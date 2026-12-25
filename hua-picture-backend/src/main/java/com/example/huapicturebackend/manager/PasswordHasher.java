package com.example.huapicturebackend.manager;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 密码哈希工具
 * <p>
 * 新注册密码使用 BCrypt(自带随机盐,抗彩虹表与 GPU 穷举)。
 * 存量用户的历史密码为 MD5(固定盐),登录校验通过后由 UserServiceImpl 自动升级为 BCrypt,
 * 无需强制重置密码。
 */
@Component
public class PasswordHasher {

    /**
     * BCrypt 强度,10 为通用安全与性能折中(单次约 50-100ms)
     */
    private static final int BCRYPT_STRENGTH = 10;

    /**
     * 历史 MD5 固定盐,仅用于校验并升级存量老密码。
     * 等所有存量 MD5 密码在登录后自动升级为 BCrypt(或强制重置密码)完成后,可删除该常量与兼容逻辑。
     */
    private static final String LEGACY_SALT = "lihua";

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(BCRYPT_STRENGTH);

    /**
     * 生成 BCrypt 哈希(用于新注册/新密码)
     */
    public String hash(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    /**
     * 是否为 BCrypt 格式哈希($2a$/$2b$/$2y$ 开头)
     */
    public boolean isBcrypt(String stored) {
        return stored != null
                && (stored.startsWith("$2a$") || stored.startsWith("$2b$") || stored.startsWith("$2y$"));
    }

    /**
     * 校验密码:自动兼容 BCrypt 与历史 MD5
     *
     * @param rawPassword    用户输入的明文密码
     * @param storedPassword 数据库中的密码串
     * @return 是否匹配
     */
    public boolean matches(String rawPassword, String storedPassword) {
        if (rawPassword == null || storedPassword == null) {
            return false;
        }
        if (isBcrypt(storedPassword)) {
            return encoder.matches(rawPassword, storedPassword);
        }
        // 存量 MD5(固定盐)兜底校验
        String legacy = md5(rawPassword + LEGACY_SALT);
        return legacy.equalsIgnoreCase(storedPassword);
    }

    /**
     * 是否为历史 MD5 格式(非 BCrypt),用于登录时判断是否需要升级
     */
    public boolean needsUpgrade(String storedPassword) {
        return storedPassword != null && !isBcrypt(storedPassword);
    }

    /**
     * 计算历史 MD5(仅用于兼容校验与造数据,新密码一律 BCrypt)
     */
    public String md5(String text) {
        return org.springframework.util.DigestUtils.md5DigestAsHex(text.getBytes());
    }
}
