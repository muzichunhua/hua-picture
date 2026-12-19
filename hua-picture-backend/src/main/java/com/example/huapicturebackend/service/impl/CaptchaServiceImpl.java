package com.example.huapicturebackend.service.impl;

import cn.hutool.captcha.CaptchaUtil;
import cn.hutool.captcha.LineCaptcha;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.model.vo.CaptchaVO;
import com.example.huapicturebackend.service.CaptchaService;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.concurrent.TimeUnit;

    /**
     * 图形验证码服务实现
     * <p>
     * Redis Key 设计:captcha:code:{captchaId} 验证码答案,TTL 2 分钟,
     * 校验时通过 getAndDelete 原子取出并删除(一次性消费,并发只有一个请求能拿到)。
     */
@Service
public class CaptchaServiceImpl implements CaptchaService {

    /**
     * 验证码有效期(分钟)
     */
    private static final long CAPTCHA_TTL_MINUTES = 2;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public CaptchaVO getCaptcha() {
        // 生成 4 位字符的干扰线验证码(宽 200 高 80)
        LineCaptcha captcha = CaptchaUtil.createLineCaptcha(200, 80, 4, 30);
        String code = captcha.getCode();
        String captchaId = IdUtil.simpleUUID();
        // 答案存 Redis,2 分钟过期
        stringRedisTemplate.opsForValue()
                .set("captcha:code:" + captchaId, code, CAPTCHA_TTL_MINUTES, TimeUnit.MINUTES);
        CaptchaVO captchaVO = new CaptchaVO();
        captchaVO.setCaptchaId(captchaId);
        // 注意用 getImageBase64Data() 返回带 data:image/png;base64, 前缀的 data URI,
        // getImageBase64() 返回的是纯 base64,img 标签无法直接显示
        captchaVO.setImageBase64(captcha.getImageBase64Data());
        return captchaVO;
    }

    @Override
    public void verifyCaptcha(String captchaId, String captchaCode) {
        if (StrUtil.isBlank(captchaId) || StrUtil.isBlank(captchaCode)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "验证码不能为空");
        }
        String key = "captcha:code:" + captchaId;
        // 原子取出并删除(getAndDelete):一次性消费,并发请求只有一个能拿到答案
        String storedCode;
        try {
            storedCode = stringRedisTemplate.opsForValue().getAndDelete(key);
        } catch (Exception e) {
            // 低版本 Spring Data Redis 或异常兜底:先读后删(仍保持一次性)
            storedCode = stringRedisTemplate.opsForValue().get(key);
            stringRedisTemplate.delete(key);
        }
        if (StrUtil.isBlank(storedCode)) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "验证码已过期,请点击图片刷新");
        }
        if (!storedCode.equalsIgnoreCase(captchaCode.trim())) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "验证码错误,请重新输入");
        }
    }
}
