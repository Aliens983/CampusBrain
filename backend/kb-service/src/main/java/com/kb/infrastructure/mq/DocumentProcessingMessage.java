package com.kb.infrastructure.mq;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 异步文档处理的消息载荷.
 *
 * @author forever-king
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentProcessingMessage implements Serializable {

    /** 序列化版本UID */
    @Serial
    private static final long serialVersionUID = 1L;

    /** 待处理的文档ID */
    private Long documentId;

    /** 是否强制重新处理（即使已处于READY状态） */
    private boolean forceReprocess;
}
