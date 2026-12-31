package com.kb.infrastructure.rag.retrieval;

import com.kb.domain.rag.RetrievalResult;
import com.kb.domain.rag.SearchService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import org.springframework.beans.factory.annotation.Qualifier;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 混合检索编排器.
 * <p>
 * 并行执行关键词（ES BM25）与向量（Qdrant ANN）检索，
 * 再使用倒数排名融合（RRF）合并结果.
 * </p>
 * <p>
 * RRF 公式：score = Σ 1/(k + rank_i)
 * 其中 k 为常数（默认 60），rank_i 为各结果列表中的排名位置.
 * 这样无需手工调校关键词与向量两路的权重.
 * </p>
 *
 * @author forever-king
 */
@Slf4j
@Component
public class HybridRetriever implements SearchService {

    /** 关键词检索器，基于 Elasticsearch BM25 */
    private final KeywordRetriever keywordRetriever;
    /** 向量检索器，基于 Qdrant 近似最近邻搜索 */
    private final VectorRetriever vectorRetriever;
    /** Spring 管理的线程池，参与优雅关闭和 Micrometer 指标暴露 */
    private final ExecutorService executor;

    @Value("${retrieval.rerank.candidate-size:30}")
    /** 融合后送入精排阶段的候选池大小上限（精排或 NoOp 内部再截取 final-top-k） */
    private int candidatePoolSize = 30;

    @Value("${retrieval.rrf-k:60}")
    /** RRF 融合算法中的常数 k，默认值 60 */
    private double rrfK;

    @Value("${kb.retrieval.timeout-seconds:30}")
    /** 关键词/向量并行检索的最大等待秒数（超时按空结果降级，不阻塞问答链路） */
    private int retrievalTimeoutSeconds;

    public HybridRetriever(KeywordRetriever keywordRetriever,
                           VectorRetriever vectorRetriever,
                           @Qualifier("retrievalExecutor") ExecutorService retrievalExecutor) {
        this.keywordRetriever = keywordRetriever;
        this.vectorRetriever = vectorRetriever;
        this.executor = retrievalExecutor;
    }

    @Override
    public List<RetrievalResult> search(String query, Long userId, Integer role) {
        return hybridRetrieve(query, userId, role);
    }

    @Override
    public List<RetrievalResult> keywordSearch(String query, Long userId, Integer role) {
        return keywordRetriever.retrieve(query, userId, role);
    }

    @Override
    public List<RetrievalResult> vectorSearch(String query, Long userId, Integer role) {
        return vectorRetriever.retrieve(query, userId, role);
    }

    /**
     * 执行双路召回与 RRF 融合（按角色与归属过滤可见文档）.
     * @param userId 由请求线程解析后显式传入，池线程不再依赖 SecurityContext
     * @param role   由请求线程解析后显式传入的角色 code
     */
    public List<RetrievalResult> hybridRetrieve(String query, Long userId) {
        return hybridRetrieve(query, userId, null);
    }

    public List<RetrievalResult> hybridRetrieve(String query, Long userId, Integer role) {
        // 1. 并行双路召回：userId 与 role 均为请求线程解析好的局部变量，随 lambda 带入池线程
        CompletableFuture<List<RetrievalResult>> keywordFuture =
                CompletableFuture.supplyAsync(
                        () -> keywordRetriever.retrieve(query, userId, role), executor);
        CompletableFuture<List<RetrievalResult>> vectorFuture =
                CompletableFuture.supplyAsync(
                        () -> vectorRetriever.retrieve(query, userId, role), executor);

        List<RetrievalResult> keywordResults;
        List<RetrievalResult> vectorResults;

        // 修正"降级"名不副实——Future 若<b>异常完成</b>（检索抛错），
        // 旧实现的 getNow() 会抛 CompletionException 让异常穿透，注释却称"按空结果降级".
        // 现区分三种情形：超时未完成→取 now 或空；异常完成→按空结果降级并记日志；正常→用结果.
        keywordResults = awaitResult("关键词检索", keywordFuture);
        vectorResults = awaitResult("向量检索", vectorFuture);

        log.debug("Keyword results: {}, Vector results: {}",
                keywordResults.size(), vectorResults.size());

        // 2. RRF 融合
        List<RetrievalResult> fused = rrfFusion(keywordResults, vectorResults);

        log.debug("Fused results (after RRF): {}", fused.size());
        return fused;
    }

    /**
     * 等待单侧检索结果并按空结果降级：
     * <ul>
     *   <li>超时未完成 → 尽力取已完成值，未完成则空列表；</li>
     *   <li>异常完成（检索侧抛错）→ 空列表，另一侧照常参与融合；</li>
     *   <li>正常返回 → 结果.</li>
     * </ul>
     */
    private List<RetrievalResult> awaitResult(String label,
                                              CompletableFuture<List<RetrievalResult>> future) {
        try {
            return future.get(retrievalTimeoutSeconds, TimeUnit.SECONDS);
        } catch (TimeoutException te) {
            log.warn("{}超时（{}s），按空结果降级", label, retrievalTimeoutSeconds);
            return future.isCompletedExceptionally() ? List.of() : future.getNow(List.of());
        } catch (Exception e) {
            log.error("{}失败，按空结果降级", label, e);
            return List.of();
        }
    }

    /**
     * 倒数排名融合（RRF）.
     * <p>
     * 对每个唯一分块，累加各结果列表中的 1/(k + rank).
     * 同时出现在两路结果中的分块会获得更高的综合分数.
     * </p>
     */
    private List<RetrievalResult> rrfFusion(List<RetrievalResult> keywordResults,
                                            List<RetrievalResult> vectorResults) {
        Map<String, RetrievalResult> merged = new LinkedHashMap<>();

        // 累加关键词检索结果分数
        for (int i = 0; i < keywordResults.size(); i++) {
            RetrievalResult result = keywordResults.get(i);
            String key = result.getChunkId();
            double rrfScore = 1.0 / (rrfK + i + 1);
            result.setScore(rrfScore);
            merged.put(key, result);
        }

        // 累加向量检索结果分数，同一分块则叠加
        for (int i = 0; i < vectorResults.size(); i++) {
            RetrievalResult result = vectorResults.get(i);
            String key = result.getChunkId();
            double rrfScore = 1.0 / (rrfK + i + 1);

            if (merged.containsKey(key)) {
                RetrievalResult existing = merged.get(key);
                existing.setScore(existing.getScore() + rrfScore);
                existing.setSource("hybrid");
            } else {
                result.setScore(rrfScore);
                merged.put(key, result);
            }
        }

        // 按综合 RRF 分数降序排序
        List<RetrievalResult> sorted = new ArrayList<>(merged.values());
        sorted.sort(Comparator.comparingDouble(RetrievalResult::getScore).reversed());

        // 返回候选池 Top-N 供第二阶段精排（精排内部再截取 final-top-k）
        return sorted.subList(0, Math.min(candidatePoolSize, sorted.size()));
    }
}