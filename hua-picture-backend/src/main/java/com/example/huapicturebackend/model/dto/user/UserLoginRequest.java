package com.example.huapicturebackend.model.dto.user;

import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserLoginRequest implements Serializable {

    private static final long serialVersionUID = -8601933066827629178L;

    /**
     * 用户账号
     */
    private String userAccount;
    /**
     * 用户密码
     */
    private String userPassword;
    /**
     * 图形验证码 id(连续登录失败达到阈值后必填)
     */
    private String captchaId;
    /**
     * 图形验证码(连续登录失败达到阈值后必填)
     */
    private String captchaCode;

}
