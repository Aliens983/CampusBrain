package com.kb.infrastructure.mq;

import com.kb.domain.document.DocumentProcessingDispatcher;
import com.kb.infrastructure.config.RabbitMqConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * 生产者：向 RabbitMQ 发送文档处理消息.
 * <p>
 * 文档保存到本地存储后，发送消息触发
 * 异步处理流水线：解析 → 分块 → 向量化 → 存储.
 * </p>
 * <p>
 * 本类直接 implements {@link DocumentProcessingDispatcher}
 * （基础设施实现领域端口），已删除纯委托的 adapter 转发层.
 * </p>
 *
 * @author forever-king
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentProcessingProducer implements DocumentProcessingDispatcher {

    /** RabbitMQ消息发送模板 */
    private final RabbitTemplate rabbitTemplate;

    /**
     * 将文档加入异步处理队列.
     */
    @Override
    public void send(Long documentId) {
        send(documentId, false);
    }

    /**
     * 将文档加入异步处理队列，可选择强制重新处理.
     */
    public void send(Long documentId, boolean forceReprocess) {
        DocumentProcessingMessage message = new DocumentProcessingMessage(
                documentId, forceReprocess);
        rabbitTemplate.convertAndSend(
                RabbitMqConfig.EXCHANGE_DOCUMENT,
                RabbitMqConfig.ROUTING_KEY_DOCUMENT_PROCESSING,
                message
        );
        log.info("Sent document processing message: documentId={}", documentId);
    }
}
