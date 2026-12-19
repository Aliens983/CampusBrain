package com.kb.domain.rag;

import java.util.List;

/**
 * 检索结果重排领域接口.
 * <p>
 * Cross-Encoder 模型将 query 与 passage 一起作为输入，
 * 相比 bi-encoder 向量相似度能给出更准确的相关性分数；
 * 它用于粗召回之后的第二阶段精排，
 * 以提升最终排序质量.
 * </p>
 * @author forever-king
 */
public interface RerankerService {

    /**
     * 对候选检索结果列表进行重排.
     * <p>
     * 更新每个候选结果的分数，以反映
     * Cross-Encoder 的相关性判断.
     * </p>
     *
     * @param query      用户的原始问题
     * @param candidates 粗排候选列表（通常为前 10-20 条）
     * @return 重排后的候选列表（同一列表，更新分数后重新排序）
     */
    List<RetrievalResult> rerank(String query, List<RetrievalResult> candidates);
}
