package com.laoliu.cas.system.application.service;

import com.laoliu.cas.system.interfaces.dto.request.ChangeEmailRequest;

/**
 * 当前登录用户自助更改登录邮箱（原邮箱 + 新邮箱双验证码）
 *
 * @author forever-king
 */
public interface EmailChangeService {

    /** 向当前登录用户的原邮箱发送更改邮箱验证码 */
    void sendOldEmailCode(Long userId);

    /** 向待绑定的新邮箱发送更改邮箱验证码 */
    void sendNewEmailCode(Long userId, String newEmail);

    /** 校验双验证码并更新登录邮箱 */
    void changeEmail(Long userId, ChangeEmailRequest request);
}
