package com.kb.infrastructure.rag.reranker;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kb.domain.rag.RetrievalResult;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SiliconFlowReranker 精排与降级测试")
class SiliconFlowRerankerTest {

    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private String startServer(int status, String responseBody, long sleepMs, AtomicReference<String> bodyCapture) {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.createContext("/v1/rerank", exchange -> {
            String reqBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (bodyCapture != null) {
                bodyCapture.set(reqBody + "|" + exchange.getRequestHeaders().getFirst("Authorization"));
            }
            if (sleepMs > 0) {
                try {
                    Thread.sleep(sleepMs);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
            byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
            try {
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(bytes);
                }
            } catch (IOException ignored) {
                // 客户端超时断开连接时写响应会失败，测试忽略即可
            }
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
    }

    private SiliconFlowReranker newReranker(String baseUrl, String apiKey, long timeoutMs, int finalTopK) {
        return new SiliconFlowReranker(new ObjectMapper(), HttpClient.newBuilder().build(),
                baseUrl, apiKey, "BAAI/bge-reranker-v2-m3", timeoutMs, finalTopK);
    }

    private static List<RetrievalResult> candidates() {
        List<RetrievalResult> list = new ArrayList<>();
        list.add(RetrievalResult.builder().chunkId("A").documentId("1").content("甲内容").chunkIndex(0).score(0.03).build());
        list.add(RetrievalResult.builder().chunkId("B").documentId("1").content("乙内容").chunkIndex(1).score(0.02).build());
        list.add(RetrievalResult.builder().chunkId("C").documentId("1").content("丙内容").chunkIndex(2).score(0.01).build());
        return list;
    }

    @Test
    @DisplayName("按精排模型返回的 index 顺序重排并更新分数、截取 finalTopK")
    void reranksAndTruncatesByModelOrder() {
        AtomicReference<String> captured = new AtomicReference<>();
        String url = startServer(200,
                "{\"results\":[{\"index\":2,\"relevance_score\":0.95},{\"index\":0,\"relevance_score\":0.8},{\"index\":1,\"relevance_score\":0.2}]}",
                0, captured);

        List<RetrievalResult> out = newReranker(url, "sk-test", 3000, 2).rerank("问题", candidates());

        assertThat(out).extracting(RetrievalResult::getChunkId).containsExactly("C", "A");
        assertThat(out.get(0).getScore()).isEqualTo(0.95);
        assertThat(out.get(0).getContent()).isEqualTo("丙内容");
        assertThat(out.get(0).getChunkIndex()).isEqualTo(2);
        assertThat(captured.get()).contains("\"model\":\"BAAI/bge-reranker-v2-m3\"")
                .contains("\"top_n\":2")
                .contains("|Bearer sk-test");
    }

    @Test
    @DisplayName("HTTP 500 时降级回 RRF 顺序并截取 finalTopK，不抛异常")
    void fallsBackOnHttp500() {
        String url = startServer(500, "{\"error\":\"boom\"}", 0, null);
        List<RetrievalResult> out = newReranker(url, "sk-test", 3000, 2).rerank("问题", candidates());
        assertThat(out).extracting(RetrievalResult::getChunkId).containsExactly("A", "B");
    }

    @Test
    @DisplayName("请求超时（服务响应慢于 timeout-ms）时降级回 RRF 顺序，不拖垮问答")
    void fallsBackOnTimeout() {
        String url = startServer(200, "{\"results\":[{\"index\":2,\"relevance_score\":0.99}]}", 1500, null);
        long start = System.currentTimeMillis();
        List<RetrievalResult> out = newReranker(url, "sk-test", 250, 3).rerank("问题", candidates());
        long cost = System.currentTimeMillis() - start;

        assertThat(out).extracting(RetrievalResult::getChunkId).containsExactly("A", "B", "C");
        assertThat(cost).isLessThan(1400L);
    }

    @Test
    @DisplayName("api-key 缺失时直接降级 RRF，不发起外部请求")
    void fallsBackWhenApiKeyMissing() {
        List<RetrievalResult> out = newReranker("http://127.0.0.1:1/v1", "", 500, 2)
                .rerank("问题", candidates());
        assertThat(out).extracting(RetrievalResult::getChunkId).containsExactly("A", "B");
    }

    @Test
    @DisplayName("空候选直接返回空列表")
    void returnsEmptyForEmptyCandidates() {
        assertThat(newReranker("http://127.0.0.1:1/v1", "sk", 500, 10).rerank("问题", List.of())).isEmpty();
    }
}
