package com.laoliu.cas.system.application.service.impl;

import com.laoliu.auth.policy.RolePolicy;
import com.laoliu.cas.common.exception.BusinessException;
import com.laoliu.cas.common.exception.ForbiddenException;
import com.laoliu.cas.common.exception.ResourceNotFoundException;
import com.laoliu.cas.common.exception.code.UserErrorCode;
import com.laoliu.cas.common.log.AuditLog;
import com.laoliu.cas.common.util.EmailUtil;
import com.laoliu.cas.infra.api.email.EmailService;
import com.laoliu.cas.system.application.service.AdminUserProfileService;
import com.laoliu.cas.system.domain.entity.User;
import com.laoliu.cas.system.domain.repository.UserRepository;
import com.laoliu.cas.system.interfaces.convert.UserConvert;
import com.laoliu.cas.system.interfaces.dto.request.AdminUpdateUserRequest;
import com.laoliu.cas.system.interfaces.dto.response.UserResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 管理员编辑用户资料服务实现
 * <p>
 * 邮箱即登录账号，后台代改属于高权限操作，因此禁止修改超级管理员账号并强制写审计日志.
 *
 * @author forever-king
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminUserProfileServiceImpl implements AdminUserProfileService {

    private final UserRepository userRepository;
    private final EmailService emailService;

    @Override
    public UserResponse updateProfile(Long operatorId, AdminUpdateUserRequest request) {
        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException(404, "用户不存在"));

        if (user.getRole() != null && user.getRole() == RolePolicy.SUPER_ADMIN.getCode()) {
            throw new ForbiddenException(403, "不能修改超级管理员的资料");
        }

        String oldEmail = user.getEmail();
        String newEmail = null;
        if (StringUtils.hasText(request.getEmail())) {
            newEmail = EmailUtil.normalize(request.getEmail());
            if (!newEmail.equalsIgnoreCase(oldEmail)) {
                Long ownerId = userRepository.getUserIdByEmail(newEmail);
                if (ownerId != null && !ownerId.equals(user.getId())) {
                    throw new BusinessException(UserErrorCode.USER_ALREADY_EXISTS);
                }
                user.setEmail(newEmail);
            } else {
                newEmail = null;
            }
        }

        if (request.getName() != null) {
            user.setName(request.getName());
        }
        if (request.getGrade() != null) {
            user.setGrade(request.getGrade());
        }
        if (request.getSex() != null) {
            user.setSex(request.getSex());
        }
        if (request.getAge() != null) {
            user.setAge(request.getAge());
        }

        try {
            userRepository.save(user);
        } catch (DuplicateKeyException e) {
            AuditLog.failure("USER_PROFILE_ADMIN_UPDATE", operatorId, "USER", user.getId(),
                    "reason=USER_ALREADY_EXISTS");
            throw new BusinessException(UserErrorCode.USER_ALREADY_EXISTS);
        }

        AuditLog.success("USER_PROFILE_ADMIN_UPDATE", operatorId, "USER", user.getId(),
                "emailChanged=" + (newEmail != null)
                        + (newEmail != null ? " from=" + EmailUtil.mask(oldEmail)
                                + " to=" + EmailUtil.mask(newEmail) : ""));
        if (newEmail != null) {
            notifyEmailChange(oldEmail, newEmail);
        }
        return UserConvert.INSTANCE.convert(user);
    }

    /** 邮件通道异常不回滚已生效的资料变更，仅告警留痕 */
    private void notifyEmailChange(String oldEmail, String newEmail) {
        try {
            emailService.sendEmail(oldEmail, "校园预约系统 - 登录邮箱已变更",
                    "管理员已将您的账号登录邮箱变更为：" + newEmail + "。如非本人知情，请联系管理员。");
            emailService.sendEmail(newEmail, "校园预约系统 - 登录邮箱绑定通知",
                    "您的账号登录邮箱已变更为：" + newEmail + "，请使用新邮箱登录。");
        } catch (Exception e) {
            log.warn("管理员改邮箱通知发送失败 old={} new={} reason={}",
                    EmailUtil.mask(oldEmail), EmailUtil.mask(newEmail), e.toString());
        }
    }
}
