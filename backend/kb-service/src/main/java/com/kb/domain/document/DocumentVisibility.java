package com.kb.domain.document;

import com.laoliu.auth.policy.RolePolicy;

import java.util.List;
import java.util.Locale;

/**
 * 文档可见范围.
 * <p>
 * PUBLIC：全员可见（学生、教师、管理员均可检索）；
 * STUDENT：仅学生（普通用户）可见；
 * TEACHER：仅教师可见；
 * PRIVATE：仅上传者本人可见（教师上传文档固定为该值）.
 * 管理员在任何场景下均可检索全部文档.
 * </p>
 *
 * @author forever-king
 */
public enum DocumentVisibility {

    PUBLIC,
    STUDENT,
    TEACHER,
    PRIVATE;

    /**
     * 解析请求参数；空值按 PUBLIC 处理，非法值返回 null，由应用层转成参数错误，
     * 避免领域层依赖 Web/基础设施异常类型.
     */
    public static DocumentVisibility parseOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return PUBLIC;
        }
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** 角色 code 是否为管理员（含超管） */
    public static boolean isAdminRole(Integer role) {
        return RolePolicy.isAdminCode(role);
    }

    /** 角色 code 是否为教师 */
    public static boolean isTeacherRole(Integer role) {
        return role != null && role == RolePolicy.TEACHER.getCode();
    }

    /**
     * 该角色可直接命中的群体可见范围名称（不含本人私有 owner_id 维度）.
     *
     * @return 管理员返回 null，表示不限制群体可见范围（全召回）；
     *         教师返回 PUBLIC + TEACHER；明确的学生/普通用户角色返回 PUBLIC + STUDENT；
     *         role 为 null（匿名或角色缺失）最小权限兜底仅返回 PUBLIC
     */
    public static List<String> groupVisibilityNamesForRole(Integer role) {
        if (isAdminRole(role)) {
            return null;
        }
        if (isTeacherRole(role)) {
            return List.of(PUBLIC.name(), TEACHER.name());
        }
        if (role != null) {
            return List.of(PUBLIC.name(), STUDENT.name());
        }
        return List.of(PUBLIC.name());
    }

    /**
     * 内存二次可见性判定（与 ES / Qdrant filter 规则完全一致）.
     * 匿名或角色缺失（role=null）仅可见 PUBLIC 与本人文档，学生档仅对明确的非教师登录角色开放；
     * visibility 为空按异常数据最小权限不放行（表列 NOT NULL，正常索引必有值）.
     */
    public static boolean isVisibleTo(String visibility, Long docOwnerId, Long userId, Integer role) {
        if (isAdminRole(role)) {
            return true;
        }
        if (userId != null && userId.equals(docOwnerId)) {
            return true;
        }
        if (visibility == null || visibility.isBlank()) {
            return false;
        }
        if (PUBLIC.name().equals(visibility)) {
            return true;
        }
        if (TEACHER.name().equals(visibility)) {
            return isTeacherRole(role);
        }
        if (STUDENT.name().equals(visibility)) {
            return role != null && !isTeacherRole(role);
        }
        return false;
    }
}
