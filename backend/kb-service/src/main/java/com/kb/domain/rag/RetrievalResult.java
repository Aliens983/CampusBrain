package com.kb.domain.rag;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 单条检索结果值对象，来自
 * 混合检索流水线（关键词 + 向量 → RRF 融合）.
 * @author forever-king
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class RetrievalResult {

    /** 分块唯一标识 */
    private String chunkId;

    /** 所属文档ID */
    private String documentId;

    /** 文档标题，用于引用展示 */
    private String documentTitle;

    /** 分块的实际文本内容（引用摘要与卡片展示均以此为准） */
    private String content;

    /** 拼接相邻块后的 LLM 上下文文本（可选，仅喂给模型，不影响引用 snippet） */
    private String contextContent;

    /** 分块在文档中的序号 */
    private int chunkIndex;

    /** RRF 融合后的综合相关性得分 */
    private double score;

    /** 结果来源：keyword（关键词检索）、vector（向量检索）或 hybrid（混合检索） */
    private String source;

    /** 页码（如果可从 PDF 元数据中获取） */
    private Integer pageNumber;

    /** 章节标题（如果可获取） */
    private String sectionTitle;

    /**
     * 返回用于引用展示的短摘要.
     */
    public String getSnippet(int maxLength) {
        if (content == null) return "";
        return content.length() <= maxLength
                ? content
                : content.substring(0, maxLength) + "...";
    }
}
