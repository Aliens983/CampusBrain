package com.laoliu.cas.system.application.service.impl;

import com.laoliu.cas.common.exception.BusinessException;
import com.laoliu.cas.common.exception.code.UserErrorCode;
import com.laoliu.cas.infra.api.email.EmailService;
import com.laoliu.cas.redis.util.RedisUtil;
import com.laoliu.cas.system.application.service.EmailVerificationService;
import com.laoliu.cas.system.domain.entity.User;
import com.laoliu.cas.system.domain.repository.UserRepository;
import com.laoliu.cas.system.interfaces.dto.request.ChangeEmailRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 自助更改邮箱服务单元测试
 *
 * @author forever-king
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("自助更改邮箱服务单元测试")
class EmailChangeServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailVerificationService emailVerificationService;

    @Mock
    private EmailService emailService;

    @Mock
    private RedisUtil redisUtil;

    private EmailChangeServiceImpl service;

    private static final Long USER_ID = 7L;
    private static final String OLD_EMAIL = "old@campus.com";
    private static final String NEW_EMAIL = "new@campus.com";
    private static final String OLD_CODE_KEY = EmailVerificationService.OLD_EMAIL_CODE_PREFIX + OLD_EMAIL;
    private static final String NEW_CODE_KEY = EmailVerificationService.NEW_EMAIL_CODE_PREFIX + NEW_EMAIL;
    private static final String OLD_FAIL_KEY = "email_change:fail:old:" + USER_ID;
    private static final String NEW_FAIL_KEY = "email_change:fail:new:" + USER_ID;

    @BeforeEach
    void setUp() {
        service = new EmailChangeServiceImpl(userRepository, emailVerificationService, emailService, redisUtil);
    }

    private User currentUser() {
        return User.builder().id(USER_ID).name("测试用户").email(OLD_EMAIL).role(0).build();
    }

    private ChangeEmailRequest request(String oldCode, String newCode) {
        ChangeEmailRequest request = new ChangeEmailRequest();
        request.setNewEmail(NEW_EMAIL);
        request.setOldEmailCode(oldCode);
        request.setNewEmailCode(newCode);
        return request;
    }

    @Test
    @DisplayName("发送原邮箱验证码时取当前登录账号绑定的邮箱")
    void shouldSendOldCodeToCurrentEmail() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(currentUser()));

        service.sendOldEmailCode(USER_ID);

        verify(emailVerificationService).sendOldEmailCode(OLD_EMAIL);
    }

    @Test
    @DisplayName("发送新邮箱验证码时拒绝与自己邮箱相同或已被占用的地址")
    void shouldRejectInvalidNewEmailWhenSendingCode() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(currentUser()));
        when(userRepository.getUserIdByEmail("other@campus.com")).thenReturn(9L);

        assertEquals(UserErrorCode.EMAIL_CHANGE_SAME_EMAIL.getCode(),
                assertThrows(BusinessException.class, () -> service.sendNewEmailCode(USER_ID, "OLD@CAMPUS.COM")).getCode());
        assertEquals(UserErrorCode.USER_ALREADY_EXISTS.getCode(),
                assertThrows(BusinessException.class, () -> service.sendNewEmailCode(USER_ID, "other@campus.com")).getCode());
        verifyNoInteractions(emailVerificationService);
    }

    @Test
    @DisplayName("双验证码正确时更新邮箱、作废验证码并发送原邮箱提醒")
    void shouldChangeEmailWhenBothCodesValid() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(currentUser()));
        when(userRepository.getUserIdByEmail(NEW_EMAIL)).thenReturn(null);
        when(redisUtil.getVerificationCode(OLD_CODE_KEY)).thenReturn("111111");
        when(redisUtil.getVerificationCode(NEW_CODE_KEY)).thenReturn("222222");

        service.changeEmail(USER_ID, request("111111", "222222"));

        verify(userRepository).save(argThat(u -> NEW_EMAIL.equals(u.getEmail()) && USER_ID.equals(u.getId())));
        verify(redisUtil).removeVerificationCode(OLD_CODE_KEY);
        verify(redisUtil).removeVerificationCode(NEW_CODE_KEY);
        verify(redisUtil).delete(OLD_FAIL_KEY);
        verify(redisUtil).delete(NEW_FAIL_KEY);
        verify(emailService).sendEmail(eq(OLD_EMAIL), contains("登录邮箱已变更"), contains(NEW_EMAIL));
    }

    @Test
    @DisplayName("原邮箱验证码错误时累加试错计数且不更新邮箱")
    void shouldRejectWrongOldCode() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(currentUser()));
        when(userRepository.getUserIdByEmail(NEW_EMAIL)).thenReturn(null);
        when(redisUtil.getVerificationCode(OLD_CODE_KEY)).thenReturn("111111");
        when(redisUtil.increment(OLD_FAIL_KEY)).thenReturn(1L);

        BusinessException e = assertThrows(BusinessException.class,
                () -> service.changeEmail(USER_ID, request("999999", "222222")));
        assertEquals(UserErrorCode.VERIFICATION_CODE_ERROR.getCode(), e.getCode());
        verify(redisUtil).expire(OLD_FAIL_KEY, 15 * 60, TimeUnit.SECONDS);
        verify(userRepository, never()).save(any());
        verify(redisUtil, never()).removeVerificationCode(OLD_CODE_KEY);
    }

    @Test
    @DisplayName("新邮箱验证码错误时累加新邮箱侧试错计数")
    void shouldRejectWrongNewCode() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(currentUser()));
        when(userRepository.getUserIdByEmail(NEW_EMAIL)).thenReturn(null);
        when(redisUtil.getVerificationCode(OLD_CODE_KEY)).thenReturn("111111");
        when(redisUtil.getVerificationCode(NEW_CODE_KEY)).thenReturn("222222");
        when(redisUtil.increment(NEW_FAIL_KEY)).thenReturn(2L);

        BusinessException e = assertThrows(BusinessException.class,
                () -> service.changeEmail(USER_ID, request("111111", "999999")));
        assertEquals(UserErrorCode.VERIFICATION_CODE_ERROR.getCode(), e.getCode());
        verify(redisUtil, never()).expire(eq(NEW_FAIL_KEY), anyLong(), any());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("连续试错达阈值后锁定验证码校验")
    void shouldLockAfterTooManyFailures() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(currentUser()));
        when(userRepository.getUserIdByEmail(NEW_EMAIL)).thenReturn(null);
        when(redisUtil.getCounter(OLD_FAIL_KEY)).thenReturn(5L);

        assertEquals(UserErrorCode.EMAIL_CHANGE_CODE_TRY_LOCKED.getCode(),
                assertThrows(BusinessException.class,
                        () -> service.changeEmail(USER_ID, request("111111", "222222"))).getCode());
        verify(redisUtil, never()).getVerificationCode(anyString());
    }

    @Test
    @DisplayName("验证码缺失时返回已过期错误")
    void shouldRejectMissingCode() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(currentUser()));
        when(userRepository.getUserIdByEmail(NEW_EMAIL)).thenReturn(null);

        assertEquals(UserErrorCode.VERIFICATION_CODE_EXPIRED.getCode(),
                assertThrows(BusinessException.class,
                        () -> service.changeEmail(USER_ID, request("111111", "222222"))).getCode());
    }

    @Test
    @DisplayName("新邮箱与当前邮箱相同时拒绝变更")
    void shouldRejectSameEmail() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(currentUser()));

        assertEquals(UserErrorCode.EMAIL_CHANGE_SAME_EMAIL.getCode(),
                assertThrows(BusinessException.class,
                        () -> service.sendNewEmailCode(USER_ID, OLD_EMAIL)).getCode());
    }

    @Test
    @DisplayName("数据库唯一索引冲突时转为用户友好错误")
    void shouldHandleDuplicateKeyException() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(currentUser()));
        when(userRepository.getUserIdByEmail(NEW_EMAIL)).thenReturn(null);
        when(redisUtil.getVerificationCode(OLD_CODE_KEY)).thenReturn("111111");
        when(redisUtil.getVerificationCode(NEW_CODE_KEY)).thenReturn("222222");
        doThrow(new DuplicateKeyException("uk_user_email")).when(userRepository).save(any());

        assertEquals(UserErrorCode.USER_ALREADY_EXISTS.getCode(),
                assertThrows(BusinessException.class,
                        () -> service.changeEmail(USER_ID, request("111111", "222222"))).getCode());
        verify(redisUtil, never()).removeVerificationCode(anyString());
    }

    @Test
    @DisplayName("提醒邮件发送失败不影响邮箱变更结果")
    void shouldNotRollbackWhenNotificationFails() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(currentUser()));
        when(userRepository.getUserIdByEmail(NEW_EMAIL)).thenReturn(null);
        when(redisUtil.getVerificationCode(OLD_CODE_KEY)).thenReturn("111111");
        when(redisUtil.getVerificationCode(NEW_CODE_KEY)).thenReturn("222222");
        doThrow(new RuntimeException("SMTP down")).when(emailService)
                .sendEmail(anyString(), anyString(), anyString());

        assertDoesNotThrow(() -> service.changeEmail(USER_ID, request("111111", "222222")));
        verify(userRepository).save(any());
    }
}
