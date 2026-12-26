package com.kb.infrastructure.persistence.mysql;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kb.infrastructure.persistence.mysql.dataobject.ConversationDO;
import com.kb.infrastructure.persistence.mysql.dataobject.ConversationSummaryDO;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * conversation 表的 MyBatis-Plus Mapper.
 * 所有查询默认排除 deleted_at 非空的软删除行.
 *
 * @author forever-king
 */
@Mapper
public interface ConversationMapper extends BaseMapper<ConversationDO> {

    /**
     * 取某用户会话最近 N 条消息，按时间<b>正序</b>返回（便于直接拼成对话历史）.
     * 内层先按倒序取最近 N 条，外层再翻转回正序.
     * 归属过滤：只返回 user_id 匹配且未软删除的消息.
     */
    @Select("SELECT * FROM (SELECT * FROM conversation WHERE session_id = #{sessionId} " +
            "AND user_id = #{userId} AND deleted_at IS NULL ORDER BY created_at DESC, id DESC LIMIT #{limit}) t " +
            "ORDER BY created_at ASC, id ASC")
    List<ConversationDO> selectRecentBySessionId(@Param("sessionId") String sessionId,
                                                  @Param("userId") Long userId,
                                                  @Param("limit") int limit);

    /**
     * 查询某用户在指定会话中的全部未删除消息（按时间正序）.
     */
    @Select("SELECT * FROM conversation WHERE session_id = #{sessionId} " +
            "AND user_id = #{userId} AND deleted_at IS NULL ORDER BY created_at ASC, id ASC")
    List<ConversationDO> selectBySessionId(@Param("sessionId") String sessionId,
                                            @Param("userId") Long userId);

    /**
     * 查询会话归属人：同一 session 的所有消息 user_id 一致，取最早一条未删除消息即可.
     * 返回 null 表示该会话尚无未删除消息或存在无主（V2 之前的存量）数据.
     */
    @Select("SELECT user_id FROM conversation WHERE session_id = #{sessionId} " +
            "AND deleted_at IS NULL ORDER BY id ASC LIMIT 1")
    Long selectOwnerUserIdBySessionId(@Param("sessionId") String sessionId);

    /**
     * 首写者认领无主存量消息：把该会话下 user_id 为空的未删除消息绑定到当前用户.
     */
    @Update("UPDATE conversation SET user_id = #{userId} " +
            "WHERE session_id = #{sessionId} AND user_id IS NULL AND deleted_at IS NULL")
    int bindOwnerlessMessages(@Param("sessionId") String sessionId,
                              @Param("userId") Long userId);

    /**
     * 反馈更新带归属条件，返回影响行数（0 表示消息不存在、已删除或不属于当前用户）.
     */
    @Update("UPDATE conversation SET feedback = #{feedback} " +
            "WHERE id = #{id} AND user_id = #{userId} AND deleted_at IS NULL")
    int updateFeedback(@Param("id") Long id,
                       @Param("feedback") String feedback,
                       @Param("userId") Long userId);

    /**
     * 软删除会话中属于 userId 的全部未删除消息，返回影响行数.
     */
    @Update("UPDATE conversation SET deleted_at = NOW() " +
            "WHERE session_id = #{sessionId} AND user_id = #{userId} AND deleted_at IS NULL")
    int softDeleteBySessionId(@Param("sessionId") String sessionId,
                              @Param("userId") Long userId);

    /**
     * 聚合查询某用户的未删除会话摘要列表（历史侧边栏数据源）：
     * title 取该会话第一条用户消息（相关子查询按 id 正序取 1 行），
     * updatedAt 取会话内最后一条消息时间，按最近活跃倒序.
     * 仅统计归属当前用户的消息.
     */
    @Select("SELECT c.session_id AS sessionId, " +
            "(SELECT c2.content FROM conversation c2 WHERE c2.session_id = c.session_id " +
            " AND c2.user_id = #{userId} AND c2.role = 'user' AND c2.deleted_at IS NULL " +
            " ORDER BY c2.id ASC LIMIT 1) AS title, " +
            "MAX(c.created_at) AS updatedAt " +
            "FROM conversation c WHERE c.user_id = #{userId} AND c.deleted_at IS NULL " +
            "GROUP BY c.session_id ORDER BY updatedAt DESC LIMIT #{limit}")
    List<ConversationSummaryDO> selectSessionSummaries(@Param("userId") Long userId,
                                                       @Param("limit") int limit);
}
