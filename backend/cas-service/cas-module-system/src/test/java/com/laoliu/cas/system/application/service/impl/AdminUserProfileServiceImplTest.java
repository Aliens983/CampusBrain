package com.laoliu.cas.system.application.service.impl;

import com.laoliu.cas.common.exception.BusinessException;
import com.laoliu.cas.common.exception.ForbiddenException;
import com.laoliu.cas.common.exception.ResourceNotFoundException;
import com.laoliu.cas.common.exception.code.UserErrorCode;
import com.laoliu.cas.infra.api.email.EmailService;
import com.laoliu.cas.system.domain.entity.User;
import com.laoliu.cas.system.domain.repository.UserRepository;
import com.laoliu.cas.system.interfaces.dto.request.AdminUpdateUserRequest;
import com.laoliu.cas.system.interfaces.dto.response.UserResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 管理员编辑用户资料服务单元测试
 *
 * @author forever-king
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("管理员编辑用户资料服务单元测试")
class AdminUserProfileServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailService emailService;

    private AdminUserProfileServiceImpl service;

    private static final Long OPERATOR_ID = 1L;
    private static final Long TARGET_ID = 7L;
    private static final String OLD_EMAIL = "old@campus.com";
    private static final String NEW_EMAIL = "new@campus.com";

    @BeforeEach
    void setUp() {
        service = new AdminUserProfileServiceImpl(userRepository, emailService);
    }

    private User targetUser() {
        return User.builder().id(TARGET_ID).name("张三").email(OLD_EMAIL).role(0).build();
    }

    private AdminUpdateUserRequest request(String email) {
        AdminUpdateUserRequest request = new AdminUpdateUserRequest();
        request.setUserId(TARGET_ID);
        request.setName("李四");
        request.setEmail(email);
        return request;
    }

    @Test
    @DisplayName("仅修改基础资料时不触发邮箱校验与通知")
    void shouldUpdateBasicProfileWithoutEmailChange() {
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(targetUser()));

        UserResponse result = service.updateProfile(OPERATOR_ID, request(null));

        assertEquals("李四", result.getName());
        assertEquals(OLD_EMAIL, result.getEmail());
        verify(userRepository, never()).getUserIdByEmail(anyString());
        verifyNoInteractions(emailService);
    }

    @Test
    @DisplayName("管理员改邮箱成功并把归一化后的邮箱写入数据库")
    void shouldUpdateEmailAndNotifyBothSides() {
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(targetUser()));
        when(userRepository.getUserIdByEmail(NEW_EMAIL)).thenReturn(null);

        UserResponse result = service.updateProfile(OPERATOR_ID, request("  NEW@Campus.com "));

        assertEquals(NEW_EMAIL, result.getEmail());
        verify(userRepository).save(argThat(u -> NEW_EMAIL.equals(u.getEmail())));
        verify(emailService).sendEmail(eq(OLD_EMAIL), contains("登录邮箱已变更"), contains(NEW_EMAIL));
        verify(emailService).sendEmail(eq(NEW_EMAIL), contains("登录邮箱绑定通知"), contains(NEW_EMAIL));
    }

    @Test
    @DisplayName("邮箱与现有一致时视为未修改，不重复发通知")
    void shouldIgnoreSameEmail() {
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(targetUser()));

        UserResponse result = service.updateProfile(OPERATOR_ID, request("OLD@CAMPUS.COM"));

        assertEquals(OLD_EMAIL, result.getEmail());
        verify(userRepository, never()).getUserIdByEmail(anyString());
        verifyNoInteractions(emailService);
    }

    @Test
    @DisplayName("拒绝修改超级管理员资料")
    void shouldRejectSuperAdmin() {
        User superAdmin = targetUser();
        superAdmin.setRole(2);
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(superAdmin));

        assertThrows(ForbiddenException.class, () -> service.updateProfile(OPERATOR_ID, request(NEW_EMAIL)));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("新邮箱被其他账号占用时拒绝修改")
    void shouldRejectOccupiedEmail() {
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(targetUser()));
        when(userRepository.getUserIdByEmail(NEW_EMAIL)).thenReturn(99L);

        assertEquals(UserErrorCode.USER_ALREADY_EXISTS.getCode(),
                assertThrows(BusinessException.class,
                        () -> service.updateProfile(OPERATOR_ID, request(NEW_EMAIL))).getCode());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("目标用户不存在时抛出 404")
    void shouldRejectMissingUser() {
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.updateProfile(OPERATOR_ID, request(NEW_EMAIL)));
    }

    @Test
    @DisplayName("数据库唯一索引冲突时转为用户友好错误")
    void shouldHandleDuplicateKeyException() {
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(targetUser()));
        when(userRepository.getUserIdByEmail(NEW_EMAIL)).thenReturn(null);
        doThrow(new DuplicateKeyException("uk_user_email")).when(userRepository).save(any());

        assertEquals(UserErrorCode.USER_ALREADY_EXISTS.getCode(),
                assertThrows(BusinessException.class,
                        () -> service.updateProfile(OPERATOR_ID, request(NEW_EMAIL))).getCode());
    }

    @Test
    @DisplayName("通知邮件失败不回滚资料更新")
    void shouldNotRollbackWhenNotificationFails() {
        when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(targetUser()));
        when(userRepository.getUserIdByEmail(NEW_EMAIL)).thenReturn(null);
        doThrow(new RuntimeException("SMTP down")).when(emailService)
                .sendEmail(anyString(), anyString(), anyString());

        assertDoesNotThrow(() -> service.updateProfile(OPERATOR_ID, request(NEW_EMAIL)));
        verify(userRepository).save(any());
    }
}
