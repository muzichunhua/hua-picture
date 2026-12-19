package com.example.huapicturebackend.service;

/**
 * 邮箱验证码服务(注册主通道)
 */
public interface EmailCodeService {

    /**
     * 发送邮箱验证码
     * <p>内置防刷策略:图形验证码(人机验证)、60 秒发送冷却、每日发送上限、邮箱格式校验
     *
     * @param email       邮箱
     * @param captchaId   图形验证码 id
     * @param captchaCode 图形验证码(用户输入)
     * @param userIp      用户 IP
     */
    void sendEmailCode(String email, String captchaId, String captchaCode, String userIp);

    /**
     * 校验邮箱验证码(一次性,校验通过后立即失效)
     * <p>内置防爆破策略:验证码 5 分钟过期、最多错误 5 次,超过则作废需重新获取
     *
     * @param email 邮箱
     * @param code  验证码
     */
    void verifyEmailCode(String email, String code);
}
