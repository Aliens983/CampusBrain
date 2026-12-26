package com.kb.domain.conversation;

import java.util.List;
import java.util.Optional;

/**
 * Conversation 实体的仓储接口.
 *
 * @author forever-king
 */
public interface ConversationRepository {

    /**
     * 保存一条会话消息.会话在首条消息写入时绑定归属用户，
     * 后续写入必须为同一用户，否则抛出业务异常.
     */
    Long save(String sessionId, String role, String content, Long userId);

    /**
     * 保存一条带引用来源的会话消息.
     *
     * @return 保存后的消息 ID（供前端反馈使用）
     */
    Long saveWithReferences(String sessionId, String role, String content,
                            List<Conversation.CitationRef> references, Long userId);

    /**
     * 获取会话最近 N 条消息（按时间正序）.
     * 仅返回归属 userId 的消息.
     */
    List<Conversation> getRecentMessages(String sessionId, int limit, Long userId);

    /**
     * 查询指定用户在指定会话中的全部消息.
     */
    List<Conversation> findBySession(String sessionId, Long userId);

    /**
     * 查询某用户的历史会话摘要列表（标题=首条用户消息，按最后活跃时间倒序）.
     */
    List<ConversationSummary> findSessionsByUser(Long userId, int limit);

    /**
     * 更新消息反馈，带归属条件.
     *
     * @return true 表示命中且更新成功；false 表示消息不存在或不属于该用户
     */
    boolean updateFeedback(Long messageId, String feedback, Long userId);

    /**
     * 按 ID 查询消息.
     */
    Optional<Conversation> findById(Long id);

    /**
     * 查询会话归属用户 ID；会话无消息或存量数据无主时返回 null.
     */
    Long findOwnerIdBySessionId(String sessionId);

    /**
     * 软删除会话中属于 userId 的全部未删除消息.
     *
     * @return true 表示本次确有消息被软删除；false 表示会话不存在、已删除或不属于该用户
     */
    boolean softDeleteBySession(String sessionId, Long userId);

    /**
     * 统计会话消息总数.
     */
    long count();
}
