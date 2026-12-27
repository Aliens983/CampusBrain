<template>
  <div class="chat-window">
    <header class="chat-titlebar">
      <div class="chat-titlebar__left">
        <strong>{{ peerName || '咨询沟通' }}</strong>
        <span v-if="peerRole" class="role-tag" :class="peerRole === 'teacher' ? 'is-teacher' : 'is-student'">
          {{ peerRole === 'teacher' ? '咨询教师' : '学生' }}
        </span>
      </div>
      <span class="chat-titlebar__hint">留言沟通 · 实时接收</span>
    </header>

    <div ref="bodyRef" class="chat-messages">
      <el-empty
        v-if="!loading && messages.length === 0"
        description="还没有聊天记录，在下方发送第一条消息吧"
        :image-size="72"
      />
      <template v-for="(m, idx) in messages" :key="m.id">
        <div v-if="shouldShowTime(m, idx)" class="time-divider">{{ fmtDividerTime(m.createdAt) }}</div>
        <div class="msg-row" :class="{ 'is-mine': m.isMine }">
          <span class="msg-avatar" :class="[m.isMine ? 'mine' : 'peer', peerRole === 'student' && !m.isMine ? 'student' : '']">
            {{ m.isMine ? myAvatarText : peerAvatarText }}
          </span>
          <div class="bubble" :class="{ mine: m.isMine }">
            <p>{{ m.content }}</p>
          </div>
        </div>
      </template>
      <div v-if="loading" class="thread-loading" v-loading="true" />
    </div>

    <footer class="chat-composer">
      <div class="composer-tools">
        <el-popover placement="top-start" :width="252" trigger="click">
          <template #reference>
            <button type="button" class="tool-trigger" title="插入表情">
              <span class="emoji-face">😊</span>
              <span>表情</span>
            </button>
          </template>
          <div class="emoji-grid">
            <button
              v-for="e in emojis"
              :key="e"
              type="button"
              @click="insertEmoji(e)"
            >
              {{ e }}
            </button>
          </div>
        </el-popover>
        <span class="composer-tools__hint">Enter 发送，Shift+Enter 换行</span>
      </div>
      <div class="composer-body">
        <el-input
          ref="inputRef"
          v-model="text"
          type="textarea"
          :autosize="{ minRows: 3, maxRows: 6 }"
          resize="none"
          maxlength="2000"
          placeholder="输入消息…"
          @keydown.enter.exact.prevent="send"
          @keydown.alt.s.prevent="send"
        />
        <div class="composer-send">
          <el-button
            class="send-btn"
            :disabled="!text.trim() || sending"
            :loading="sending"
            @click="send"
          >
            发送(S)
          </el-button>
        </div>
      </div>
    </footer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, ref, nextTick, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/common/stores/user'
import { pollDelay } from '@/common/utils/pollBackoff'
import { mergeMessagesById } from './messageMerge'
import {
  fetchChatMessages,
  sendChatMessage,
  refreshChatUnread,
  type ChatMessage,
} from '@/common/consultChat'

const props = defineProps<{
  conversationId: number
  peerName?: string
  peerRole?: string
}>()

const emit = defineEmits<{
  (e: 'read', conversationId: number): void
}>()

const userStore = useUserStore()
const bodyRef = ref<HTMLElement | null>(null)
const inputRef = ref()
const messages = ref<ChatMessage[]>([])
const text = ref('')
const loading = ref(false)
const sending = ref(false)

const emojis = ['😊', '👍', '👌', '🙏', '😄', '🤔', '👋', '💪', '🌹', '🎉', '📚', '📅', '✅', '❤️', '🙌', '🙋']

const peerAvatarText = computed(() => (props.peerName ? props.peerName.trim().slice(0, 1) : '师'))
const myAvatarText = computed(() => {
  const name = userStore.userInfo?.username || '我'
  const first = name.trim().slice(0, 1)
  return /[a-z]/i.test(first) ? first.toUpperCase() : first
})

let pollTimer: number | undefined
let pollFailures = 0
let disposed = false

onMounted(async () => {
  loading.value = true
  await loadInitial()
  if (disposed) return
  loading.value = false
  scrollBottom()
  schedulePoll()
  refreshChatUnread()
})

onUnmounted(() => {
  disposed = true
  if (pollTimer) window.clearTimeout(pollTimer)
})

async function loadInitial() {
  try {
    const rows = await fetchChatMessages(props.conversationId)
    if (disposed) return
    messages.value = mergeMessagesById([], rows)
    emit('read', props.conversationId)
  } catch (error: unknown) {
    if (disposed) return
    const err = error as { message?: string }
    ElMessage.error(err.message || '加载会话失败')
  }
}

async function poll() {
  if (disposed) return
  try {
    const last = messages.value[messages.value.length - 1]?.id
    const fresh = await fetchChatMessages(props.conversationId, last)
    if (disposed) return
    pollFailures = 0
    const merged = mergeMessagesById(messages.value, fresh)
    if (merged !== messages.value) {
      messages.value = merged
      scrollBottom()
      emit('read', props.conversationId)
      refreshChatUnread()
    }
  } catch {
    // 轮询失败静默并退避，避免服务抖动时持续打满请求
    pollFailures += 1
  }
}

/** 增量消息轮询，连续失败时按 3s → 6s → 12s → 24s 退避，成功后恢复 3s */
function schedulePoll() {
  if (disposed) return
  pollTimer = window.setTimeout(async () => {
    await poll()
    schedulePoll()
  }, pollDelay(3000, 24000, pollFailures))
}

async function send() {
  const content = text.value.trim()
  if (!content || sending.value) return
  sending.value = true
  try {
    const msg = await sendChatMessage(props.conversationId, content)
    if (disposed) return
    // 与轮询共用按 id 合并，无论接口响应与轮询谁先到达都只出现一次
    messages.value = mergeMessagesById(messages.value, [msg])
    text.value = ''
    scrollBottom()
    nextTick(() => inputRef.value?.focus())
  } catch (error: unknown) {
    if (disposed) return
    const err = error as { message?: string }
    ElMessage.error(err.message || '发送失败')
  } finally {
    sending.value = false
  }
}

function insertEmoji(emoji: string) {
  text.value += emoji
  nextTick(() => inputRef.value?.focus())
}

function scrollBottom() {
  nextTick(() => {
    const el = bodyRef.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

function parseTime(t?: string) {
  if (!t) return null
  const d = new Date(t.includes('T') ? t : t.replace(' ', 'T'))
  return Number.isNaN(d.getTime()) ? null : d
}

/** 微信/企业微信式：首条或距上一条超过 5 分钟才插入居中时间分隔 */
function shouldShowTime(m: ChatMessage, idx: number) {
  if (idx === 0) return true
  const cur = parseTime(m.createdAt)
  const prev = parseTime(messages.value[idx - 1]?.createdAt)
  if (!cur || !prev) return false
  return cur.getTime() - prev.getTime() > 5 * 60 * 1000
}

function fmtDividerTime(t?: string) {
  const d = parseTime(t)
  if (!d) return ''
  const hhmm = `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
  const today = new Date()
  if (d.toDateString() === today.toDateString()) return hhmm
  return `${d.getMonth() + 1}月${d.getDate()}日 ${hhmm}`
}
</script>

<style scoped lang="scss">
/* 配色复用 global.css 的 --wecom-* 变量，对齐企业微信官方色值表 */
.chat-window {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  background: var(--wecom-chat-bg);
}

.chat-titlebar {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 58px;
  padding: 0 22px;
  border-bottom: 1px solid var(--wecom-line);
  background: #ffffff;
}

.chat-titlebar__left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.chat-titlebar__left strong {
  font-size: 16px;
  font-weight: 600;
  color: var(--wecom-text);
}

.role-tag {
  padding: 2px 7px;
  border-radius: 3px;
  font-size: 11px;
}

.role-tag.is-teacher {
  background: var(--wecom-teacher-bg);
  color: var(--wecom-blue);
}

.role-tag.is-student {
  background: var(--wecom-student-bg);
  color: var(--wecom-green);
}

.chat-titlebar__hint {
  font-size: 12px;
  color: var(--wecom-muted);
}

.chat-messages {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 16px 26px 20px;
}

.time-divider {
  margin: 8px auto 16px;
  width: fit-content;
  color: var(--wecom-time);
  font-size: 11px;
  line-height: 1.5;
  user-select: none;
}

.msg-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 18px;
}

.msg-row.is-mine {
  flex-direction: row-reverse;
}

.msg-avatar {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  border-radius: 4px;
  font-size: 14px;
  font-weight: 600;
}

.msg-avatar.peer {
  background: var(--wecom-teacher-bg);
  color: var(--wecom-blue);
}

.msg-avatar.peer.student {
  background: var(--wecom-student-bg);
  color: var(--wecom-green);
}

.msg-avatar.mine {
  background: var(--wecom-blue-nav);
  color: #ffffff;
}

.bubble {
  position: relative;
  max-width: min(64%, 620px);
  padding: 9px 12px;
  border: 1px solid var(--wecom-line);
  border-radius: 4px;
  background: #ffffff;
  color: var(--wecom-text);
  font-size: 14px;
  line-height: 1.6;
}

/* 实心小三角尖角：双层描边会拼出空心「>」伪影，这里只用单层填充 */
.bubble::before {
  content: "";
  position: absolute;
  top: 12px;
  left: -6px;
  width: 0;
  height: 0;
  border-top: 5px solid transparent;
  border-bottom: 5px solid transparent;
  border-right: 6px solid #ffffff;
}

.bubble.mine {
  border-color: var(--wecom-self-border);
  background: var(--wecom-self-bubble);
  color: var(--wecom-text);
}

.bubble.mine::before {
  left: auto;
  right: -6px;
  border-right: 0;
  border-left: 6px solid var(--wecom-self-bubble);
}

.bubble p {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
}

.thread-loading {
  min-height: 40px;
}

.chat-composer {
  flex-shrink: 0;
  border-top: 1px solid var(--wecom-line);
  background: #ffffff;
}

.composer-tools {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 18px 0;
}

.tool-trigger {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 28px;
  padding: 0 7px;
  border: 0;
  border-radius: 4px;
  background: transparent;
  color: var(--wecom-tab);
  font-family: var(--font-sans);
  font-size: 12px;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.tool-trigger:hover {
  background: #f2f4f7;
  color: var(--wecom-blue);
}

.emoji-face {
  font-size: 17px;
  line-height: 1;
}

.composer-tools__hint {
  font-size: 11px;
  color: var(--wecom-time);
}

.emoji-grid {
  display: grid;
  grid-template-columns: repeat(6, 1fr);
  gap: 4px;
}

.emoji-grid button {
  height: 32px;
  border: 0;
  border-radius: 4px;
  background: transparent;
  font-size: 20px;
  cursor: pointer;
}

.emoji-grid button:hover {
  background: #eef3fa;
}

.composer-body {
  display: flex;
  align-items: flex-end;
  gap: 14px;
  padding: 2px 18px 14px;
}

.composer-body .el-textarea {
  flex: 1;
}

.composer-body :deep(.el-textarea__inner) {
  padding: 4px 0;
  border: 0;
  /* 覆盖 global.css 的 .el-textarea__inner:focus 内阴影，避免聚焦时出现双层框 */
  box-shadow: none !important;
  background: transparent;
  font-family: var(--font-sans);
  font-size: 14px;
  line-height: 1.6;
  color: var(--wecom-text);
}

.composer-body :deep(.el-textarea__inner::placeholder) {
  color: var(--wecom-placeholder);
}

.send-btn {
  min-width: 84px;
  height: 30px;
  border-color: var(--wecom-blue);
  background: var(--wecom-blue);
  color: #ffffff;
  font-size: 12.5px;
}

.send-btn:hover {
  background: #3d8bf2;
  border-color: #3d8bf2;
}
</style>
