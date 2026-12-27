package com.kb.infrastructure.persistence.mysql;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kb.infrastructure.persistence.mysql.dataobject.DocumentDO;
import org.apache.ibatis.annotations.*;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * document 表的 MyBatis-Plus Mapper.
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
}
