package com.example.huapicturebackend.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.huapicturebackend.constant.UserConstant;
import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import com.example.huapicturebackend.exception.ThrowUtils;
import com.example.huapicturebackend.manager.PasswordHasher;
import com.example.huapicturebackend.manager.auth.StpKit;
import com.example.huapicturebackend.model.dto.user.UserQueryRequest;
import com.example.huapicturebackend.model.entity.User;
import com.example.huapicturebackend.model.enums.UserRoleEnum;
import com.example.huapicturebackend.model.vo.LoginUserVO;
import com.example.huapicturebackend.model.vo.UserVO;
import com.example.huapicturebackend.service.CaptchaService;
import com.example.huapicturebackend.service.EmailCodeService;
import com.example.huapicturebackend.service.UserService;
import com.example.huapicturebackend.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
* @author TR
* @description 针对表【user(用户)】的数据库操作Service实现
* @createDate 2026-10-19 14:29:18
*/
@Service
@Slf4j
public class UserServiceImpl extends ServiceImpl<UserMapper, User>
    implements UserService{

    /**
     * 允许排序的字段白名单,防止 sortField 直接拼接进 SQL 造成注入
     */
    private static final List<String> ALLOWED_SORT_FIELDS = Arrays.asList(
            "id", "userAccount", "userName", "userAvatar", "userProfile",
            "userRole", "createTime", "editTime", "updateTime");

    /**
     * 同一 IP 每日注册上限(防批量注册)
     */
    private static final long DAILY_REGISTER_LIMIT_PER_IP = 10;

    /**
     * 登录失败上限:同一账号连续失败达到该次数后锁定
     */
    private static final int LOGIN_FAIL_LIMIT = 5;

    /**
     * 登录失败计数/锁定时长(秒):15 分钟内未成功则计数自然过期
     */
    private static final long LOGIN_FAIL_WINDOW_SECONDS = 15 * 60;

    /**
     * 登录失败达到该次数后,后续尝试必须携带图形验证码
     */
    private static final int LOGIN_CAPTCHA_THRESHOLD = 3;

    /**
     * 同一 IP 登录失败达到该次数后,该 IP 后续任何账号登录都必须携带图形验证码
     * (防止攻击者每换一个账号只试 3 次绕过按账号阈值,即密码喷洒)
     */
    private static final int LOGIN_IP_CAPTCHA_THRESHOLD = 10;

    @Resource
    private EmailCodeService emailCodeService;

    @Resource
    private CaptchaService captchaService;

    @Resource
    private PasswordHasher passwordHasher;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 用户注册(需先通过邮箱验证码校验,防暴力注册)
     * @param userAccount 用户账号
     * @param userPassword 用户密码
     * @param checkPassword 确认密码
     * @param email 邮箱
     * @param code 邮箱验证码
     * @param userIp 用户 IP
     * @return 注册结果，0：失败，1：成功
     */
    @Override
    public long userRegister(String userAccount, String userPassword, String checkPassword,
                             String email, String code, String userIp) {
        // 校验参数
        if (StrUtil.hasBlank(userAccount, userPassword, checkPassword, email, code)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }
        if (userAccount.length() < 1 || userAccount.length() > 16) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "账号长度必须在1-16之间");
        }
        if (userPassword.length() < 8 || userPassword.length() > 16) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "密码长度必须在8-16之间");
        }
        if (!userPassword.equals(checkPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "两次输入密码不一致");
        }
        // 同一 IP 每日注册上限,防止批量注册
        String ipKey = "register:ip:" + userIp;
        String ipCount = stringRedisTemplate.opsForValue().get(ipKey);
        long registerCount = StrUtil.isBlank(ipCount) ? 0 : Long.parseLong(ipCount);
        if (registerCount >= DAILY_REGISTER_LIMIT_PER_IP) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "今日注册次数已达上限,请明天再试");
        }
        // 先校验邮箱验证码(一次性,校验通过后立即失效),
        // 再做账号/邮箱唯一性判断: 未持有有效验证码的匿名用户无法通过"账号已存在"提示枚举账号
        emailCodeService.verifyEmailCode(email, code);
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userAccount", userAccount);
        long count = baseMapper.selectCount(queryWrapper);
        if (count > 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "账号已存在");
        }
        QueryWrapper<User> emailQueryWrapper = new QueryWrapper<>();
        emailQueryWrapper.eq("email", email);
        if (baseMapper.selectCount(emailQueryWrapper) > 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "该邮箱已注册");
        }
        // 加密密码(BCrypt,含随机盐)
        String encryptPassword = getEncryptPassword(userPassword);
        // 保存用户
        User user = new User();
        user.setUserAccount(userAccount);
        user.setUserPassword(encryptPassword);
        user.setEmail(email);
        // 默认昵称与账号一致,用户可在个人中心修改
        user.setUserName(userAccount);
        user.setUserRole(UserRoleEnum.USER.getValue());
        try {
            boolean saveResult = this.save(user);
            if (!saveResult) {
                throw new BusinessException(ErrorCode.SYSTEM_ERROR, "注册失败");
            }
        } catch (DuplicateKeyException e) {
            // 并发场景下唯一索引兜底,防止重复注册
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "账号或邮箱已注册");
        }
        // 注册成功后 IP 计数自增(首次设置时过期时间到当天 24 点)
        Long newCount = stringRedisTemplate.opsForValue().increment(ipKey);
        if (newCount != null && newCount == 1) {
            stringRedisTemplate.expire(ipKey, Duration.between(LocalDateTime.now(),
                    LocalDateTime.now().with(LocalTime.MAX)));
        }
        return user.getId();
    }


    @Override
    public User getLoginUser(HttpServletRequest request) {
        // 判断用户是否登录(使用 getSession(false),避免匿名请求生成 JSESSIONID 会话)
        HttpSession session = request.getSession(false);
        Object loginUser = session == null ? null : session.getAttribute(UserConstant.IS_LOGIN);
        User currentUser = (User) loginUser;
        if (currentUser == null || currentUser.getId() == null || currentUser.getId() <= 0) {
            log.info("用户未登录");
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }
        Long userId = currentUser.getId();
        currentUser = this.getById(userId);
        if (currentUser == null) {
            log.info("用户不存在");
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);

        }
        return currentUser;

    }

    @Override
    public boolean userLogout(HttpServletRequest request) {
        // 判断用户是否登录(使用 getSession(false),避免匿名请求生成会话)
        HttpSession session = request.getSession(false);
        Object loginUser = session == null ? null : session.getAttribute(UserConstant.IS_LOGIN);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR);
        }
        // 标记登录状态为false
        session.removeAttribute(UserConstant.IS_LOGIN);
        // 清除 Sa-Token 登录态
        StpKit.SPACE.logout();
        return true;
    }

    /**
     * 用户登录(BCrypt 校验,兼容存量 MD5 自动升级;连续失败锁定 + 图形验证码防暴破)
     * @param userAccount 用户账号
     * @param userPassword 用户密码
     * @param captchaId 图形验证码 id(失败达到阈值后必填)
     * @param captchaCode 图形验证码(失败达到阈值后必填)
     * @return 登录结果，0：失败，1：成功
     */
    @Override
    public LoginUserVO userLogin(String userAccount, String userPassword,
                                 String captchaId, String captchaCode, HttpServletRequest request) {
        // 校验参数
        if(StrUtil.hasBlank(userAccount,userPassword)){
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"参数不能为空");
        }
        if (userAccount.length() < 1 || userAccount.length() > 16){
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"账号长度必须在1-16之间");
        }
        // 登录不强制最小长度:存量账号密码可能为早期规则下的 6 位,仅限制最大长度
        if (userPassword.length() > 64){
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"密码长度必须在64位以内");
        }
        String clientIp = resolveClientIp(request);
        // IP 级限流:防止攻击者每换一个账号试 3 次(密码喷洒)绕过按账号的验证码阈值
        String ipFailKey = "login:ip:fail:" + clientIp;
        String ipFailCountStr = stringRedisTemplate.opsForValue().get(ipFailKey);
        long ipFailCount = StrUtil.isBlank(ipFailCountStr) ? 0 : Long.parseLong(ipFailCountStr);
        if (ipFailCount >= LOGIN_IP_CAPTCHA_THRESHOLD) {
            // IP 失败次数达到阈值后,后续任意账号登录必须通过图形验证码
            captchaService.verifyCaptcha(captchaId, captchaCode);
        }
        // 锁定检查:连续失败达到上限后,在锁定窗口内禁止登录,防止密码暴力穷举
        String failKey = "login:fail:" + userAccount;
        String failCountStr = stringRedisTemplate.opsForValue().get(failKey);
        long failCount = StrUtil.isBlank(failCountStr) ? 0 : Long.parseLong(failCountStr);
        if (failCount >= LOGIN_FAIL_LIMIT) {
            Long ttl = stringRedisTemplate.getExpire(failKey, TimeUnit.SECONDS);
            long remainMinutes = ttl == null || ttl <= 0 ? 15 : (ttl + 59) / 60;
            throw new BusinessException(ErrorCode.OPERATION_ERROR,
                    "登录失败次数过多,账号已锁定,请 " + remainMinutes + " 分钟后再试");
        }
        // 失败达到阈值后,必须通过图形验证码,增加脚本穷举成本
        if (failCount >= LOGIN_CAPTCHA_THRESHOLD) {
            captchaService.verifyCaptcha(captchaId, captchaCode);
        }
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userAccount", userAccount);
        User user = this.baseMapper.selectOne(queryWrapper);
        boolean matched = user != null && passwordHasher.matches(userPassword, user.getUserPassword());
        if (!matched) {
            // 账号维度失败计数:每次失败刷新 15 分钟窗口,连续失败才累计到锁定
            Long newFailCount = stringRedisTemplate.opsForValue().increment(failKey);
            if (newFailCount != null && newFailCount >= 1) {
                stringRedisTemplate.expire(failKey, LOGIN_FAIL_WINDOW_SECONDS, TimeUnit.SECONDS);
            }
            // IP 维度失败计数:用于密码喷洒防护(同一 IP 对不同账号试错)
            Long newIpFailCount = stringRedisTemplate.opsForValue().increment(ipFailKey);
            if (newIpFailCount != null && newIpFailCount >= 1) {
                stringRedisTemplate.expire(ipFailKey, LOGIN_FAIL_WINDOW_SECONDS, TimeUnit.SECONDS);
            }
            // 不区分"账号不存在"与"密码错误",防止账号枚举
            if (user == null) {
                log.info("账号或密码错误(账号不存在): {}", userAccount);
            } else {
                log.info("账号或密码错误: {}", userAccount);
            }
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "账号或密码错误");
        }
        // 存量 MD5 密码在登录成功后透明升级为 BCrypt,后续登录用新哈希
        if (passwordHasher.needsUpgrade(user.getUserPassword())) {
            String upgraded = passwordHasher.hash(userPassword);
            User upgradeUser = new User();
            upgradeUser.setId(user.getId());
            upgradeUser.setUserPassword(upgraded);
            this.updateById(upgradeUser);
            user.setUserPassword(upgraded);
        }
        // 登录成功:清除账号失败计数(IP 计数保留,持续累计可识别集中试错)
        stringRedisTemplate.delete(failKey);
        // 标记登录状态;登录成功后更换 Session ID,防止会话固定攻击
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        session.setAttribute(UserConstant.IS_LOGIN, user);
        // 记录用户登录态到 Sa-Token,便于空间鉴权时使用
        // (注意保证该用户信息与 Session 中的信息过期时间一致)
        StpKit.SPACE.login(user.getId());
        StpKit.SPACE.getSession().set(UserConstant.USER_LOGIN_STATE, user);

        return this.getLoginUserVO(user);
    }

    /**
     * 解析客户端真实 IP(用于登录 IP 级限流)
     * <p>
     * 生产环境经 Nginx 反代,{@code getRemoteAddr()} 拿到的是 127.0.0.1,
     * 因此优先使用 Nginx 设置的 X-Real-IP / X-Forwarded-For 第一段。
     * 仅当请求来自本机反代时才信任这些头,防止客户端直接伪造。
     */
    private static String resolveClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        boolean fromTrustedProxy = "127.0.0.1".equals(remoteAddr) || "0:0:0:0:0:0:0:1".equals(remoteAddr)
                || "::1".equals(remoteAddr);
        if (fromTrustedProxy) {
            // Nginx 的 proxy_set_header X-Real-IP $remote_addr 直接写入真实客户端地址,不可被客户端伪造
            String realIp = request.getHeader("X-Real-IP");
            if (StrUtil.isNotBlank(realIp)) {
                return realIp.trim();
            }
            // X-Forwarded-For 形如 "客户端伪造值, 真实客户端, 代理",取最右侧一段才是可信的客户端地址
            String forwarded = request.getHeader("X-Forwarded-For");
            if (StrUtil.isNotBlank(forwarded)) {
                String[] parts = forwarded.split(",");
                return parts[parts.length - 1].trim();
            }
        }
        return remoteIpFallback(remoteAddr);
    }

    private static String remoteIpFallback(String remoteAddr) {
        return StrUtil.isBlank(remoteAddr) ? "unknown" : remoteAddr;
    }





     /**
     * 获取登录用户VO
     * @param user 用户
     * @return 登录用户VO
     */
    @Override
    public LoginUserVO getLoginUserVO(User user) {
        //校验用户是否存在
        if (user == null) {
            return null;
        }
        LoginUserVO loginUserVO = new LoginUserVO();
        BeanUtil.copyProperties(user, loginUserVO);
        return loginUserVO;
    }

    @Override
    public UserVO getPublicUserVO(User user) {
        if (user == null) {
            return null;
        }
        UserVO userVO = new UserVO();
        userVO.setId(user.getId());
        userVO.setUserName(user.getUserName());
        userVO.setUserAvatar(user.getUserAvatar());
        userVO.setUserProfile(user.getUserProfile());
        return userVO;
    }

    @Override
    public UserVO getUserVO(User user) {
        if (user == null) {
            return null;
        }
        UserVO userVO = new UserVO();
        BeanUtil.copyProperties(user, userVO);
        // 手机号/邮箱脱敏展示,保护用户隐私
        userVO.setPhone(maskPhone(user.getPhone()));
        userVO.setEmail(maskEmail(user.getEmail()));
        return userVO;
    }

    /**
     * 手机号脱敏:138****1234(仅保留前 3 后 4 位)
     */
    private String maskPhone(String phone) {
        if (StrUtil.isBlank(phone) || phone.length() != 11) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(7);
    }

    /**
     * 邮箱脱敏:l***@qq.com(仅保留首字符和域名)
     */
    private String maskEmail(String email) {
        if (StrUtil.isBlank(email) || !email.contains("@")) {
            return email;
        }
        return email.charAt(0) + "***" + email.substring(email.indexOf("@"));
    }

    /**
     * 获取脱敏用户VO列表
     * @param users 用户列表
     * @return 用户VO列表
     */
    @Override
    public List<UserVO> getUserVOList(List<User> users) {
        if (CollUtil.isEmpty(users)) {
            return new ArrayList<>();
        }
        return users.stream().map(this::getUserVO).collect(Collectors.toList());
    }

    @Override
    public QueryWrapper<User> getQueryWrapper(UserQueryRequest userQueryRequest) {
        if (userQueryRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }
        Long id = userQueryRequest.getId();
        String userName = userQueryRequest.getUserName();
        String userAccount = userQueryRequest.getUserAccount();
        String userProfile = userQueryRequest.getUserProfile();
        String userRole = userQueryRequest.getUserRole();
        int pageNum = userQueryRequest.getPageNum();
        int pageSize = userQueryRequest.getPageSize();
        String sortField = userQueryRequest.getSortField();
        String sortOrder = userQueryRequest.getSortOrder();
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(ObjUtil.isNotNull(id), "id", id);
        queryWrapper.like(StrUtil.isNotBlank(userName), "userName", userName);
        queryWrapper.like(StrUtil.isNotBlank(userAccount), "userAccount", userAccount);
        queryWrapper.like(StrUtil.isNotBlank(userProfile), "userProfile", userProfile);
        queryWrapper.eq(StrUtil.isNotBlank(userRole), "userRole", userRole);
        // 排序:仅允许白名单字段参与排序,防止 SQL 注入
        if (StrUtil.isNotBlank(sortField)) {
            ThrowUtils.throwIf(!ALLOWED_SORT_FIELDS.contains(sortField),
                    ErrorCode.PARAMS_ERROR, "不支持的排序字段: " + sortField);
            // ascend 或未传时升序,descend 降序
            queryWrapper.orderBy(true, !"descend".equals(sortOrder), sortField);
        }

        return queryWrapper;
    }

    /**
     * 加密用户密码(BCrypt 随机盐)
     * @param userPassword 用户密码
     * @return 加密后的密码
     */
    @Override
    public String getEncryptPassword(String userPassword) {
        return passwordHasher.hash(userPassword);
    }


    @Override
    public boolean isAdmin(User user) {
        return user != null && UserRoleEnum.ADMIN.getValue().equals(user.getUserRole());
    }

}





