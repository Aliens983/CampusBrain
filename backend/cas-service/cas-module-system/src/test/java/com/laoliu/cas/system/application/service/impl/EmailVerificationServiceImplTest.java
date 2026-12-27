package com.laoliu.cas.system.application.service.impl;

import com.laoliu.cas.common.exception.BusinessException;
import com.laoliu.cas.common.exception.code.UserErrorCode;
import com.laoliu.cas.common.util.CodeGenerator;
import com.laoliu.cas.infra.api.email.EmailService;
import com.laoliu.cas.redis.util.RedisUtil;
import com.laoliu.cas.system.application.service.EmailVerificationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * EmailVerificationServiceImpl 单元测试
 *
 * @author forever-king
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("邮箱验证码服务单元测试")
class EmailVerificationServiceImplTest {

    @Mock
    private EmailService emailService;

    @Mock
    private RedisUtil redisUtil;

    private MockedStatic<CodeGenerator> codeGeneratorMock;

    private EmailVerificationService emailVerificationService;

    private static final String EMAIL = "test@example.com";
    private static final String CODE = "123456";
    private static final String RATE_LIMIT_KEY = "rate_limit:email:" + EMAIL;
    private static final String REDIS_KEY = "verification_code:" + EMAIL;
    private static final String SUBJECT = "校园预约系统 - 邮箱验证码";

    @BeforeEach
    void setUp() {
        codeGeneratorMock = mockStatic(CodeGenerator.class);
        emailVerificationService = new EmailVerificationServiceImpl(emailService, redisUtil);
    }

    @AfterEach
    void tearDown() {
        codeGeneratorMock.close();
    }

    @Nested
    @DisplayName("发送验证码 - sendVerificationCode")
    class SendVerificationCodeTests {

        @Test
        @DisplayName("应当成功发送验证码")
        void shouldSendVerificationCodeSuccessfully() {
            // 准备
            when(redisUtil.getVerificationCode(RATE_LIMIT_KEY)).thenReturn(null);
            codeGeneratorMock.when(CodeGenerator::generateCode).thenReturn(CODE);

            // 执行
            emailVerificationService.sendVerificationCode(EMAIL);

            // 断言
            verify(redisUtil).setVerificationCode(REDIS_KEY, CODE, 300);
            verify(redisUtil).setVerificationCode(RATE_LIMIT_KEY, "1", 60);
            verify(emailService).sendEmail(eq(EMAIL), eq(SUBJECT), contains(CODE));
        }

        @Test
        @DisplayName("邮箱为空时应当抛出 EMAIL_NOT_PROVIDED 异常")
        void shouldThrowExceptionWhenEmailEmpty() {
            // 执行并断言
            BusinessException exception = assertThrows(BusinessException.class,
                    () -> emailVerificationService.sendVerificationCode(null));
            assertEquals(UserErrorCode.EMAIL_NOT_PROVIDED.getCode(), exception.getCode());

            exception = assertThrows(BusinessException.class,
                    () -> emailVerificationService.sendVerificationCode(""));
            assertEquals(UserErrorCode.EMAIL_NOT_PROVIDED.getCode(), exception.getCode());

            verify(redisUtil, never()).setVerificationCode(anyString(), anyString(), anyLong());
            verify(emailService, never()).sendEmail(anyString(), anyString(), anyString());
        }

        @Test
        @DisplayName("发送频率限制时应当抛出 EMAIL_SEND_TOO_FREQUENTLY 异常")
        void shouldThrowExceptionWhenTooFrequent() {
            // 准备
            when(redisUtil.getVerificationCode(RATE_LIMIT_KEY)).thenReturn("1");

            // 执行并断言
            BusinessException exception = assertThrows(BusinessException.class,
                    () -> emailVerificationService.sendVerificationCode(EMAIL));
            assertEquals(UserErrorCode.EMAIL_SEND_TOO_FREQUENTLY.getCode(), exception.getCode());

            verify(redisUtil, never()).setVerificationCode(anyString(), anyString(), anyLong());
            verify(emailService, never()).sendEmail(anyString(), anyString(), anyString());
        }
    }

    @Nested
    @DisplayName("更改邮箱专用验证码 - sendOldEmailCode / sendNewEmailCode")
    class EmailChangeCodeTests {

        @Test
        @DisplayName("原邮箱与新邮箱验证码使用独立 Redis 命名空间")
        void shouldUseDedicatedNamespaces() {
            when(redisUtil.getVerificationCode(anyString())).thenReturn(null);
            codeGeneratorMock.when(CodeGenerator::generateCode).thenReturn(CODE);

            emailVerificationService.sendOldEmailCode(EMAIL);
            emailVerificationService.sendNewEmailCode(EMAIL);

            verify(redisUtil).setVerificationCode(
                    EmailVerificationService.OLD_EMAIL_CODE_PREFIX + EMAIL, CODE, 300);
            verify(redisUtil).setVerificationCode(
                    EmailVerificationService.NEW_EMAIL_CODE_PREFIX + EMAIL, CODE, 300);
            verify(redisUtil).setVerificationCode("rate_limit:email_change:old:" + EMAIL, "1", 60);
            verify(redisUtil).setVerificationCode("rate_limit:email_change:new:" + EMAIL, "1", 60);
            verify(redisUtil, never()).setVerificationCode(eq(REDIS_KEY), anyString(), anyLong());
        }

        @Test
        @DisplayName("更改邮箱验证码同样受 60 秒频控")
        void shouldApplyRateLimit() {
            when(redisUtil.getVerificationCode("rate_limit:email_change:new:" + EMAIL)).thenReturn("1");

            assertEquals(UserErrorCode.EMAIL_SEND_TOO_FREQUENTLY.getCode(),
                    assertThrows(BusinessException.class,
                            () -> emailVerificationService.sendNewEmailCode(EMAIL)).getCode());
            verifyNoInteractions(emailService);
        }
    }
}
