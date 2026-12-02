package com.laoliu.cas.common.exception.code;

import com.laoliu.cas.common.exception.ErrorCode;

/**
 * 咨询沟通（学生 ⇄ 教师 1:1 在线留言）错误码 (40031-40039)
 *
 * @author forever-king
 */
public interface ChatErrorCode {

    /** 仅支持与「教师咨询」类别的咨询教师发起沟通 */
    ErrorCode PEER_NOT_CONSULT_TEACHER = new ErrorCode(40031, "仅支持与教师咨询类咨询师沟通");

    /** 教师只能与自己名下咨询过的学生发起会话 */
    ErrorCode PEER_NOT_CONSULTED = new ErrorCode(40032, "对方尚未向你咨询过，无法发起会话");

    /** 消息内容不能为空 */
    ErrorCode MESSAGE_CONTENT_BLANK = new ErrorCode(40033, "消息内容不能为空");

    /** 会话不存在或无权访问 */
    ErrorCode CONVERSATION_NOT_FOUND = new ErrorCode(40034, "会话不存在或无权访问");

    /** 非咨询预约，不开放沟通 */
    ErrorCode BOOKING_NOT_CONSULT = new ErrorCode(40035, "仅咨询类预约支持在线沟通");

    /** 仅普通用户(学生)/教师可参与咨询沟通 */
    ErrorCode ROLE_NOT_ALLOWED = new ErrorCode(40036, "当前角色不支持咨询沟通");

    /** 不能和自己发起会话 */
    ErrorCode SELF_CHAT = new ErrorCode(40037, "不能和自己发起会话");

    /** 预约单不存在或无权限 */
    ErrorCode BOOKING_NOT_FOUND = new ErrorCode(40038, "预约单不存在或无权限访问");

    /** 预约状态不允许发起沟通（仅待审核/已通过可聊，已拒绝/已取消/已完成废单不可聊） */
    ErrorCode BOOKING_STATUS_NOT_ALLOWED = new ErrorCode(40039, "当前预约状态不支持在线沟通");

}
