package com.laoliu.cas.system.application.service.impl;

import com.laoliu.cas.common.exception.BusinessException;
import com.laoliu.cas.common.exception.ResourceNotFoundException;
import com.laoliu.cas.common.exception.code.UserErrorCode;
import com.laoliu.cas.common.log.AuditLog;
import com.laoliu.cas.common.util.EmailUtil;
import com.laoliu.cas.infra.api.email.EmailService;
import com.laoliu.cas.redis.util.RedisUtil;
import com.laoliu.cas.system.application.service.EmailChangeService;
import com.laoliu.cas.system.application.service.EmailVerificationService;
import com.laoliu.cas.system.domain.entity.User;
import com.laoliu.cas.system.domain.repository.UserRepository;
import com.laoliu.cas.system.interfaces.dto.request.ChangeEmailRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 自助更改邮箱服务实现
 * <p>
 * 6 位数字验证码 5 分钟内有效，与重置密码同口径做 5 次试错锁定；
 * 旧/新邮箱验证码使用独立的 Redis 命名空间，不覆盖注册与重置密码验证码.
 *
 * @author forever-king
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailChangeServiceImpl implements EmailChangeService {

    /** 验证码最大连续试错次数 */
    private static final int MAX_CODE_FAIL = 5;
    /** 试错锁定时长（秒） */
    private static final long CODE_FAIL_LOCK_SECONDS = 15 * 60;

    private final UserRepository userRepository;
    private final EmailVerificationService emailVerificationService;
    private final EmailService emailService;
    private final RedisUtil redisUtil;

    @Override
    public void sendOldEmailCode(Long userId) {
        User user = requireUser(userId);
        emailVerificationService.sendOldEmailCode(user.getEmail());
    }

    @Override
    public void sendNewEmailCode(Long userId, String newEmail) {
        User user = requireUser(userId);
        String normalized = validateNewEmail(user, newEmail);
        emailVerificationService.sendNewEmailCode(normalized);
    }

    @Override
    public void changeEmail(Long userId, ChangeEmailRequest request) {
        User user = requireUser(userId);
        String oldEmail = user.getEmail();
        String newEmail = validateNewEmail(user, request.getNewEmail());

        String oldFailKey = "email_change:fail:old:" + userId;
        String newFailKey = "email_change:fail:new:" + userId;
        checkTryLock(oldFailKey);
        checkTryLock(newFailKey);

        verifyCode(EmailVerificationService.OLD_EMAIL_CODE_PREFIX + oldEmail,
                request.getOldEmailCode(), oldFailKey);
        verifyCode(EmailVerificationService.NEW_EMAIL_CODE_PREFIX + newEmail,
                request.getNewEmailCode(), newFailKey);

        user.setEmail(newEmail);
        try {
            userRepository.save(user);
        } catch (DuplicateKeyException e) {
            AuditLog.failure("USER_EMAIL_CHANGE", userId, "USER", userId, "reason=USER_ALREADY_EXISTS");
            throw new BusinessException(UserErrorCode.USER_ALREADY_EXISTS);
        }

        // 验证码一次性：更新成功后立即作废，防止重放
        redisUtil.removeVerificationCode(EmailVerificationService.OLD_EMAIL_CODE_PREFIX + oldEmail);
        redisUtil.removeVerificationCode(EmailVerificationService.NEW_EMAIL_CODE_PREFIX + newEmail);
        redisUtil.delete(oldFailKey);
        redisUtil.delete(newFailKey);

        AuditLog.success("USER_EMAIL_CHANGE", userId, "USER", userId,
                "from=" + EmailUtil.mask(oldEmail) + " to=" + EmailUtil.mask(newEmail));
        notifyOldEmail(oldEmail, newEmail);
    }

    /** 新邮箱不能与当前邮箱相同，且不能占用其他账号已绑定的邮箱 */
    private String validateNewEmail(User user, String rawEmail) {
        String normalized = EmailUtil.normalize(rawEmail);
        if (normalized == null || normalized.isBlank()) {
            throw new BusinessException(UserErrorCode.EMAIL_EMPTY);
        }
        if (normalized.equalsIgnoreCase(user.getEmail())) {
            throw new BusinessException(UserErrorCode.EMAIL_CHANGE_SAME_EMAIL);
        }
        Long ownerId = userRepository.getUserIdByEmail(normalized);
        if (ownerId != null && !ownerId.equals(user.getId())) {
            throw new BusinessException(UserErrorCode.USER_ALREADY_EXISTS);
        }
        return normalized;
    }

    private void checkTryLock(String failKey) {
        Long failCount = redisUtil.getCounter(failKey);
        if (failCount != null && failCount >= MAX_CODE_FAIL) {
            throw new BusinessException(UserErrorCode.EMAIL_CHANGE_CODE_TRY_LOCKED);
        }
    }

    private void verifyCode(String redisKey, String submittedCode, String failKey) {
        String storedCode = redisUtil.getVerificationCode(redisKey);
        if (storedCode == null) {
            throw new BusinessException(UserErrorCode.VERIFICATION_CODE_EXPIRED);
        }
        if (!storedCode.equals(submittedCode)) {
            Long count = redisUtil.increment(failKey);
            if (count != null && count == 1L) {
                redisUtil.expire(failKey, CODE_FAIL_LOCK_SECONDS, TimeUnit.SECONDS);
            }
            throw new BusinessException(UserErrorCode.VERIFICATION_CODE_ERROR);
        }
    }

    private User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(404, "用户不存在"));
    }

    /** 变更成功后向原邮箱发送提醒（邮件通道异常不回滚已生效的邮箱变更） */
    private void notifyOldEmail(String oldEmail, String newEmail) {
        try {
            emailService.sendEmail(oldEmail, "校园预约系统 - 登录邮箱已变更",
                    "您的账号登录邮箱已变更为：" + newEmail + "。如非本人操作，请立即联系管理员。");
        } catch (Exception e) {
            log.warn("邮箱变更提醒发送失败 old={} reason={}", EmailUtil.mask(oldEmail), e.toString());
        }
    }
}
