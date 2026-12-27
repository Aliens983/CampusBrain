package com.kb.domain.document;

import lombok.Builder;
import lombok.Value;

/**
 * 按当前用户可见范围统计的文档状态分布.
 *
 * @author forever-king
 */
@Value
@Builder
public class DocumentSummary {

    long total;
    long ready;
    long processing;
    long failed;
}
