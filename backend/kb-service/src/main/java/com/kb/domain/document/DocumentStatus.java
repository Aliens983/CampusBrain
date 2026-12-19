package com.kb.domain.document;

/**
 * 文档处理生命周期状态.
 * @author forever-king
 */
public enum DocumentStatus {

    /** 上传后的初始状态，尚未开始处理 */
    UPLOADED,

    /** 文档正在由 Tika 解析 */
    PARSING,

    /** 文档文本正在切分为分块 */
    CHUNKING,

    /** 分块正在向量化 */
    EMBEDDING,

    /** 文档已处理完成并可检索 */
    READY,

    /** 处理失败 */
    FAILED
}
