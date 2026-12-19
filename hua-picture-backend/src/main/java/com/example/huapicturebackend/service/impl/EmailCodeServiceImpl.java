package com.example.huapicturebackend.service.impl;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.manager.EmailCodeSender;
import com.example.huapicturebackend.service.CaptchaService;
import com.example.huapicturebackend.service.EmailCodeService;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

/**
 * 邮箱验证码服务实现(基于 Redis 存储验证码与防刷计数)
 * <p>
 * Redis Key 设计:
 * email:code:{email}      验证码,TTL 5 分钟,校验通过或错误超限后删除
 * email:cooldown:{email}  发送冷却标记,TTL 60 秒
 * email:daily:{email}     当日发送次数计数,TTL 到当天结束
 * email:attempts:{email}  验证码错误次数计数,TTL 5 分钟
 */
@Service
public class EmailCodeServiceImpl implements EmailCodeService {

    /**
     * 发送冷却时间(秒)
     */
    private static final long SEND_COOLDOWN_SECONDS = 60;

    /**
     * 每日发送上限
     */
    private static final long DAILY_SEND_LIMIT = 10;

    /**
     * 验证码有效期(分钟)
     */
    private static final long CODE_TTL_MINUTES = 5;

    /**
     * 验证码最大错误次数,超过后作废需重新获取
     */
    private static final int MAX_VERIFY_ATTEMPTS = 5;

    /**
     * 邮箱格式
     */
    private static final String EMAIL_PATTERN = "^[\\w.%+-]+@[\\w-]+(\\.[\\w-]+)+$";

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private EmailCodeSender emailCodeSender;

    @Resource
    private CaptchaService captchaService;

    @Override
    public void sendEmailCode(String email, String captchaId, String captchaCode, String userIp) {
        validEmail(email);
        // 1. 60 秒发送冷却(用 setIfAbsent 保证原子性,防并发绕过)
        String cooldownKey = "email:cooldown:" + email;
        Boolean locked = stringRedisTemplate.opsForValue()
                .setIfAbsent(cooldownKey, "1", SEND_COOLDOWN_SECONDS, TimeUnit.SECONDS);
        if (locked == null || !locked) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "发送太频繁,请 60 秒后再试");
        }
        try {
            // 2. 每日发送上限
            String dailyKey = "email:daily:" + email;
            String dailyCount = stringRedisTemplate.opsForValue().get(dailyKey);
            long count = StrUtil.isBlank(dailyCount) ? 0 : Long.parseLong(dailyCount);
            if (count >= DAILY_SEND_LIMIT) {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "今日发送次数已达上限,请明天再试");
            }
            // 3. 图形验证码(人机验证,防批量刷邮件轰炸,一次性使用)
            captchaService.verifyCaptcha(captchaId, captchaCode);
            // 4. 生成验证码并存储(先写 Redis 再发邮件,避免邮件发出但验证码没存上的情况)
            String code = RandomUtil.randomNumbers(6);
            stringRedisTemplate.opsForValue()
                    .set("email:code:" + email, code, CODE_TTL_MINUTES, TimeUnit.MINUTES);
            // 5. 发送邮件
            emailCodeSender.sendCode(email, code);
            // 6. 每日计数自增(首次设置时过期时间到当天 24 点)
            Long newCount = stringRedisTemplate.opsForValue().increment(dailyKey);
            if (newCount != null && newCount == 1) {
                stringRedisTemplate.expire(dailyKey, Duration.between(LocalDateTime.now(),
                        LocalDateTime.now().with(LocalTime.MAX)));
            }
        } catch (BusinessException e) {
            // 发送失败时释放冷却,允许用户立即重试
            stringRedisTemplate.delete(cooldownKey);
            throw e;
        }
    }

    @Override
    public void verifyEmailCode(String email, String code) {
        validEmail(email);
        if (StrUtil.isBlank(code)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "验证码不能为空");
        }
        String codeKey = "email:code:" + email;
        String attemptsKey = "email:attempts:" + email;
        // Lua 脚本原子完成"比对成功则删除":并发提交同一验证码时只有一个请求能通过
        Long result = stringRedisTemplate.execute(VERIFY_SCRIPT,
                Arrays.asList(codeKey, attemptsKey), code.trim());
        if (result != null && result == 1L) {
            // 校验通过:验证码已由脚本原子删除(一次性),错误计数一并清除
            return;
        }
        if (result != null && result == -1L) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "验证码已过期,请重新获取");
        }
        if (result != null && result == 2L) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "验证码错误次数过多,请重新获取");
        }
        // 校验失败(未达到上限):脚本内已自增错误次数
        String attemptsStr = stringRedisTemplate.opsForValue().get(attemptsKey);
        long attempts = StrUtil.isBlank(attemptsStr) ? 1 : Long.parseLong(attemptsStr);
        long remain = MAX_VERIFY_ATTEMPTS - attempts;
        throw new BusinessException(ErrorCode.OPERATION_ERROR, "验证码错误,还剩 " + remain + " 次机会");
    }

    /**
     * 原子校验脚本:
     * KEYS[1]=验证码 key, KEYS[2]=错误次数 key, ARGV[1]=用户输入
     * 返回: 1-校验通过(已删除验证码与错误计数); -1-验证码不存在/已过期;
     *       2-校验失败且达到错误上限(已作废验证码); 0-校验失败(已累计错误次数)
     */
    private static final DefaultRedisScript<Long> VERIFY_SCRIPT = new DefaultRedisScript<>(
            "local stored = redis.call('GET', KEYS[1]) " +
            "if not stored then return -1 end " +
            "if stored == ARGV[1] then " +
            "  redis.call('DEL', KEYS[1]) " +
            "  redis.call('DEL', KEYS[2]) " +
            "  return 1 " +
            "end " +
            "local attempts = redis.call('INCR', KEYS[2]) " +
            "if attempts == 1 then redis.call('EXPIRE', KEYS[2], 300) end " +
            "if attempts >= " + MAX_VERIFY_ATTEMPTS + " then " +
            "  redis.call('DEL', KEYS[1]) " +
            "  redis.call('DEL', KEYS[2]) " +
            "  return 2 " +
            "end " +
            "return 0",
            Long.class);

    /**
     * 邮箱格式校验
     */
    private void validEmail(String email) {
        if (StrUtil.isBlank(email) || !email.matches(EMAIL_PATTERN)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "邮箱格式不正确");
        }
    }
}
