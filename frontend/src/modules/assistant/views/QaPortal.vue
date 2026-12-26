<template>
  <div class="qa-portal">
    <SessionSidebar
      v-if="!sidebarCollapsed"
      :sessions="sessions"
      :current-session-id="currentSessionId"
      :format-session-date="formatSessionDate"
      :streaming="streaming"
      @switch="onSwitchSession"
      @new="startNewSession"
    />

    <section class="qa-main">
      <header class="qa-topbar">
        <div class="qa-topbar__left">
          <button
            type="button"
            class="topbar-icon-btn"
            :title="sidebarCollapsed ? '展开会话栏' : '收起会话栏'"
            @click="sidebarCollapsed = !sidebarCollapsed"
          >
            <el-icon :size="17"><Expand v-if="sidebarCollapsed" /><Fold v-else /></el-icon>
          </button>
          <span class="qa-topbar__title">{{ currentTitle }}</span>
        </div>

        <div class="qa-topbar__right">
          <KnowledgeStrip
            v-if="isAdmin && !props.chatOnly"
            compact
            v-model:visible="documentsVisible"
            v-model:upload-visibility="uploadVisibility"
            :documents="documents"
            :uploading="uploading"
            :status-type="statusType"
            :status-label="statusLabel"
            @refresh="refreshDocuments"
            @pick="onPickFiles"
            @delete="onDeleteDocument"
          />
        </div>
      </header>

      <ContextStrip :chips="slotChips" @reset="resetContext" />

      <div
        ref="chatBodyRef"
        class="qa-body"
        :class="{ 'is-empty': !messages.length }"
        @scroll="onBodyScroll"
      >
        <div class="qa-thread" :class="{ 'is-empty': !messages.length }">
          <ChatEmpty v-if="!messages.length" @ask="askSuggestion" />
          <ChatMessage
            v-for="(m, idx) in messages"
            v-else
            :key="idx"
            :message="m"
            :streaming="streaming && idx === messages.length - 1"
            :active="pendingIndex === idx"
            :can-feedback="canFeedback && idx === lastAssistantIndex"
            @reply="reply"
            @feedback="recordFeedback"
          />
        </div>
      </div>

      <ChatComposer
        v-model="query"
        :streaming="streaming"
        @send="askQuestion"
        @stop="stopUserStream"
      />
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { Expand, Fold } from '@element-plus/icons-vue'
import type { DocumentItem } from '../composables'
import { useQaPortal } from '../composables'
import SessionSidebar from '../components/SessionSidebar.vue'
import ChatComposer from '../components/ChatComposer.vue'
import ChatEmpty from '../components/ChatEmpty.vue'
import ChatMessage from '../components/ChatMessage.vue'
import ContextStrip from '../components/ContextStrip.vue'
import KnowledgeStrip from '../components/KnowledgeStrip.vue'

/**
 * AI 助手页：参考 DeepSeek / ChatGPT 网页版的双栏聊天布局
 * 同时被 /assistant、/admin/assistant 与 /teacher/assistant 复用
 * 管理员文档管理能力通过顶栏紧凑按钮提供；chatOnly 为 true 时强制仅对话
 */
const props = withDefaults(defineProps<{ chatOnly?: boolean }>(), { chatOnly: false })

const sidebarCollapsed = ref(false)

const {
  isAdmin, query, messages, streaming, slotChips,
  sessions, currentSessionId,
  documents, documentsVisible, uploading, uploadVisibility,
  pendingIndex, chatBodyRef, canFeedback,
  onSwitchSession, startNewSession, formatSessionDate, resetContext,
  askQuestion, reply, onBodyScroll, recordFeedback, stopUserStream,
  refreshDocuments, deleteDocument, statusType, statusLabel, uploadFile,
} = useQaPortal(props.chatOnly)

const lastAssistantIndex = computed(() => {
  for (let i = messages.value.length - 1; i >= 0; i--) {
    if (messages.value[i].role === 'assistant') return i
  }
  return -1
})

const currentTitle = computed(() => {
  if (!currentSessionId.value) return '新对话'
  const found = sessions.value.find(s => s.id === currentSessionId.value)
  return found?.title || '历史对话'
})

function askSuggestion(question: string) {
  if (streaming.value) return
  query.value = question
  askQuestion()
}

async function onPickFiles(files: FileList) {
  for (const file of Array.from(files)) {
    await uploadFile(file)
  }
}

function onDeleteDocument(doc: DocumentItem) {
  void deleteDocument(doc)
}
</script>

<style scoped lang="scss">
.qa-portal {
  display: flex;
  height: calc(100vh - 178px);
  min-height: 580px;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: #ffffff;
  box-shadow: 0 4px 20px -12px rgba(15, 45, 80, 0.12);
  overflow: hidden;
}

.qa-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  background: #ffffff;
}

.qa-topbar {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  min-height: 54px;
  padding: 8px 20px;
  border-bottom: 1px solid #f0f2f5;
  background: #ffffff;
}

.qa-topbar__left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.topbar-icon-btn {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #64748b;
  cursor: pointer;
}

.topbar-icon-btn:hover {
  background: #f1f5f9;
  color: #005bac;
}

.qa-topbar__title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 14px;
  font-weight: 600;
  color: #1f2937;
}

.qa-topbar__right {
  flex-shrink: 0;
}

.qa-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  background: #ffffff;
}

.qa-body.is-empty {
  display: flex;
  flex-direction: column;
}

.qa-thread {
  max-width: 800px;
  width: 100%;
  margin: 0 auto;
  padding: 24px 24px 12px;
  display: flex;
  flex-direction: column;
  gap: 26px;
}

.qa-thread.is-empty {
  flex: 1;
  padding-top: 12px;
  padding-bottom: 12px;
}

@media (max-width: 860px) {
  .qa-portal {
    height: calc(100vh - 150px);
  }

  .qa-thread {
    padding: 18px 16px 10px;
  }
}
</style>
