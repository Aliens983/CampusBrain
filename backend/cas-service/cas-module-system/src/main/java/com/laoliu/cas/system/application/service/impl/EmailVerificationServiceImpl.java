package com.laoliu.cas.system.application.service.impl;

import com.laoliu.cas.common.exception.BusinessException;
import com.laoliu.cas.common.exception.code.UserErrorCode;
import com.laoliu.cas.common.util.CodeGenerator;
import com.laoliu.cas.infra.api.email.EmailService;
import com.laoliu.cas.redis.util.RedisUtil;
import com.laoliu.cas.system.application.service.EmailVerificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * @author forever-king
 */
@Service
@RequiredArgsConstructor
public class EmailVerificationServiceImpl implements EmailVerificationService {

    private final EmailService emailService;
    private final RedisUtil redisUtil;

    @Override
    public void sendVerificationCode(String email) {
        sendScopedCode("verification_code:", "rate_limit:email:", email,
                "校园预约系统 - 邮箱验证码", "您的验证码是：%s，5 分钟内有效，请勿泄露给他人。");
    }

    @Override
    public void sendOldEmailCode(String email) {
        sendScopedCode(OLD_EMAIL_CODE_PREFIX, "rate_limit:email_change:old:", email,
                "校园预约系统 - 更改邮箱（原邮箱验证）",
                "您正在申请更改登录邮箱，原邮箱验证码是：%s，5 分钟内有效。如非本人操作请忽略。");
    }

    @Override
    public void sendNewEmailCode(String email) {
        sendScopedCode(NEW_EMAIL_CODE_PREFIX, "rate_limit:email_change:new:", email,
                "校园预约系统 - 更改邮箱（新邮箱验证）",
                "您正在绑定新的登录邮箱，新邮箱验证码是：%s，5 分钟内有效。如非本人操作请忽略。");
    }

    /** 统一的验证码签发：60 秒频控 + 6 位数字码 + Redis 300 秒有效. */
    private void sendScopedCode(String codePrefix, String ratePrefix, String email,
                                String subject, String contentTemplate) {
        if (email == null || email.isEmpty()) {
            throw new BusinessException(UserErrorCode.EMAIL_NOT_PROVIDED);
        }

        String rateLimitKey = ratePrefix + email;
        String lastSendTime = redisUtil.getVerificationCode(rateLimitKey);
        if (lastSendTime != null) {
            throw new BusinessException(UserErrorCode.EMAIL_SEND_TOO_FREQUENTLY);
        }

        String code = CodeGenerator.generateCode();
        redisUtil.setVerificationCode(codePrefix + email, code, 300);
        redisUtil.setVerificationCode(rateLimitKey, "1", 60);

        emailService.sendEmail(email, subject, String.format(contentTemplate, code));
    }
}
