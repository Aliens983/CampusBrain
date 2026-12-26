package com.kb.application.service;

import com.kb.infrastructure.rag.retrieval.ContextExpander;
import com.kb.infrastructure.persistence.elasticsearch.EsDocumentRepository;
import com.kb.domain.chat.ChatSessionRepository;
import com.kb.domain.conversation.ConversationRepository;
import com.kb.domain.rag.LlmService;
import com.kb.domain.rag.RerankerService;
import com.kb.domain.rag.SearchService;
import com.kb.infrastructure.cache.QaCacheService;
import com.kb.infrastructure.cache.SemanticCacheService;
import com.kb.infrastructure.client.CasClient;
import com.kb.infrastructure.common.BusinessException;
import com.kb.infrastructure.common.ErrorCode;
import com.kb.infrastructure.metrics.BusinessMetrics;
import com.kb.infrastructure.rag.graph.GraphAssistedRetriever;
import com.kb.infrastructure.rag.intent.KeywordIntentClassifier;
import com.kb.infrastructure.rag.rewrite.ContextualQueryRewriter;
import com.kb.infrastructure.security.SecurityFrameworkUtils;
import com.laoliu.auth.dto.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 历史会话软删除测试：覆盖归属校验、软删除落库与 Redis 上下文清理.
 *
 * @author forever-king
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("历史会话软删除测试")
class QaSessionDeleteTest {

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

    private QaApplicationService service;

    private static final Long USER_ID = 7L;

    @BeforeEach
    void setUp() {
        AnswerPipeline pipeline = new AnswerPipeline(searchService, rerankerService, llmService,
                graphRetriever, conversationRepository, metrics, new KeywordIntentClassifier(),
                new ContextExpander(esDocumentRepository));
        CacheGuard cacheGuard = new CacheGuard(new KeywordIntentClassifier(), qaCacheService,
                semanticCacheService, conversationRepository, metrics);
        PendingBookingExecutor pendingExecutor = new PendingBookingExecutor(casClient,
                chatSessionRepository, conversationRepository, metrics);
        service = new QaApplicationService(contextualRewriter, conversationRepository,
                chatSessionRepository, metrics, redisTemplate, pipeline, cacheGuard, pendingExecutor);

        LoginUser loginUser = new LoginUser();
        loginUser.setId(USER_ID);
        SecurityFrameworkUtils.setLoginUser(loginUser);
    }

    @AfterEach
    void clearUser() {
        SecurityFrameworkUtils.clearContext();
    }

    @Test
    @DisplayName("删除自己的会话：软删除消息并清理 Redis 上下文")
    void shouldSoftDeleteOwnSessionAndClearContext() {
        when(conversationRepository.findOwnerIdBySessionId("s1")).thenReturn(USER_ID);
        when(conversationRepository.softDeleteBySession("s1", USER_ID)).thenReturn(true);

        service.deleteSession("s1");

        verify(conversationRepository).softDeleteBySession("s1", USER_ID);
        verify(chatSessionRepository).clear("s1", USER_ID);
    }

    @Test
    @DisplayName("他人会话拒绝删除：不软删除、不清上下文")
    void shouldRejectDeletingOtherUsersSession() {
        when(conversationRepository.findOwnerIdBySessionId("s1")).thenReturn(99L);

        assertThatThrownBy(() -> service.deleteSession("s1"))
                .isInstanceOf(BusinessException.QaException.class)
                .hasMessageContaining(ErrorCode.QA_SESSION_FORBIDDEN.getMessage());

        verify(conversationRepository, never()).softDeleteBySession("s1", USER_ID);
        verify(chatSessionRepository, never()).clear("s1", USER_ID);
    }

    @Test
    @DisplayName("会话已删除或不存在：返回未找到，不清理上下文")
    void shouldThrowWhenSessionAlreadyDeleted() {
        when(conversationRepository.findOwnerIdBySessionId("s1")).thenReturn(null);
        when(conversationRepository.softDeleteBySession("s1", USER_ID)).thenReturn(false);

        assertThatThrownBy(() -> service.deleteSession("s1"))
                .isInstanceOf(BusinessException.QaException.class)
                .hasMessageContaining(ErrorCode.QA_MESSAGE_NOT_FOUND.getMessage());

        verify(chatSessionRepository, never()).clear("s1", USER_ID);
    }

    @Test
    @DisplayName("空白 sessionId 直接返回，不触达仓储")
    void shouldIgnoreBlankSessionId() {
        service.deleteSession("  ");

        verify(conversationRepository, never()).findOwnerIdBySessionId("  ");
    }
}
