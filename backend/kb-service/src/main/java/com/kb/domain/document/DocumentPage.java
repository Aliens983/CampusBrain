package com.kb.domain.document;

import lombok.Builder;
import lombok.Value;

import java.util.List;

/**
 * 文档分页领域结果 — 避免 domain 层依赖 interfaces DTO.
 *
 * @author forever-king
 */
@Value
@Builder
public class DocumentPage {

    /** 当前页文档 */
    List<Document> records;
    /** 符合筛选条件的总数 */
    long total;
    /** 规范化后的 0 基页码 */
    int page;
    /** 规范化后的每页条数 */
    int size;
}
