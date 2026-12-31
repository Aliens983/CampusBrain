package com.kb.domain.document;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 文档角色可见范围判定矩阵测试
 *
 * @author forever-king
 */
@DisplayName("文档可见范围角色判定测试")
class DocumentVisibilityTest {

    @Test
    @DisplayName("群体可见范围：管理员不限、教师 PUBLIC+TEACHER、学生 PUBLIC+STUDENT、角色缺失仅 PUBLIC")
    void groupVisibilitiesMatchRoles() {
        assertNull(DocumentVisibility.groupVisibilityNamesForRole(1));
        assertNull(DocumentVisibility.groupVisibilityNamesForRole(2));
        assertEquals(java.util.List.of("PUBLIC", "TEACHER"), DocumentVisibility.groupVisibilityNamesForRole(3));
        assertEquals(java.util.List.of("PUBLIC", "STUDENT"), DocumentVisibility.groupVisibilityNamesForRole(0));
        assertEquals(java.util.List.of("PUBLIC"), DocumentVisibility.groupVisibilityNamesForRole(null));
    }

    @Test
    @DisplayName("学生不可见 TEACHER 档，教师不可见 STUDENT 档，管理员全部可见")
    void roleScopedVisibilityMatrix() {
        // STUDENT 档
        assertTrue(DocumentVisibility.isVisibleTo("STUDENT", 1L, 10L, 0));
        assertFalse(DocumentVisibility.isVisibleTo("STUDENT", 1L, 20L, 3));
        assertTrue(DocumentVisibility.isVisibleTo("STUDENT", 1L, 30L, 1));

        // TEACHER 档
        assertFalse(DocumentVisibility.isVisibleTo("TEACHER", 1L, 10L, 0));
        assertTrue(DocumentVisibility.isVisibleTo("TEACHER", 1L, 20L, 3));
        assertTrue(DocumentVisibility.isVisibleTo("TEACHER", 1L, 30L, 2));

        // PRIVATE 仅 owner 或管理员
        assertTrue(DocumentVisibility.isVisibleTo("PRIVATE", 20L, 20L, 3));
        assertFalse(DocumentVisibility.isVisibleTo("PRIVATE", 20L, 21L, 3));
        assertTrue(DocumentVisibility.isVisibleTo("PRIVATE", 20L, 30L, 1));

        // PUBLIC 对登录用户开放；visibility 为空或空白按异常数据 fail-closed（本人除外）
        assertTrue(DocumentVisibility.isVisibleTo("PUBLIC", 20L, 10L, 0));
        assertFalse(DocumentVisibility.isVisibleTo(null, 20L, 10L, 0));
        assertFalse(DocumentVisibility.isVisibleTo("  ", 20L, 10L, 0));
        assertTrue(DocumentVisibility.isVisibleTo("  ", 20L, 20L, 3));
    }

    @Test
    @DisplayName("role=null（匿名或角色缺失）最小权限兜底：不可见 STUDENT/TEACHER/PRIVATE（非本人），仅见 PUBLIC 与本人文档")
    void nullRoleFallsBackToPublicOnly() {
        assertFalse(DocumentVisibility.isVisibleTo("STUDENT", 1L, null, null));
        assertFalse(DocumentVisibility.isVisibleTo("STUDENT", 1L, 10L, null));
        assertFalse(DocumentVisibility.isVisibleTo("TEACHER", 1L, null, null));
        assertFalse(DocumentVisibility.isVisibleTo("TEACHER", 1L, 10L, null));
        assertFalse(DocumentVisibility.isVisibleTo("PRIVATE", 1L, null, null));
        assertFalse(DocumentVisibility.isVisibleTo("PRIVATE", 1L, 10L, null));

        assertTrue(DocumentVisibility.isVisibleTo("PUBLIC", 1L, null, null));
        assertTrue(DocumentVisibility.isVisibleTo("PUBLIC", 1L, 10L, null));
        assertFalse(DocumentVisibility.isVisibleTo(null, 1L, null, null));
        assertTrue(DocumentVisibility.isVisibleTo("STUDENT", 10L, 10L, null));
        assertTrue(DocumentVisibility.isVisibleTo("PRIVATE", 10L, 10L, null));
    }
}
