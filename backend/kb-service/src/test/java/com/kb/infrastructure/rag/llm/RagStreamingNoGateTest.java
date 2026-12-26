package com.kb.infrastructure.rag.llm;

import com.kb.domain.rag.CancellationToken;
import com.kb.domain.rag.RetrievalResult;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.model.StreamingResponseHandler;
import dev.langchain4j.model.output.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("RAG 流式废除无答案前缀门控回归测试")
class RagStreamingNoGateTest {

    @Test
    @DisplayName("前 16 字含「无法给出」等标记也完整下发 RAG 回答，绝不中止切换无文档直答")
    void noAnswerMarkerInPrefixDoesNotAbortRag() {
        StreamingModelFactory factory = mock(StreamingModelFactory.class);
        CancellableOpenAiStreamingChatModel model = mock(CancellableOpenAiStreamingChatModel.class);
        when(factory.create(any(CancellationToken.class))).thenReturn(model);

        String t1 = "抱歉，现有片段无法给出";
        String t2 = "全部认定分值，但学生手册明确最低毕业学分为166学分";
        AtomicReference<List<ChatMessage>> capturedMessages = new AtomicReference<>();

        doAnswer(inv -> {
            capturedMessages.set(new ArrayList<>(inv.getArgument(0)));
            StreamingResponseHandler<AiMessage> handler = inv.getArgument(1);
            handler.onNext(t1);
            handler.onNext(t2);
            handler.onComplete(Response.from(AiMessage.from(t1 + t2)));
            return null;
        }).when(model).generate(anyList(), any(StreamingResponseHandler.class));

        LangChain4jLlmService service = new LangChain4jLlmService(
                null, new PromptTemplateEngine(), null, factory, null);
        RetrievalResult doc = RetrievalResult.builder()
                .chunkId("c1").documentId("1").documentTitle("培养方案 2023版.pdf")
                .content("本专业最低毕业学分为 166 学分")
                .build();

        List<String> deliveredTokens = new ArrayList<>();
        String returned = service.generateAnswerStreaming(
                "我要修满多少分才能毕业", List.of(doc), List.of(),
                deliveredTokens::add, CancellationToken.none());

        assertThat(returned).isEqualTo(t1 + t2);
        assertThat(String.join("", deliveredTokens)).isEqualTo(t1 + t2);
        // 只调用一次流式模型（RAG 自身），没有发起第二次直答流式请求
        verify(factory, times(1)).create(any(CancellationToken.class));
        // 传给模型的消息里确实带有检索到的参考文档正文
        assertThat(capturedMessages.get()).anySatisfy(m ->
                assertThat(m.toString()).contains("本专业最低毕业学分为 166 学分"));
        verify(model, times(1)).generate(anyList(), any(StreamingResponseHandler.class));
    }
}
