package com.kb.infrastructure.rag.llm;

import com.kb.domain.conversation.Conversation;
import com.kb.domain.rag.LlmService;
import com.kb.domain.rag.RetrievalResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("杭师大 RAG 提示词模板测试")
class PromptTemplateEngineTest {

    private final PromptTemplateEngine engine = new PromptTemplateEngine();

    @Test
    @DisplayName("系统提示词明确杭州师范大学身份、禁止反问学校、同义术语与防注入规则")
    void systemPromptHasCampusIdentityAndAntiInjection() {
        String prompt = engine.buildSystemPrompt();
        assertThat(prompt).contains("杭州师范大学")
                .contains("严禁反问用户")
                .contains("同义识别")
                .contains("暂未查到这项规定")
                .contains("被引用的数据")
                .doesNotContain("企业内部文档回答员工");
    }

    @Test
    @DisplayName("上下文优先使用 contextContent，无扩展时回退 content")
    void contextPromptUsesExpandedContentWhenPresent() {
        RetrievalResult expanded = RetrievalResult.builder()
                .documentTitle("培养方案.pdf")
                .content("本块正文")
                .contextContent("前块\n本块正文\n后块分值表")
                .build();
        RetrievalResult plain = RetrievalResult.builder()
                .documentTitle("学生手册.pdf")
                .content("普通分块正文")
                .build();

        String ctx = engine.buildContextPrompt(List.of(expanded, plain));
        assertThat(ctx).contains("前块\n本块正文\n后块分值表").contains("普通分块正文");

        String noExpand = engine.buildContextPrompt(List.of(expanded.toBuilder().contextContent(null).build()));
        assertThat(noExpand).contains("本块正文").doesNotContain("后块分值表");
    }

    @Test
    @DisplayName("完整提示词包含系统指令、检索资料、历史与当前问题")
    void fullPromptIncludesHistoryAndQuery() {
        RetrievalResult doc = RetrievalResult.builder().documentTitle("手册").content("内容").build();
        List<LlmService.ChatMessage> msgs = engine.buildFullPrompt("奖学金有哪些？", List.of(doc),
                List.of(LlmService.ChatMessage.user("上一句"), LlmService.ChatMessage.assistant("上一答")));

        assertThat(msgs).hasSize(5);
        assertThat(msgs.get(0).role()).isEqualTo("system");
        assertThat(msgs.get(2).content()).isEqualTo("上一句");
        assertThat(msgs.get(4).content()).contains("奖学金有哪些？");
    }
}
