package com.kb.domain.rag;

import java.util.List;

/**
 * 混合检索流水线的领域接口.
 * <p>
 * 编排多路召回（关键词 + 向量）与 RRF 融合，产出最终排序的相关文档分块列表.
 * </p>
 * @author forever-king
 */
public interface SearchService {

    /** 不带角色信息的兼容入口：按最小权限兜底（role=null 仅检索 PUBLIC + 本人文档）. */
    default List<RetrievalResult> search(String query, Long userId) {
        return search(query, userId, null);
    }

    /**
     * 执行混合检索：关键词（ES）+ 向量（Qdrant）→ RRF 融合.
     *
     * @param query  用户的自然语言问题
     * @param userId 归属用户 ID（必须由请求线程显式解析传入，不能在线程池内读 SecurityContext）
     * @param role   当前登录用户角色 code（管理员全召回，教师含 TEACHER 档，学生角色含 STUDENT 档；role=null 仅 PUBLIC + 本人文档）
     * @return 融合并按相关性排序的检索结果
     */
    List<RetrievalResult> search(String query, Long userId, Integer role);

    /** 仅执行关键词检索（用于调试/对比，未指定角色按 role=null 最小权限规则）. */
    default List<RetrievalResult> keywordSearch(String query, Long userId) {
        return keywordSearch(query, userId, null);
    }

    List<RetrievalResult> keywordSearch(String query, Long userId, Integer role);

    /** 仅执行向量检索（用于调试/对比，未指定角色按 role=null 最小权限规则）. */
    default List<RetrievalResult> vectorSearch(String query, Long userId) {
        return vectorSearch(query, userId, null);
    }

    List<RetrievalResult> vectorSearch(String query, Long userId, Integer role);
}
