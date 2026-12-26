package com.kb.infrastructure.rag.retrieval;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("检索查询归一化测试")
class QueryNormalizerTest {

    @Test
    @DisplayName("拉丁 II类 归一化为 Ⅱ类，单词 ii 前后不紧贴英文字母时也归一化")
    void normalizesLatinRomanBeforeClass() {
        assertThat(QueryNormalizer.normalize("II类学分怎么修")).isEqualTo("Ⅱ类学分怎么修");
        assertThat(QueryNormalizer.normalize("I类学分是多少")).isEqualTo("Ⅰ类学分是多少");
        assertThat(QueryNormalizer.normalize("ii类学分")).isEqualTo("Ⅱ类学分");
    }

    @Test
    @DisplayName("英文单词内部的字母不误替换")
    void doesNotCorruptEnglishWords() {
        assertThat(QueryNormalizer.normalize("C语言编程基础")).isEqualTo("C语言编程基础");
        assertThat(QueryNormalizer.normalize("软件II专业")).isEqualTo("软件II专业");
    }

    @Test
    @DisplayName("关键词变体同时包含 Ⅱ类 与 二类 双向形式")
    void buildsBidirectionalVariants() {
        List<String> v1 = QueryNormalizer.keywordVariants("II类学分怎么修");
        assertThat(v1).contains("Ⅱ类学分怎么修", "二类学分怎么修");

        List<String> v2 = QueryNormalizer.keywordVariants("我二类学分要修多少分才能毕业？");
        assertThat(v2).contains("我二类学分要修多少分才能毕业？", "我Ⅱ类学分要修多少分才能毕业？");
        assertThat(v1).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("提取罗马数字类短语供 verbatim 精确短语匹配")
    void extractsRomanClassPhrases() {
        assertThat(QueryNormalizer.romanClassPhrases(QueryNormalizer.keywordVariants("II类学分怎么修")))
                .containsExactly("Ⅱ类");
        assertThat(QueryNormalizer.romanClassPhrases(QueryNormalizer.keywordVariants("学校有哪些奖学金")))
                .isEmpty();
    }
}
