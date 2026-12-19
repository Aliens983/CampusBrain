package com.kb.domain.rag;

import java.util.List;
import java.util.function.Consumer;

/**
 * LLM 回答生成的领域接口.
 * <p>
 * 支持同步与流式（SSE）两种响应模式.
 * </p>
 * @author forever-king
 */
public interface LlmService {

    /**
     * 同步生成回答.
     *
     * @param query               用户的问题
     * @param retrievedDocs       检索返回的相关文档分块
     * @param conversationHistory 当前会话的历史消息
     * @return 生成的回答文本
     */
    String generateAnswer(String query, List<RetrievalResult> retrievedDocs,
                          List<ChatMessage> conversationHistory);

    /**
     * 流式生成回答（通过回调逐 token 输出）.
     * 3 参版零业务调用，改 default 委托 4 参可取消版，避免“未实现即掩盖签名漂移”.
     *
     * @param query               用户的问题
     * @param retrievedDocs       检索返回的相关文档分块
     * @param conversationHistory 当前会话的历史消息
     * @param tokenConsumer       每个生成 token 的回调
     * @return 完整的生成回答文本
     */
    default String generateAnswerStreaming(String query, List<RetrievalResult> retrievedDocs,
                                           List<ChatMessage> conversationHistory,
                                           Consumer<String> tokenConsumer) {
        return generateAnswerStreaming(query, retrievedDocs, conversationHistory,
                tokenConsumer, CancellationToken.none());
    }

    /**
     * 流式生成（可取消版）：客户端断连时应尽快中止供应商侧的在途生成，避免空烧 token.
     */
    String generateAnswerStreaming(String query, List<RetrievalResult> retrievedDocs,
                                   List<ChatMessage> conversationHistory,
                                   Consumer<String> tokenConsumer, CancellationToken cancellationToken);

    /**
     * 使用实时工具（Function Calling）增强生成回答.
     * LLM 可在回答时自主调用预约查询工具获取实时数据
     *
     * @param query               用户的问题
     * @param retrievedDocs       检索返回的相关文档分块
     * @param conversationHistory 当前会话的历史消息
     * @param tokenConsumer       接收生成回答的回调
     * @return 生成的回答文本
     */
    default String generateAnswerWithTools(String query, List<RetrievalResult> retrievedDocs,
                                           List<ChatMessage> conversationHistory,
                                           Consumer<String> tokenConsumer) {
        return generateAnswerWithTools(query, retrievedDocs, conversationHistory, tokenConsumer, null);
    }

    /**
     * 使用实时工具（Function Calling）增强生成回答.
     *
     * @param query               用户的问题
     * @param retrievedDocs       检索返回的相关文档分块
     * @param conversationHistory 当前会话的历史消息
     * @param tokenConsumer       接收生成回答的回调
     * @param contextHint         本轮已知的预约上下文（槽位摘要），用于帮助 LLM 正确填工具参数；无则传 null
     * @return 生成的回答文本
     */
    String generateAnswerWithTools(String query, List<RetrievalResult> retrievedDocs,
                                   List<ChatMessage> conversationHistory,
                                   Consumer<String> tokenConsumer, String contextHint);

    /**
     * 预约工具链路的真流式版（Function Calling 期间也逐 token 推送），支持断连取消.
     */
    String generateAnswerWithToolsStreaming(String query, List<RetrievalResult> retrievedDocs,
                                            List<ChatMessage> conversationHistory,
                                            Consumer<String> tokenConsumer, String contextHint,
                                            CancellationToken cancellationToken);

    /**
     * 本地资料库未检索到相关内容时的兜底回答：直接用大模型（DeepSeek）对话，
     * 不携带 RAG 上下文
     *
     * @param query               用户的问题
     * @param conversationHistory 当前会话的历史消息
     * @return 生成的回答文本
     */
    String generateAnswerDirect(String query, List<ChatMessage> conversationHistory);

    /**
     * 本地资料库未检索到相关内容时的兜底回答（流式版，SSE 逐 token 推送）.
     * 3 参版零业务调用，改 default 委托 4 参可取消版.
     */
    default String generateAnswerDirectStreaming(String query, List<ChatMessage> conversationHistory,
                                                 Consumer<String> tokenConsumer) {
        return generateAnswerDirectStreaming(query, conversationHistory, tokenConsumer,
                CancellationToken.none());
    }

    /**
     * 本地资料库未检索到相关内容时的兜底回答（流式可取消版）.
     */
    String generateAnswerDirectStreaming(String query, List<ChatMessage> conversationHistory,
                                         Consumer<String> tokenConsumer,
                                         CancellationToken cancellationToken);

    /**
     * 供领域层使用的简化聊天消息（不依赖 LangChain4j）.
     */
    record ChatMessage(String role, String content) {
        public static ChatMessage user(String content) {
            return new ChatMessage("user", content);
        }
        public static ChatMessage assistant(String content) {
            return new ChatMessage("assistant", content);
        }
        public static ChatMessage system(String content) {
            return new ChatMessage("system", content);
        }
    }
}
