<template>
  <div class="chat-window">
    <header class="chat-titlebar">
      <div class="chat-titlebar__left">
        <strong>{{ peerName || '咨询沟通' }}</strong>
        <span v-if="peerRole" class="role-tag" :class="peerRole === 'teacher' ? 'is-teacher' : 'is-student'">
          {{ peerRole === 'teacher' ? '咨询教师' : '学生' }}
        </span>
      </div>
      <span class="chat-titlebar__hint">在线留言 · 实时接收</span>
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
            <button type="button" class="emoji-trigger" title="插入表情">😊</button>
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
      </div>
      <div class="composer-body">
        <el-input
          ref="inputRef"
          v-model="text"
          type="textarea"
          :autosize="{ minRows: 2, maxRows: 5 }"
          resize="none"
          maxlength="2000"
          placeholder="输入消息…"
          @keydown.enter.exact.prevent="send"
        />
        <div class="composer-send">
          <span class="send-hint">Enter 发送</span>
          <el-button
            type="primary"
            class="send-btn"
            :disabled="!text.trim() || sending"
            :loading="sending"
            @click="send"
          >
            发送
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

let timer: number | undefined
let disposed = false

onMounted(async () => {
  loading.value = true
  await loadInitial()
  if (disposed) return
  loading.value = false
  scrollBottom()
  timer = window.setInterval(poll, 3000)
  refreshChatUnread()
})

onUnmounted(() => {
  disposed = true
  if (timer) window.clearInterval(timer)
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
    const merged = mergeMessagesById(messages.value, fresh)
    if (merged !== messages.value) {
      messages.value = merged
      scrollBottom()
      emit('read', props.conversationId)
      refreshChatUnread()
    }
  } catch {
    // 轮询失败静默，下轮再试
  }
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
.chat-window {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  background: #f3f5f8;
}

.chat-titlebar {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 56px;
  padding: 0 22px;
  border-bottom: 1px solid #e5e7eb;
  background: #ffffff;
}

.chat-titlebar__left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.chat-titlebar__left strong {
  font-size: 15.5px;
  font-weight: 600;
  color: #1f2329;
}

.role-tag {
  padding: 2px 8px;
  border-radius: 4px;
  font-size: 11px;
}

.role-tag.is-teacher {
  background: #e8f3ff;
  color: #1677ff;
}

.role-tag.is-student {
  background: #e6f7ee;
  color: #16a34a;
}

.chat-titlebar__hint {
  font-size: 12px;
  color: #9aa0a8;
}

.chat-messages {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 18px 24px 20px;
}

.time-divider {
  margin: 10px auto 16px;
  width: fit-content;
  padding: 2px 10px;
  border-radius: 10px;
  background: #e4e7ed;
  color: #6b7280;
  font-size: 11.5px;
  line-height: 1.6;
}

.msg-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 16px;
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
  border-radius: 6px;
  font-size: 14px;
  font-weight: 600;
}

.msg-avatar.peer {
  background: #e0edff;
  color: #1677ff;
}

.msg-avatar.peer.student {
  background: #e2f5ec;
  color: #16a34a;
}

.msg-avatar.mine {
  background: #0082ef;
  color: #ffffff;
}

.bubble {
  position: relative;
  max-width: min(66%, 620px);
  padding: 9px 13px;
  border-radius: 6px;
  background: #ffffff;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.04);
  color: #1f2329;
  font-size: 13.5px;
  line-height: 1.65;
}

.bubble::before {
  content: "";
  position: absolute;
  top: 12px;
  left: -5px;
  border-width: 5px 6px 5px 0;
  border-style: solid;
  border-color: transparent #ffffff transparent transparent;
}

.bubble.mine {
  background: #0082ef;
  color: #ffffff;
}

.bubble.mine::before {
  left: auto;
  right: -5px;
  border-width: 5px 0 5px 6px;
  border-color: transparent transparent transparent #0082ef;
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
  border-top: 1px solid #e5e7eb;
  background: #ffffff;
}

.composer-tools {
  display: flex;
  align-items: center;
  padding: 8px 16px 0;
}

.emoji-trigger {
  width: 30px;
  height: 28px;
  padding: 0;
  border: 0;
  border-radius: 4px;
  background: transparent;
  font-size: 20px;
  line-height: 1;
  cursor: pointer;
  transition: background-color 0.15s ease;
}

.emoji-trigger:hover {
  background: #f2f4f7;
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
  padding: 4px 18px 14px;
}

.composer-body .el-textarea {
  flex: 1;
}

.composer-body :deep(.el-textarea__inner) {
  padding: 4px 0;
  border: 0;
  box-shadow: none;
  background: transparent;
  font-family: var(--font-sans);
  font-size: 14px;
  line-height: 1.6;
  color: #1f2329;
}

.composer-send {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
}

.send-hint {
  font-size: 11px;
  color: #b0b6bf;
}

.send-btn {
  min-width: 82px;
  background: #0082ef;
  border-color: #0082ef;
}

.send-btn:hover {
  background: #1a90f2;
  border-color: #1a90f2;
}
</style>
