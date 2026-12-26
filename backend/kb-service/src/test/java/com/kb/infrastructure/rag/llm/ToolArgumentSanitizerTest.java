package com.kb.infrastructure.rag.llm;

import com.kb.domain.chat.BookingSlots;
import com.kb.domain.chat.ChatContextHolder;
import com.kb.domain.chat.ChatSession;
import com.kb.domain.chat.ChatSessionRepository;
import com.kb.infrastructure.client.CasClient;
import com.kb.infrastructure.client.CasResult;
import com.kb.infrastructure.client.dto.CasBookingDraft;
import com.kb.infrastructure.client.dto.CasBookingDraftRequest;
import com.kb.infrastructure.client.dto.CasRoomOption;
import com.kb.infrastructure.rag.tool.AppointmentTool;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.service.tool.DefaultToolExecutor;
import dev.langchain4j.service.tool.ToolExecutor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 工具显式 null 参数清洗与生产执行包装链路回归测试
 * <p>
 * 复现故障：用户确认预约后模型调用 prepareBooking 传入
 * {"slotId": null, "quantity": null, ...}，langchain4j 0.34 的 DefaultToolExecutor
 * 因 containsKey 为 true 对 null 值执行强转而 NPE，随后整条流式对话退化为纯 RAG 拒答
 *
 * @author forever-king
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("工具显式 null 参数清洗")
class ToolArgumentSanitizerTest {

    @Mock
    private CasClient casClient;
    @Mock
    private ChatSessionRepository chatSessionRepository;

    @AfterEach
    void tearDown() {
        ChatContextHolder.clear();
    }

    @Test
    @DisplayName("仅剔除值为 null 的键，保留数字/字符串/布尔并兼容尾逗号")
    void shouldStripOnlyNullKeys() {
        ToolExecutionRequest raw = request("{\"roomId\":3,\"slotId\":null,\"purpose\":\"自习\",\"flag\":false,\"quantity\":null,}");

        ToolExecutionRequest cleaned = ToolArgumentSanitizer.stripNullArguments(raw);

        assertThat(cleaned).isNotSameAs(raw);
        assertThat(cleaned.id()).isEqualTo(raw.id());
        assertThat(cleaned.name()).isEqualTo(raw.name());
        // 无 null 值时返回原实例，避免无谓重建
        ToolExecutionRequest noNull = request("{\"roomId\":3,\"quantity\":2}");
        assertThat(ToolArgumentSanitizer.stripNullArguments(noNull)).isSameAs(noNull);
        // 解析清洗后结果中只剩非 null 字段
        assertThat(cleaned.arguments()).contains("\"roomId\":3", "\"purpose\":\"自习\"", "\"flag\":false");
        assertThat(cleaned.arguments()).doesNotContain("slotId", "quantity");
    }

    @Test
    @DisplayName("空参数或非 JSON 输入原样返回不抛异常")
    void shouldKeepBlankOrInvalidJsonUntouched() {
        assertThat(ToolArgumentSanitizer.stripNullArguments(null)).isNull();
        assertThat(ToolArgumentSanitizer.stripNullArguments(request(""))).isNotNull();
        ToolExecutionRequest broken = request("{bad json");
        assertThat(ToolArgumentSanitizer.stripNullArguments(broken)).isSameAs(broken);
    }

    @Test
    @DisplayName("生产包装器执行 prepareBooking 带 5 个显式 null 参数时正常生成草稿")
    void productionExecutorHandlesExplicitNullsForPrepareBooking() throws Exception {
        AppointmentTool tool = new AppointmentTool(casClient, chatSessionRepository);
        prepareContext();
        CasBookingDraft draft = CasBookingDraft.builder()
                .draftId("draft-1")
                .resourceType("ROOM")
                .resourceTypeName("教室空间")
                .serviceId(1L)
                .serviceName("教室空间")
                .campus("cq")
                .campusName("仓前校区")
                .categoryCode("space")
                .resourceId(3L)
                .resourceName("勤园6号楼")
                .date("2026-12-27")
                .startTime("08:00")
                .endTime("12:00")
                .needAudit(true)
                .valid(true)
                .summary("仓前校区 · 教室空间 · 勤园6号楼")
                .confirmPrompt("请确认是否提交以下预约")
                .expiresAt(System.currentTimeMillis() + 600000L)
                .build();
        CasResult<CasBookingDraft> ok = new CasResult<>();
        ok.setCode(200);
        ok.setData(draft);
        when(casClient.createBookingDraft(any(CasBookingDraftRequest.class))).thenReturn(ok);

        ToolExecutor productionExecutor = productionExecutor("prepareBooking");
        ToolExecutionRequest raw = request(
                "{\"date\":\"2026-12-27\",\"quantity\":null,\"purpose\":\"自习\","
                        + "\"consultantId\":null,\"slotId\":null,\"startTime\":\"08:00\","
                        + "\"endTime\":\"12:00\",\"serviceId\":1,\"equipmentId\":null,\"roomId\":3}");

        String result = productionExecutor.execute(raw, null);

        assertThat(result).contains("已为你生成预约草稿").contains("仓前校区 · 教室空间 · 勤园6号楼");
        ArgumentCaptor<CasBookingDraftRequest> captor = ArgumentCaptor.forClass(CasBookingDraftRequest.class);
        verify(casClient).createBookingDraft(captor.capture());
        CasBookingDraftRequest sent = captor.getValue();
        assertThat(sent.getServiceId()).isEqualTo(1L);
        assertThat(sent.getRoomId()).isEqualTo(3L);
        assertThat(sent.getSlotId()).isNull();
        assertThat(sent.getQuantity()).isNull();
        assertThat(sent.getConsultantId()).isNull();
        assertThat(sent.getEquipmentId()).isNull();
        assertThat(sent.getStartTime()).isEqualTo("08:00");
        assertThat(sent.getEndTime()).isEqualTo("12:00");
        assertThat(sent.getPurpose()).isEqualTo("自习");
    }

    @Test
    @DisplayName("DefaultToolExecutor 对 String 型显式 null 清洗后传 Java null 而非 NPE")
    void stringExplicitNullBecomesJavaNullInSearchRooms() throws Exception {
        AppointmentTool tool = new AppointmentTool(casClient, chatSessionRepository);
        prepareContext();
        CasResult<List<CasRoomOption>> empty = new CasResult<>();
        empty.setCode(200);
        empty.setData(List.of());
        when(casClient.getAssistantRooms(isNull(), any(), isNull(), isNull())).thenReturn(empty);

        Method method = AppointmentTool.class.getMethod("searchRooms",
                String.class, String.class, String.class, String.class);
        DefaultToolExecutor executor = new DefaultToolExecutor(tool, method);
        ToolExecutionRequest raw = ToolArgumentSanitizer.stripNullArguments(request(
                "{\"campus\":null,\"date\":\"2026-12-27\",\"startTime\":null,\"endTime\":null}"));

        String result = executor.execute(raw, null);

        assertThat(result).contains("没有查到符合条件的教室");
        verify(casClient).getAssistantRooms(isNull(), org.mockito.ArgumentMatchers.eq("2026-12-27"), isNull(), isNull());
    }

    @Test
    @DisplayName("searchMyBookings 显式 status=null 清洗后走查全部接口")
    void myBookingsNullStatusQueriesAll() throws Exception {
        AppointmentTool tool = new AppointmentTool(casClient, chatSessionRepository);
        CasResult<List<com.kb.infrastructure.client.CasBooking>> empty = new CasResult<>();
        empty.setCode(200);
        empty.setData(List.of());
        when(casClient.getMyBookings()).thenReturn(empty);

        Method method = AppointmentTool.class.getMethod("searchMyBookings", Integer.class);
        DefaultToolExecutor executor = new DefaultToolExecutor(tool, method);
        ToolExecutionRequest raw = ToolArgumentSanitizer.stripNullArguments(request("{\"status\":null}"));

        String result = executor.execute(raw, null);

        assertThat(result).contains("没有符合条件的预约记录");
        verify(casClient).getMyBookings();
        verify(casClient, never()).getMyBookingsByStatus(any());
    }

    private void prepareContext() {
        ChatSession session = new ChatSession();
        org.mockito.Mockito.lenient().when(chatSessionRepository.loadForUser("s1", 1L)).thenReturn(session);
        ChatContextHolder.set(new ChatContextHolder.ChatContext("s1", 1L, new BookingSlots()));
    }

    private static ToolExecutionRequest request(String args) {
        return ToolExecutionRequest.builder().id("call-1").name("tool").arguments(args).build();
    }

    @SuppressWarnings("unchecked")
    private ToolExecutor productionExecutor(String toolName) throws Exception {
        LangChain4jLlmService service = new LangChain4jLlmService(null, null, new AppointmentTool(casClient, chatSessionRepository), null, null);
        Class<?> trackerClass = Class.forName("com.kb.infrastructure.rag.llm.LangChain4jLlmService$ToolTurnTracker");
        Constructor<?> ctor = trackerClass.getDeclaredConstructor();
        ctor.setAccessible(true);
        Method m = LangChain4jLlmService.class.getDeclaredMethod("trackedToolExecutors", trackerClass);
        m.setAccessible(true);
        Map<ToolSpecification, ToolExecutor> executors = (Map<ToolSpecification, ToolExecutor>) m.invoke(service, ctor.newInstance());
        return executors.entrySet().stream()
                .filter(e -> toolName.equals(e.getKey().name()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElseThrow();
    }
}
