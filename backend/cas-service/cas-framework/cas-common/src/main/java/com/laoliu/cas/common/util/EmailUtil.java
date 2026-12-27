package com.laoliu.cas.common.util;

import java.util.Locale;

/**
 * 邮箱地址归一化与脱敏工具
 *
 * @author forever-king
 */
public final class EmailUtil {

    private EmailUtil() {
    }

    /** 去除首尾空白并统一小写，避免大小写差异绕过邮箱唯一索引 */
    public static String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    /** 审计日志脱敏：仅保留首字符与域名，避免完整邮箱进入日志平台 */
    public static String mask(String email) {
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
