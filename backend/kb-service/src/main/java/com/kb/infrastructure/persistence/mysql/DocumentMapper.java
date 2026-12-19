package com.kb.infrastructure.persistence.mysql;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kb.infrastructure.persistence.mysql.dataobject.DocumentDO;
import org.apache.ibatis.annotations.*;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * MyBatis-Plus mapper for document table.
 *
 * @author forever-king
 */
@Mapper
public interface DocumentMapper extends BaseMapper<DocumentDO> {

    @Select("SELECT * FROM document WHERE status = #{status} ORDER BY created_at DESC")
    List<DocumentDO> selectByStatus(@Param("status") String status);

    @Update("UPDATE document SET status = #{status}, error_msg = #{errorMsg} WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") String status,
                     @Param("errorMsg") String errorMsg);

    @Update("UPDATE document SET status = 'READY', chunk_count = #{chunkCount} WHERE id = #{id}")
    int markReady(@Param("id") Long id, @Param("chunkCount") int chunkCount);

    @Select("SELECT COUNT(*) FROM document WHERE status = #{status}")
    long countByStatus(@Param("status") String status);

    /**
     * 查询长时间停留在中间态的文档（超时回收）.
     * <p>
     * 文档表 updated_at 为 ON UPDATE CURRENT_TIMESTAMP，每次状态流转都会刷新；
     * updated_at 早于阈值说明处理链路中断（消费者宕机、消息丢失、重试耗尽进 DLQ）.
     */
    @Select({
            "<script>",
            "SELECT * FROM document WHERE status IN ",
            "<foreach collection='statuses' item='s' open='(' separator=',' close=')'>#{s}</foreach>",
            " AND updated_at &lt; #{threshold} ",
            "ORDER BY updated_at ASC LIMIT #{limit}",
            "</script>"
    })
    List<DocumentDO> selectStuckInProcessing(@Param("statuses") Collection<String> statuses,
                                             @Param("threshold") LocalDateTime threshold,
                                             @Param("limit") int limit);

    /**
     * 按可见范围分页查询：PUBLIC + 本人 PRIVATE.
     */
    @Select("SELECT * FROM document WHERE (visibility = 'PUBLIC' OR owner_id = #{userId}) " +
            "ORDER BY created_at DESC LIMIT #{offset}, #{size}")
    List<DocumentDO> selectPageVisibleToUser(@Param("userId") Long userId,
                                             @Param("offset") long offset,
                                             @Param("size") int size);

    /**
     * 全量分页查询（管理员列表）.
     */
    @Select("SELECT * FROM document ORDER BY created_at DESC LIMIT #{offset}, #{size}")
    List<DocumentDO> selectPageAll(@Param("offset") long offset, @Param("size") int size);

    /**
     * 可见范围 + 标题关键词分页搜索.
     */
    @Select("SELECT * FROM document WHERE (visibility = 'PUBLIC' OR owner_id = #{userId}) " +
            "AND LOWER(title) LIKE CONCAT('%', LOWER(#{keyword}), '%') " +
            "ORDER BY created_at DESC LIMIT #{offset}, #{size}")
    List<DocumentDO> selectPageVisibleToUserAndTitle(@Param("userId") Long userId,
                                                     @Param("keyword") String keyword,
                                                     @Param("offset") long offset,
                                                     @Param("size") int size);

    /**
     * 全量标题关键词分页搜索（管理员）.
     */
    @Select("SELECT * FROM document WHERE LOWER(title) LIKE CONCAT('%', LOWER(#{keyword}), '%') " +
            "ORDER BY created_at DESC LIMIT #{offset}, #{size}")
    List<DocumentDO> selectPageByTitle(@Param("keyword") String keyword,
                                       @Param("offset") long offset,
                                       @Param("size") int size);
}
