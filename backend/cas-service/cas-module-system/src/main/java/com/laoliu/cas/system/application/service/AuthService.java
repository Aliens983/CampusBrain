package com.laoliu.cas.system.application.service;

import com.laoliu.cas.system.domain.entity.User;
import com.laoliu.cas.common.enums.UserRoleEnum;
import com.laoliu.cas.common.exception.BusinessException;
import com.laoliu.cas.common.exception.code.UserErrorCode;
import com.laoliu.cas.common.log.AuditLog;
import com.laoliu.cas.redis.util.RedisUtil;
import com.laoliu.auth.JWTUtils;
import com.laoliu.auth.dto.LoginUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.laoliu.cas.system.interfaces.dto.request.UserRegisterRequest;
import com.laoliu.cas.system.domain.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * @author forever-king
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    /** 同一账号允许的最大连续登录失败次数，达到后临时锁定 */
    private static final int MAX_LOGIN_FAIL = 5;
    /** 达到失败阈值后的锁定时长（秒） */
    private static final long LOGIN_FAIL_LOCK_SECONDS = 15 * 60;
    /** 登录失败计数在 Redis 中的 key 前缀 */
    private static final String LOGIN_FAIL_KEY_PREFIX = "login:fail:";

    /**
     * 重置密码验证码允许的最大连续试错次数.
     * 验证码为 6 位数字、300 秒有效，无计数时 5 分钟可穷举 10^6 组合改掉他人密码，
     * 因此校验侧必须与登录侧同款计数锁定，不能只靠发送侧 60 秒频控.
     */
    private static final int MAX_RESET_CODE_FAIL = 5;
    /** 重置试错锁定时长（秒） */
    private static final long RESET_FAIL_LOCK_SECONDS = 15 * 60;
    /** 重置密码验证码试错计数 key 前缀 */
    private static final String RESET_FAIL_KEY_PREFIX = "reset:fail:";

    private final UserRepository userRepository;
    private final JWTUtils jwtUtils;
    private final PasswordEncoder passwordEncoder;
    private final RedisUtil redisUtil;
    private final CaptchaService captchaService;

    /**
     * 用户登录.
     * <p>
     * 校验顺序：失败限频 → 图形验证码 → 账号密码.
     * 图形验证码为一次性，密码错误也会作废当前验证码，需重新获取.
     */
    public String login(String email, String password, String captchaUuid, String captchaCode) {
        if (email == null || password == null) {
            AuditLog.failure("LOGIN", null, "USER", maskEmail(email), "reason=EMPTY_CREDENTIALS");
            throw new BusinessException(UserErrorCode.EMAIL_OR_PASSWORD_EMPTY);
        }

        // 1. 限频前置：已锁定账号直接拒绝，避免继续消耗验证码
        String failKey = LOGIN_FAIL_KEY_PREFIX + email;
        Long failCount = redisUtil.getCounter(failKey);
        if (failCount != null && failCount >= MAX_LOGIN_FAIL) {
            AuditLog.failure("LOGIN", null, "USER", maskEmail(email), "reason=LOCKED");
            throw new BusinessException(UserErrorCode.LOGIN_FAILED_TOO_MANY_TIMES);
        }

        // 2. 图形验证码校验（一次性）
        try {
            captchaService.validateCaptcha(captchaUuid, captchaCode);
        } catch (BusinessException e) {
            AuditLog.failure("LOGIN", null, "USER", maskEmail(email), "reason=CAPTCHA:" + e.getMessage());
            throw e;
        }

        // 3. 校验账号与密码
        String encodePassword = userRepository.getEncodePasswordByEmail(email);
        if (encodePassword == null) {
            recordLoginFailure(failKey);
            AuditLog.failure("LOGIN", null, "USER", maskEmail(email), "reason=USER_NOT_EXIST");
            throw new BusinessException(UserErrorCode.USER_NOT_EXIST);
        }
        if (passwordEncoder.matches(password, encodePassword)) {
            redisUtil.delete(failKey);
            Long userId = userRepository.getUserIdByEmail(email);
            AuditLog.success("LOGIN", userId, "USER", userId, "email=" + maskEmail(email));
            return jwtUtils.generateToken(buildLoginUser(userId, email));
        }
        recordLoginFailure(failKey);
        AuditLog.failure("LOGIN", null, "USER", maskEmail(email), "reason=PASSWORD_ERROR");
        throw new BusinessException(UserErrorCode.PASSWORD_ERROR);
    }

    /** 记录一次登录失败：原子自增计数，首次失败时设定锁定期 */
    private void recordLoginFailure(String failKey) {
        Long count = redisUtil.increment(failKey);
        if (count != null && count == 1L) {
            redisUtil.expire(failKey, LOGIN_FAIL_LOCK_SECONDS, TimeUnit.SECONDS);
        }
    }

    /** 重置密码 */
    public String resetPassword(String email, String code, String password) {
        if (email == null || email.isEmpty()) {
            throw new BusinessException(UserErrorCode.EMAIL_EMPTY);
        }
        if (code == null || code.isEmpty()) {
            throw new BusinessException(UserErrorCode.VERIFICATION_CODE_EMPTY);
        }
        if (password == null || password.isEmpty()) {
            throw new BusinessException(UserErrorCode.PASSWORD_EMPTY);
        }

        // 试错锁定：6 位数字码有效期 5 分钟，无计数可在线穷举，必须先锁再验
        String failKey = RESET_FAIL_KEY_PREFIX + email;
        Long failCount = redisUtil.getCounter(failKey);
        if (failCount != null && failCount >= MAX_RESET_CODE_FAIL) {
            throw new BusinessException(UserErrorCode.RESET_CODE_TRY_LOCKED);
        }

        String storedCode = redisUtil.getVerificationCode("verification_code:" + email);
        if (storedCode == null) {
            throw new BusinessException(UserErrorCode.VERIFICATION_CODE_EXPIRED);
        }
        if (!storedCode.equals(code)) {
            recordResetCodeFailure(failKey);
            throw new BusinessException(UserErrorCode.VERIFICATION_CODE_ERROR);
        }

        Long userId = userRepository.getUserIdByEmail(email);
        if (userId == null) {
            throw new BusinessException(UserErrorCode.USER_NOT_EXIST_BY_EMAIL);
        }

        String encodedPassword = passwordEncoder.encode(password);
        userRepository.updatePasswordByEmail(email, encodedPassword);
        redisUtil.removeVerificationCode("verification_code:" + email);
        // 重置成功，清掉历史试错计数
        redisUtil.delete(failKey);
        AuditLog.success("PASSWORD_RESET", userId, "USER", userId, "email=" + maskEmail(email));

        return jwtUtils.generateToken(buildLoginUser(userId, email));
    }

    /** 记录一次重置验证码试错：原子自增，首次失败时设定锁定期（与登录失败计数同款） */
    private void recordResetCodeFailure(String failKey) {
        Long count = redisUtil.increment(failKey);
        if (count != null && count == 1L) {
            redisUtil.expire(failKey, RESET_FAIL_LOCK_SECONDS, TimeUnit.SECONDS);
        }
    }

    /** 构建带角色的登录上下文，用于签发包含 role 声明的 JWT */
    private LoginUser buildLoginUser(Long userId, String email) {
        LoginUser loginUser = new LoginUser();
        loginUser.setId(userId);
        loginUser.setEmail(email);
        String role = userRepository.getRoleByUserId(userId);
        loginUser.setRole(role == null ? UserRoleEnum.USER.getCode() : Integer.parseInt(role));
        return loginUser;
    }

    /** 用户注册 */
    public Long register(UserRegisterRequest request) {
        String email = request.getEmail();
        String code = request.getCode();

        if (email == null || code == null) {
            throw new BusinessException(UserErrorCode.EMAIL_OR_CODE_EMPTY);
        }

        Long ifUserId = userRepository.getUserIdByEmail(email);
        if (ifUserId != null) {
            throw new BusinessException(UserErrorCode.USER_ALREADY_EXISTS);
        }

        String storedCode = redisUtil.getVerificationCode("verification_code:" + email);
        if (storedCode == null) {
            throw new BusinessException(UserErrorCode.VERIFICATION_CODE_EXPIRED);
        }
        if (!storedCode.equals(code)) {
            throw new BusinessException(UserErrorCode.VERIFICATION_CODE_ERROR);
        }

        redisUtil.removeVerificationCode("verification_code:" + email);

        String password = request.getPassword();
        String encodedPassword = passwordEncoder.encode(password);

        User user = User.builder()
                .name(request.getName()).grade(request.getGrade())
                .sex(request.getSex()).age(request.getAge())
                .role(UserRoleEnum.USER.getCode()).email(email)
                .password(encodedPassword)
                .build();

        try {
            User savedUser = userRepository.save(user);
            AuditLog.success("USER_REGISTER", savedUser.getId(), "USER", savedUser.getId(),
                    "email=" + maskEmail(email));
            return savedUser.getId();
        } catch (DuplicateKeyException e) {
            // 邮箱唯一索引兜底：两个请求同时通过前面的「先查」并发注册时，
            // 数据库拒绝第二个插入，统一返回「邮箱已注册」而非把 1062 抛成 500
            AuditLog.failure("USER_REGISTER", null, "USER", maskEmail(email), "reason=USER_ALREADY_EXISTS");
            throw new BusinessException(UserErrorCode.USER_ALREADY_EXISTS);
        }
    }

    /** 审计日志只保留邮箱域名与首字符，避免完整邮箱进入日志平台. */
    private static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "-";
        }
        int at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
