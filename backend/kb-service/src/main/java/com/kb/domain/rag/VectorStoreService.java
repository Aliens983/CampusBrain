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

    /** 不带角色信息的兼容入口：按最小权限兜底过滤（role=null 仅全员 + 本人私有）. */
    default List<ScoredVector> search(float[] queryVector, int limit, double scoreThreshold, Long ownerId) {
        return search(queryVector, limit, scoreThreshold, ownerId, null);
    }

    /**
     * 检索与查询向量最相似的向量，并按角色与归属过滤可见文档.
     *
     * @param queryVector    查询向量
     * @param limit          返回结果数量上限
     * @param scoreThreshold 最低相似度阈值（0.0 - 1.0）
     * @param ownerId        当前登录用户 ID（null 表示匿名检索，仅可见全员文档）
     * @param role           当前登录用户角色 code（管理员全召回，教师召回全员+教师+本人私有，学生角色召回全员+学生+本人私有；role=null 仅全员+本人私有）
     * @return 带完整 payload 的评分结果
     */
    List<ScoredVector> search(float[] queryVector, int limit, double scoreThreshold, Long ownerId, Integer role);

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
