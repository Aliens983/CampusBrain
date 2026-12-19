package com.kb.domain.rag;

import java.util.List;

/**
 * 文本向量化领域接口.
 * <p>
 * 实现可使用 OpenAI Embedding API、本地 BGE 模型，
 * 或其他任意 Embedding 提供方.
 * </p>
 * @author forever-king
 */
public interface EmbeddingService {

    /**
     * 将单条文本转换为浮点向量.
     *
     * @param text 待向量化的文本
     * @return 浮点数组（维度取决于模型，例如 bge-large-zh 为 1024）.
     */
    float[] embed(String text);

    /**
     * 批量将多条文本转换为向量.
     * <p>实现类应尽量合并为批量 API 调用.</p>
     *
     * @param texts 待向量化的文本列表
     * @return 浮点向量列表，顺序与输入一致
     */
    List<float[]> embedBatch(List<String> texts);
}
