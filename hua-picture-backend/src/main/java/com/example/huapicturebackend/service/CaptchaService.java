package com.example.huapicturebackend.service;

import com.example.huapicturebackend.model.vo.CaptchaVO;

/**
 * 图形验证码服务(服务端生成,零外部依赖零成本,替代短信验证码)
 */
public interface CaptchaService {

    /**
     * 生成图形验证码并返回(id + base64 图片)
     *
     * @return 验证码信息
     */
    CaptchaVO getCaptcha();

    /**
     * 校验图形验证码
     * <p>一次性使用:无论校验对错,校验一次后立即失效,防止暴力重试
     *
     * @param captchaId   验证码 id
     * @param captchaCode 用户输入的验证码
     */
    void verifyCaptcha(String captchaId, String captchaCode);
}
