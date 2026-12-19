package com.example.huapicturebackend.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 图形验证码响应
 */
@Data
public class CaptchaVO implements Serializable {

    /**
     * 验证码 id(校验时需原样带回)
     */
    private String captchaId;

    /**
     * 验证码图片(base64 data URI,可直接作为 img src)
     */
    private String imageBase64;

    private static final long serialVersionUID = 1L;
}
