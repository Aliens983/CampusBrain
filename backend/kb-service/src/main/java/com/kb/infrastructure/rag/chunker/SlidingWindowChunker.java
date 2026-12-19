package com.kb.infrastructure.rag.chunker;

import com.kb.domain.document.DocumentChunk;
import com.kb.domain.rag.ChunkStrategy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 滑动窗口分块策略.
 * <p>
 * 先将文本按段落切分，再将段落组合为不超过
 * {@code windowSize} 字符的分块，相邻分块之间保留
 * 前一个分块末尾的 {@code overlap} 个字符作为重叠.
 * 这比纯固定大小分块具有更好的语义连贯性.
 * </p>
 *
 * @author forever-king
 */
@Component
public class SlidingWindowChunker implements ChunkStrategy {

    /** 滑动窗口大小（字符数） */
    @Value("${chunking.default-size}")
    private int windowSize;

    /** 相邻窗口之间的重叠字符数 */
    @Value("${chunking.default-overlap}")
    private int overlap;

    @Override
    public List<DocumentChunk> chunk(String text, Map<String, Object> metadata) {
        List<DocumentChunk> chunks = new ArrayList<>();

        if (text == null || text.isEmpty()) {
            return chunks;
        }

        // 按段落切分
        String[] paragraphs = text.split("\n\n+");
        StringBuilder buffer = new StringBuilder();
        int index = 0;

        for (String paragraph : paragraphs) {
            String trimmed = paragraph.trim();
            if (trimmed.isEmpty()) continue;

            // 加入当前段落后超出窗口，则输出当前缓冲区
            if (buffer.length() > 0 && buffer.length() + trimmed.length() > windowSize) {
                chunks.add(buildChunk(buffer.toString(), index++, metadata));

                // 保留上一分块尾部内容以维持上下文连续性
                String prevContent = buffer.toString();
                if (prevContent.length() > overlap) {
                    String tail = prevContent.substring(prevContent.length() - overlap);
                    // 从干净的边界重新开始
                    int cleanStart = findSentenceStart(tail);
                    buffer = new StringBuilder(tail.substring(cleanStart) + "\n\n" + trimmed);
                } else {
                    buffer = new StringBuilder(trimmed);
                }
            } else {
                if (buffer.length() > 0) buffer.append("\n\n");
                buffer.append(trimmed);
            }
        }

        // 不要遗漏最后一个分块
        if (buffer.length() > 0) {
            chunks.add(buildChunk(buffer.toString(), index, metadata));
        }

        return chunks;
    }

    private int findSentenceStart(String text) {
        // 尽量从句子边界开始，使上下文更干净
        int period = text.indexOf("。");
        int newline = text.indexOf("\n");
        int start = 0;
        if (period > 0) start = period + 1;
        if (newline > 0 && newline < (period > 0 ? period : Integer.MAX_VALUE)) {
            start = newline + 1;
        }
        return Math.min(start, text.length());
    }

    private DocumentChunk buildChunk(String text, int index, Map<String, Object> metadata) {
        Map<String, Object> chunkMeta = new HashMap<>(metadata != null ? metadata : Map.of());
        return DocumentChunk.builder()
                .content(text.trim())
                .chunkIndex(index)
                .tokenCount(estimateTokens(text))
                .metadata(chunkMeta)
                .build();
    }

    private int estimateTokens(String text) {
        if (text == null || text.isEmpty()) return 0;
        return (int) (text.length() * 0.5);
    }
}
