package com.laoliu.cas.system.interfaces.controller.admin;

import com.laoliu.cas.common.annotation.RequireRole;
import com.laoliu.cas.common.api.GetUserIdViaTokenApi;
import com.laoliu.cas.common.enums.UserRoleEnum;
import com.laoliu.cas.common.result.CommonResult;
import com.laoliu.cas.system.application.service.AdminUserProfileService;
import com.laoliu.cas.system.interfaces.dto.request.AdminUpdateUserRequest;
import com.laoliu.cas.system.interfaces.dto.response.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员端用户资料编辑接口（含登录邮箱代改）
 *
 * @author forever-king
 */
@Tag(name = "用户资料管理（管理）")
@RestController
@RequestMapping("/admin/users")
@RequiredArgsConstructor
public class AdminUserProfileController {

    private final AdminUserProfileService adminUserProfileService;
    private final GetUserIdViaTokenApi getUserIdViaTokenApi;

    @Operation(summary = "编辑用户资料", description = "管理员修改指定用户的姓名、年级、性别、年龄与登录邮箱；不可修改超级管理员")
    @PutMapping("/profile")
    @RequireRole({UserRoleEnum.ADMIN, UserRoleEnum.SUPER_ADMIN})
    public CommonResult<UserResponse> updateProfile(@Valid @RequestBody AdminUpdateUserRequest request) {
        Long operatorId = getUserIdViaTokenApi.getUserId();
        return CommonResult.success("资料更新成功", adminUserProfileService.updateProfile(operatorId, request));
    }
}
