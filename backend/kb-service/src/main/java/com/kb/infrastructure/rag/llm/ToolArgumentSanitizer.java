package com.kb.infrastructure.rag.llm;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 工具调用参数清洗：剔除值为 JSON null 的参数键
 * <p>
 * langchain4j 0.34 的 DefaultToolExecutor.prepareArguments 在判断参数是否传入时只看
 * {@code Map.containsKey(name)}：模型按 @P 提示显式输出 "slotId": null 时，键存在但值为 null，
 * 随后对 null 调用 coerceArgument 会在 getDoubleValue / argument.toString 处抛 NullPointerException，
 * 且该方法在 DefaultToolExecutor 的异常兜底 try 块之外，异常会直接中断整条流式工具对话
 * <p>
 * 将 null 值键剔除后，containsKey 为 false，非原始类型形参（Long/Integer/String）拿到 Java null 槽位，
 * 与模型「未传该参数」的语义完全一致；非 null 参数序列化回 JSON 后数值与类型保持不变
 *
 * @author forever-king
 */
final class ToolArgumentSanitizer {

    private static final Logger log = LoggerFactory.getLogger(ToolArgumentSanitizer.class);

    /** 开启尾逗号兼容，与 langchain4j 自身解析模型输出的容错口径保持一致 */
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(JsonParser.Feature.ALLOW_TRAILING_COMMA, true);

    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE =
            new TypeReference<LinkedHashMap<String, Object>>() {
            };

    private ToolArgumentSanitizer() {
    }

    static ToolExecutionRequest stripNullArguments(ToolExecutionRequest request) {
        if (request == null || request.arguments() == null || request.arguments().isBlank()) {
            return request;
        }
        try {
            Map<String, Object> args = MAPPER.readValue(request.arguments(), MAP_TYPE);
            if (args == null || !args.containsValue(null)) {
                return request;
            }
            args.entrySet().removeIf(entry -> entry.getValue() == null);
            return ToolExecutionRequest.builder()
                    .id(request.id())
                    .name(request.name())
                    .arguments(MAPPER.writeValueAsString(args))
                    .build();
        } catch (Exception e) {
            log.debug("工具参数 null 键清洗跳过，按原始参数执行: {}", e.getMessage());
            return request;
        }
    }
}
