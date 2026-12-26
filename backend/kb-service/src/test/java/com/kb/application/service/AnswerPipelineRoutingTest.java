package com.kb.application.service;

import com.kb.infrastructure.rag.retrieval.ContextExpander;
import com.kb.infrastructure.persistence.elasticsearch.EsDocumentRepository;
import com.kb.domain.chat.BookingSlots;
import com.kb.domain.chat.ChatSession;
import com.kb.domain.conversation.ConversationRepository;
import com.kb.domain.rag.CancellationToken;
import com.kb.domain.rag.LlmService;
import com.kb.domain.rag.RerankerService;
import com.kb.domain.rag.RetrievalResult;
import com.kb.domain.rag.SearchService;
import com.kb.infrastructure.metrics.BusinessMetrics;
import com.kb.infrastructure.rag.graph.GraphAssistedRetriever;
import com.kb.infrastructure.rag.intent.KeywordIntentClassifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * AnswerPipeline 同步/流式分支路由测试.
 * <p>
 * 重点守护同步/流式分支的修后行为不回归：
 * <ul>
 *   <li>同步链路<b>无召回</b>必须走 {@code generateAnswerDirect}（旧实现传 null 消费者走流式 → NPE）；</li>
 *   <li>同步/流式链路<b>有召回</b>即使模型措辞含「未找到/无法给出」标记词，也必须保留 RAG 回答与资料，绝不切无文档裸答；</li>
 *   <li>流式链路无召回 → 走 4 参 {@code generateAnswerDirectStreaming}（含 CancellationToken），
 *       绝不可退化成同步直答（会吞掉逐 token 推送语义）.</li>
 * </ul>
 *
 * @author forever-king
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AnswerPipeline 同步/流式分支路由（3.2 回归守护）")
class AnswerPipelineRoutingTest {

    @Mock private SearchService searchService;
    @Mock private RerankerService rerankerService;
    @Mock private LlmService llmService;
    @Mock private GraphAssistedRetriever graphRetriever;
    @Mock private ConversationRepository conversationRepository;
    @Mock private BusinessMetrics metrics;
    @Mock private EsDocumentRepository esDocumentRepository;

    private AnswerPipeline pipeline;

    @BeforeEach
    void setUp() {
        pipeline = new AnswerPipeline(searchService, rerankerService, llmService,
                graphRetriever, conversationRepository, metrics, new KeywordIntentClassifier(),
                new ContextExpander(esDocumentRepository));
    }

    private ChatSession emptySession() {
        return ChatSession.create("s1", 1L);
    }

    @Test
    @DisplayName("同步 + 无召回：走 generateAnswerDirect，绝不调流式")
    void syncNoRecallGoesDirect() {
        when(llmService.generateAnswerDirect(eq("科普问题"), anyList())).thenReturn("直接兜底答案");

        String answer = pipeline.generate("科普问题", List.of(), List.of(),
                emptySession(), null, CancellationToken.none());

        assertEquals("直接兜底答案", answer);
        // 回归守护：同步无召回绝不能走流式（旧实现传 null 消费者 → NPE）
        verify(llmService).generateAnswerDirect("科普问题", List.of());
        verify(llmService, never()).generateAnswerStreaming(anyString(), anyList(), anyList(), any(), any());
    }

    @Test
    @DisplayName("同步 + 有召回但回答含未找到标记：保留 RAG 原回答，绝不切无文档直答")
    void syncRecallHitsNoAnswerMarkerStillKeepsRag() {
        RetrievalResult doc = RetrievalResult.builder().chunkId("c1").content("毕业需修满166学分").build();
        String ragAnswer = "根据知识库片段，部分细则未找到，但毕业最低学分为166学分";
        when(llmService.generateAnswer("毕业多少学分", List.of(doc), List.of())).thenReturn(ragAnswer);

        String answer = pipeline.generate("毕业多少学分", List.of(doc), List.of(),
                emptySession(), null, CancellationToken.none());

        assertEquals(ragAnswer, answer);
        verify(llmService).generateAnswer("毕业多少学分", List.of(doc), List.of());
        verify(llmService, never()).generateAnswerDirect(anyString(), anyList());
    }

    @Test
    @DisplayName("流式 + 有召回但回答含无法给出标记：走 RAG 流式，绝不调 DirectStreaming")
    void streamingRecallHitsNoAnswerMarkerStillKeepsRag() {
        RetrievalResult doc = RetrievalResult.builder().chunkId("c1").content("Ⅱ类学分需修6学分").build();
        when(llmService.generateAnswerStreaming(anyString(), anyList(), anyList(), any(), any()))
                .thenReturn("暂未查到完整分值，但已知Ⅱ类需6学分");

        String answer = pipeline.generate("II类学分怎么修", List.of(doc), List.of(),
                emptySession(), t -> {}, CancellationToken.none());

        assertEquals("暂未查到完整分值，但已知Ⅱ类需6学分", answer);
        verify(llmService).generateAnswerStreaming(eq("II类学分怎么修"), eq(List.of(doc)), anyList(), any(), any());
        verify(llmService, never()).generateAnswerDirectStreaming(anyString(), anyList(), any(), any());
        verify(llmService, never()).generateAnswerDirect(anyString(), anyList());
    }

    @Test
    @DisplayName("同步 + 正常召回：只走 generateAnswer，不触发兜底")
    void syncRecallNormalUsesRagOnly() {
        RetrievalResult doc = RetrievalResult.builder().chunkId("c1").content("知识库内容").build();
        when(llmService.generateAnswer("科普问题", List.of(doc), List.of())).thenReturn("RAG 回答");

        String answer = pipeline.generate("科普问题", List.of(doc), List.of(),
                emptySession(), null, CancellationToken.none());

        assertEquals("RAG 回答", answer);
        verify(llmService, never()).generateAnswerDirect(anyString(), anyList());
    }

    @Test
    @DisplayName("同步 + 预约相关：走 generateAnswerWithTools")
    void syncAppointmentUsesTools() {
        when(llmService.generateAnswerWithTools(anyString(), anyList(), anyList(), any(), any()))
                .thenReturn("工具回答");

        ChatSession session = emptySession();
        session.setSlots(BookingSlots.builder().campus("cq").build());
        String answer = pipeline.generate("还有哪些服务可预约", List.of(), List.of(),
                session, null, CancellationToken.none());

        assertEquals("工具回答", answer);
        verify(llmService, never()).generateAnswerDirect(anyString(), anyList());
    }

    @Test
    @DisplayName("流式 + 无召回：走 4 参 generateAnswerDirectStreaming，token 回调贯通")
    void streamingNoRecallGoesDirectStreaming() {
        when(llmService.generateAnswerDirectStreaming(eq("科普问题"), eq(List.of()), any(), any()))
                .thenReturn("流式直答");

        AtomicInteger tokens = new AtomicInteger();
        String answer = pipeline.generate("科普问题", List.of(), List.of(),
                emptySession(), t -> tokens.incrementAndGet(), CancellationToken.none());

        assertEquals("流式直答", answer);
        // 必须是 4 参可取消版本（带 CancellationToken），3 参打桩在此不再匹配
        verify(llmService).generateAnswerDirectStreaming(eq("科普问题"), eq(List.of()), any(), any());
        // 同步直答绝不能在流式链路中被调用（会丢逐 token 推送）
        verify(llmService, never()).generateAnswerDirect(anyString(), anyList());
    }
}