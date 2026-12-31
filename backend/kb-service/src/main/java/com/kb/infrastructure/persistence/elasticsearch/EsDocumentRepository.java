package com.kb.infrastructure.persistence.elasticsearch;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.BulkRequest;
import co.elastic.clients.elasticsearch.core.BulkResponse;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.kb.domain.document.DocumentIndexCleaner;
import com.kb.domain.rag.RetrievalResult;
import com.kb.infrastructure.rag.retrieval.QueryNormalizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 文档分块的 Elasticsearch 操作仓储.
 * <p>
 * 在混合检索流水线中承担基于关键词的全文检索（BM25）.
 * </p>
 *
 * @author forever-king
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class EsDocumentRepository implements DocumentIndexCleaner {

    /** Elasticsearch客户端，用于执行索引、搜索、删除等操作 */
    private final ElasticsearchClient esClient;

    /** Elasticsearch索引名称，从配置文件注入 */
    @Value("${elasticsearch.index-name}")
    private String indexName;

    /**
     * 批量索引文档分块列表.
     */
    public void bulkIndex(List<EsDocumentEntity> documents) {
        BulkRequest.Builder bulkBuilder = new BulkRequest.Builder();

        for (EsDocumentEntity doc : documents) {
            bulkBuilder.operations(op -> op
                    .index(idx -> idx
                            .index(indexName)
                            .id(doc.getChunkId())
                            .document(doc)
                    )
            );
        }

        try {
            BulkResponse response = esClient.bulk(bulkBuilder.build());
            if (response.errors()) {
                // 分片失败不得只 warn：部分 chunk 未落 ES 时文档却会被标记 READY，
                // 关键词检索永久丢片，且对账链路感知不到.收集失败明细后上抛，
                // 由 MQ 消费端按可重试异常退避重试（按 chunkId 幂等覆盖写），
                // 超限进 DLQ 人工补偿，不留「READY 但索引残缺」的静默不一致.
                String details = response.items().stream()
                        .filter(item -> item.error() != null)
                        .map(item -> "{id=" + item.id()
                                + ", status=" + item.status()
                                + ", reason=" + item.error().reason() + "}")
                        .collect(Collectors.joining(", "));
                long failedCount = response.items().stream()
                        .filter(item -> item.error() != null)
                        .count();
                log.error("ES bulk index 部分分片失败: total={}, failed={}, errors={}",
                        documents.size(), failedCount, details);
                throw new RuntimeException("ES bulk index 部分分片失败: failed="
                        + failedCount + "/" + documents.size() + " — " + details);
            }
        } catch (IOException e) {
            throw new RuntimeException("ES bulk index failed", e);
        }
    }

    /**
     * 对文档分块内容执行关键词（BM25）检索.
     * 按归属过滤——可见 = 全局共享（ownerId 缺失/未知）OR 当前用户私有.
     *
     * @param ownerId 当前登录用户 ID；null 表示匿名/系统检索，仅返回共享文档
     */
    public List<RetrievalResult> keywordSearch(String query, int topK, Long ownerId) {
        return keywordSearch(query, topK, ownerId, null);
    }

    public List<RetrievalResult> keywordSearch(String query, int topK, Long ownerId, Integer role) {
        if (query == null || query.isBlank() || topK <= 0) {
            return List.of();
        }
        try {
            SearchResponse<EsDocumentEntity> response = esClient.search(s -> s
                            .index(indexName)
                            .query(q -> q
                                    .bool(b -> b
                                            // 可见性条件放在 filter 上下文：只过滤不打分，
                                            // 避免 PUBLIC/ownerId 匹配贡献 BM25 分数污染相关性排序
                                            .filter(visibilityFilter(ownerId, role))
                                            .must(m -> m.bool(buildContentBool(query)))
                                    )
                            )
                            .size(topK)
                            .sort(sort -> sort
                                    .score(sc -> sc.order(SortOrder.Desc))
                            ),
                    EsDocumentEntity.class
            );

            return response.hits().hits().stream()
                    .map(this::toRetrievalResult)
                    .toList();

        } catch (IOException e) {
            throw new RuntimeException("ES keyword search failed", e);
        }
    }

    /**
     * 按文档 ID 与分块序号批量拉取相邻分块（带同一套可见性过滤），供上下文扩展配对.
     */
    public List<EsDocumentEntity> findNeighborChunks(List<String> documentIds,
                                                      List<Integer> chunkIndices,
                                                      Long ownerId) {
        return findNeighborChunks(documentIds, chunkIndices, ownerId, null);
    }

    public List<EsDocumentEntity> findNeighborChunks(List<String> documentIds,
                                                      List<Integer> chunkIndices,
                                                      Long ownerId,
                                                      Integer role) {
        if (documentIds == null || documentIds.isEmpty()
                || chunkIndices == null || chunkIndices.isEmpty()) {
            return List.of();
        }
        List<FieldValue> docValues = documentIds.stream().map(FieldValue::of).collect(Collectors.toList());
        List<FieldValue> idxValues = chunkIndices.stream()
                .map(i -> FieldValue.of((long) i)).collect(Collectors.toList());
        int maxSize = Math.min(1000, Math.max(50, documentIds.size() * chunkIndices.size()));

        try {
            SearchResponse<EsDocumentEntity> response = esClient.search(s -> s
                            .index(indexName)
                            .query(q -> q.bool(b -> b
                                    .filter(visibilityFilter(ownerId, role))
                                    .filter(f -> f.terms(t -> t.field("documentId")
                                            .terms(tv -> tv.value(docValues))))
                                    .filter(f -> f.terms(t -> t.field("chunkIndex")
                                            .terms(tv -> tv.value(idxValues))))
                            ))
                            .size(maxSize),
                    EsDocumentEntity.class
            );
            return response.hits().hits().stream()
                    .map(Hit::source)
                    .toList();
        } catch (IOException e) {
            throw new RuntimeException("ES neighbor chunks search failed", e);
        }
    }

    /**
     * 可见性过滤（非打分）：管理员全召回；教师 PUBLIC+TEACHER，明确学生角色 PUBLIC+STUDENT，
     * role 为 null（匿名/角色缺失）仅 PUBLIC；外加本人私有（ownerId 非空时）.
     * 文档写入时必写 visibility，不做缺失字段兼容放行.
     */
    private Query visibilityFilter(Long ownerId, Integer role) {
        List<String> groupVisibilities =
                com.kb.domain.document.DocumentVisibility.groupVisibilityNamesForRole(role);
        if (groupVisibilities == null) {
            return Query.of(q -> q.matchAll(m -> m));
        }
        List<FieldValue> visValues = groupVisibilities.stream().map(FieldValue::of).toList();
        List<Query> shoulds = new ArrayList<>();
        shoulds.add(Query.of(q -> q.terms(t -> t.field("visibility")
                .terms(tv -> tv.value(visValues)))));
        if (ownerId != null) {
            shoulds.add(Query.of(q -> q.term(t -> t.field("ownerId").value(ownerId.longValue()))));
        }
        BoolQuery b = BoolQuery.of(bb -> bb.should(shoulds).minimumShouldMatch("1"));
        return Query.of(q -> q.bool(b));
    }

    /**
     * 关键词正文匹配（打分）：IK 词级 match（至少命中 2 个词，单 token 自动收敛为 1）
     * + 罗马数字短语在 content.verbatim 子字段上的精确短语高权重加权.
     */
    private BoolQuery buildContentBool(String query) {
        List<String> variants = QueryNormalizer.keywordVariants(query);
        List<Query> shoulds = new ArrayList<>();
        for (String variant : variants) {
            shoulds.add(Query.of(q -> q.match(m -> m
                    .field("content")
                    .query(variant)
                    .minimumShouldMatch("2")
                    .boost(1.0f))));
        }
        for (String romanPhrase : QueryNormalizer.romanClassPhrases(variants)) {
            shoulds.add(Query.of(q -> q.matchPhrase(mp -> mp
                    .field("content.verbatim")
                    .query(romanPhrase)
                    .boost(6.0f))));
        }
        return BoolQuery.of(b -> b.should(shoulds).minimumShouldMatch("1"));
    }

    /**
     * 按 ID 从 ES 删除单个文档分块.
     */
    public void deleteByChunkId(String chunkId) {
        try {
            esClient.delete(d -> d.index(indexName).id(chunkId));
        } catch (IOException e) {
            log.warn("Failed to delete ES document: {}", chunkId, e);
        }
    }

    /**
     * 删除某文档的全部 chunk.
     */
    @Override
    public void deleteByDocumentId(String documentId) {
        try {
            esClient.deleteByQuery(d -> d
                    .index(indexName)
                    .query(q -> q
                            .term(t -> t
                                    .field("documentId")
                                    .value(documentId)
                            )
                    )
            );
        } catch (IOException e) {
            // 不得吞掉失败——否则上层的有限重试与"失败落库 + 补偿对账"全部失效，
            // 已删除文档的 ES 孤儿记录会长期残留.转为非受检异常向上传播，
            // 由 DocumentApplicationService 的重试/对账链路与 MQ 消费端的清理 catch 处理.
            log.error("Failed to delete ES docs for document: {}", documentId, e);
            throw new UncheckedIOException(
                    "ES 删除文档索引失败: documentId=" + documentId, e);
        }
    }

    private RetrievalResult toRetrievalResult(Hit<EsDocumentEntity> hit) {
        EsDocumentEntity doc = hit.source();
        return RetrievalResult.builder()
                .chunkId(doc.getChunkId())
                .documentId(doc.getDocumentId())
                .documentTitle(doc.getDocumentTitle())
                .content(doc.getContent())
                .chunkIndex(doc.getChunkIndex() != null ? doc.getChunkIndex() : 0)
                .score(hit.score() != null ? hit.score().doubleValue() : 0.0)
                .source("keyword")
                .pageNumber(doc.getPageNumber())
                .sectionTitle(doc.getSectionTitle())
                .build();
    }
}