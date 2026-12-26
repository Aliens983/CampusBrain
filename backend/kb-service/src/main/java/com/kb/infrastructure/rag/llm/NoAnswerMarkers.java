package com.kb.infrastructure.rag.llm;

import java.util.List;

/**
 * 回答「未基于资料给出结论/资料不足/拒答」的标记词表.
 * <p>
 * <b>当前唯一用途：问答缓存写入守卫</b>（{@link com.kb.application.service.CacheGuard}
 * 与 {@link com.kb.infrastructure.cache.SemanticCacheService}）——避免把「暂未查到规定」
 * 或拒答话术缓存起来，导致后续相同/相似问题一直命中坏缓存.
 * </p>
 * <p>
 * <b>严禁再用于回答生成阶段掐断 RAG 流</b>：历史实现用它在前 16 字缓冲期中止 RAG 并
 * 改调不带文档的直答兜底，造成文档里明明有答案却回答「你没告诉我学校」的严重缺陷.
 * 现在只要本地有召回，就完整走完 RAG 生成；即便模型诚实说资料不足，也原样保留其回答与引用.
 * </p>
 *
 * @author forever-king
 */
public final class NoAnswerMarkers {

    private static final List<String> MARKERS = List.of(
            "无法回答", "没有相关", "未包含", "暂无法", "没有找到", "未找到",
            "无法根据", "无法为您", "没有足够的", "文档中未",
            "无法给出", "无法作答", "暂无相关信息", "资料中没有提及", "未能找到",
            "暂未查到", "未查到这项", "资料中暂未", "知识库现有资料中未");

    private NoAnswerMarkers() {
    }

    public static boolean looksLikeNoAnswer(String answer) {
        if (answer == null || answer.isBlank()) {
            return true;
        }
        for (String marker : MARKERS) {
            if (answer.contains(marker)) {
                return true;
            }
        }
        return false;
    }
}
