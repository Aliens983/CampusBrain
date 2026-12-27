package com.kb.interfaces.dto;

import com.kb.domain.document.DocumentSummary;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 文档状态统计响应 DTO.
 *
 * @author forever-king
 */
@Data
@Builder
@Schema(description = "文档状态统计")
public class DocumentSummaryDTO {

    @Schema(description = "文档总数")
    private long total;
    @Schema(description = "已就绪数")
    private long ready;
    @Schema(description = "处理中数")
    private long processing;
    @Schema(description = "处理失败数")
    private long failed;

    public static DocumentSummaryDTO from(DocumentSummary summary) {
        return DocumentSummaryDTO.builder()
                .total(summary.getTotal())
                .ready(summary.getReady())
                .processing(summary.getProcessing())
                .failed(summary.getFailed())
                .build();
    }
}
