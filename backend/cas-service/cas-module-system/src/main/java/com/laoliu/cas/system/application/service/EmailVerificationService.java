package com.laoliu.cas.system.application.service;

/**
 * @author forever-king
 */
public interface EmailVerificationService {

    /** 注册/重置密码验证码的 Redis key 前缀 */
    String CODE_PREFIX = "verification_code:";

    /** 更改邮箱时「原邮箱」验证码的 Redis key 前缀（独立命名空间，避免与注册/重置码互相覆盖） */
    String OLD_EMAIL_CODE_PREFIX = "email_change:old:";

    /** 更改邮箱时「新邮箱」验证码的 Redis key 前缀 */
    String NEW_EMAIL_CODE_PREFIX = "email_change:new:";

    /** 发送邮箱验证码 */
    void sendVerificationCode(String email);

    /** 向当前登录用户的原邮箱发送「更改邮箱」专用验证码 */
    void sendOldEmailCode(String email);

    /** 向待绑定的新邮箱发送「更改邮箱」专用验证码 */
    void sendNewEmailCode(String email);
}
