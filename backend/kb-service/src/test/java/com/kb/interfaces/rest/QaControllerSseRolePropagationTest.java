package com.kb.interfaces.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kb.application.service.IQaApplicationService;
import com.laoliu.auth.dto.LoginUser;
import com.kb.infrastructure.concurrency.SseConcurrencyLimiter;
import com.kb.infrastructure.security.SecurityFrameworkUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.codec.ServerSentEvent;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * SSE 角色显式透传测试：Servlet 线程解析 role 后传入 9 参 askStreaming，
 * 即使执行线程（boundedElastic）上 SecurityContext 为空，role 也不丢失.
 *
 * @author forever-king
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SSE 流式问答角色透传测试")
class QaControllerSseRolePropagationTest {

    @Mock private IQaApplicationService qaService;
    @Mock private SseConcurrencyLimiter limiter;

    @AfterEach
    void tearDown() {
        SecurityFrameworkUtils.clearContext();
    }

    @Test
    @DisplayName("教师在 Servlet 线程登录：池线程 SecurityContext 为空但传入 userId=20、role=3")
    @SuppressWarnings("unchecked")
    void servletThreadRoleIsPassedToPoolThreadExecution() {
        LoginUser teacher = new LoginUser();
        teacher.setId(20L);
        teacher.setName("王老师");
        teacher.setRole(3);
        SecurityFrameworkUtils.setLoginUser(teacher);

        when(limiter.tryAcquire()).thenReturn(true);
        AtomicReference<Long> capturedUserId = new AtomicReference<>();
        AtomicReference<Integer> capturedRole = new AtomicReference<>();
        AtomicReference<LoginUser> loginUserOnWorkerThread = new AtomicReference<>(teacher);

        when(qaService.askStreaming(anyString(), anyString(), any(), any(), any(),
                any(Consumer.class), any(Consumer.class), any(Consumer.class), any(Consumer.class)))
                .thenAnswer(inv -> {
                    capturedUserId.set(inv.getArgument(2));
                    capturedRole.set(inv.getArgument(3));
                    loginUserOnWorkerThread.set(SecurityFrameworkUtils.getLoginUser());
                    Consumer<String> onToken = inv.getArgument(5);
                    onToken.accept("教师规范答复");
                    return "教师规范答复";
                });

        QaController controller = new QaController(qaService, new ObjectMapper(), limiter, null);
        Flux<ServerSentEvent<?>> flux = controller.askStreaming("教师教学规范是什么", "s-role", null);
        List<ServerSentEvent<?>> events = flux.collectList().block(Duration.ofSeconds(5));

        assertThat(events).isNotNull();
        assertThat(String.valueOf(events.get(0).data())).isEqualTo("教师规范答复");
        assertThat(String.valueOf(events.get(events.size() - 1).data())).isEqualTo("[DONE]");
        assertThat(capturedUserId.get()).isEqualTo(20L);
        assertThat(capturedRole.get()).isEqualTo(3);
        // 确认确实切到了非 Servlet 线程执行（SecurityContext 未跨线程继承），角色依然正确送达
        assertThat(loginUserOnWorkerThread.get()).isNull();
    }
}
