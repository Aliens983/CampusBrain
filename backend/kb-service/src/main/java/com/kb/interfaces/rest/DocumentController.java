package com.kb.interfaces.rest;

import com.kb.application.service.IDocumentApplicationService;
import com.kb.domain.document.Document;
import com.kb.domain.document.DocumentFile;
import com.kb.interfaces.dto.ApiResponse;
import com.kb.interfaces.dto.DocumentDTO;
import com.kb.interfaces.dto.DocumentPageDTO;
import com.kb.interfaces.dto.DocumentSummaryDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.util.Map;

/**
 * 文档管理 REST 控制器.
 * @author forever-king
 */
@Tag(name = "文档管理", description = "文档上传、查询、删除等管理接口")
@RestController
@RequestMapping("/documents")
@RequiredArgsConstructor
public class DocumentController {

    /** 文档应用服务 */
    private final IDocumentApplicationService documentService;

    @Operation(summary = "上传文档",
            description = "上传文档文件（支持 PDF/Markdown/TXT/Excel），后台异步处理；管理员可选 PUBLIC/STUDENT/TEACHER（默认 PUBLIC），教师仅可上传 PRIVATE")
    @PostMapping("/upload")
    public ApiResponse<Map<String, Object>> uploadDocument(
            @Parameter(description = "文档文件，最大 50MB") @RequestParam("file") MultipartFile file,
            @Parameter(description = "可见范围：管理员 PUBLIC/STUDENT/TEACHER；教师仅 PRIVATE（不传自动按 PRIVATE）")
            @RequestParam(value = "visibility", required = false) String visibility) {
        if (file.isEmpty()) {
            return ApiResponse.badRequest("文件不能为空");
        }

        // 直接使用上传落库返回的对象组装响应，避免事务提交且 MQ 已派发后再查库导致二次失败或冗余查询
        Document uploaded = documentService.uploadDocument(file, visibility);
        return ApiResponse.success(Map.of(
                "documentId", uploaded.getId(),
                "fileName", file.getOriginalFilename(),
                "visibility", uploaded.getVisibility().name(),
                "message", "文档已上传，正在后台处理中..."
        ));
    }

    @Operation(summary = "获取文档详情", description = "根据文档 ID 查询文档元信息")
    @GetMapping("/{id}")
    public ApiResponse<DocumentDTO> getDocument(
            @Parameter(description = "文档 ID") @PathVariable Long id) {
        return ApiResponse.success(DocumentDTO.from(documentService.getDocument(id)));
    }

    @Operation(summary = "获取文档列表",
            description = "分页列出当前用户有权管理的文档：本人上传的文档；ADMIN 返回全部。"
                    + "支持标题关键词、状态（PROCESSING 表示全部中间态）与可见范围筛选，返回 records 与 total")
    @GetMapping
    public ApiResponse<DocumentPageDTO> listDocuments(
            @Parameter(description = "标题关键词，模糊匹配") @RequestParam(required = false) String keyword,
            @Parameter(description = "处理状态：READY/FAILED/PROCESSING/UPLOADED/PARSING/CHUNKING/EMBEDDING")
            @RequestParam(required = false) String status,
            @Parameter(description = "可见范围：PUBLIC / STUDENT / TEACHER / PRIVATE") @RequestParam(required = false) String visibility,
            @Parameter(description = "页码，0 基") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "每页条数，最大 100") @RequestParam(defaultValue = "20") int size) {
        var result = documentService.listDocuments(keyword, status, visibility, page, size);
        return ApiResponse.success(DocumentPageDTO.of(result));
    }

    @Operation(summary = "文档状态统计",
            description = "一次返回当前用户可见范围内的总数、就绪数、处理中数与失败数")
    @GetMapping("/summary")
    public ApiResponse<DocumentSummaryDTO> getSummary() {
        return ApiResponse.success(DocumentSummaryDTO.from(documentService.getDocumentSummary()));
    }

    @Operation(summary = "下载原文档",
            description = "下载上传时保存的原始文件，仅文档上传者本人或管理员可下载；文件名取脱敏后的原始标题")
    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> downloadDocument(
            @Parameter(description = "文档 ID") @PathVariable Long id) {
        // 服务层已一次性完成可见性鉴权、符号链接解析与真实路径校验
        DocumentFile file = documentService.getDocumentFile(id);
        String ext = file.path().getFileName().toString();
        int dot = ext.lastIndexOf('.');
        String asciiFallback = "document-" + id + (dot > 0 ? ext.substring(dot) : "");
        String encoded = URLEncoder.encode(file.filename(), StandardCharsets.UTF_8)
                .replace("+", "%20");
        try {
            Resource resource = new FileSystemResource(file.path());
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + asciiFallback + "\"; filename*=UTF-8''" + encoded)
                    .contentLength(Files.size(file.path()))
                    .body(resource);
        } catch (NoSuchFileException e) {
            // 校验与读取之间文件被并发删除时返回 404 而非 500
            return ResponseEntity.notFound().build();
        } catch (IOException e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @Operation(summary = "删除文档",
            description = "删除指定文档及其所有关联数据（向量、索引、分块）。文档 owner 本人或 ADMIN 可删除")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteDocument(
            @Parameter(description = "文档 ID") @PathVariable Long id) {
        documentService.deleteDocument(id);
        return ApiResponse.success();
    }

    @Operation(summary = "搜索文档",
            description = "listDocuments 的关键词别名：按标题模糊匹配并沿用同一套权限与筛选语义")
    @GetMapping("/search")
    public ApiResponse<DocumentPageDTO> searchDocuments(
            @Parameter(description = "搜索关键词") @RequestParam String keyword,
            @Parameter(description = "处理状态，可选") @RequestParam(required = false) String status,
            @Parameter(description = "可见范围，可选") @RequestParam(required = false) String visibility,
            @Parameter(description = "页码，0 基") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "每页条数，最大 100") @RequestParam(defaultValue = "20") int size) {
        return listDocuments(keyword, status, visibility, page, size);
    }
}