package com.example.huapicturebackend.manager;

/**
 * 邮箱验证码发送器接口(注册主通道)
 * <p>本地开发使用 mock 实现(验证码打印到日志),生产环境使用 QQ 邮箱 SMTP 实现,
 * 通过配置 email.mock 切换。
 * <p>注意:接口名不能叫 MailSender,会与 Spring Boot 自动配置的 mailSender Bean 冲突。
 */
public interface EmailCodeSender {

    /**
     * 发送邮箱验证码
     *
     * @param email 收件邮箱
     * @param code  验证码
     */
    void sendCode(String email, String code);
}
