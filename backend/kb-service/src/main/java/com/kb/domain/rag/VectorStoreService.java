package com.kb.domain.rag;

import java.util.List;
import java.util.Map;

/**
 * 向量存储与相似度检索的领域接口.
 * <p>
 * 当前由 Qdrant 实现，抽象向量数据库操作，
 * 使领域层不依赖 Qdrant 细节.
 * </p>
 * @author forever-king
 */
public interface VectorStoreService {

    /**
     * 确保目标集合存在（幂等）.
     * 在应用启动时调用.
     */
    void ensureCollection();

    /**
     * 批量写入/更新向量及其 payload.
     *
     * @param points (id, vector, payload) 元组列表
     */
    void upsert(List<VectorPoint> points);

    /**
     * 检索与查询向量最相似的向量.
     * 按归属过滤——仅返回当前用户私有文档（owner_id=userId）
     * 与全局共享文档（owner_id 缺失/空）的向量；跨用户私有泄露由此杜绝.
     *
     * @param queryVector    查询向量
     * @param limit          返回结果数量上限
     * @param scoreThreshold 最低相似度阈值（0.0 - 1.0）
     * @param ownerId        当前登录用户 ID（null 表示匿名/系统检索，仅可见共享文档）
     * @return 带完整 payload 的评分结果
     */
    List<ScoredVector> search(float[] queryVector, int limit, double scoreThreshold, Long ownerId);

    /**
     * 按点位 ID 列表删除向量.
     */
    void delete(List<String> pointIds);

    /**
     * 删除某文档关联的全部向量.
     */
    void deleteByDocumentId(String documentId);

    // ========== 内部类型 ==========

    /**
     * 待写入的向量点.
     */
    record VectorPoint(String id, float[] vector, Map<String, Object> payload) {}

    /**
     * 带分值与 payload 的检索结果.
     */
    record ScoredVector(String id, double score, Map<String, Object> payload) {}
}
