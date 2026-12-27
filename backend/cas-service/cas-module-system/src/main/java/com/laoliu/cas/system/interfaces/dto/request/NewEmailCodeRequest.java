package com.laoliu.cas.system.interfaces.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 向待绑定的新邮箱发送验证码请求
 *
 * @author forever-king
 */
@Data
@Schema(description = "新邮箱验证码发送请求")
public class NewEmailCodeRequest {

    @NotBlank(message = "邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    @Schema(description = "待绑定的新邮箱", requiredMode = Schema.RequiredMode.REQUIRED, example = "new@example.com")
    private String to;
}
