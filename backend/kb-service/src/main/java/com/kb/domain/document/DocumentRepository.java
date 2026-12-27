package com.kb.domain.document;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Document 聚合根的仓储接口.
 * 由基础设施层使用 MyBatis-Plus 实现.
 * @author forever-king
 */
public interface DocumentRepository {

    /**
     * 保存或更新文档.
     */
    Document save(Document document);

    /**
     * 按 ID 查询文档.
     */
    Optional<Document> findById(Long id);

    /**
     * 统一分页查询：按可见性授权 + 标题/状态/可见范围筛选，返回当前页记录与总数.
     * <p>
     * 管理员可见全量，普通用户仅限 PUBLIC 或本人 PRIVATE；
     * filter 条件叠加在授权谓词之上，不扩大可见范围.
     */
    DocumentPage findPage(String keyword, List<DocumentStatus> statuses,
                          DocumentVisibility visibility, Long userId, boolean admin,
                          int page, int size);

    /**
     * 按当前用户可见范围统计总数与各处理状态数量.
     */
    DocumentSummary summary(Long userId, boolean admin);

    /**
     * 按处理状态查询文档.
     */
    List<Document> findByStatus(DocumentStatus status);

    /**
     * 查找长时间停留在给定中间态、updated_at 早于阈值的文档（超时回收用）.
     *
     * @param statuses  中间态集合（UPLOADED/PARSING/CHUNKING/EMBEDDING）
     * @param threshold updated_at 上界（早于该时间才算卡死）
     * @param limit     单次最多返回条数
     */
    List<Document> findStuckInProcessing(List<DocumentStatus> statuses,
                                         LocalDateTime threshold, int limit);

    /**
     * 仅更新文档状态.
     */
    void updateStatus(Long id, DocumentStatus status, String errorMsg);

    /**
     * 更新分块数量并将状态置为 READY.
     */
    void markReady(Long id, int chunkCount);

    /**
     * 批量保存分块记录.
     */
    void saveChunks(List<DocumentChunk> chunks, Long documentId);

    /**
     * 按文档 ID 查询分块.
     */
    List<DocumentChunk> findChunksByDocumentId(Long documentId);

    /**
     * 删除文档及其分块（级联）.
     */
    void delete(Long id);

    /**
     * 删除某个文档的全部分块（用于重试时清空旧数据，保证幂等）
     */
    void deleteChunksByDocumentId(Long documentId);

    /**
     * 统计文档总数.
     */
    long count();

    /**
     * 按状态统计文档数.
     */
    long countByStatus(DocumentStatus status);
}
