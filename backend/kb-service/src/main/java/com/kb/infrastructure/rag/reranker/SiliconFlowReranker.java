package com.kb.infrastructure.rag.reranker;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.kb.domain.rag.RerankerService;
import com.kb.domain.rag.RetrievalResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 基于硅基流动 Cross-Encoder（默认 BAAI/bge-reranker-v2-m3）的真实精排实现.
 * <p>
 * 将 query 与候选分块正文成对送入 Cross-Encoder 重新打分，再截取前 {@code finalTopK} 条；
 * 超时（默认 5s）、非 2xx、网络异常、JSON 异常或 key 未配置时均降级回 RRF 原顺序并记 WARN，
 * 绝不因精排服务抖动导致问答失败.
 * </p>
 *
 * @author forever-king
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "retrieval.rerank.enabled", havingValue = "true", matchIfMissing = true)
public class SiliconFlowReranker implements RerankerService {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final long timeoutMs;
    private final int finalTopK;

    @Autowired
    public SiliconFlowReranker(
            ObjectMapper objectMapper,
            @Value("${retrieval.rerank.base-url:https://api.siliconflow.cn/v1}") String baseUrl,
            @Value("${retrieval.rerank.api-key:${EMBEDDING_API_KEY:}}") String apiKey,
            @Value("${retrieval.rerank.model:BAAI/bge-reranker-v2-m3}") String model,
            @Value("${retrieval.rerank.timeout-ms:5000}") long timeoutMs,
            @Value("${retrieval.final-top-k:10}") int finalTopK) {
        this(objectMapper,
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofMillis(Math.max(100, timeoutMs)))
                        .build(),
                baseUrl, apiKey, model, timeoutMs, finalTopK);
    }

    /** 测试可注入 HttpClient 的完整构造器 */
    public SiliconFlowReranker(ObjectMapper objectMapper, HttpClient httpClient,
                               String baseUrl, String apiKey, String model,
                               long timeoutMs, int finalTopK) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
        this.baseUrl = trimTrailingSlash(baseUrl);
        this.apiKey = apiKey;
        this.model = model;
        this.timeoutMs = timeoutMs;
        this.finalTopK = Math.max(1, finalTopK);
    }

    @Override
    public List<RetrievalResult> rerank(String query, List<RetrievalResult> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }

        int limit = Math.min(finalTopK, candidates.size());
        // RRF 降级列表：按融合分数降序截取前 limit 条，不修改调用方原列表
        List<RetrievalResult> rrfFallback = candidates.stream()
                .sorted(Comparator.comparingDouble(RetrievalResult::getScore).reversed())
                .limit(limit)
                .toList();

        if (apiKey == null || apiKey.isBlank()) {
            log.warn("Rerank api-key 未配置（retrieval.rerank.api-key / EMBEDDING_API_KEY），降级回 RRF 顺序");
            return rrfFallback;
        }

        long start = System.currentTimeMillis();
        try {
            ArrayNode docs = objectMapper.createArrayNode();
            for (RetrievalResult c : candidates) {
                docs.add(c.getContent() == null ? "" : c.getContent());
            }
            ObjectNode payload = objectMapper.createObjectNode();
            payload.put("model", model);
            payload.put("query", query == null ? "" : query);
            payload.set("documents", docs);
            payload.put("top_n", limit);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/rerank"))
                    .timeout(Duration.ofMillis(Math.max(100, timeoutMs)))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(payload), StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Rerank HTTP " + response.statusCode());
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode results = root != null ? root.get("results") : null;
            if (results == null || !results.isArray() || results.isEmpty()) {
                log.warn("Rerank 返回空 results，降级回 RRF 顺序");
                return rrfFallback;
            }

            List<RetrievalResult> reranked = new ArrayList<>(limit);
            Set<Integer> usedIndexes = new HashSet<>();
            for (JsonNode item : results) {
                int idx = item.path("index").asInt(-1);
                if (idx < 0 || idx >= candidates.size() || !usedIndexes.add(idx)) {
                    continue;
                }
                double score = item.path("relevance_score").asDouble(0.0);
                reranked.add(candidates.get(idx).toBuilder().score(score).build());
                if (reranked.size() >= limit) {
                    break;
                }
            }

            if (reranked.isEmpty()) {
                log.warn("Rerank results 索引全部非法，降级回 RRF 顺序");
                return rrfFallback;
            }

            // 若供应商返回条数少于 limit，用 RRF 候选按 chunkId 去重补齐，保证 Top-K 稳定
            if (reranked.size() < limit) {
                Set<String> presentIds = new HashSet<>();
                for (RetrievalResult r : reranked) {
                    presentIds.add(r.getChunkId());
                }
                for (RetrievalResult candidate : rrfFallback) {
                    if (reranked.size() >= limit) {
                        break;
                    }
                    if (presentIds.add(candidate.getChunkId())) {
                        reranked.add(candidate);
                    }
                }
            }

            log.debug("rerank_completed model={} candidates={} out={} durationMs={}",
                    model, candidates.size(), reranked.size(), System.currentTimeMillis() - start);
            return reranked;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Rerank 请求被中断，降级回 RRF 顺序");
            return rrfFallback;
        } catch (Exception e) {
            log.warn("Rerank 精排失败，降级回 RRF 顺序: {}", e.toString());
            return rrfFallback;
        }
    }

    private static String trimTrailingSlash(String url) {
        if (url == null) {
            return "https://api.siliconflow.cn/v1";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
