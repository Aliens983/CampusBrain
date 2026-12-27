package com.laoliu.cas.system.interfaces.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 用户自助更改登录邮箱请求（需原邮箱与新邮箱双验证码）
 *
 * @author forever-king
 */
@Data
@Schema(description = "更改登录邮箱请求")
public class ChangeEmailRequest {

    @NotBlank(message = "新邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    @Schema(description = "待绑定的新邮箱", requiredMode = Schema.RequiredMode.REQUIRED, example = "new@example.com")
    private String newEmail;

    @NotBlank(message = "原邮箱验证码不能为空")
    @Pattern(regexp = "\\d{6}", message = "验证码为 6 位数字")
    @Schema(description = "原邮箱收到的 6 位验证码", requiredMode = Schema.RequiredMode.REQUIRED)
    private String oldEmailCode;

    @NotBlank(message = "新邮箱验证码不能为空")
    @Pattern(regexp = "\\d{6}", message = "验证码为 6 位数字")
    @Schema(description = "新邮箱收到的 6 位验证码", requiredMode = Schema.RequiredMode.REQUIRED)
    private String newEmailCode;
}
