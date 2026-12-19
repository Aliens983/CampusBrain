package com.kb.infrastructure.rag.reranker;

import com.kb.domain.rag.RerankerService;
import com.kb.domain.rag.RetrievalResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * MVP 阶段的空重排实现.
 * <p>
 * 原样返回候选列表，保留 RRF 分数.
 * 接入重排模型时可替换为 CrossEncoderReranker
 * （例如 Jina Reranker API、bge-reranker-large、Cohere Rerank）.
 * </p>
 *
 * @author forever-king
 */
@Slf4j
@Component
public class NoOpReranker implements RerankerService {

    @Override
    public List<RetrievalResult> rerank(String query, List<RetrievalResult> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }

        // 按现有分数（来自 RRF 融合）排序
        candidates.sort(Comparator.comparingDouble(RetrievalResult::getScore).reversed());

        log.debug("Reranker (no-op): returning {} candidates", candidates.size());
        return candidates;
    }
}
