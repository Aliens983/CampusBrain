package com.kb.domain.rag;

import java.util.List;

/**
 * 混合检索流水线的领域接口.
 * <p>
 * 编排多路召回（关键词 + 向量）与 RRF 融合，
 * 产出最终排序的相关文档分块列表.
 * </p>
 * @author forever-king
 */
public interface SearchService {

    /**
     * 执行混合检索：关键词（ES）+ 向量（Qdrant）→ RRF 融合.
     *
     * @param query  用户的自然语言问题
     * @param userId 归属用户（null = 仅共享文档）.<b>必须显式传入</b>：检索实际执行在
     *               线程池上，SecurityContext 是 MODE_THREADLOCAL，池线程取不到身份
     *               .由调用方在请求线程解析一次后沿链路传下来.
     * @return 融合并按相关性排序的检索结果（最多为配置的 top-K）
     */
    List<RetrievalResult> search(String query, Long userId);

    /**
     * 仅执行关键词检索（用于调试/对比）.
     */
    List<RetrievalResult> keywordSearch(String query, Long userId);

    /**
     * 仅执行向量检索（用于调试/对比）.
     */
    List<RetrievalResult> vectorSearch(String query, Long userId);
}
