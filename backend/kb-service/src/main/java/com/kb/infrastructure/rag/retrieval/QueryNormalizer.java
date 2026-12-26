package com.kb.infrastructure.rag.retrieval;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 检索查询归一化工具：统一拉丁罗马数字与中文数字表述.
 * <p>
 * IK 分词器会丢弃 Unicode 罗马数字「Ⅱ」（而拉丁「II」被切成英文 ii），
 * 导致「II类」与文档原文「Ⅱ类」在向量与词级分词上都难以对齐；
 * 这里把「II类 / II 类 / ii类」统一映射为「Ⅱ类」，并在关键词检索时同时构造
 * 「Ⅱ类 ↔ 二类」双向变体扩大召回，交由 BM25 与精排模型打分排序.
 * </p>
 *
 * @author forever-king
 */
public final class QueryNormalizer {

    private static final Pattern LATIN_ROMAN_BEFORE_CLASS = Pattern.compile(
            "(?<![A-Za-z])(III|IV|II|VI|V|I)(?=\\s*类)", Pattern.CASE_INSENSITIVE);
    private static final Pattern ROMAN_CLASS = Pattern.compile("[ⅠⅡⅢⅣⅤ]+类");

    private static final String[][] CN_ROMAN_PAIRS = {
            {"一", "Ⅰ"}, {"二", "Ⅱ"}, {"三", "Ⅲ"}, {"四", "Ⅳ"}, {"五", "Ⅴ"}
    };

    private QueryNormalizer() {
    }

    /**
     * 归一化检索查询（用于向量检索与关键词主变体，不改动用户原始提问的落库与展示）.
     */
    public static String normalize(String query) {
        if (query == null || query.isEmpty()) {
            return query == null ? "" : query;
        }
        Matcher m = LATIN_ROMAN_BEFORE_CLASS.matcher(query);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String roman = switch (m.group(1).toUpperCase()) {
                case "I" -> "Ⅰ";
                case "II" -> "Ⅱ";
                case "III" -> "Ⅲ";
                case "IV" -> "Ⅳ";
                case "V" -> "Ⅴ";
                case "VI" -> "Ⅵ";
                default -> m.group(1);
            };
            m.appendReplacement(sb, Matcher.quoteReplacement(roman));
        }
        m.appendTail(sb);
        return sb.toString().trim();
    }

    /**
     * 关键词检索查询变体（去重保序）：包含归一化主查询、原始查询（若不同）
     * 以及「二类 ↔ Ⅱ类」中文数字/罗马数字互换变体.
     */
    public static List<String> keywordVariants(String query) {
        Set<String> variants = new LinkedHashSet<>();
        if (query != null) {
            variants.add(normalize(query));
            if (!query.isBlank() && !variants.contains(query.trim())) {
                variants.add(query.trim());
            }
        }
        List<String> snapshot = new ArrayList<>(variants);
        for (String base : snapshot) {
            for (String[] pair : CN_ROMAN_PAIRS) {
                String cnToRoman = base.replace(pair[0] + "类", pair[1] + "类");
                String romanToCn = base.replace(pair[1] + "类", pair[0] + "类");
                if (!cnToRoman.isBlank()) {
                    variants.add(cnToRoman);
                }
                if (!romanToCn.isBlank()) {
                    variants.add(romanToCn);
                }
            }
        }
        return List.copyOf(variants);
    }

    /**
     * 从变体中提取「Ⅱ类」类罗马数字短语，用于 content.verbatim 子字段精确短语加权.
     */
    public static List<String> romanClassPhrases(List<String> variants) {
        Set<String> out = new LinkedHashSet<>();
        if (variants != null) {
            for (String v : variants) {
                if (v == null) {
                    continue;
                }
                Matcher m = ROMAN_CLASS.matcher(v);
                while (m.find()) {
                    out.add(m.group());
                }
            }
        }
        return List.copyOf(out);
    }
}
