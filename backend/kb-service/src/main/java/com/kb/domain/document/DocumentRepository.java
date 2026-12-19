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
     * 分页查询文档，按创建时间倒序.
     * @param page 从 0 开始的页码
     * @param size 每页条数
     */
    List<Document> findAll(int page, int size);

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
     * 按可见范围分页查询：PUBLIC 文档 + 当前用户自己的 PRIVATE 文档，按创建时间倒序.
     *
     * @param userId 当前登录用户ID
     * @param page   0 基页码
     * @param size   每页条数
     */
    List<Document> findVisibleToUser(Long userId, int page, int size);

    /**
     * 按可见范围 + 标题关键词分页查询（下推 SQL，避免全表内存过滤）.
     *
     * @param userId  当前登录用户ID
     * @param keyword 标题关键词
     * @param page    0 基页码
     * @param size    每页条数
     */
    List<Document> searchVisibleToUser(Long userId, String keyword, int page, int size);

    /**
     * 管理员视角：全量标题关键词分页查询（无 owner 条件，下推 SQL）.
     *
     * @param keyword 标题关键词
     * @param page    0 基页码
     * @param size    每页条数
     */
    List<Document> searchAllByTitle(String keyword, int page, int size);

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
