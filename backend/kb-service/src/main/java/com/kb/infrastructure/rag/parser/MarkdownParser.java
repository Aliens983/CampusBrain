package com.kb.infrastructure.rag.parser;

import com.kb.domain.rag.ParsedDocument;
import com.kb.infrastructure.common.ParseException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 将 Markdown（.md）文件解析为纯文本.
 *
 * @author forever-king
 */
@Component
public class MarkdownParser implements DocumentParser, DocumentParserSpi {

    /** 用于匹配Markdown一级标题的正则表达式模式 */
    private static final Pattern HEADING_PATTERN = Pattern.compile("^#\\s+(.+)$", Pattern.MULTILINE);

    @Override
    public boolean supports(String fileType) {
        String lower = fileType.toLowerCase(Locale.ROOT);
        return "md".equals(lower) || "markdown".equals(lower);
    }

    @Override
    public ParsedDocument parse(InputStream inputStream, String fileName) throws ParseException {
        try {
            String content = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);

            // 尝试从第一个 H1 标题提取文档标题
            String title = extractTitle(content, fileName);

            // 提取章节标题
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("sectionCount", countSections(content));

            return ParsedDocument.builder()
                    .title(title)
                    .content(cleanMarkdown(content))
                    .fileType("md")
                    .metadata(metadata)
                    .build();

        } catch (IOException e) {
            throw new ParseException("Failed to parse Markdown file: " + fileName, e);
        }
    }

    private String extractTitle(String content, String defaultTitle) {
        Matcher matcher = HEADING_PATTERN.matcher(content);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        // 回退为去扩展名的文件名
        if (defaultTitle != null && defaultTitle.contains(".")) {
            return defaultTitle.substring(0, defaultTitle.lastIndexOf("."));
        }
        return defaultTitle;
    }

    private int countSections(String content) {
        Matcher matcher = Pattern.compile("^#{1,3}\\s", Pattern.MULTILINE).matcher(content);
        int count = 0;
        while (matcher.find()) count++;
        return count;
    }

    // ===== DocumentParserSpi 接口方法 =====

    @Override
    public Set<String> supportedExtensions() {
        return Set.of("md", "markdown", "txt");
    }

    @Override
    public int priority() { return 5; }

    @Override
    public String getName() { return "MarkdownParser"; }

    /**
     * 去除 Markdown 格式语法，保留可读文本.
     */
    private String cleanMarkdown(String content) {
        return content
                // 去除代码块标记但保留内容
                .replaceAll("```[\\s\\S]*?```", "")
                // 去除行内代码标记
                .replaceAll("`([^`]+)`", "$1")
                // 去除图片语法
                .replaceAll("!\\[.*?]\\(.*?\\)", "")
                // 将链接转换为纯文本
                .replaceAll("\\[(.*?)]\\(.*?\\)", "$1")
                // 去除加粗/斜体标记
                .replaceAll("\\*{1,3}([^*]+)\\*{1,3}", "$1")
                // 去除水平分割线
                .replaceAll("^[-*_]{3,}\\s*$", "")
                // 去除引用块标记
                .replaceAll("(?m)^>\\s?", "")
                // 合并多余空行
                .replaceAll("\n{3,}", "\n\n")
                .trim();
    }
}
