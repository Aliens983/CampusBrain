package com.kb.application.service;

import com.kb.domain.chat.AssistantEvent;
import com.kb.domain.conversation.Conversation;
import com.kb.domain.conversation.ConversationSummary;
import com.kb.domain.rag.CancellationToken;

import java.util.List;
import java.util.function.Consumer;

/**
 * Q&A 应用服务接口
 * @author forever-king
 */
public interface IQaApplicationService {

    /**
     * 流式问答（带结构化事件回调）
     *
     * @param userId  当前登录用户；传 null 时由服务内部从 SecurityContext 解析
     * @param onEvent 用于向前端推送槽位更新、待确认预约草稿、预约动作结果
     */
    String askStreaming(String query, String sessionId, Long userId,
                        Consumer<String> onToken,
                        Consumer<List<Conversation.CitationRef>> onCitations,
                        Consumer<Long> onMessageId,
                        Consumer<AssistantEvent> onEvent);

    /**
     * 流式问答（可取消版）：{@code cancellationToken} 由 SSE 控制器在客户端断连时触发，
     * 服务端据此中止供应商在途生成，避免空烧 token.
     */
    String askStreaming(String query, String sessionId, Long userId,
                        CancellationToken cancellationToken,
                        Consumer<String> onToken,
                        Consumer<List<Conversation.CitationRef>> onCitations,
                        Consumer<Long> onMessageId,
                        Consumer<AssistantEvent> onEvent);

    /**
     * 流式问答（显式角色透传版）：SSE 在 boundedElastic 池线程执行，SecurityContext 不跨线程继承，
     * 调用方须在 Servlet 请求线程解析好 {@code userId} 与 {@code role} 后一并传入.
     *
     * @param userId 当前登录用户 ID；传 null 时仅在当前线程兜底解析
     * @param role   当前登录角色 code（原样透传给检索与缓存隔离，不再在线程池内读取 SecurityContext）
     */
    String askStreaming(String query, String sessionId, Long userId, Integer role,
                        CancellationToken cancellationToken,
                        Consumer<String> onToken,
                        Consumer<List<Conversation.CitationRef>> onCitations,
                        Consumer<Long> onMessageId,
                        Consumer<AssistantEvent> onEvent);

    /**
     * 流式问答（带结构化事件回调，用户身份由服务内部解析）
     *
     * @param onEvent 用于向前端推送槽位更新、待确认预约草稿、预约动作结果
     */
    String askStreaming(String query, String sessionId,
                        Consumer<String> onToken,
                        Consumer<List<Conversation.CitationRef>> onCitations,
                        Consumer<Long> onMessageId,
                        Consumer<AssistantEvent> onEvent);

    /**
     * 流式问答（无事件回调的简化签名）
     */
    String askStreaming(String query, String sessionId,
                        Consumer<String> onToken,
                        Consumer<List<Conversation.CitationRef>> onCitations,
                        Consumer<Long> onMessageId);

    String ask(String query, String sessionId);

    List<Conversation> getConversationHistory(String sessionId);

    /** 查询当前登录用户的历史会话摘要列表（按最后活跃时间倒序） */
    List<ConversationSummary> listConversations();

    void recordFeedback(Long messageId, String feedback);

    /** 清空会话上下文（槽位与待确认草稿），不影响消息历史 */
    void resetSession(String sessionId);

    /** 软删除当前登录用户的历史会话，并同步清理 Redis 会话上下文 */
    void deleteSession(String sessionId);
}
