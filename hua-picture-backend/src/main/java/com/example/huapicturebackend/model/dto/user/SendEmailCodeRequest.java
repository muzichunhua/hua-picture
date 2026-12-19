package com.example.huapicturebackend.model.dto.user;

import lombok.Data;

import java.io.Serializable;

/**
 * 发送邮箱验证码请求(注册主通道)
 */
@Data
public class SendEmailCodeRequest implements Serializable {

    /**
     * 邮箱
     */
    private String email;

    /**
     * 图形验证码 id(由 /user/captcha 下发)
     */
    private String captchaId;

    /**
     * 图形验证码(用户输入,发邮件的人机验证)
     */
    private String captchaCode;

    private static final long serialVersionUID = 1L;
}
