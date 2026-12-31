package com.kb.infrastructure.rag.retrieval;

import com.kb.domain.document.DocumentVisibility;
import com.kb.domain.rag.RetrievalResult;
import com.kb.infrastructure.persistence.elasticsearch.EsDocumentEntity;
import com.kb.infrastructure.persistence.elasticsearch.EsDocumentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 相邻块上下文扩展器：在精排后的 Top 结果两侧拼接同一文档的前后相邻分块.
 * <p>
 * 解决固定 512 字滑窗把分值表、条款细则跨块切断的问题；
 * 相邻块从 ES 查询时强制套用与检索一致的可见性 filter（PUBLIC / 本人私有 / 兼容旧无主数据），
 * 绝不把相邻的他人私有文档内容泄露进提示词.
 * contextContent 只供 LLM 阅读，引用卡片 snippet 仍取原分块 content.
 * </p>
 *
 * @author forever-king
 */
@Slf4j
@Component
public class ContextExpander {

    private final EsDocumentRepository esDocumentRepository;

    @Value("${kb.qa.context-expand-enabled:true}")
    private boolean enabled = true;

    @Value("${kb.qa.context-expand-radius:1}")
    private int neighborRadius = 1;

    @Autowired
    public ContextExpander(EsDocumentRepository esDocumentRepository) {
        this.esDocumentRepository = esDocumentRepository;
    }

    /** 测试或显式构造用 */
    public ContextExpander(EsDocumentRepository esDocumentRepository, boolean enabled, int neighborRadius) {
        this.esDocumentRepository = esDocumentRepository;
        this.enabled = enabled;
        this.neighborRadius = neighborRadius;
    }

    /**
     * 对精排结果扩展相邻块上下文；查询失败或无相邻块时原样返回，不影响主链路.
     * 不带角色信息时按最小权限处理（role=null 仅扩展 PUBLIC 与本人相邻块）.
     */
    public List<RetrievalResult> expand(List<RetrievalResult> reranked, Long ownerId) {
        return expand(reranked, ownerId, null);
    }

    public List<RetrievalResult> expand(List<RetrievalResult> reranked, Long ownerId, Integer role) {
        if (!enabled || reranked == null || reranked.isEmpty() || neighborRadius < 0) {
            return reranked;
        }

        Set<String> documentIds = new LinkedHashSet<>();
        Set<Integer> indices = new LinkedHashSet<>();
        Set<String> primaryKeys = new LinkedHashSet<>();
        for (RetrievalResult r : reranked) {
            if (r == null || r.getDocumentId() == null || r.getDocumentId().isBlank()) {
                continue;
            }
            documentIds.add(r.getDocumentId());
            primaryKeys.add(key(r.getDocumentId(), r.getChunkIndex()));
            for (int d = -neighborRadius; d <= neighborRadius; d++) {
                int idx = r.getChunkIndex() + d;
                if (idx >= 0) {
                    indices.add(idx);
                }
            }
        }
        if (documentIds.isEmpty()) {
            return reranked;
        }

        List<EsDocumentEntity> neighbors;
        try {
            neighbors = esDocumentRepository.findNeighborChunks(
                    new ArrayList<>(documentIds), new ArrayList<>(indices), ownerId, role);
        } catch (Exception e) {
            log.warn("相邻块上下文扩展查询失败，回退原始分块内容: {}", e.getMessage());
            return reranked;
        }
        if (neighbors == null || neighbors.isEmpty()) {
            return reranked;
        }

        Map<String, EsDocumentEntity> byKey = new HashMap<>();
        for (EsDocumentEntity doc : neighbors) {
            if (doc != null && doc.getDocumentId() != null && doc.getChunkIndex() != null
                    && isVisible(doc, ownerId, role)) {
                byKey.put(key(doc.getDocumentId(), doc.getChunkIndex()), doc);
            }
        }

        List<RetrievalResult> out = new ArrayList<>(reranked.size());
        for (RetrievalResult r : reranked) {
            if (r == null || r.getDocumentId() == null || r.getDocumentId().isBlank()) {
                out.add(r);
                continue;
            }
            List<String> parts = new ArrayList<>();
            boolean hasNeighbor = false;
            for (int d = -neighborRadius; d <= neighborRadius; d++) {
                String k = key(r.getDocumentId(), r.getChunkIndex() + d);
                // 相邻块本身已在 Top 结果中时跳过，避免同一段文字在提示词中重复出现
                if (d != 0 && primaryKeys.contains(k)) {
                    continue;
                }
                EsDocumentEntity doc = byKey.get(k);
                if (doc == null || doc.getContent() == null || doc.getContent().isBlank()) {
                    continue;
                }
                if (d != 0) {
                    hasNeighbor = true;
                    parts.add(d < 0 ? "（前文衔接）" + doc.getContent() : "（后文衔接）" + doc.getContent());
                } else {
                    parts.add(doc.getContent());
                }
            }
            if (hasNeighbor && !parts.isEmpty()) {
                out.add(r.toBuilder().contextContent(String.join("\n", parts)).build());
            } else {
                out.add(r);
            }
        }
        return out;
    }

    /**
     * 二次内存可见性校验（纵深防御）：ES filter 已过滤，此处再兜底非 PUBLIC 非本人的块.
     */
    private boolean isVisible(EsDocumentEntity doc, Long ownerId, Integer role) {
        return DocumentVisibility.isVisibleTo(doc.getVisibility(), doc.getOwnerId(), ownerId, role);
    }

    private static String key(String documentId, int chunkIndex) {
        return documentId + ":" + chunkIndex;
    }
}