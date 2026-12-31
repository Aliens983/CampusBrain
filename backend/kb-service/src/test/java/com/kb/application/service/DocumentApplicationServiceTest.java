package com.kb.application.service;

import com.kb.domain.document.Document;
import com.kb.domain.document.DocumentIndexCleaner;
import com.kb.domain.document.DocumentProcessingDispatcher;
import com.kb.domain.document.DocumentPage;
import com.kb.domain.document.DocumentRepository;
import com.kb.domain.document.DocumentStatus;
import com.kb.domain.document.DocumentSummary;
import com.kb.domain.document.DocumentTypeRegistry;
import com.kb.domain.document.DocumentVisibility;
import com.kb.domain.document.IndexDeleteFailureRepository;
import com.kb.domain.document.IndexTarget;
import com.kb.domain.document.KnowledgeCacheInvalidator;
import com.kb.domain.rag.VectorStoreService;
import com.kb.infrastructure.common.BusinessException;
import com.kb.infrastructure.common.ErrorCode;
import com.kb.infrastructure.metrics.BusinessMetrics;
import com.kb.infrastructure.rag.graph.KnowledgeGraphService;
import com.laoliu.auth.dto.LoginUser;
import com.kb.infrastructure.security.SecurityFrameworkUtils;
import com.laoliu.auth.policy.RolePolicy;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 文档应用服务测试：管理员搜索下推、删除"先 DB 后外部存储"、上传失败补偿.
 *
 * @author forever-king
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("文档生命周期一致性测试")
class DocumentApplicationServiceTest {

    @Mock private DocumentRepository documentRepository;
    @Mock private DocumentProcessingDispatcher documentDispatcher;
    @Mock private VectorStoreService vectorStore;
    @Mock private DocumentIndexCleaner indexCleaner;
    @Mock private BusinessMetrics metrics;
    @Mock private DocumentTypeRegistry documentTypeRegistry;
    @Mock private KnowledgeCacheInvalidator cacheInvalidator;
    @Mock private KnowledgeGraphService knowledgeGraphService;
    @Mock private IndexDeleteFailureRepository indexDeleteFailureRepository;

    private DocumentApplicationService service;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        service = new DocumentApplicationService(documentRepository, documentDispatcher, vectorStore,
                indexCleaner, metrics, documentTypeRegistry, cacheInvalidator,
                knowledgeGraphService, indexDeleteFailureRepository);
        ReflectionTestUtils.setField(service, "fileStoragePath", tempDir.toString());
    }

    @AfterEach
    void tearDown() {
        SecurityFrameworkUtils.clearContext();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clear();
        }
    }

    private void loginAsTeacher(Long userId) {
        LoginUser loginUser = new LoginUser();
        loginUser.setId(userId);
        loginUser.setName("t" + userId);
        loginUser.setRole(RolePolicy.TEACHER.getCode());
        SecurityFrameworkUtils.setLoginUser(loginUser);
    }

    private void login(Long userId, String role) {
        // 统一模型使用数字角色 code（ADMIN=1，其余按普通用户 0）
        LoginUser loginUser = new LoginUser();
        loginUser.setId(userId);
        loginUser.setName("u" + userId);
        loginUser.setRole("ADMIN".equalsIgnoreCase(role)
                ? RolePolicy.ADMIN.getCode()
                : RolePolicy.USER.getCode());
        SecurityFrameworkUtils.setLoginUser(loginUser);
    }

    @Test
    @DisplayName("管理员关键词搜索下推统一分页查询，返回总数")
    void adminSearchShouldPushDownToSql() {
        login(1L, "ADMIN");
        DocumentPage page = DocumentPage.builder()
                .records(List.of()).total(3).page(0).size(20).build();
        when(documentRepository.findPage(eq("向量"), eq(List.of()), isNull(), eq(1L), eq(true), eq(0), eq(20)))
                .thenReturn(page);

        DocumentPage result = service.listDocuments("向量", null, null, 0, 20);

        assertThat(result.getTotal()).isEqualTo(3);
        assertThat(result.getPage()).isZero();
        assertThat(result.getSize()).isEqualTo(20);
        verify(documentRepository).findPage("向量", List.of(), null, 1L, true, 0, 20);
    }

    @Test
    @DisplayName("普通用户搜索叠加可见范围授权，size 上限被截断到 100")
    void userSearchShouldClampSize() {
        login(9L, "USER");
        when(documentRepository.findPage(eq("rag"), eq(List.of()), isNull(), eq(9L), eq(false), eq(2), eq(100)))
                .thenReturn(DocumentPage.builder().records(List.of()).total(0).build());

        service.listDocuments("rag", null, null, 2, 999);

        verify(documentRepository).findPage("rag", List.of(), null, 9L, false, 2, 100);
    }

    @Test
    @DisplayName("普通用户列表走可见范围授权，可叠加可见范围筛选")
    void userListShouldUseVisibilityQuery() {
        login(9L, "USER");
        when(documentRepository.findPage(isNull(), eq(List.of()),
                eq(DocumentVisibility.PUBLIC), eq(9L), eq(false), eq(0), eq(20)))
                .thenReturn(DocumentPage.builder().records(List.of()).total(0).build());

        service.listDocuments(null, null, "PUBLIC", 0, 20);

        verify(documentRepository).findPage(null, List.of(), DocumentVisibility.PUBLIC, 9L, false, 0, 20);
    }

    @Test
    @DisplayName("PROCESSING 复合状态映射为四个中间态")
    void processingStatusShouldMapToIntermediateStates() {
        login(1L, "ADMIN");
        List<DocumentStatus> expected = List.of(DocumentStatus.UPLOADED, DocumentStatus.PARSING,
                DocumentStatus.CHUNKING, DocumentStatus.EMBEDDING);
        when(documentRepository.findPage(isNull(), eq(expected), isNull(), eq(1L), eq(true), eq(0), eq(20)))
                .thenReturn(DocumentPage.builder().records(List.of()).total(2).build());

        DocumentPage result = service.listDocuments(null, "PROCESSING", null, 0, 20);

        assertThat(result.getTotal()).isEqualTo(2);
        verify(documentRepository).findPage(null, expected, null, 1L, true, 0, 20);
    }

    @Test
    @DisplayName("状态统计按当前用户可见范围委托仓储")
    void summaryShouldRespectVisibility() {
        login(9L, "USER");
        DocumentSummary expected = DocumentSummary.builder()
                .total(5).ready(3).processing(1).failed(1).build();
        when(documentRepository.summary(9L, false)).thenReturn(expected);

        assertThat(service.getDocumentSummary()).isEqualTo(expected);
        verify(documentRepository).summary(9L, false);
    }

    @Test
    @DisplayName("非法状态和非法可见范围均抛 400，不下推仓储")
    void invalidFiltersShouldBeRejected() {
        login(1L, "ADMIN");
        assertThatThrownBy(() -> service.listDocuments(null, "UNKNOWN_STATUS", null, 0, 20))
                .isInstanceOf(BusinessException.DocumentException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode())
                        .isEqualTo(ErrorCode.DOCUMENT_INVALID_STATUS));
        assertThatThrownBy(() -> service.listDocuments(null, null, "SECRET", 0, 20))
                .isInstanceOf(BusinessException.DocumentException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode())
                        .isEqualTo(ErrorCode.DOCUMENT_INVALID_VISIBILITY));
        verifyNoInteractions(documentRepository);
    }

    @Test
    @DisplayName("上传默认 PUBLIC，显式 PRIVATE 时落库为 PRIVATE")
    void uploadShouldPersistVisibility() {
        login(1L, "ADMIN");
        MockMultipartFile file = new MockMultipartFile(
                "file", "guide.md", "text/markdown", "content".getBytes());
        when(documentTypeRegistry.extractFileType("guide.md")).thenReturn("md");
        when(documentTypeRegistry.supports("md")).thenReturn(true);
        when(documentRepository.save(any(Document.class)))
                .thenAnswer(invocation -> {
                    Document saved = invocation.getArgument(0);
                    return Document.builder().id(12L).visibility(saved.getVisibility()).build();
                });

        service.uploadDocument(file);
        service.uploadDocument(file, "PRIVATE");

        ArgumentCaptor<Document> captor =
                ArgumentCaptor.forClass(Document.class);
        verify(documentRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues().get(0).getVisibility())
                .isEqualTo(DocumentVisibility.PUBLIC);
        assertThat(captor.getAllValues().get(1).getVisibility())
                .isEqualTo(DocumentVisibility.PRIVATE);
    }

    @Test
    @DisplayName("上传非法 visibility 直接拒绝，不落盘不落库")
    void uploadShouldRejectInvalidVisibility() {
        login(1L, "ADMIN");
        MockMultipartFile file = new MockMultipartFile(
                "file", "guide.md", "text/markdown", "content".getBytes());

        assertThatThrownBy(() -> service.uploadDocument(file, "SECRET"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("可见性");

        verifyNoInteractions(documentRepository);
        verify(documentDispatcher, never()).send(anyLong());
    }

    @Test
    @DisplayName("详情/下载仅限 owner 本人或管理员，非 owner 对他人 PUBLIC 文档也视为不存在")
    void onlyOwnerOrAdminCanReadDocument() {
        Document publicDoc = Document.builder().id(20L).ownerId(1L)
                .visibility(DocumentVisibility.PUBLIC).build();
        when(documentRepository.findById(20L)).thenReturn(Optional.of(publicDoc));

        login(9L, "USER");
        assertThatThrownBy(() -> service.getDocument(20L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("文档不存在");

        loginAsTeacher(1L);
        assertThat(service.getDocument(20L)).isSameAs(publicDoc);

        login(99L, "ADMIN");
        assertThat(service.getDocument(20L)).isSameAs(publicDoc);
    }

    @Test
    @DisplayName("下载文件信息校验归属可见性与存储目录边界")
    void downloadFileInfoShouldValidateVisibilityAndPath() throws Exception {
        login(9L, "USER");
        Path file = tempDir.resolve("ok.pdf");
        Files.writeString(file, "pdf");
        Document publicDoc = Document.builder().id(30L).ownerId(9L)
                .visibility(DocumentVisibility.PUBLIC).title("培养方案.pdf")
                .filePath(file.toString()).build();
        when(documentRepository.findById(30L)).thenReturn(Optional.of(publicDoc));
        assertThat(service.getDocumentFile(30L).filename()).isEqualTo("培养方案.pdf");
        assertThat(service.getDocumentFile(30L).path()).isEqualTo(file.toRealPath());

        Document outsideDoc = Document.builder().id(31L).ownerId(9L)
                .visibility(DocumentVisibility.PUBLIC).filePath("/etc/passwd").build();
        when(documentRepository.findById(31L)).thenReturn(Optional.of(outsideDoc));
        assertThatThrownBy(() -> service.getDocumentFile(31L))
                .isInstanceOf(BusinessException.DocumentException.class)
                .hasMessageContaining("路径非法");

        Document privateDoc = Document.builder().id(32L).ownerId(1L)
                .visibility(DocumentVisibility.PRIVATE).filePath(file.toString()).build();
        when(documentRepository.findById(32L)).thenReturn(Optional.of(privateDoc));
        assertThatThrownBy(() -> service.getDocumentFile(32L))
                .isInstanceOf(BusinessException.DocumentException.class)
                .hasMessageContaining("文档不存在");

        Document fallbackNameDoc = Document.builder().id(33L).ownerId(9L)
                .visibility(DocumentVisibility.PUBLIC).title("").fileType("md")
                .filePath(file.toString()).build();
        when(documentRepository.findById(33L)).thenReturn(Optional.of(fallbackNameDoc));
        assertThat(service.getDocumentFile(33L).filename()).isEqualTo("document-33.md");
    }

    @Test
    @DisplayName("删除：无事务环境下 DB 删除先于向量/ES/文件清理")
    void deleteShouldRemoveDbBeforeExternalStores() throws Exception {
        login(1L, "USER");
        Path file = tempDir.resolve("doc.txt");
        Files.writeString(file, "data");
        Document doc = Document.builder().id(5L).ownerId(1L).filePath(file.toString()).build();
        when(documentRepository.findById(5L)).thenReturn(Optional.of(doc));

        service.deleteDocument(5L);

        InOrder inOrder = inOrder(documentRepository, vectorStore, indexCleaner);
        inOrder.verify(documentRepository).delete(5L);
        inOrder.verify(vectorStore).deleteByDocumentId("5");
        inOrder.verify(indexCleaner).deleteByDocumentId("5");
        assertThat(Files.exists(file)).isFalse();
        verify(metrics, never()).recordDocumentFailure();
    }

    @Test
    @DisplayName("删除：有事务时外部存储清理延迟到 afterCommit，未提交前不动外部存储")
    void deleteShouldDeferExternalCleanupUntilCommit() {
        login(1L, "USER");
        Document doc = Document.builder().id(6L).ownerId(1L).filePath(null).build();
        when(documentRepository.findById(6L)).thenReturn(Optional.of(doc));
        TransactionSynchronizationManager.initSynchronization();

        service.deleteDocument(6L);

        verify(documentRepository).delete(6L);
        verifyNoInteractions(vectorStore, indexCleaner);

        // 模拟事务提交
        List<TransactionSynchronization> syncs = TransactionSynchronizationManager.getSynchronizations();
        assertThat(syncs).hasSize(1);
        syncs.forEach(TransactionSynchronization::afterCommit);

        verify(vectorStore).deleteByDocumentId("6");
        verify(indexCleaner).deleteByDocumentId("6");
    }

    @Test
    @DisplayName("删除：事务回滚（afterCommit 未触发）时外部存储一律不动")
    void rollbackShouldSkipExternalCleanup() {
        login(1L, "USER");
        Document doc = Document.builder().id(8L).ownerId(1L).filePath(null).build();
        when(documentRepository.findById(8L)).thenReturn(Optional.of(doc));
        TransactionSynchronizationManager.initSynchronization();

        service.deleteDocument(8L);

        // 不触发 afterCommit，直接清理同步器（模拟回滚后的清理）
        TransactionSynchronizationManager.clear();

        verifyNoInteractions(vectorStore, indexCleaner);
    }

    @Test
    @DisplayName("删除：向量删除最终失败时仍清理 ES，且计入失败指标（不静默吞掉）")
    void cleanupFailureShouldStillProceedAndRecordMetric() {
        login(1L, "USER");
        Document doc = Document.builder().id(9L).ownerId(1L).filePath(null).build();
        when(documentRepository.findById(9L)).thenReturn(Optional.of(doc));
        doThrow(new RuntimeException("qdrant down"))
                .when(vectorStore).deleteByDocumentId("9");

        service.deleteDocument(9L);

        verify(vectorStore, times(3)).deleteByDocumentId("9");
        verify(indexCleaner).deleteByDocumentId("9");
        verify(metrics).recordDocumentFailure();
        // Qdrant 最终失败必须落对账表等待补偿，并打 index.cleanup 失败指标
        verify(indexDeleteFailureRepository)
                .recordOrIncrement(eq(9L), eq(IndexTarget.QDRANT), anyString());
        verify(metrics).recordIndexCleanupFailure("QDRANT");
    }

    @Test
    @DisplayName("上传：DB 落库失败时补偿删除已落盘文件并向上抛出")
    void uploadFailureShouldCompensateLocalFile() throws Exception {
        login(1L, "ADMIN");
        MockMultipartFile file = new MockMultipartFile(
                "file", "note.txt", "text/plain", "hello".getBytes());
        when(documentTypeRegistry.extractFileType("note.txt")).thenReturn("txt");
        when(documentTypeRegistry.supports("txt")).thenReturn(true);
        when(documentRepository.save(any(Document.class)))
                .thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> service.uploadDocument(file))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("db down");

        assertThat(Files.list(tempDir).count()).isZero();
        verify(documentDispatcher, never()).send(anyLong());
    }

    @Test
    @DisplayName("上传：成功时 MQ 消息延迟到事务提交后发送")
    void uploadShouldSendMqAfterCommit() {
        login(1L, "ADMIN");
        MockMultipartFile file = new MockMultipartFile(
                "file", "note2.txt", "text/plain", "world".getBytes());
        when(documentTypeRegistry.extractFileType("note2.txt")).thenReturn("txt");
        when(documentTypeRegistry.supports("txt")).thenReturn(true);
        when(documentRepository.save(any(Document.class)))
                .thenReturn(Document.builder().id(11L).visibility(DocumentVisibility.PUBLIC).build());
        TransactionSynchronizationManager.initSynchronization();

        Document uploaded = service.uploadDocument(file);

        assertThat(uploaded.getId()).isEqualTo(11L);
        assertThat(uploaded.getVisibility()).isEqualTo(DocumentVisibility.PUBLIC);
        verify(documentDispatcher, never()).send(anyLong());

        TransactionSynchronizationManager.getSynchronizations()
                .forEach(TransactionSynchronization::afterCommit);

        verify(documentDispatcher).send(11L);
        verify(metrics).recordDocumentUpload();
    }

    @Test
    @DisplayName("管理员上传可选 STUDENT / TEACHER 角色可见范围并落库")
    void adminUploadShouldSupportRoleVisibilities() {
        login(1L, "ADMIN");
        MockMultipartFile file = new MockMultipartFile(
                "file", "guide.md", "text/markdown", "content".getBytes());
        when(documentTypeRegistry.extractFileType("guide.md")).thenReturn("md");
        when(documentTypeRegistry.supports("md")).thenReturn(true);
        when(documentRepository.save(any(Document.class)))
                .thenAnswer(inv -> {
                    Document d = inv.getArgument(0);
                    return Document.builder().id(50L).visibility(d.getVisibility()).build();
                });

        service.uploadDocument(file, "STUDENT");
        service.uploadDocument(file, "TEACHER");

        ArgumentCaptor<Document> captor = ArgumentCaptor.forClass(Document.class);
        verify(documentRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues().get(0).getVisibility()).isEqualTo(DocumentVisibility.STUDENT);
        assertThat(captor.getAllValues().get(1).getVisibility()).isEqualTo(DocumentVisibility.TEACHER);
    }

    @Test
    @DisplayName("教师上传不传 visibility 时默认 PRIVATE，显式传 PUBLIC/STUDENT/TEACHER 均拒绝")
    void teacherUploadShouldOnlyAllowPrivate() {
        loginAsTeacher(7L);
        MockMultipartFile file = new MockMultipartFile(
                "file", "notes.md", "text/markdown", "content".getBytes());
        when(documentTypeRegistry.extractFileType("notes.md")).thenReturn("md");
        when(documentTypeRegistry.supports("md")).thenReturn(true);
        when(documentRepository.save(any(Document.class)))
                .thenAnswer(inv -> {
                    Document d = inv.getArgument(0);
                    return Document.builder().id(60L).visibility(d.getVisibility()).build();
                });

        Document uploaded = service.uploadDocument(file, null);
        ArgumentCaptor<Document> captor = ArgumentCaptor.forClass(Document.class);
        verify(documentRepository).save(captor.capture());
        assertThat(captor.getValue().getVisibility()).isEqualTo(DocumentVisibility.PRIVATE);
        assertThat(captor.getValue().getOwnerId()).isEqualTo(7L);
        assertThat(uploaded.getId()).isEqualTo(60L);
        assertThat(uploaded.getVisibility()).isEqualTo(DocumentVisibility.PRIVATE);
        // 上传返回直接复用落库结果，绝不在事务提交后再走 findById 二次查库
        verify(documentRepository, never()).findById(anyLong());

        for (String v : List.of("PUBLIC", "STUDENT", "TEACHER")) {
            assertThatThrownBy(() -> service.uploadDocument(file, v))
                    .isInstanceOf(BusinessException.DocumentException.class)
                    .satisfies(e -> assertThat(((BusinessException) e).getErrorCode())
                            .isEqualTo(ErrorCode.DOCUMENT_TEACHER_UPLOAD_ONLY_PRIVATE));
        }
        // 拒绝后不应产生额外落盘或投递
        verify(documentRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("教师本人可下载自己的 PRIVATE 文档，他人不可下载")
    void teacherCanDownloadOwnPrivateDocumentOnly() throws Exception {
        loginAsTeacher(7L);
        Path file = tempDir.resolve("own.pdf");
        Files.writeString(file, "pdf");
        Document ownDoc = Document.builder().id(70L).ownerId(7L)
                .visibility(DocumentVisibility.PRIVATE).title("内部讲义.pdf")
                .filePath(file.toString()).build();
        when(documentRepository.findById(70L)).thenReturn(Optional.of(ownDoc));
        assertThat(service.getDocumentFile(70L).filename()).isEqualTo("内部讲义.pdf");

        loginAsTeacher(8L);
        assertThatThrownBy(() -> service.getDocumentFile(70L))
                .isInstanceOf(BusinessException.DocumentException.class);
    }
}
