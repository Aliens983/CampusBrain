package com.kb.application.service;

import com.kb.infrastructure.rag.retrieval.ContextExpander;
import com.kb.infrastructure.persistence.elasticsearch.EsDocumentRepository;
import com.kb.domain.chat.AssistantEvent;
import com.kb.domain.chat.BookingSlots;
import com.kb.domain.chat.ChatSession;
import com.kb.domain.chat.ChatSessionRepository;
import com.kb.domain.chat.PendingBooking;
import com.kb.domain.conversation.Conversation;
import com.kb.domain.conversation.ConversationRepository;
import com.kb.domain.rag.LlmService;
import com.kb.domain.rag.RerankerService;
import com.kb.domain.rag.RetrievalResult;
import com.kb.domain.rag.SearchService;
import com.kb.infrastructure.cache.QaCacheService;
import com.kb.infrastructure.cache.SemanticCacheService;
import com.kb.infrastructure.client.CasClient;
import com.kb.infrastructure.metrics.BusinessMetrics;
import com.kb.infrastructure.rag.graph.GraphAssistedRetriever;
import com.kb.infrastructure.rag.intent.KeywordIntentClassifier;
import com.kb.infrastructure.rag.rewrite.ContextualQueryRewriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Function Calling 意图路由测试
 * <p>
 * 验证：
 * 1. 预约类问题 → 走 {@code generateAnswerWithTools}（Function Calling 链路）；
 * 2. 非预约类问题 → 走 RAG / DeepSeek 兜底，不触发工具；
 * 3. {@code isAppointmentQuery} 关键词边界.
 * </p>
 *
 * @author forever-king
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("QaApplicationService 工具意图路由测试")
class QaAppServiceToolRoutingTest {

    @Mock private SearchService searchService;
    @Mock private RerankerService rerankerService;
    @Mock private LlmService llmService;
    @Mock private ConversationRepository conversationRepository;
    @Mock private ContextualQueryRewriter contextualRewriter;
    @Mock private GraphAssistedRetriever graphRetriever;
    @Mock private BusinessMetrics metrics;
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ChatSessionRepository chatSessionRepository;
    @Mock private CasClient casClient;
    @Mock private QaCacheService qaCacheService;
    @Mock private SemanticCacheService semanticCacheService;
    @Mock private EsDocumentRepository esDocumentRepository;

    private AnswerPipeline pipeline;
    private QaApplicationService service;

    @BeforeEach
    void setUp() {
        // CacheGuard 依赖 IntentClassifier（真实关键词实现），AnswerPipeline 亦注入之
        pipeline = new AnswerPipeline(searchService, rerankerService, llmService,
                graphRetriever, conversationRepository, metrics, new KeywordIntentClassifier(),
                new ContextExpander(esDocumentRepository));
        CacheGuard cacheGuard = new CacheGuard(new KeywordIntentClassifier(), qaCacheService,
                semanticCacheService, conversationRepository, metrics);
        PendingBookingExecutor pendingExecutor = new PendingBookingExecutor(casClient,
                chatSessionRepository, conversationRepository, metrics);
        service = new QaApplicationService(contextualRewriter, conversationRepository,
                chatSessionRepository, metrics, redisTemplate, pipeline, cacheGuard, pendingExecutor);
    }

    /** 会话上下文桩：每次返回干净会话，模拟首轮提问 */
    private void stubSession() {
        when(chatSessionRepository.loadForUser(anyString(), any()))
                .thenAnswer(inv -> ChatSession.create(inv.getArgument(0), 1L));
    }

    private void stubPipeline(String query) {
        stubSession();
        when(contextualRewriter.rewrite(eq(query), anyList(), any(BookingSlots.class)))
                .thenReturn(new ContextualQueryRewriter.RewriteResult(query, new BookingSlots(), false));
        when(graphRetriever.retrieve(eq(query), isNull(), any())).thenReturn(List.<RetrievalResult>of());
        when(rerankerService.rerank(query, List.of())).thenReturn(List.<RetrievalResult>of());
        when(conversationRepository.saveWithReferences(anyString(), anyString(), anyString(), any(), any()))
                .thenReturn(1L);
    }

    @Nested
    @DisplayName("意图路由分流")
    class Routing {

        @Test
        @DisplayName("预约类问题应走 Function Calling 工具链路（真流式）")
        void shouldRouteAppointmentQueryToTools() {
            String query = "有哪些服务可以预约？";
            stubPipeline(query);
            when(llmService.generateAnswerWithToolsStreaming(
                    anyString(), anyList(), anyList(), any(), any(), any()))
                    .thenReturn("实时答案");

            service.askStreaming(query, "s1", t -> {}, c -> {}, id -> {});

            verify(llmService).generateAnswerWithToolsStreaming(
                    anyString(), anyList(), anyList(), any(), any(), any());
            verify(llmService, never()).generateAnswerDirectStreaming(
                    anyString(), anyList(), any(), any());
        }

        @Test
        @DisplayName("非预约类 + 无本地资料 → 走 DeepSeek 流式兜底（不走工具）")
        void shouldRouteNonAppointmentToDirectWhenNoDocs() {
            String query = "什么是 RAG 检索？";
            stubPipeline(query);
            when(llmService.generateAnswerDirectStreaming(anyString(), anyList(), any(), any()))
                    .thenReturn("兜底答案");

            service.askStreaming(query, "s1", t -> {}, c -> {}, id -> {});

            verify(llmService, never()).generateAnswerWithToolsStreaming(
                    anyString(), anyList(), anyList(), any(), any(), any());
            verify(llmService).generateAnswerDirectStreaming(anyString(), anyList(), any(), any());
        }

        @Test
        @DisplayName("非预约类 + 有本地资料 → 走 RAG 回答（不走工具）")
        void shouldRouteNonAppointmentToRagWhenDocsExist() {
            String query = "什么是向量检索？";
            stubSession();
            when(contextualRewriter.rewrite(eq(query), anyList(), any(BookingSlots.class)))
                    .thenReturn(new ContextualQueryRewriter.RewriteResult(query, new BookingSlots(), false));
            RetrievalResult doc = RetrievalResult.builder()
                    .chunkId("c1").documentId("d1").documentTitle("文档")
                    .content("向量检索是...").chunkIndex(0).score(0.9).source("keyword")
                    .build();
            when(graphRetriever.retrieve(eq(query), isNull(), any())).thenReturn(List.of(doc));
            when(rerankerService.rerank(query, List.of(doc))).thenReturn(List.of(doc));
            when(conversationRepository.saveWithReferences(anyString(), anyString(), anyString(), any(), any()))
                    .thenReturn(1L);
            when(llmService.generateAnswerStreaming(anyString(), anyList(), anyList(), any(), any()))
                    .thenReturn("RAG 答案");

            service.askStreaming(query, "s1", t -> {}, c -> {}, id -> {});

            verify(llmService, never()).generateAnswerWithToolsStreaming(
                    anyString(), anyList(), anyList(), any(), any(), any());
            verify(llmService).generateAnswerStreaming(anyString(), anyList(), anyList(), any(), any());
        }

        @Test
        @DisplayName("工具链路应回传 messageId")
        void shouldPassMessageIdOnToolPath() {
            String query = "会议室还有多少余量？";
            stubPipeline(query);
            when(llmService.generateAnswerWithToolsStreaming(
                    anyString(), anyList(), anyList(), any(), any(), any()))
                    .thenReturn("实时答案");

            long[] captured = {0L};
            service.askStreaming(query, "s1", t -> {}, c -> {}, id -> captured[0] = id);

            assertTrue(captured[0] == 1L);
        }
    }

    @Nested
    @DisplayName("isAppointmentQuery 关键词边界")
    class KeywordBoundary {

        @Test
        @DisplayName("预约场景关键词应命中")
        void shouldHitForAppointmentKeywords() {
            assertTrue(invokeIsAppointment("有哪些服务可预约"));
            assertTrue(invokeIsAppointment("会议室还能约吗"));
            assertTrue(invokeIsAppointment("怎么借用设备"));
            assertTrue(invokeIsAppointment("预约心理咨询"));
            assertTrue(invokeIsAppointment("自习室还有名额吗"));
            assertTrue(invokeIsAppointment("下沙校区有空闲教室吗"));
        }

        @Test
        @DisplayName("普通知识问答不应命中")
        void shouldNotHitForGeneralQueries() {
            assertFalse(invokeIsAppointment("什么是向量检索"));
            assertFalse(invokeIsAppointment("介绍一下知识库功能"));
            assertFalse(invokeIsAppointment(null));
            assertFalse(invokeIsAppointment(""));
        }
    }

    @Nested
    @DisplayName("会话归属隔离：persistAndNotify 不得回读他人会话")
    class SessionOwnership {

        @Test
        @DisplayName("Redis 中会话归属他人时，不得推送其槽位/草稿事件（防 sessionId 冒用泄露）")
        void shouldNotLeakOtherUsersSessionOnPersist() {
            String query = "有哪些服务可以预约？";
            stubPipeline(query);
            // 冒用窗口：受害者仅在 Redis 有上下文（无 MySQL 消息），find 会读到其会话
            ChatSession victim = ChatSession.builder()
                    .sessionId("s1").userId(999L)
                    .slots(BookingSlots.builder().campus("xs").category("teacher").build())
                    .pendingBooking(PendingBooking.builder().draftId("draft-victim").summary("受害者草稿").build())
                    .build();
            when(chatSessionRepository.find("s1")).thenReturn(Optional.of(victim));
            when(llmService.generateAnswerWithToolsStreaming(
                    anyString(), anyList(), anyList(), any(), any(), any()))
                    .thenReturn("实时答案");

            List<AssistantEvent> events = new ArrayList<>();
            service.askStreaming(query, "s1", 1L, t -> {}, c -> {}, id -> {}, events::add);

            // 当前用户自己的会话是干净的：不得出现任何携带受害者数据的 slots/confirm 事件
            for (AssistantEvent event : events) {
                assertFalse(AssistantEvent.TYPE_SLOTS.equals(event.getType())
                                || AssistantEvent.TYPE_CONFIRM.equals(event.getType()),
                        "归属不一致的会话快照不得进入 SSE 事件推送: " + event.getType());
            }
        }
    }

    private boolean invokeIsAppointment(String q) {
        return pipeline.isAppointmentQuery(q);
    }
}
