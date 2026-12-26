package com.kb.infrastructure.rag.llm;

import com.kb.domain.rag.CancellationToken;
import com.kb.infrastructure.rag.tool.AppointmentTool;
import com.kb.infrastructure.rag.tool.DeterministicBookingFallback;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.StreamingResponseHandler;
import dev.langchain4j.model.output.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 工具流式异常兜底的一致性测试：保证返回给上层的落库文本与实际下发给前端的文本一致
 *
 * @author forever-king
 */
@DisplayName("工具流式异常兜底一致性")
class ToolStreamFallbackTest {

    @Test
    @DisplayName("未下发任何内容时追加后缀即兜底全文，已下发部分文本时用分隔线隔开")
    void shouldBuildSeparatedSuffixWhenAlreadyDelivered() {
        assertThat(LangChain4jLlmService.fallbackAppendSuffix("", "提示")).isEqualTo("提示");
        assertThat(LangChain4jLlmService.fallbackAppendSuffix(null, "提示")).isEqualTo("提示");
        assertThat(LangChain4jLlmService.fallbackAppendSuffix("半截话", "提示"))
                .isEqualTo("\n\n---\n提示");
        assertThat(LangChain4jLlmService.fallbackAppendSuffix("半截话", null))
                .isEqualTo("\n\n---\n");
    }

    @Test
    @DisplayName("工具已执行且流式输出半截文本后异常：返回值等于前端实际收到的全部文本")
    void shouldReturnExactDeliveredTextOnToolStreamFailure() {
        StreamingModelFactory factory = mock(StreamingModelFactory.class);
        CancellableOpenAiStreamingChatModel model = mock(CancellableOpenAiStreamingChatModel.class);
        when(factory.create(any(CancellationToken.class))).thenReturn(model);

        AtomicInteger modelCalls = new AtomicInteger();
        doAnswer(invocation -> {
            @SuppressWarnings("unchecked")
            StreamingResponseHandler<AiMessage> handler = invocation.getArgument(2);
            if (modelCalls.incrementAndGet() == 1) {
                // 首轮模型发起工具调用，使 tracker 计数并打开流式门控
                ToolExecutionRequest toolRequest = ToolExecutionRequest.builder()
                        .id("call-1")
                        .name("searchRooms")
                        .arguments("{\"campus\":\"cq\",\"date\":\"2026-12-27\"}")
                        .build();
                handler.onComplete(Response.from(AiMessage.from(toolRequest)));
            } else {
                // 工具结果返回后的最终回答流：先下发半截文本，再模拟流中断
                handler.onNext("我查到勤园6号楼空闲，现在为您");
                handler.onError(new RuntimeException("stream broken mid-answer"));
            }
            return null;
        }).when(model).generate(anyList(), anyList(), any());

        AppointmentTool appointmentTool = mock(AppointmentTool.class);
        when(appointmentTool.searchRooms(any(), any(), any(), any())).thenReturn("勤园6号楼空闲");

        LangChain4jLlmService service = new LangChain4jLlmService(
                null, null, appointmentTool, factory, mock(DeterministicBookingFallback.class));

        StringBuilder screenText = new StringBuilder();
        Consumer<String> consumer = screenText::append;

        String returned = service.generateAnswerWithToolsStreaming(
                "帮我预约勤园6号楼明天第一节课", List.of(), List.of(),
                consumer, null, new CancellationToken());

        assertThat(modelCalls.get()).isEqualTo(2);
        assertThat(returned).isEqualTo(screenText.toString());
        assertThat(returned)
                .contains("我查到勤园6号楼空闲，现在为您")
                .contains("---")
                .contains("尚未为您提交预约")
                .doesNotContain("根据已有文档");
    }
}
