package com.kb.application.service;

import com.kb.domain.conversation.ConversationRepository;
import com.kb.domain.rag.IntentClassifier;
import com.kb.infrastructure.cache.QaCacheService;
import com.kb.infrastructure.cache.SemanticCacheService;
import com.kb.infrastructure.metrics.BusinessMetrics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@DisplayName("缓存写入拒答守卫测试")
@ExtendWith(MockitoExtension.class)
class CacheGuardTest {

    @Mock private IntentClassifier intentClassifier;
    @Mock private QaCacheService qaCacheService;
    @Mock private SemanticCacheService semanticCacheService;
    @Mock private ConversationRepository conversationRepository;
    @Mock private BusinessMetrics metrics;

    private CacheGuard newGuard() {
        return new CacheGuard(intentClassifier, qaCacheService, semanticCacheService, conversationRepository, metrics);
    }

    @Test
    @DisplayName("回答含「暂未查到这项规定」时不写精确缓存与语义缓存，防坏缓存复现")
    void skipsCachingHonestNotFoundAnswer() {
        newGuard().populateKnowledgeCache("食堂三楼几点关门",
                "知识库现有资料中暂未查到这项规定。建议尝试关键词：「食堂营业时间」。",
                List.of(), 2L, 0);

        verify(qaCacheService, never()).cacheAnswer(anyString(), anyString(), anyList(), any(), any());
        verify(semanticCacheService, never()).store(anyString(), anyString(), anyList(), any(), any());
    }

    @Test
    @DisplayName("正常基于资料的回答正常写入两级缓存并携带角色维度")
    void cachesNormalKnowledgeAnswer() {
        String answer = "最低毕业学分为166学分 [培养方案 2023版.pdf]";
        newGuard().populateKnowledgeCache("毕业学分", answer, List.of(), 2L, 3);

        verify(qaCacheService).cacheAnswer(org.mockito.ArgumentMatchers.eq("毕业学分"),
                org.mockito.ArgumentMatchers.eq(answer), anyList(),
                org.mockito.ArgumentMatchers.eq(2L), org.mockito.ArgumentMatchers.eq(3));
        verify(semanticCacheService).store(org.mockito.ArgumentMatchers.eq("毕业学分"),
                org.mockito.ArgumentMatchers.eq(answer), anyList(),
                org.mockito.ArgumentMatchers.eq(2L), org.mockito.ArgumentMatchers.eq(3));
    }
}
