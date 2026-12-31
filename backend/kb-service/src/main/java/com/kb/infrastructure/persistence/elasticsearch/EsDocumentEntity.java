package com.kb.infrastructure.persistence.elasticsearch;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 用于全文与向量检索的 Elasticsearch 文档实体.
 *
 * @author forever-king
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EsDocumentEntity {

    /**
     * 分块唯一ID（与Qdrant中的point ID保持一致）
     * 分块唯一 ID（与 Qdrant 点位 ID 相同）
     */
    private String chunkId;

    /**
     * 所属文档ID
     * 所属文档 ID
     */
    private String documentId;

    /**
     * 文档显示标题
     * 文档展示标题
     */
    private String documentTitle;

    /**
     * 分块文本内容，用于关键词检索
     * 分块文本内容（用于关键词检索）
     */
    private String content;

    /**
     * 稠密向量嵌入（1024维，用于ES 8.x的kNN搜索）
     * 稠密向量（1024 维，用于 ES 8.x 的 kNN 检索）
     */
    private List<Float> contentVector;

    /**
     * 分块在文档中的顺序索引
     * 分块在文档中的顺序索引
     */
    private Integer chunkIndex;

    /**
     * 源文件类型
     * 源文件类型
     */
    private String fileType;

    /**
     * PDF文件中的页码（如适用）
     * PDF 来源的页码
     */
    private Integer pageNumber;

    /**
     * 章节标题
     * 章节标题
     */
    private String sectionTitle;

    /**
     * 创建时间，用于排序
     * 用于排序的创建时间戳
     */
    private String createdAt;

    /**
     * 文档归属用户 ID：上传者用户 ID.
     * 检索端据此过滤本人私有文档.
     */
    private Long ownerId;

    /**
     * 文档可见范围：PUBLIC 全员 / STUDENT 仅学生 / TEACHER 仅教师 / PRIVATE 仅本人.
     * 写入索引时始终携带，查询按该字段过滤.
     */
    private String visibility;
}
