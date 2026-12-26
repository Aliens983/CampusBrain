package com.kb.infrastructure.rag.reranker;

import com.kb.domain.rag.RerankerService;
import com.kb.domain.rag.RetrievalResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * 空重排实现（仅当 retrieval.rerank.enabled=false 时装配）.
 * <p>
 * 不调用外部模型，按 RRF 分数降序排列并截取 {@code finalTopK} 条；
 * 用于运维临时关闭精排或单元测试隔离外部 HTTP 调用.
 * </p>
 *
 * @author forever-king
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "retrieval.rerank.enabled", havingValue = "false")
public class NoOpReranker implements RerankerService {

    @Value("${retrieval.final-top-k:10}")
    private int finalTopK = 10;

    @Override
    public List<RetrievalResult> rerank(String query, List<RetrievalResult> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }

        List<RetrievalResult> sorted = candidates.stream()
                .sorted(Comparator.comparingDouble(RetrievalResult::getScore).reversed())
                .limit(Math.max(1, finalTopK))
                .toList();

        log.debug("Reranker disabled (no-op): returning {} of {} candidates", sorted.size(), candidates.size());
        return sorted;
    }
}
