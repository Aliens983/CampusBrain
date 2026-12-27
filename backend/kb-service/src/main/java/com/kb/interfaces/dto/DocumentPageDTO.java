package com.kb.interfaces.dto;

import com.kb.domain.document.DocumentPage;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 文档分页响应 DTO — 携带 records 与 total 供管理端服务端分页使用.
 *
 * @author forever-king
 */
@Data
@Builder
@Schema(description = "文档分页结果")
public class DocumentPageDTO {

    @Schema(description = "当前页文档列表")
    private List<DocumentDTO> records;
    @Schema(description = "符合筛选条件的文档总数")
    private long total;
    @Schema(description = "当前页码，0 基")
    private int page;
    @Schema(description = "每页条数")
    private int size;

    /** 直接映射领域分页结果，页码与条数规范化由应用服务统一完成 */
    public static DocumentPageDTO of(DocumentPage page) {
        return DocumentPageDTO.builder()
                .records(page.getRecords().stream().map(DocumentDTO::from).toList())
                .total(page.getTotal())
                .page(page.getPage())
                .size(page.getSize())
                .build();
    }
}
