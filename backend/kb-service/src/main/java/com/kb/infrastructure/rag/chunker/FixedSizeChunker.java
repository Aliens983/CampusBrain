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
 * 带智能断点检测的固定大小分块策略.
 * <p>
 * 将文本切分为约 {@code chunkSize} 个字符的分块，
 * 相邻分块之间保留 {@code overlap} 个字符的上下文重叠.
 * 尽量在自然边界处断开（句末、换行），
 * 而不是在单词中间切断.
 * </p>
 *
 * @author forever-king
 */
@Component
public class FixedSizeChunker implements ChunkStrategy {

    /** 分块大小（字符数） */
    @Value("${chunking.default-size}")
    private int chunkSize;

    /** 相邻块之间的重叠字符数 */
    @Value("${chunking.default-overlap}")
    private int overlap;

    @Override
    public List<DocumentChunk> chunk(String text, Map<String, Object> metadata) {
        List<DocumentChunk> chunks = new ArrayList<>();

        if (text == null || text.isEmpty()) {
            return chunks;
        }

        int start = 0;
        int index = 0;

        while (start < text.length()) {
            int end = Math.min(start + chunkSize, text.length());

            // 如果还没到文本末尾，尝试寻找自然断点
            if (end < text.length()) {
                end = findBestBreakPoint(text, end);
            }

            String chunkText = text.substring(start, end).trim();
            if (!chunkText.isEmpty()) {
                Map<String, Object> chunkMeta = new HashMap<>(metadata != null ? metadata : Map.of());
                chunkMeta.put("chunkStart", start);
                chunkMeta.put("chunkEnd", end);

                chunks.add(DocumentChunk.builder()
                        .content(chunkText)
                        .chunkIndex(index++)
                        .tokenCount(estimateTokens(chunkText))
                        .metadata(chunkMeta)
                        .build());
            }

            // 已消费到文本末尾：直接结束，避免重叠逻辑导致 start 原地踏步而无限循环
            if (end >= text.length()) {
                break;
            }

            // 下一块从 (end - overlap) 开始；若未前进则强制跳到 end，保证每次循环都前进
            int nextStart = end - overlap;
            if (nextStart <= start) {
                nextStart = end;
            }
            start = nextStart;
        }

        return chunks;
    }

    /**
     * 在理想结束位置附近寻找最佳自然断点.
     * 优先级：段落分隔 > 换行 > 句末 > 逗号 > 空格.
     */
    private int findBestBreakPoint(String text, int idealEnd) {
        int searchStart = Math.max(0, idealEnd - 100);
        int searchEnd = Math.min(text.length(), idealEnd + 50);
        String window = text.substring(searchStart, searchEnd);

        // 优先级 1：两个连续换行（段落）
        int best = window.lastIndexOf("\n\n");
        if (best >= 20) return searchStart + best + 2;

        // 优先级 2：单个换行
        best = window.lastIndexOf("\n");
        if (best >= 20) return searchStart + best + 1;

        // 优先级 3：中文句号
        best = window.lastIndexOf("。");
        if (best >= 20) return searchStart + best + 1;

        // 优先级 4：英文句点 + 空格
        best = window.lastIndexOf(". ");
        if (best >= 20) return searchStart + best + 2;

        // 优先级 5：逗号
        best = window.lastIndexOf("，");
        if (best >= 20) return searchStart + best + 1;

        // 兜底：直接使用理想结束位置
        return idealEnd;
    }

    /**
     * 粗略估算 Token 数量.
     * 中文字符约 0.5 token/字，英文单词约 1.3 token/词.
     */
    private int estimateTokens(String text) {
        if (text == null || text.isEmpty()) return 0;
        // 简化估算：统计中文字符数 + 英文单词数
        int chineseChars = 0;
        int englishWords = 0;
        for (char c : text.toCharArray()) {
            if (Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS) {
                chineseChars++;
            }
        }
        englishWords = text.split("\\s+").length;
        return (int) (chineseChars * 0.5 + englishWords * 1.3);
    }
}
