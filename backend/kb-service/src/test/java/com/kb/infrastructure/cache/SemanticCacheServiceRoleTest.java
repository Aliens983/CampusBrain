package com.kb.infrastructure.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kb.domain.rag.EmbeddingService;
import com.kb.infrastructure.persistence.qdrant.QdrantSupport;
import io.qdrant.client.grpc.Points.Condition;
import io.qdrant.client.grpc.Points.PointStruct;
import io.qdrant.client.grpc.Points.SearchPoints;
import io.qdrant.client.grpc.Points.UpsertPoints;
import io.qdrant.client.QdrantClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.google.common.util.concurrent.Futures;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 语义缓存角色隔离测试：点 ID 按「问题 + 归属 + 角色」派生，payload 带 role，
 * 检索 filter 强制匹配 role 字段，跨角色互不覆盖也互不命中.
 *
 * @author forever-king
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("语义缓存角色隔离测试")
class SemanticCacheServiceRoleTest {

    @Mock private QdrantClient qdrantClient;
    @Mock private EmbeddingService embeddingService;
    @Mock private QdrantSupport qdrantSupport;

    private SemanticCacheService service;

    @BeforeEach
    void setUp() {
        service = new SemanticCacheService(qdrantClient, embeddingService, new ObjectMapper(), qdrantSupport);
        ReflectionTestUtils.setField(service, "cacheEnabled", true);
        ReflectionTestUtils.setField(service, "similarityThreshold", 0.95d);
        ReflectionTestUtils.setField(service, "ttlHours", 24L);
        ReflectionTestUtils.setField(service, "collectionName", "qa_semantic_cache_test");
        when(embeddingService.embed(anyString())).thenReturn(new float[]{0.1f, 0.2f});
        org.mockito.Mockito.lenient().when(qdrantSupport.toFloatList(any(float[].class)))
                .thenReturn(List.of(0.1f, 0.2f));
    }

    @Test
    @DisplayName("lookup 过滤条件强制包含 role integer 精确匹配（role=3 匹配 3，role=null 匹配哨兵 -1）")
    void lookupFilterMatchesRoleField() {
        doReturn(Futures.immediateFuture(List.of()))
                .when(qdrantClient).searchAsync(any(SearchPoints.class));

        service.lookup("毕业学分要求", 20L, 3);
        service.lookup("毕业学分要求", null, null);

        ArgumentCaptor<SearchPoints> captor = ArgumentCaptor.forClass(SearchPoints.class);
        verify(qdrantClient, times(2)).searchAsync(captor.capture());
        List<SearchPoints> requests = captor.getAllValues();

        Condition teacherRoleCond = findRoleCondition(requests.get(0));
        assertThat(teacherRoleCond.getField().getMatch().getInteger()).isEqualTo(3L);

        Condition anonymousRoleCond = findRoleCondition(requests.get(1));
        assertThat(anonymousRoleCond.getField().getMatch().getInteger()).isEqualTo(-1L);
    }

    @Test
    @DisplayName("store 写入 role payload 且不同角色/归属生成不同点 ID，同参数幂等复用同一 ID")
    void storeUsesRoleAndOwnerInPointIdAndPayload() {
        doReturn(Futures.immediateFuture(null))
                .when(qdrantClient).upsertAsync(any(UpsertPoints.class));

        service.store("毕业学分要求", "教师侧说明 166 学分", List.of(), 10L, 3);
        service.store("毕业学分要求", "学生侧说明 166 学分", List.of(), 10L, 0);
        service.store("毕业学分要求", "匿名共享说明", List.of(), null, null);
        service.store("毕业学分要求", "教师侧更新说明 166 学分", List.of(), 10L, 3);

        ArgumentCaptor<UpsertPoints> captor = ArgumentCaptor.forClass(UpsertPoints.class);
        verify(qdrantClient, times(4)).upsertAsync(captor.capture());
        List<PointStruct> points = captor.getAllValues().stream()
                .map(u -> u.getPoints(0))
                .toList();

        assertThat(points.get(0).getPayloadMap().get("role").getIntegerValue()).isEqualTo(3L);
        assertThat(points.get(1).getPayloadMap().get("role").getIntegerValue()).isEqualTo(0L);
        assertThat(points.get(2).getPayloadMap().get("role").getIntegerValue()).isEqualTo(-1L);

        assertThat(points.get(0).getId()).isNotEqualTo(points.get(1).getId());
        assertThat(points.get(1).getId()).isNotEqualTo(points.get(2).getId());
        assertThat(points.get(0).getId()).isNotEqualTo(points.get(2).getId());
        // 同问题 + 同归属 + 同角色幂等覆盖同一点位
        assertThat(points.get(3).getId()).isEqualTo(points.get(0).getId());
    }

    @Test
    @DisplayName("命中仅接受带答案的返回点且按 filter 请求")
    void lookupUsesSearchFilter() throws Exception {
        doReturn(Futures.immediateFuture(List.of()))
                .when(qdrantClient).searchAsync(any(SearchPoints.class));

        assertThat(service.lookup("  ", 1L, 3)).isNull();
        assertThat(service.lookup("正常问题", 1L, 3)).isNull();

        ArgumentCaptor<SearchPoints> captor = ArgumentCaptor.forClass(SearchPoints.class);
        verify(qdrantClient, times(1)).searchAsync(captor.capture());
        SearchPoints sp = captor.getValue();
        assertThat(sp.hasFilter()).isTrue();
        assertThat(sp.getFilter().getMustList()).hasSize(4);
    }

    private Condition findRoleCondition(SearchPoints sp) {
        return sp.getFilter().getMustList().stream()
                .filter(c -> c.hasField() && "role".equals(c.getField().getKey()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("缺少 role 过滤条件"));
    }
}
