package com.kb.domain.document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 文档聚合根.
 * <p>
 * 表示一份已上传的企业文档在 RAG 入库流水线中的生命周期：
 * 上传 → 解析 → 分块 → 向量化 → 就绪.
 * </p>
 * @author forever-king
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Document {

    /** 文档唯一标识 */
    private Long id;

    /** 文档标题 */
    private String title;

    /** 文件类型（如 pdf、md、txt、xlsx 等） */
    private String fileType;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 文件存储路径 */
    private String filePath;

    /** 文档处理状态 */
    private DocumentStatus status;

    /** 文档被分割后的分块数量 */
    private Integer chunkCount;

    /** 文档所属用户ID */
    private Long ownerId;

    /** 文档可见范围：PUBLIC 全员可检索，PRIVATE 仅 owner */
    private DocumentVisibility visibility;

    /** 文档元数据（如作者、页数、创建日期等） */
    private Map<String, Object> metadata;

    /** 处理失败时的错误信息 */
    private String errorMsg;

    /** 文档创建时间 */
    private LocalDateTime createdAt;

    /** 文档最后更新时间 */
    private LocalDateTime updatedAt;

    // ========== 领域行为 ==========

    /**
     * 进入 PARSING 状态（开始解析）.
     */
    public void startParsing() {
        if (this.status != DocumentStatus.UPLOADED) {
            throw new IllegalStateException(
                    "Cannot parse document in status: " + this.status);
        }
        this.status = DocumentStatus.PARSING;
    }

    /**
     * 进入 CHUNKING 状态（开始分块）.
     */
    public void startChunking() {
        if (this.status != DocumentStatus.PARSING) {
            throw new IllegalStateException(
                    "Cannot chunk document in status: " + this.status);
        }
        this.status = DocumentStatus.CHUNKING;
    }

    /**
     * 进入 EMBEDDING 状态（开始向量化）.
     */
    public void startEmbedding() {
        if (this.status != DocumentStatus.CHUNKING) {
            throw new IllegalStateException(
                    "Cannot embed document in status: " + this.status);
        }
        this.status = DocumentStatus.EMBEDDING;
    }

    /**
     * 标记文档为 READY（已完成索引，可被检索）.
     */
    public void markReady(int chunkCount) {
        this.status = DocumentStatus.READY;
        this.chunkCount = chunkCount;
    }

    /**
     * 标记文档为 FAILED 并记录错误信息.
     */
    public void markFailed(String errorMessage) {
        this.status = DocumentStatus.FAILED;
        this.errorMsg = errorMessage;
    }

    /**
     * 文档是否已就绪、可用于问答检索.
     */
    public boolean isReady() {
        return this.status == DocumentStatus.READY;
    }

    /**
     * 添加自定义元数据键值对.
     */
    public void addMetadata(String key, Object value) {
        if (this.metadata == null) {
            this.metadata = new HashMap<>();
        }
        this.metadata.put(key, value);
    }
}
