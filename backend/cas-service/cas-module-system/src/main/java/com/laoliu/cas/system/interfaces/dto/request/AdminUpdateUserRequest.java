package com.laoliu.cas.system.interfaces.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员编辑用户资料请求（仅传需要修改的字段，邮箱变更直接生效无需验证码）
 *
 * @author forever-king
 */
@Data
@Schema(description = "管理员编辑用户资料请求")
public class AdminUpdateUserRequest {

    @NotNull(message = "用户 ID 不能为空")
    @Schema(description = "目标用户 ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long userId;

    @Size(min = 2, max = 50, message = "用户名长度必须在2-50之间")
    @Schema(description = "姓名", example = "张三")
    private String name;

    @Schema(description = "年级", example = "大一")
    private String grade;

    @Schema(description = "性别", example = "男")
    private String sex;

    @Min(value = 1, message = "年龄必须大于0")
    @Max(value = 150, message = "年龄不能超过150")
    @Schema(description = "年龄", example = "18")
    private Integer age;

    @Email(message = "邮箱格式不正确")
    @Schema(description = "登录邮箱（留空表示不修改）", example = "user@example.com")
    private String email;
}
