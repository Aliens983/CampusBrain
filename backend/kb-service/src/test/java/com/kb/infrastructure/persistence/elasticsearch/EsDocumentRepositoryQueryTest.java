package com.kb.infrastructure.persistence.elasticsearch;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.HitsMetadata;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("ES 关键词与相邻块查询结构测试")
@ExtendWith(MockitoExtension.class)
class EsDocumentRepositoryQueryTest {

    @Mock
    private ElasticsearchClient esClient;

    private EsDocumentRepository repository;
    private final AtomicReference<SearchRequest> captured = new AtomicReference<>();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws Exception {
        repository = new EsDocumentRepository(esClient);
        ReflectionTestUtils.setField(repository, "indexName", "kb_documents");

        SearchResponse<EsDocumentEntity> resp = mock(SearchResponse.class);
        HitsMetadata<EsDocumentEntity> hits = mock(HitsMetadata.class);
        lenient().when(hits.hits()).thenReturn(List.of());
        lenient().when(resp.hits()).thenReturn(hits);

        lenient().when(esClient.search(any(Function.class), eq(EsDocumentEntity.class)))
                .thenAnswer(inv -> {
                    Function<SearchRequest.Builder, ?> fn = inv.getArgument(0);
                    SearchRequest.Builder builder = new SearchRequest.Builder();
                    fn.apply(builder);
                    captured.set(builder.build());
                    return resp;
                });
    }

    private static boolean hasTerm(Query q, String field, String textValue) {
        return q.isTerm() && q.term().field().equals(field)
                && q.term().value().stringValue().equals(textValue);
    }

    @Test
    @DisplayName("可见性条件放在 filter 而非 should/must 打分中，不打分污染 BM25")
    void visibilityConditionsLiveInFilterNotScoringShould() {
        repository.keywordSearch("学校有哪些奖学金", 20, 2L);

        SearchRequest req = captured.get();
        assertThat(req.size()).isEqualTo(20);
        assertThat(req.query().bool().should()).isEmpty();
        assertThat(req.query().bool().filter()).hasSize(1);

        List<Query> visShoulds = req.query().bool().filter().get(0).bool().should();
        assertThat(visShoulds.stream().anyMatch(q -> hasTerm(q, "visibility", "PUBLIC"))).isTrue();
        assertThat(visShoulds.stream().anyMatch(q ->
                q.isTerm() && q.term().field().equals("ownerId")
                        && q.term().value().longValue() == 2L)).isTrue();
        // filter 内子 bool 的 minimumShouldMatch = 1
        assertThat(req.query().bool().filter().get(0).bool().minimumShouldMatch()).isEqualTo("1");

        // must 子句为 IK match 组合，minimumShouldMatch=2 防单字凑数
        List<Query> mustShoulds = req.query().bool().must().get(0).bool().should();
        assertThat(mustShoulds.stream().anyMatch(q ->
                q.isMatch() && q.match().field().equals("content")
                        && "2".equals(q.match().minimumShouldMatch()))).isTrue();
    }

    @Test
    @DisplayName("II类 查询同时召回 Ⅱ类/二类 词级变体并对 Ⅱ类 做 verbatim 短语高权重加权")
    void romanVariantsAndVerbatimPhraseBoostPresent() {
        repository.keywordSearch("II类学分怎么修", 20, null);

        // ownerId 为 null 时 filter 不含 ownerId 条件
        List<Query> visShoulds = captured.get().query().bool().filter().get(0).bool().should();
        assertThat(visShoulds.stream().noneMatch(q -> q.isTerm() && q.term().field().equals("ownerId"))).isTrue();

        List<Query> mustShoulds = captured.get().query().bool().must().get(0).bool().should();
        assertThat(mustShoulds.stream().anyMatch(q -> q.isMatch()
                && q.match().query().stringValue().contains("Ⅱ类学分"))).isTrue();
        assertThat(mustShoulds.stream().anyMatch(q -> q.isMatch()
                && q.match().query().stringValue().contains("二类学分"))).isTrue();
        assertThat(mustShoulds.stream().anyMatch(q -> q.isMatchPhrase()
                && q.matchPhrase().field().equals("content.verbatim")
                && q.matchPhrase().query().equals("Ⅱ类")
                && q.matchPhrase().boost() != null && q.matchPhrase().boost() > 5.0f)).isTrue();
    }

    @Test
    @DisplayName("相邻块批量查询同样带可见性 filter + documentId/chunkIndex 范围过滤")
    void neighborChunksQueryHasVisibilityFilterAndIndexTerms() {
        repository.findNeighborChunks(List.of("2"), List.of(80, 81, 82), 7L);

        SearchRequest req = captured.get();
        assertThat(req.query().bool().filter()).hasSize(3);
        List<Query> filters = req.query().bool().filter();
        List<Query> visShoulds = filters.get(0).bool().should();
        assertThat(visShoulds.stream().anyMatch(q -> hasTerm(q, "visibility", "PUBLIC"))).isTrue();
        assertThat(visShoulds.stream().anyMatch(q -> q.isTerm() && q.term().field().equals("ownerId"))).isTrue();
        assertThat(filters.stream().anyMatch(q -> q.isTerms() && q.terms().field().equals("documentId"))).isTrue();
        assertThat(filters.stream().anyMatch(q -> q.isTerms() && q.terms().field().equals("chunkIndex"))).isTrue();
        assertThat(req.query().bool().should()).isEmpty();
        assertThat(req.query().bool().must()).isEmpty();
    }

    @Test
    @DisplayName("空白查询直接返回空列表不访问 ES")
    void blankQueryShortCircuits() {
        assertThat(repository.keywordSearch("  ", 20, 2L)).isEmpty();
    }
}
