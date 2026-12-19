package com.kb.infrastructure.rag.chunker;

import com.kb.domain.rag.ChunkStrategy;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * 按名称选择分块策略的工厂.
 *
 * @author forever-king
 */
@Component
@RequiredArgsConstructor
public class ChunkerFactory {

    /** 固定大小分块策略 */
    private final FixedSizeChunker fixedSizeChunker;
    /** 滑动窗口分块策略 */
    private final SlidingWindowChunker slidingWindowChunker;

    /**
     * 按名称获取分块策略.
     *
     * @param name 策略名称："fixed_size" 或 "sliding_window"
     * @return 对应的 ChunkStrategy
     */
    public ChunkStrategy getStrategy(String name) {
        return switch (name != null ? name.toLowerCase(Locale.ROOT) : "") {
            case "fixed_size" -> fixedSizeChunker;
            default -> slidingWindowChunker;
        };
    }
}
