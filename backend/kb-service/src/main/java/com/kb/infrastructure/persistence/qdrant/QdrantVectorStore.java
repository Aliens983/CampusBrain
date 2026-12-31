package com.kb.infrastructure.persistence.qdrant;

import com.kb.domain.document.DocumentVisibility;
import com.kb.domain.rag.VectorStoreService;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.grpc.Collections.Distance;
import io.qdrant.client.grpc.JsonWithInt;
import io.qdrant.client.grpc.Points;
import io.qdrant.client.grpc.Points.*;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static io.qdrant.client.PointIdFactory.id;
import static io.qdrant.client.VectorsFactory.vectors;
import static io.qdrant.client.WithPayloadSelectorFactory.enable;

/**
 * Qdrant 向量存储实现.
 * 使用 Qdrant Java 客户端的 gRPC API.
 *
 * @author forever-king
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QdrantVectorStore implements VectorStoreService {

    /** Qdrant gRPC 调用等待上限（秒），防止外部客户端挂起堵线程 */
    private static final int QDRANT_TIMEOUT_SECONDS = 30;

    /** Qdrant客户端实例，用于与Qdrant向量数据库通信 */
    private final QdrantClient qdrantClient;

    /** Qdrant gRPC 公共样板（collection 创建/payload 转换） */
    private final QdrantSupport qdrantSupport;

    /** Qdrant集合名称 */
    @Value("${qdrant.collection-name}")
    private String collectionName;

    /** 向量维度大小 */
    @Value("${qdrant.vector-size}")
    private int vectorSize;

    /** 距离计算类型（Cosine/Euclid） */
    @Value("${qdrant.distance}")
    private String distanceType;

    @Override
    @PostConstruct
    public void ensureCollection() {
        // collection 幂等创建收敛到 QdrantSupport；保持历史容错语义（failFast=false）
        qdrantSupport.ensureCollection(collectionName, vectorSize, distanceType,
                Distance.Euclid, false);
    }

    @Override
    public void upsert(List<VectorPoint> points) {
        if (points == null || points.isEmpty()) {
            return;
        }

        List<PointStruct> qdrantPoints = new ArrayList<>();
        for (VectorPoint p : points) {
            // 将 Map<String, Object> 转换为 Map<String, Value>
            Map<String, JsonWithInt.Value> payload = new HashMap<>();
            for (Map.Entry<String, Object> entry : p.payload().entrySet()) {
                payload.put(entry.getKey(), qdrantSupport.toValue(entry.getValue()));
            }

            PointStruct point = PointStruct.newBuilder()
                    .setId(id(UUID.fromString(p.id())))
                    .setVectors(vectors(p.vector()))
                    .putAllPayload(payload)
                    .build();
            qdrantPoints.add(point);
        }

        try {
            qdrantClient.upsertAsync(
                    UpsertPoints.newBuilder()
                            .setCollectionName(collectionName)
                            .setWait(true)
                            .addAllPoints(qdrantPoints)
                            .build()
            ).get(QDRANT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            log.debug("Upserted {} vectors to Qdrant", points.size());
        } catch (InterruptedException | ExecutionException | TimeoutException e) {
            log.error("Qdrant upsert failed", e);
            Thread.currentThread().interrupt();
            throw new RuntimeException("Qdrant upsert failed", e);
        }
    }

    @Override
    public List<ScoredVector> search(float[] queryVector, int limit, double scoreThreshold, Long ownerId, Integer role) {
        try {
            SearchPoints.Builder spb = SearchPoints.newBuilder()
                    .setCollectionName(collectionName)
                    .addAllVector(qdrantSupport.toFloatList(queryVector))
                    .setLimit(limit)
                    .setScoreThreshold((float) scoreThreshold)
                    .setWithPayload(enable(true));

            // 可见性过滤（管理员全召回不加 filter；教师 PUBLIC+TEACHER，学生角色 PUBLIC+STUDENT，role=null 仅 PUBLIC；另含本人私有，不做缺失 visibility 兼容）
            List<String> groupVisibilities =
                    DocumentVisibility.groupVisibilityNamesForRole(role);
            if (groupVisibilities != null) {
                Filter.Builder filterBuilder = Filter.newBuilder();
                if (ownerId != null) {
                    filterBuilder.addShould(Condition.newBuilder().setField(
                            FieldCondition.newBuilder().setKey("owner_id").setMatch(
                                    Match.newBuilder().setKeyword(String.valueOf(ownerId)))));
                }
                for (String name : groupVisibilities) {
                    filterBuilder.addShould(Condition.newBuilder().setField(
                            FieldCondition.newBuilder().setKey("visibility").setMatch(
                                    Match.newBuilder().setKeyword(name))));
                }
                spb.setFilter(filterBuilder.build());
            }

            List<ScoredPoint> results = qdrantClient.searchAsync(spb.build())
                    .get(QDRANT_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            List<ScoredVector> svList = new ArrayList<>();
            for (ScoredPoint sp : results) {
                // 将 protobuf payload 还原为普通 Map<String, Object>
                Map<String, Object> plainPayload = new HashMap<>();
                for (Map.Entry<String, JsonWithInt.Value> entry :
                        sp.getPayloadMap().entrySet()) {
                    plainPayload.put(entry.getKey(), qdrantSupport.fromValue(entry.getValue()));
                }

                svList.add(new ScoredVector(
                        sp.getId().getUuid(),
                        sp.getScore(),
                        plainPayload
                ));
            }
            return svList;

        } catch (InterruptedException | ExecutionException | TimeoutException e) {
            log.error("Qdrant search failed", e);
            Thread.currentThread().interrupt();
            throw new RuntimeException("Qdrant search failed", e);
        }
    }

    @Override
    public void delete(List<String> pointIds) {
        if (pointIds == null || pointIds.isEmpty()) return;
        try {
            List<Points.PointId> ids = pointIds.stream()
                    .map(uid -> id(UUID.fromString(uid)))
                    .toList();

            qdrantClient.deleteAsync(
                    DeletePoints.newBuilder()
                            .setCollectionName(collectionName)
                            .setPoints(PointsSelector.newBuilder()
                                    .setPoints(PointsIdsList.newBuilder()
                                            .addAllIds(ids)
                                            .build())
                                    .build())
                            .setWait(true)
                            .build()
            ).get(QDRANT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            log.debug("Deleted {} vectors from Qdrant", pointIds.size());
        } catch (InterruptedException | ExecutionException | TimeoutException e) {
            log.error("Qdrant delete failed", e);
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void deleteByDocumentId(String documentId) {
        try {
            qdrantClient.deleteAsync(
                    DeletePoints.newBuilder()
                            .setCollectionName(collectionName)
                            .setPoints(PointsSelector.newBuilder()
                                    .setFilter(Filter.newBuilder()
                                            .addMust(Condition.newBuilder()
                                                    .setField(FieldCondition.newBuilder()
                                                            .setKey("document_id")
                                                            .setMatch(Match.newBuilder()
                                                                    .setKeyword(documentId)
                                                                    .build())
                                                            .build())
                                                    .build())
                                            .build())
                                    .build())
                            .setWait(true)
                            .build()
            ).get(QDRANT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            log.debug("Deleted vectors for document {} from Qdrant", documentId);
        } catch (InterruptedException e) {
            // 恢复中断标志并向上抛出，让上层重试/对账链路感知失败，
            // 不能静默吞掉导致 Qdrant 孤儿向量永久残留
            Thread.currentThread().interrupt();
            log.error("Qdrant deleteByDocumentId interrupted: documentId={}", documentId, e);
            throw new IllegalStateException(
                    "Qdrant 删除文档向量被中断: documentId=" + documentId, e);
        } catch (ExecutionException | TimeoutException e) {
            // 超时同样按失败上抛，由 IndexDeleteFailure 对账链路补偿
            log.error("Qdrant deleteByDocumentId failed: documentId={}", documentId, e);
            throw new IllegalStateException(
                    "Qdrant 删除文档向量失败: documentId=" + documentId, e);
        }
    }

}
