package com.kb.infrastructure.rag.parser;

import com.kb.domain.rag.ParsedDocument;
import com.kb.infrastructure.common.ParseException;

import java.io.InputStream;

/**
 * 文档解析器接口.
 * 每个实现负责一种或多种文件类型.
 *
 * @author forever-king
 */
public interface DocumentParser {

    /**
     * 检查当前解析器是否支持指定文件类型.
     */
    boolean supports(String fileType);

    /**
     * 将文档输入流解析为纯文本.
     *
     * @param inputStream 文件内容流
     * @param fileName    原始文件名（用于提取元数据）
     * @return 含纯文本与元数据的解析结果
     * @throws ParseException 解析失败时抛出
     */
    ParsedDocument parse(InputStream inputStream, String fileName) throws ParseException;
}
