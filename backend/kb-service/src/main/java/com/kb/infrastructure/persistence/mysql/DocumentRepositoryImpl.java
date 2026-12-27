package com.kb.infrastructure.persistence.mysql;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.kb.domain.document.Document;
import com.kb.domain.document.DocumentChunk;
import com.kb.domain.document.DocumentPage;
import com.kb.domain.document.DocumentRepository;
import com.kb.domain.document.DocumentStatus;
import com.kb.domain.document.DocumentSummary;
import com.kb.domain.document.DocumentVisibility;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.kb.infrastructure.persistence.mysql.dataobject.DocumentChunkDO;
import com.kb.infrastructure.persistence.mysql.dataobject.DocumentDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 基于 MySQL（MyBatis-Plus）的 DocumentRepository 实现.
 *
 * @author forever-king
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class DocumentRepositoryImpl implements DocumentRepository {

    /** 文档Mapper */
    private final DocumentMapper documentMapper;

    /** 文档分块Mapper */
    private final DocumentChunkMapper chunkMapper;

    /** JSON序列化/反序列化工具 */
    private final ObjectMapper objectMapper;

    // ========== 文档 ==========

    @Override
    public Document save(Document document) {
        DocumentDO docDO = toDocumentDO(document);
        if (docDO.getId() == null) {
            documentMapper.insert(docDO);
        } else {
            documentMapper.updateById(docDO);
        }
        return toDocument(docDO);
    }

    @Override
    public Optional<Document> findById(Long id) {
        DocumentDO docDO = documentMapper.selectById(id);
        return Optional.ofNullable(docDO).map(this::toDocument);
    }

    @Override
    public DocumentPage findPage(String keyword, List<DocumentStatus> statuses,
                                 DocumentVisibility visibility, Long userId, boolean admin,
                                 int page, int size) {
        LambdaQueryWrapper<DocumentDO> wrapper = authorizationWrapper(userId, admin);
        if (keyword != null && !keyword.isBlank()) {
            // 用 ! 作为 LIKE 转义符，兼容 MySQL 各种 sql_mode，避免 % / _ 通配注入
            String escaped = keyword.trim()
                    .replace("!", "!!")
                    .replace("%", "!%")
                    .replace("_", "!_");
            wrapper.apply("title LIKE CONCAT('%', {0}, '%') ESCAPE '!'", escaped);
        }
        if (statuses != null && !statuses.isEmpty()) {
            wrapper.in(DocumentDO::getStatus, statuses.stream().map(Enum::name).toList());
        }
        if (visibility != null) {
            wrapper.eq(DocumentDO::getVisibility, visibility.name());
        }
        // 二级按 id 排序，保证同 created_at 文档翻页顺序稳定
        wrapper.orderByDesc(DocumentDO::getCreatedAt).orderByDesc(DocumentDO::getId);

        // MyBatis-Plus Page 为 1 基页码，外部接口保持 0 基
        IPage<DocumentDO> result = documentMapper.selectPage(new Page<>(page + 1L, size), wrapper);
        return DocumentPage.builder()
                .records(result.getRecords().stream().map(this::toDocument).toList())
                .total(result.getTotal())
                .page(page)
                .size(size)
                .build();
    }

    @Override
    public DocumentSummary summary(Long userId, boolean admin) {
        LambdaQueryWrapper<DocumentDO> base = authorizationWrapper(userId, admin);
        long total = documentMapper.selectCount(base);
        long ready = documentMapper.selectCount(base.clone()
                .eq(DocumentDO::getStatus, DocumentStatus.READY.name()));
        long processing = documentMapper.selectCount(base.clone()
                .in(DocumentDO::getStatus, List.of(
                        DocumentStatus.UPLOADED.name(), DocumentStatus.PARSING.name(),
                        DocumentStatus.CHUNKING.name(), DocumentStatus.EMBEDDING.name())));
        long failed = documentMapper.selectCount(base.clone()
                .eq(DocumentDO::getStatus, DocumentStatus.FAILED.name()));
        return DocumentSummary.builder()
                .total(total).ready(ready).processing(processing).failed(failed)
                .build();
    }

    /** 授权谓词：管理员看全量，普通用户仅限 PUBLIC 或本人 PRIVATE */
    private LambdaQueryWrapper<DocumentDO> authorizationWrapper(Long userId, boolean admin) {
        LambdaQueryWrapper<DocumentDO> wrapper = new LambdaQueryWrapper<DocumentDO>();
        if (!admin) {
            wrapper.and(w -> w.eq(DocumentDO::getVisibility, DocumentVisibility.PUBLIC.name())
                    .or().eq(DocumentDO::getOwnerId, userId));
        }
        return wrapper;
    }

    @Override
    public List<Document> findByStatus(DocumentStatus status) {
        return documentMapper.selectByStatus(status.name()).stream()
                .map(this::toDocument)
                .toList();
    }

    @Override
    public List<Document> findStuckInProcessing(List<DocumentStatus> statuses,
                                                LocalDateTime threshold, int limit) {
        List<String> statusNames = statuses.stream().map(Enum::name).toList();
        return documentMapper.selectStuckInProcessing(statusNames, threshold, limit).stream()
                .map(this::toDocument)
                .toList();
    }

    @Override
    public void updateStatus(Long id, DocumentStatus status, String errorMsg) {
        documentMapper.updateStatus(id, status.name(), errorMsg);
    }

    @Override
    public void markReady(Long id, int chunkCount) {
        documentMapper.markReady(id, chunkCount);
    }

    @Override
    public void delete(Long id) {
        int deleted = documentMapper.deleteById(id);
        if (deleted == 0) {
            return;
        }
        chunkMapper.deleteByDocumentId(id);
    }

    @Override
    public long count() {
        return documentMapper.selectCount(null);
    }

    @Override
    public long countByStatus(DocumentStatus status) {
        LambdaQueryWrapper<DocumentDO> wrapper = new LambdaQueryWrapper<DocumentDO>()
                .eq(DocumentDO::getStatus, status.name());
        return documentMapper.selectCount(wrapper);
    }

    // ========== 分块 ==========

    @Override
    public void saveChunks(List<DocumentChunk> chunks, Long documentId) {
        for (DocumentChunk chunk : chunks) {
            DocumentChunkDO chunkDO = new DocumentChunkDO();
            chunkDO.setDocumentId(documentId);
            chunkDO.setChunkIndex(chunk.getChunkIndex());
            chunkDO.setContent(chunk.getContent());
            chunkDO.setChunkHash(computeHash(chunk.getContent()));
            chunkDO.setTokenCount(chunk.getTokenCount());
            chunkDO.setMetadataJson(toJson(chunk.getMetadata()));
            chunkDO.setQdrantId(chunk.getQdrantId());
            chunkMapper.insert(chunkDO);
        }
    }

    @Override
    public List<DocumentChunk> findChunksByDocumentId(Long documentId) {
        return chunkMapper.selectByDocumentId(documentId).stream()
                .map(this::toChunk)
                .toList();
    }

    @Override
    public void deleteChunksByDocumentId(Long documentId) {
        LambdaQueryWrapper<DocumentChunkDO> wrapper =
                new LambdaQueryWrapper<DocumentChunkDO>()
                        .eq(DocumentChunkDO::getDocumentId, documentId);
        chunkMapper.delete(wrapper);
    }

    // ========== 领域对象转换 ==========

    private Document toDocument(DocumentDO docDO) {
        return Document.builder()
                .id(docDO.getId())
                .title(docDO.getTitle())
                .fileType(docDO.getFileType())
                .fileSize(docDO.getFileSize())
                .filePath(docDO.getFilePath())
                .status(DocumentStatus.valueOf(docDO.getStatus()))
                .chunkCount(docDO.getChunkCount())
                .ownerId(docDO.getOwnerId())
                .visibility(parseVisibility(docDO.getVisibility()))
                .metadata(parseJsonMap(docDO.getMetadataJson()))
                .errorMsg(docDO.getErrorMsg())
                .createdAt(docDO.getCreatedAt())
                .updatedAt(docDO.getUpdatedAt())
                .build();
    }

    private DocumentDO toDocumentDO(Document doc) {
        DocumentDO docDO = new DocumentDO();
        docDO.setId(doc.getId());
        docDO.setTitle(doc.getTitle());
        docDO.setFileType(doc.getFileType());
        docDO.setFileSize(doc.getFileSize());
        docDO.setFilePath(doc.getFilePath());
        docDO.setStatus(doc.getStatus().name());
        docDO.setChunkCount(doc.getChunkCount());
        docDO.setOwnerId(doc.getOwnerId());
        docDO.setVisibility(doc.getVisibility() == null
                ? DocumentVisibility.PUBLIC.name() : doc.getVisibility().name());
        docDO.setMetadataJson(toJson(doc.getMetadata()));
        docDO.setErrorMsg(doc.getErrorMsg());
        return docDO;
    }

    private DocumentChunk toChunk(DocumentChunkDO chunkDO) {
        return DocumentChunk.builder()
                .id(chunkDO.getId())
                .documentId(chunkDO.getDocumentId())
                .chunkIndex(chunkDO.getChunkIndex())
                .content(chunkDO.getContent())
                .chunkHash(chunkDO.getChunkHash())
                .tokenCount(chunkDO.getTokenCount())
                .metadata(parseJsonMap(chunkDO.getMetadataJson()))
                .qdrantId(chunkDO.getQdrantId())
                .createdAt(chunkDO.getCreatedAt())
                .build();
    }

    // ========== 工具方法 ==========

    /** 存量行（null/空）按 PUBLIC 处理；非法值 fail-closed 为 PRIVATE，避免脏数据泄露. */
    private DocumentVisibility parseVisibility(String value) {
        if (value == null || value.isBlank()) {
            return DocumentVisibility.PUBLIC;
        }
        DocumentVisibility visibility = DocumentVisibility.parseOrNull(value);
        return visibility == null ? DocumentVisibility.PRIVATE : visibility;
    }

    private String toJson(Object obj) {
        if (obj == null) return null;
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize to JSON", e);
            return null;
        }
    }

    private Map<String, Object> parseJsonMap(String json) {
        if (json == null || json.isEmpty()) return null;
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException e) {
            log.warn("Failed to parse JSON: {}", json, e);
            return null;
        }
    }

    static String computeHash(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }
}
