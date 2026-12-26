package com.kb.infrastructure.persistence.elasticsearch;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.indices.CreateIndexRequest;
import co.elastic.clients.elasticsearch.indices.ExistsRequest;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 管理 Elasticsearch 索引生命周期.
 * <p>
 * 创建 kb_documents 索引并配置映射：正文/标题使用 IK 中文分词
 * （写入 ik_max_word 细粒度切词、检索 ik_smart 智能分词），
 * content 额外挂 standard 分词的 verbatim 子字段用于罗马数字等符号短语精确匹配.
 * </p>
 *
 * @author forever-king
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EsIndexService {

    /** Elasticsearch客户端，用于索引管理操作 */
    private final ElasticsearchClient esClient;

    /** Elasticsearch索引名称，从配置文件注入 */
    @Value("${elasticsearch.index-name}")
    private String indexName;

    /** 向量维度大小，与Qdrant配置保持一致，从配置文件注入 */
    @Value("${qdrant.vector-size}")
    private int vectorSize;

    /**
     * 启动时确保索引存在（幂等）.
     */
    @PostConstruct
    public void ensureIndex() {
        try {
            ExistsRequest existsRequest = ExistsRequest.of(e -> e.index(indexName));
            boolean exists = esClient.indices().exists(existsRequest).value();

            if (!exists) {
                createIndex();
                log.info("Elasticsearch index '{}' created successfully with IK mapping", indexName);
            } else {
                // 存量索引仅补齐新增 keyword/long 字段（同类型幂等）
                // 不改动已有字段 analyzer，避免触发 mapping 冲突异常
                try {
                    esClient.indices().putMapping(p -> p.index(indexName)
                            .properties("visibility", pr -> pr.keyword(k -> k))
                            .properties("ownerId", pr -> pr.long_(l -> l)));
                } catch (Exception mappingEx) {
                    log.warn("Failed to add keyword/long mapping to existing index '{}'", indexName, mappingEx);
                }
                log.info("Elasticsearch index '{}' already exists", indexName);
            }
        } catch (Exception e) {
            log.error("Failed to ensure Elasticsearch index '{}'", indexName, e);
        }
    }

    private void createIndex() throws IOException {
        esClient.indices().create(CreateIndexRequest.of(c -> c
                .index(indexName)
                .settings(s -> s
                        .numberOfShards("1")
                        .numberOfReplicas("0")
                )
                .mappings(m -> m
                        .properties("chunkId", p -> p.keyword(k -> k))
                        .properties("documentId", p -> p.keyword(k -> k))
                        .properties("documentTitle", p -> p
                                .text(t -> t.analyzer("ik_max_word").searchAnalyzer("ik_smart"))
                        )
                        .properties("content", p -> p
                                .text(t -> t.analyzer("ik_max_word").searchAnalyzer("ik_smart")
                                        .fields("verbatim", f -> f.text(ft -> ft.analyzer("standard"))))
                        )
                        .properties("contentVector", p -> p
                                .denseVector(d -> d
                                        .dims(vectorSize)
                                        .index(true)
                                        .similarity("cosine")
                                )
                        )
                        .properties("chunkIndex", p -> p.integer(i -> i))
                        .properties("fileType", p -> p.keyword(k -> k))
                        .properties("pageNumber", p -> p.integer(i -> i))
                        .properties("sectionTitle", p -> p
                                .text(t -> t.analyzer("ik_max_word").searchAnalyzer("ik_smart"))
                        )
                        .properties("visibility", p -> p.keyword(k -> k))
                        .properties("ownerId", p -> p.long_(l -> l))
                        .properties("createdAt", p -> p.date(d -> d))
                )
        ));
    }
}
