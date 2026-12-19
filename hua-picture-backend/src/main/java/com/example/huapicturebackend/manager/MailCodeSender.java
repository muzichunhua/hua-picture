package com.example.huapicturebackend.manager;

import com.example.huapicturebackend.exception.BusinessException;
import com.example.huapicturebackend.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;

/**
 * QQ 邮箱 SMTP 发送器(注册主通道,生产环境使用)
 * <p>由 email.mock=false 时生效。
 * 需先开通 QQ 邮箱的 SMTP 服务并获取授权码:
 * QQ 邮箱 → 设置 → 账户 → 开启 POP3/SMTP 服务 → 生成授权码
 * 授权码作为密码填入 spring.mail.password(环境变量 MAIL_PASSWORD)
 */
@Component
@ConditionalOnProperty(name = "email.mock", havingValue = "false", matchIfMissing = false)
@Slf4j
public class MailCodeSender implements EmailCodeSender {

    @Value("${spring.mail.username}")
    private String from;

    @Resource
    private JavaMailSender javaMailSender;

    @Override
    public void sendCode(String email, String code) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(email);
            message.setSubject("【华图】注册验证码");
            message.setText("您的验证码为:" + code + ",5 分钟内有效,请勿泄露给他人。");
            javaMailSender.send(message);
            log.info("邮件验证码发送成功: {}", email);
        } catch (Exception e) {
            log.error("邮件验证码发送失败: {}", email, e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "邮件发送失败,请稍后重试");
        }
    }
}
