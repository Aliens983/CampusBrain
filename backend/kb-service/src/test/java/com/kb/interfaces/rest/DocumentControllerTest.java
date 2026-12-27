package com.kb.interfaces.rest;

import com.kb.application.service.IDocumentApplicationService;
import com.kb.domain.document.DocumentFile;
import com.kb.domain.document.DocumentPage;
import com.kb.domain.document.DocumentSummary;
import com.kb.interfaces.dto.ApiResponse;
import com.kb.interfaces.dto.DocumentPageDTO;
import com.kb.interfaces.dto.DocumentSummaryDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.Resource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 文档控制器分页、统计与下载响应头测试.
 *
 * @author forever-king
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("文档控制器测试")
class DocumentControllerTest {

    @Mock private IDocumentApplicationService documentService;
    private DocumentController controller;

    @TempDir Path tempDir;

    @BeforeEach
    void setUp() {
        controller = new DocumentController(documentService);
    }

    @Test
    @DisplayName("下载返回原文件与 UTF-8 中文文件名，ASCII fallback 保留扩展名")
    void downloadShouldReturnFileWithEncodedFilename() throws Exception {
        Path file = tempDir.resolve("stored.pdf");
        Files.writeString(file, "%PDF-1.7 test");
        when(documentService.getDocumentFile(1L))
                .thenReturn(new DocumentFile("培养方案 2023版.pdf", file));

        ResponseEntity<Resource> response = controller.downloadDocument(1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isInstanceOf(FileSystemResource.class);
        assertThat(response.getHeaders().getContentLength()).isEqualTo(Files.size(file));
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .contains("filename=\"document-1.pdf\"")
                .contains("filename*=UTF-8''%E5%9F%B9%E5%85%BB%E6%96%B9%E6%A1%88%202023%E7%89%88.pdf");
        verify(documentService).getDocumentFile(1L);
    }

    @Test
    @DisplayName("文件在校验后被并发删除时返回 404")
    void downloadMissingFileShouldReturnNotFound() {
        when(documentService.getDocumentFile(2L))
                .thenReturn(new DocumentFile("缺失.pdf", tempDir.resolve("gone.pdf")));

        ResponseEntity<Resource> response = controller.downloadDocument(2L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("列表与统计接口映射服务结果")
    void listAndSummaryShouldMapServiceResults() {
        when(documentService.listDocuments("手册", "READY", "PUBLIC", 0, 20))
                .thenReturn(DocumentPage.builder().records(List.of()).total(3).page(0).size(20).build());
        when(documentService.getDocumentSummary())
                .thenReturn(DocumentSummary.builder().total(3).ready(2).processing(1).failed(0).build());

        ApiResponse<DocumentPageDTO> list = controller.listDocuments("手册", "READY", "PUBLIC", 0, 20);
        ApiResponse<DocumentSummaryDTO> summary = controller.getSummary();

        assertThat(list.getData().getTotal()).isEqualTo(3);
        assertThat(list.getData().getPage()).isZero();
        assertThat(list.getData().getSize()).isEqualTo(20);
        assertThat(summary.getData().getTotal()).isEqualTo(3);
        assertThat(summary.getData().getReady()).isEqualTo(2);
        assertThat(summary.getData().getProcessing()).isEqualTo(1);
    }
}
