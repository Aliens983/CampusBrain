package com.laoliu.cas.system.application.service;

import com.laoliu.cas.system.interfaces.dto.request.AdminUpdateUserRequest;
import com.laoliu.cas.system.interfaces.dto.response.UserResponse;

/**
 * 管理员编辑用户资料（含登录邮箱更正，无需验证码）
 *
 * @author forever-king
 */
public interface AdminUserProfileService {

    /** 更新指定用户资料并返回更新后的用户信息 */
    UserResponse updateProfile(Long operatorId, AdminUpdateUserRequest request);
}
