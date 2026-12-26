package com.kb.infrastructure.persistence.mysql.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话数据对象 —— 映射 `conversation` 表.
 *
 * @author forever-king
 */
@Data
@TableName("conversation")
public class ConversationDO {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 会话ID */
    private String sessionId;

    /** 会话归属用户 ID（首条消息写入时绑定） */
    private Long userId;

    /** 消息角色（user/assistant） */
    private String role;

    /** 消息内容 */
    private String content;

    /** JSON字符串，存储引用来源数组 */
    @TableField("references_json")
    private String referencesJson;

    /** 用户反馈 */
    private String feedback;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 软删除时间，NULL 表示未删除 */
    private LocalDateTime deletedAt;
}
