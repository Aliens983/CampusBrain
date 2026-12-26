<template>
  <div class="chat-msg" :class="props.message.role">
    <!-- 用户消息：ChatGPT / DeepSeek 式右侧浅蓝圆角气泡，无头像 -->
    <template v-if="props.message.role === 'user'">
      <div class="user-bubble">{{ props.message.content }}</div>
    </template>

    <!-- AI 消息：品牌头像 + 裸排版 Markdown 正文 + 操作工具条 -->
    <template v-else>
      <div class="ai-avatar">
        <el-icon :size="18"><MagicStick /></el-icon>
      </div>
      <div class="ai-body">
        <div class="ai-content">
          <div
            v-if="props.message.content"
            class="chat-msg__text md-body"
            v-html="renderedContent"
          />
          <div v-else-if="props.streaming" class="typing-indicator">
            <span class="dot" /><span class="dot" /><span class="dot" />
            <span class="typing-text">正在思考并查询…</span>
          </div>

          <div v-if="props.message.citations?.length" class="chat-msg__citations">
            <span class="citations-label">参考来源</span>
            <span
              v-for="(citation, index) in props.message.citations"
              :key="citation.chunkId || citation.documentId + '-' + index"
              class="citation-chip"
              :title="citation.snippet || citation.documentTitle || ''"
            >
              [{{ index + 1 }}] {{ citation.documentTitle || '未命名文档' }}
            </span>
          </div>

          <div v-if="props.message.action" class="action-badge">
            <span class="action-badge__dot" />{{ props.message.action.message }}
          </div>

          <div v-if="props.message.confirm && props.active" class="confirm-card">
            <div class="confirm-card__head">
              <span class="confirm-card__title">
                {{ props.message.confirm.action === 'CANCEL' ? '取消确认' : '预约确认' }}
              </span>
              <el-tag size="small" :type="props.message.confirm.needAudit ? 'warning' : 'success'" effect="light">
                {{
                  props.message.confirm.action === 'CANCEL'
                    ? '取消后不可恢复'
                    : (props.message.confirm.needAudit ? '提交后需审核' : '提交后即时通过')
                }}
              </el-tag>
            </div>
            <div class="confirm-card__summary">{{ props.message.confirm.summary }}</div>
            <div class="confirm-card__actions">
              <el-button
                size="small"
                type="primary"
                :disabled="props.streaming"
                @click="emit('reply', '确认')"
              >
                {{ props.message.confirm.action === 'CANCEL' ? '确认取消' : '确认预约' }}
              </el-button>
              <el-button size="small" :disabled="props.streaming" @click="emit('reply', '取消')">
                再想想
              </el-button>
            </div>
          </div>
        </div>

        <div v-if="props.message.content && !props.streaming" class="msg-toolbar">
          <button
            type="button"
            class="tool-btn"
            :title="copied ? '已复制' : '复制内容'"
            @click="copyContent"
          >
            <el-icon :size="14"><Check v-if="copied" /><CopyDocument v-else /></el-icon>
            <span>{{ copied ? '已复制' : '复制' }}</span>
          </button>
          <template v-if="props.canFeedback">
            <button
              type="button"
              class="tool-btn"
              :class="{ 'is-active': voted === 'like' }"
              title="回答有帮助"
              :disabled="props.streaming"
              @click="vote('like')"
            >
              <el-icon :size="14"><CircleCheck /></el-icon>
              <span>有帮助</span>
            </button>
            <button
              type="button"
              class="tool-btn"
              :class="{ 'is-active': voted === 'dislike' }"
              title="回答不准确"
              :disabled="props.streaming"
              @click="vote('dislike')"
            >
              <el-icon :size="14"><CircleClose /></el-icon>
              <span>不准确</span>
            </button>
          </template>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { MagicStick, CopyDocument, Check, CircleCheck, CircleClose } from '@element-plus/icons-vue'
import type { ChatMsg } from '../composables'
import { renderMarkdown } from '../utils/markdown'

const props = withDefaults(defineProps<{
  message: ChatMsg
  streaming: boolean
  active: boolean
  canFeedback?: boolean
}>(), { canFeedback: false })

const emit = defineEmits<{
  (e: 'reply', text: string): void
  (e: 'feedback', type: 'like' | 'dislike'): void
}>()

const renderedContent = computed(() =>
  props.message.role === 'assistant' ? renderMarkdown(props.message.content) : '',
)

const copied = ref(false)
const voted = ref<'like' | 'dislike' | null>(null)
let copyTimer: number | undefined

async function copyContent() {
  try {
    await navigator.clipboard.writeText(props.message.content)
    copied.value = true
    if (copyTimer) window.clearTimeout(copyTimer)
    copyTimer = window.setTimeout(() => { copied.value = false }, 1800)
  } catch {
    ElMessage.warning('复制失败，请手动选择文本复制')
  }
}

function vote(type: 'like' | 'dislike') {
  voted.value = type
  emit('feedback', type)
}
</script>

<style scoped>
.chat-msg {
  width: 100%;
}

.chat-msg.user {
  display: flex;
  justify-content: flex-end;
}

.user-bubble {
  max-width: 72%;
  padding: 10px 16px;
  border: 1px solid #d9e9fa;
  border-radius: 16px 16px 4px 16px;
  background: #eaf3fd;
  color: #1f2937;
  font-size: 14.5px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}

.chat-msg.assistant {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.ai-avatar {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  flex-shrink: 0;
  margin-top: 2px;
  border-radius: 50%;
  background: linear-gradient(135deg, #005bac 0%, #2b82d9 100%);
  color: #ffffff;
  box-shadow: 0 3px 8px -3px rgba(0, 91, 172, 0.45);
}

.ai-body {
  flex: 1;
  min-width: 0;
}

.ai-content {
  font-size: 14.5px;
  line-height: 1.78;
  color: #1f2937;
}

.typing-indicator {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 0;
  color: #64748b;
  font-size: 13px;
}

.typing-indicator .dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #005bac;
  animation: pulse 1.2s infinite ease-in-out;
}

.typing-indicator .dot:nth-child(2) { animation-delay: 0.2s; }
.typing-indicator .dot:nth-child(3) { animation-delay: 0.4s; }
.typing-indicator .typing-text { margin-left: 6px; }

@keyframes pulse {
  0%, 80%, 100% { opacity: 0.3; transform: scale(0.85); }
  40% { opacity: 1; transform: scale(1); }
}

.chat-msg__citations {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px dashed #e5e7eb;
}

.citations-label {
  color: #64748b;
  font-size: 12px;
}

.citation-chip {
  padding: 2px 9px;
  border-radius: 6px;
  background: #f4f7fb;
  border: 1px solid #e5ebf3;
  color: #475569;
  font-size: 12px;
  line-height: 1.6;
}

.action-badge {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  margin-top: 12px;
  padding: 8px 12px;
  border: 1px solid #bed8c6;
  border-radius: 8px;
  background: #edf6f0;
  color: var(--success-500);
  font-size: 13px;
  font-weight: 500;
}

.action-badge__dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--success-500);
}

.confirm-card {
  max-width: 580px;
  margin-top: 14px;
  padding: 14px 18px;
  border: 1px solid #d5e6f8;
  border-left: 3px solid #005bac;
  border-radius: 10px;
  background: #f7fbff;
  box-shadow: 0 4px 16px -12px rgba(0, 91, 172, 0.22);
}

.confirm-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 10px;
}

.confirm-card__title {
  font-family: var(--font-sans);
  font-size: 14.5px;
  font-weight: 600;
  color: #1f2937;
}

.confirm-card__summary {
  color: #334155;
  font-size: 13.5px;
  line-height: 1.75;
  white-space: pre-wrap;
  word-break: break-word;
}

.confirm-card__actions {
  display: flex;
  gap: 10px;
  margin-top: 12px;
}

.msg-toolbar {
  display: flex;
  align-items: center;
  gap: 2px;
  margin-top: 6px;
}

.tool-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 28px;
  padding: 0 8px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #8a94a6;
  font-family: var(--font-sans);
  font-size: 12px;
  cursor: pointer;
  transition: background-color 0.14s ease, color 0.14s ease;
}

.tool-btn:hover {
  background: #f1f5f9;
  color: #005bac;
}

.tool-btn.is-active {
  color: #005bac;
  background: #eef5fc;
}

.md-body {
  white-space: normal;
  word-break: break-word;
  line-height: 1.78;
}

.md-body :deep(p) { margin: 0 0 10px; }
.md-body :deep(p:last-child) { margin-bottom: 0; }
.md-body :deep(strong) { color: #111827; font-weight: 600; }
.md-body :deep(ul),
.md-body :deep(ol) { margin: 6px 0 12px; padding-left: 24px; }
.md-body :deep(li) { margin: 4px 0; }
.md-body :deep(li::marker) { color: #005bac; }

.md-body :deep(h1),
.md-body :deep(h2),
.md-body :deep(h3),
.md-body :deep(h4) {
  margin: 16px 0 8px;
  line-height: 1.4;
  color: #111827;
  font-family: var(--font-sans);
  font-weight: 600;
}

.md-body :deep(h1) { font-size: 19px; }
.md-body :deep(h2) { font-size: 17px; }
.md-body :deep(h3),
.md-body :deep(h4) { font-size: 15.5px; }

.md-body :deep(a) { color: #005bac; text-decoration: underline; }

.md-body :deep(blockquote) {
  margin: 10px 0;
  padding: 8px 14px;
  border-left: 3px solid #005bac;
  border-radius: 0 6px 6px 0;
  background: #f4f8fd;
  color: #475569;
}

.md-body :deep(code) {
  padding: 2px 5px;
  border-radius: 4px;
  background: #f1f5f9;
  color: #0f172a;
  font-family: 'SFMono-Regular', Consolas, 'Liberation Mono', Menlo, monospace;
  font-size: 13px;
}

.md-body :deep(pre) {
  margin: 10px 0;
  padding: 12px 14px;
  overflow-x: auto;
  border-radius: 8px;
  background: #1e293b;
}

.md-body :deep(pre code) {
  padding: 0;
  background: transparent;
  color: #e2e8f0;
}

.md-body :deep(table) {
  display: block;
  max-width: 100%;
  margin: 10px 0;
  overflow-x: auto;
  border-collapse: collapse;
  font-size: 13px;
}

.md-body :deep(th),
.md-body :deep(td) {
  padding: 7px 12px;
  border: 1px solid #e2e8f0;
  text-align: left;
}

.md-body :deep(th) { background: #f8fafc; font-weight: 600; }

.md-body :deep(hr) { margin: 14px 0; border: none; border-top: 1px solid #e5e7eb; }

@media (max-width: 720px) {
  .user-bubble { max-width: 86%; }
}
</style>
