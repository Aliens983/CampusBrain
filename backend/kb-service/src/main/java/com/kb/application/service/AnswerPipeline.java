package com.kb.application.service;

import com.kb.domain.chat.ChatSession;
import com.kb.domain.conversation.Conversation;
import com.kb.domain.conversation.ConversationRepository;
import com.kb.domain.rag.CancellationToken;
import com.kb.domain.rag.IntentClassifier;
import com.kb.domain.rag.LlmService;
import com.kb.domain.rag.RerankerService;
import com.kb.domain.rag.RetrievalResult;
import com.kb.domain.rag.SearchService;
import com.kb.infrastructure.metrics.BusinessMetrics;
import com.kb.infrastructure.rag.graph.GraphAssistedRetriever;
import com.kb.infrastructure.rag.llm.NoAnswerMarkers;
import com.kb.infrastructure.rag.retrieval.ContextExpander;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Consumer;

/**
 * 回答管线协作类（从 QaApplicationService 拆出）.
 * <p>
 * 职责：历史消息加载、检索 + 重排、意图路由 → LLM 生成（流式/同步共用）、
 * 引用快照构建.拆分为独立组件后 QaApplicationService 仅负责编排；
 * 所有行为的对外表现（SSE 协议、断连取消、兜底与工具路由）与原实现完全一致.
 * </p>
 *
 * @author forever-king
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnswerPipeline {

    private final SearchService searchService;
    private final RerankerService rerankerService;
    private final LlmService llmService;
    private final GraphAssistedRetriever graphRetriever;
    private final ConversationRepository conversationRepository;
    private final BusinessMetrics metrics;
    /** 预约意图粗筛收敛到独立分类器，三方（管线/缓存守卫/编排）各自注入 */
    private final IntentClassifier intentClassifier;
    /** 精排后相邻块上下文扩展（仅扩展给 LLM 的 contextContent，不改引用 snippet） */
    private final ContextExpander contextExpander;

    /** 注入 LLM 的历史消息条数（对话表读取上限） */
    @Value("${kb.qa.history-limit:8}")
    private int historyLimit;

    /** 引用快照 snippet 截断长度 */
    @Value("${kb.qa.citation-snippet-length:120}")
    private int citationSnippetLength;

    /**
     * 意图路由（Intent Routing）：判断用户问题是否可能涉及"实时预约数据"，委托
     * {@link IntentClassifier}（实现已从本类迁出，此处保留方法签名兼容既有调用）.
     */
    public boolean isAppointmentQuery(String q) {
        return intentClassifier.isAppointmentQuery(q);
    }

    /**
     * 加载会话历史，转为 LLM 消息（过滤空白内容）.
     */
    public List<LlmService.ChatMessage> loadHistory(String sessionId, Long userId) {
        List<Conversation> messages =
                conversationRepository.getRecentMessages(sessionId, historyLimit, userId);
        if (messages == null || messages.isEmpty()) {
            return List.of();
        }
        return messages.stream()
                .filter(m -> m.getContent() != null && !m.getContent().isBlank())
                .map(m -> "user".equalsIgnoreCase(m.getRole())
                        ? LlmService.ChatMessage.user(m.getContent())
                        : LlmService.ChatMessage.assistant(m.getContent()))
                .toList();
    }

    /**
     * 检索 + 重排：
     * <ul>
     *   <li>SSE 链路（graphAssisted=true）走图谱增强检索 {@link GraphAssistedRetriever}；</li>
     *   <li>同步链路（graphAssisted=false）走关键词检索 {@link SearchService}.</li>
     * </ul>
     * 行为与原 QaApplicationService 的 步骤 2（含检索时延埋点）完全一致.
     * @param userId 归属用户，显式透传到检索侧.检索在线程池执行，
     *               SecurityContext 无法跨越，必须在此处（请求线程）解析后传下去.
     */
    public List<RetrievalResult> retrieveAndRerank(String rewritten, boolean graphAssisted, Long userId) {
        long retrievalStart = System.currentTimeMillis();
        List<RetrievalResult> retrieved = graphAssisted
                ? graphRetriever.retrieve(rewritten, userId)
                : searchService.search(rewritten, userId);
        long retrievalMs = System.currentTimeMillis() - retrievalStart;
        metrics.recordRetrievalLatency(retrievalMs);
        List<RetrievalResult> reranked = rerankerService.rerank(rewritten, retrieved);
        log.debug("retrieval_completed hits={} reranked={} durationMs={}",
                retrieved == null ? 0 : retrieved.size(),
                reranked == null ? 0 : reranked.size(), retrievalMs);
        return contextExpander.expand(reranked, userId);
    }

    /**
     * 意图路由后的生成入口（流式/同步共用）：
     * <ul>
     *   <li>预约相关（含会话中已累积槽位）→ Function Calling 链路；</li>
     *   <li>本地资料有结果 → RAG；本地无法回答 → DeepSeek 兜底；</li>
     *   <li>本地无召回 → 直接流式兜底.</li>
     * </ul>
     */
    public String generate(String query, List<RetrievalResult> reranked,
                           List<LlmService.ChatMessage> history,
                           ChatSession session, Consumer<String> onToken,
                           CancellationToken cancellationToken) {
        long startMs = System.currentTimeMillis();
        boolean appointmentRelated = isAppointmentQuery(query) || !session.slotsOrEmpty().isEmpty();
        boolean hasDocs = reranked != null && !reranked.isEmpty();
        String contextHint = session.slotsOrEmpty().describe();
        String mode = appointmentRelated ? "tools" : (hasDocs ? "rag" : "direct");
        String answer;

        // SSE 链路（onToken != null）：三条路径全部真流式，支持断连取消
        if (onToken != null) {
            if (appointmentRelated) {
                answer = llmService.generateAnswerWithToolsStreaming(
                        query, reranked, history, onToken, contextHint, cancellationToken);
            } else if (hasDocs) {
                // RAG 流内部带"无法回答"前缀门控，命中标记时自动切换直接流式兜底，
                // 不会把"无法回答"与兜底答案拼在一起
                answer = llmService.generateAnswerStreaming(
                        query, reranked, history, onToken, cancellationToken);
            } else {
                answer = llmService.generateAnswerDirectStreaming(
                        query, history, onToken, cancellationToken);
            }
            mode += "_streaming";
        } else if (appointmentRelated) {
            // 同步链路：一次性返回
            answer = llmService.generateAnswerWithTools(query, reranked, history, null, contextHint);
        } else if (hasDocs) {
            answer = llmService.generateAnswer(query, reranked, history);
            // 同步链路与流式前缀门控共用 NoAnswerMarkers 唯一词表，不做私有复制
            if (NoAnswerMarkers.looksLikeNoAnswer(answer)) {
                mode = "rag_direct_fallback";
                answer = llmService.generateAnswerDirect(query, history);
            }
        } else {
            // 同步链路无召回时走同步兜底，绝不能走流式分支传 null 消费者，
            // 否则 LangChain4jLlmService 的 tokenConsumer.accept 会 NPE 并污染熔断统计.
            answer = llmService.generateAnswerDirect(query, history);
        }

        // 只记录模式、召回数、答案长度与耗时，不记录问题与答案正文（避免隐私进日志）
        log.info("qa_llm_completed mode={} docs={} answerChars={} durationMs={}",
                mode, hasDocs ? reranked.size() : 0,
                answer == null ? 0 : answer.length(), System.currentTimeMillis() - startMs);
        return answer;
    }

    /**
     * 检索结果 → 引用快照（snippet 截断长度可配置，默认 120）.
     */
    public List<Conversation.CitationRef> buildCitations(List<RetrievalResult> results) {
        if (results == null || results.isEmpty()) {
            return List.of();
        }
        return results.stream()
                .map(r -> Conversation.CitationRef.builder()
                        .documentId(r.getDocumentId())
                        .documentTitle(r.getDocumentTitle())
                        .chunkId(r.getChunkId())
                        .chunkIndex(r.getChunkIndex())
                        .snippet(r.getSnippet(citationSnippetLength))
                        .score(r.getScore())
                        .build())
                .toList();
    }
}