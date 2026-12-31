package com.kb.infrastructure.rag.retrieval;

import com.kb.domain.rag.RetrievalResult;
import com.kb.infrastructure.persistence.elasticsearch.EsDocumentEntity;
import com.kb.infrastructure.persistence.elasticsearch.EsDocumentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.*;

@DisplayName("相邻块上下文扩展测试")
@ExtendWith(MockitoExtension.class)
class ContextExpanderTest {

    @Mock
    private EsDocumentRepository esDocumentRepository;

    @Captor
    private ArgumentCaptor<Long> ownerIdCaptor;

    private static EsDocumentEntity doc(String id, String docId, int idx, String content,
                                        String visibility, Long ownerId) {
        return EsDocumentEntity.builder()
                .chunkId(id).documentId(docId).chunkIndex(idx).content(content)
                .documentTitle("学生手册").visibility(visibility).ownerId(ownerId)
                .build();
    }

    @Test
    @DisplayName("扩展前后相邻块到 contextContent，而原 content 与引用 snippet 保持不变")
    void expandsContextWithoutChangingCitationContent() {
        RetrievalResult top = RetrievalResult.builder()
                .chunkId("c5").documentId("2").documentTitle("学生手册")
                .content("核心第5块").chunkIndex(5).score(0.9).build();
        when(esDocumentRepository.findNeighborChunks(anyList(), anyList(), eq(2L), any()))
                .thenReturn(List.of(
                        doc("c4", "2", 4, "前一块条款", "PUBLIC", 1L),
                        doc("c5", "2", 5, "核心第5块", "PUBLIC", 1L),
                        doc("c6", "2", 6, "后一块分值", "PUBLIC", 1L)));

        ContextExpander expander = new ContextExpander(esDocumentRepository, true, 1);
        List<RetrievalResult> out = expander.expand(List.of(top), 2L);

        assertThat(out).hasSize(1);
        RetrievalResult expanded = out.get(0);
        assertThat(expanded.getContextContent())
                .contains("前一块条款").contains("核心第5块").contains("后一块分值");
        assertThat(expanded.getContent()).isEqualTo("核心第5块");
        assertThat(expanded.getSnippet(120)).isEqualTo("核心第5块");
        assertThat(top.getContextContent()).isNull();
    }

    @Test
    @DisplayName("相邻块已在 Top 结果中时跳过，避免同一文本重复送入提示词")
    void skipsNeighborsAlreadyInPrimaryResults() {
        RetrievalResult t1 = RetrievalResult.builder()
                .chunkId("c4").documentId("2").content("第4块").chunkIndex(4).build();
        RetrievalResult t2 = RetrievalResult.builder()
                .chunkId("c5").documentId("2").content("第5块").chunkIndex(5).build();
        when(esDocumentRepository.findNeighborChunks(anyList(), anyList(), isNull(), any()))
                .thenReturn(List.of(
                        doc("c3", "2", 3, "第3块前文内容", "PUBLIC", null),
                        doc("c4", "2", 4, "第4块", "PUBLIC", null),
                        doc("c5", "2", 5, "第5块", "PUBLIC", null),
                        doc("c6", "2", 6, "第6块后文内容", "PUBLIC", null)));

        List<RetrievalResult> out = new ContextExpander(esDocumentRepository, true, 1)
                .expand(List.of(t1, t2), null);

        // t1 的右邻 c5 已是主结果故不重复拼接，仅拼入非主结果的左邻 c3
        assertThat(out.get(0).getContextContent()).contains("第3块前文内容").contains("第4块")
                .doesNotContain("第5块");
        // t2 的左邻 c4 已是主结果故不重复拼接，仅拼入非主结果的右邻 c6
        assertThat(out.get(1).getContextContent()).doesNotContain("第4块")
                .contains("第5块").contains("第6块后文内容");
    }

    @Test
    @DisplayName("相邻块查询透传 ownerId，且内存二次拦截他人 PRIVATE 相邻块防泄露")
    void neverLeaksOtherUsersPrivateNeighbor() {
        RetrievalResult top = RetrievalResult.builder()
                .chunkId("c5").documentId("2").content("公共块").chunkIndex(5).build();
        // 模拟即使仓储异常返回了他人的私有相邻块，ContextExpander 也必须拦截
        when(esDocumentRepository.findNeighborChunks(anyList(), anyList(), eq(7L), any()))
                .thenReturn(List.of(
                        doc("secret", "2", 4, "张三的私密日记", "PRIVATE", 99L),
                        doc("own", "2", 6, "本人的私有笔记", "PRIVATE", 7L)));

        List<RetrievalResult> out = new ContextExpander(esDocumentRepository, true, 1)
                .expand(List.of(top), 7L);

        verify(esDocumentRepository).findNeighborChunks(anyList(), anyList(), ownerIdCaptor.capture(), any());
        assertThat(ownerIdCaptor.getValue()).isEqualTo(7L);
        assertThat(out.get(0).getContextContent())
                .contains("本人的私有笔记")
                .doesNotContain("张三的私密日记");
    }

    @Test
    @DisplayName("仓储异常或无相邻块时原样返回，不抛错不改动原结果")
    void degradesGracefullyWhenNeighborQueryFails() {
        RetrievalResult top = RetrievalResult.builder()
                .chunkId("c5").documentId("2").content("公共块").chunkIndex(5).build();
        when(esDocumentRepository.findNeighborChunks(anyList(), anyList(), eq(2L), any()))
                .thenThrow(new RuntimeException("ES down"));

        ContextExpander expander = new ContextExpander(esDocumentRepository, true, 1);
        assertThat(expander.expand(List.of(top), 2L)).containsExactly(top);
    }

    @Test
    @DisplayName("关闭开关时不调用 ES 直接返回")
    void disabledSkipsRepository() {
        RetrievalResult top = RetrievalResult.builder()
                .chunkId("c1").documentId("1").content("块").chunkIndex(1).build();
        ContextExpander expander = new ContextExpander(esDocumentRepository, false, 1);
        assertThat(expander.expand(List.of(top), 2L)).containsExactly(top);
        verify(esDocumentRepository, never()).findNeighborChunks(anyList(), anyList(), eq(2L), any());
    }

    @Test
    @DisplayName("内存二次校验按角色过滤 TEACHER 相邻块，学生角色不会拼入教师文档内容")
    void neighborExpandShouldRespectRoleVisibility() {
        RetrievalResult top = RetrievalResult.builder()
                .chunkId("c5").documentId("2").content("主块").chunkIndex(5).build();
        java.util.List<EsDocumentEntity> neighbors = java.util.List.of(
                doc("t", "2", 4, "教师内部说明", "TEACHER", 1L),
                doc("s", "2", 6, "学生公开说明", "PUBLIC", 1L));
        when(esDocumentRepository.findNeighborChunks(anyList(), anyList(), eq(9L), eq(3)))
                .thenReturn(neighbors);
        when(esDocumentRepository.findNeighborChunks(anyList(), anyList(), eq(8L), eq(0)))
                .thenReturn(neighbors);

        ContextExpander expander = new ContextExpander(esDocumentRepository, true, 1);
        String teacherCtx = expander.expand(List.of(top), 9L, 3).get(0).getContextContent();
        String studentCtx = expander.expand(List.of(top), 8L, 0).get(0).getContextContent();

        assertThat(teacherCtx).contains("教师内部说明").contains("学生公开说明");
        assertThat(studentCtx).contains("学生公开说明").doesNotContain("教师内部说明");
    }
}
