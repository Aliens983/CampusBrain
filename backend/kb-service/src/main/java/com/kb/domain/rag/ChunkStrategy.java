package com.kb.domain.rag;

import com.kb.domain.document.DocumentChunk;

import java.util.List;
import java.util.Map;

/**
 * 文档分块策略的领域接口.
 * <p>
 * 支持插拔不同策略：
 * <ul>
 *   <li>固定大小分块：按字符数切分</li>
 *   <li>滑动窗口：相邻分块之间保留重叠</li>
 *   <li>语义分块：按段落/章节边界切分</li>
 * </ul>
 * </p>
 * @author forever-king
 */
public interface ChunkStrategy {

    /**
     * 将原始文本切分为分块.
     *
     * @param text     文档全文
     * @param metadata 附加到每个分块的父文档元数据
     * @return 有序的分块列表
     */
    List<DocumentChunk> chunk(String text, Map<String, Object> metadata);
}
