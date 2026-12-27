package com.kb.domain.document;

import java.nio.file.Path;

/**
 * 已通过可见性与路径安全校验的文档原文件信息.
 *
 * @param filename 用于下载响应头的原始文件名
 * @param path     解析符号链接后的真实文件路径
 * @author forever-king
 */
public record DocumentFile(String filename, Path path) {
}
