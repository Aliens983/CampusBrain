package com.kb.infrastructure.rag.retrieval;

import com.kb.domain.rag.EmbeddingService;
import com.kb.domain.rag.RetrievalResult;
import com.kb.domain.rag.VectorStoreService;
import com.kb.infrastructure.security.SecurityFrameworkUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 基于 Qdrant 近似最近邻搜索的向量语义检索.
 *
 * @author forever-king
 */
@Component
@RequiredArgsConstructor
public class VectorRetriever {

    /** 向量存储服务，用于执行近似最近邻搜索 */
    private final VectorStoreService vectorStore;
    /** 嵌入服务，用于将查询文本转换为向量 */
    private final EmbeddingService embeddingService;

    @Value("${retrieval.top-k-vector:20}")
    /** 向量检索返回的文档数量上限 */
    private int topK = 20;

    @Value("${retrieval.similarity-threshold:0.45}")
    /** 相似度阈值，低于此分数的结果将被过滤（Qwen3-Embedding 相关块多在 0.56~0.69，0.7 会全杀光） */
    private double similarityThreshold = 0.45;

    /**
     * 将查询转换为向量并在 Qdrant 中检索相似向量.
     */
    /**
     * @param query   检索词
     * @param ownerId 归属用户（null = 仅共享文档，fail-closed）
     *                <p>
     *                同 {@link KeywordRetriever#retrieve(String, Long)}，
     *                ownerId 必须由调用方显式传入，不能在池线程内取 SecurityContext.
     */
    public List<RetrievalResult> retrieve(String query, Long ownerId) {
        return retrieve(query, ownerId, null);
    }

    public List<RetrievalResult> retrieve(String query, Long ownerId, Integer role) {
        // 1. 将查询向量化（先做罗马数字/学分表述归一化，与文档原文写法对齐）
        float[] queryVector = embeddingService.embed(QueryNormalizer.normalize(query));

        // 2. Search Qdrant（带角色与归属过滤）
        List<VectorStoreService.ScoredVector> results =
                vectorStore.search(queryVector, topK, similarityThreshold, ownerId, role);

        // 3. 映射为领域结果
        return results.stream()
                .map(sv -> RetrievalResult.builder()
                        .chunkId(sv.payload() != null
                                ? (String) sv.payload().getOrDefault("chunk_id", sv.id())
                                : sv.id())
                        .documentId(sv.payload() != null
                                ? (String) sv.payload().getOrDefault("document_id", "")
                                : "")
                        .documentTitle(sv.payload() != null
                                ? (String) sv.payload().getOrDefault("document_title", "")
                                : "")
                        .content(sv.payload() != null
                                ? (String) sv.payload().getOrDefault("content", "")
                                : "")
                        .chunkIndex(sv.payload() != null
                                && sv.payload().get("chunk_index") != null
                                ? ((Number) sv.payload().get("chunk_index")).intValue()
                                : 0)
                        .score(sv.score())
                        .source("vector")
                        .build())
                .toList();
    }
}