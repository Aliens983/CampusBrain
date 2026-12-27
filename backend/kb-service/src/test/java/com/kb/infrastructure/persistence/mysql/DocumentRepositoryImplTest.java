package com.kb.infrastructure.persistence.mysql;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kb.domain.document.DocumentPage;
import com.kb.domain.document.DocumentStatus;
import com.kb.domain.document.DocumentSummary;
import com.kb.domain.document.DocumentVisibility;
import com.kb.infrastructure.persistence.mysql.dataobject.DocumentDO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * DocumentRepositoryImpl 分页与统计 SQL 条件测试.
 *
 * @author forever-king
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("文档分页仓储条件测试")
class DocumentRepositoryImplTest {

    @Mock private DocumentMapper documentMapper;
    @Mock private DocumentChunkMapper chunkMapper;

    private DocumentRepositoryImpl repository;

    @BeforeAll
    static void initLambdaCache() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""), DocumentDO.class);
    }

    @BeforeEach
    void setUp() {
        repository = new DocumentRepositoryImpl(documentMapper, chunkMapper, new ObjectMapper());
    }

    @Test
    @DisplayName("管理员分页：LIKE 通配符转义、状态/可见性筛选、二级排序与 total 均下推")
    void adminFindPageShouldBuildSafeSql() {
        DocumentDO row = new DocumentDO();
        row.setId(7L);
        row.setTitle("培养方案.pdf");
        row.setFileType("pdf");
        row.setStatus("READY");
        row.setVisibility("PUBLIC");
        row.setOwnerId(1L);
        row.setCreatedAt(LocalDateTime.of(2026, 12, 26, 11, 43, 51));
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<DocumentDO> pageResult =
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(1, 10, 2);
        pageResult.setRecords(List.of(row));
        when(documentMapper.selectPage(any(), any())).thenReturn(pageResult);

        DocumentPage result = repository.findPage("二级%_学分",
                List.of(DocumentStatus.UPLOADED, DocumentStatus.PARSING),
                DocumentVisibility.PUBLIC, 1L, true, 0, 10);

        assertThat(result.getTotal()).isEqualTo(2);
        assertThat(result.getPage()).isZero();
        assertThat(result.getSize()).isEqualTo(10);
        assertThat(result.getRecords()).hasSize(1);
        assertThat(result.getRecords().get(0).getTitle()).isEqualTo("培养方案.pdf");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<IPage<DocumentDO>> pageCaptor = ArgumentCaptor.forClass(IPage.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<DocumentDO>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(documentMapper).selectPage(pageCaptor.capture(), wrapperCaptor.capture());
        assertThat(pageCaptor.getValue().getCurrent()).isEqualTo(1);
        assertThat(pageCaptor.getValue().getSize()).isEqualTo(10);

        String sql = wrapperCaptor.getValue().getSqlSegment();
        assertThat(sql).contains("ESCAPE '!'");
        assertThat(sql).contains("status IN").contains("visibility =");
        assertThat(sql).contains("ORDER BY created_at DESC,id DESC");
        assertThat(((AbstractWrapper<?, ?, ?>) wrapperCaptor.getValue()).getParamNameValuePairs().values())
                .contains("二级!%!_学分", DocumentVisibility.PUBLIC.name());
    }

    @Test
    @DisplayName("普通用户分页：授权谓词包裹在括号内再叠加筛选条件")
    void userFindPageShouldWrapAuthorizationPredicate() {
        when(documentMapper.selectPage(any(), any()))
                .thenReturn(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(1, 20, 0));

        repository.findPage(null, null, DocumentVisibility.PRIVATE, 9L, false, 2, 20);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<DocumentDO>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(documentMapper).selectPage(any(), wrapperCaptor.capture());
        String sql = wrapperCaptor.getValue().getSqlSegment();
        assertThat(sql).contains("(visibility = #{ew.paramNameValuePairs.MPGENVAL1} OR owner_id = #{ew.paramNameValuePairs.MPGENVAL2})");
        assertThat(sql).contains("AND visibility =");
    }

    @Test
    @DisplayName("summary 四次计数相互独立，clone 不串条件")
    void summaryShouldUseIndependentCountWrappers() {
        when(documentMapper.selectCount(any()))
                .thenReturn(10L, 6L, 3L, 1L);

        DocumentSummary summary = repository.summary(9L, false);

        assertThat(summary.getTotal()).isEqualTo(10);
        assertThat(summary.getReady()).isEqualTo(6);
        assertThat(summary.getProcessing()).isEqualTo(3);
        assertThat(summary.getFailed()).isEqualTo(1);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Wrapper<DocumentDO>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(documentMapper, times(4)).selectCount(captor.capture());
        List<String> sqls = captor.getAllValues().stream().map(Wrapper::getSqlSegment).toList();
        assertThat(sqls.get(0)).doesNotContain("status");
        assertThat(sqls.get(1)).contains("status =").doesNotContain("IN");
        assertThat(sqls.get(2)).contains("status IN").doesNotContain("status =");
        assertThat(sqls.get(3)).contains("status =").doesNotContain("IN");
        sqls.forEach(sql -> assertThat(sql)
                .contains("(visibility = #{ew.paramNameValuePairs.MPGENVAL1} OR owner_id = #{ew.paramNameValuePairs.MPGENVAL2})"));
    }
}
