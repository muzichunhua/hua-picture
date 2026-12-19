package com.example.huapicturebackend.manager;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 本地开发用的 mock 邮件发送器:不真正发邮件,只把验证码打印到日志
 * <p>由 email.mock=true 时生效
 */
@Component
@ConditionalOnProperty(name = "email.mock", havingValue = "true")
@Slf4j
public class LocalLogMailSender implements EmailCodeSender {

    @Override
    public void sendCode(String email, String code) {
        log.warn("【mock 邮件】向邮箱 {} 发送验证码:{}", email, code);
    }
}
