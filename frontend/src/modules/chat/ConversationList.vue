<template>
  <div class="wecom-workspace">
    <aside class="conv-side">
      <div class="conv-side__top">
        <div class="conv-side__title-row">
          <h1>消息</h1>
          <button
            type="button"
            class="icon-btn"
            title="发起新的教师咨询"
            @click="router.push('/services?category=teacher')"
          >
            <el-icon :size="18"><Plus /></el-icon>
          </button>
        </div>
        <el-input
          v-model="keyword"
          class="conv-search"
          size="small"
          placeholder="搜索"
          clearable
          :prefix-icon="Search"
        />
        <div class="conv-tabs">
          <button
            type="button"
            class="conv-tab"
            :class="{ 'is-active': filter === 'all' }"
            @click="filter = 'all'"
          >
            全部
          </button>
          <button
            type="button"
            class="conv-tab"
            :class="{ 'is-active': filter === 'unread' }"
            @click="filter = 'unread'"
          >
            未读
            <span v-if="unreadTotal" class="conv-tab__count">{{ unreadTotal > 99 ? '99+' : unreadTotal }}</span>
          </button>
        </div>
      </div>

      <div
        v-loading="loading"
        class="conv-items"
      >
        <template v-if="filteredList.length">
          <button
            v-for="c in filteredList"
            :key="c.id"
            type="button"
            class="conv-item"
            :class="{ 'is-active': activeId === c.id }"
            @click="selectConversation(c)"
          >
            <span class="conv-avatar" :class="c.peerRole === 'teacher' ? 'is-teacher' : 'is-student'">
              {{ avatarText(c.peerName, c.peerRole) }}
            </span>
            <span class="conv-item__main">
              <span class="conv-item__row1">
                <strong>{{ c.peerName || '未知用户' }}</strong>
                <time>{{ fmtListTime(c.lastTime) }}</time>
              </span>
              <span class="conv-item__row2">
                <span class="conv-item__preview">{{ c.lastMessage || '开始新的咨询对话' }}</span>
                <span v-if="c.unreadCount > 0" class="unread-pill">{{ c.unreadCount > 99 ? '99+' : c.unreadCount }}</span>
              </span>
            </span>
          </button>
        </template>

        <div v-else-if="!loading" class="conv-empty">
          <template v-if="keyword.trim()">
            <p>没有匹配的会话</p>
          </template>
          <template v-else-if="filter === 'unread'">
            <p>暂无未读消息</p>
          </template>
          <template v-else>
            <p>暂无咨询会话</p>
            <el-button type="primary" size="small" plain @click="router.push('/services?category=teacher')">
              去找咨询老师
            </el-button>
          </template>
        </div>
      </div>

      <div class="conv-side__foot">
        <span class="conv-side__dot" />仅「教师咨询」开放师生在线沟通
      </div>
    </aside>

    <section class="chat-stage">
      <ChatThread
        v-if="activeConversation"
        :key="activeConversation.id"
        :conversation-id="activeConversation.id"
        :peer-name="activeConversation.peerName"
        :peer-role="activeConversation.peerRole"
        @read="onConversationRead"
      />
      <div v-else class="chat-placeholder">
        <div class="chat-placeholder__icon">
          <el-icon :size="44"><ChatDotRound /></el-icon>
        </div>
        <p>选择一个会话开始咨询</p>
        <span>在左侧选择老师或学生，或直接前往教师咨询发起新会话</span>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Plus, Search, ChatDotRound } from '@element-plus/icons-vue'
import { fetchChatConversations, refreshChatUnread, type ChatConversation } from '@/common/consultChat'
import { pollDelay } from '@/common/utils/pollBackoff'
import { countUnreadConversations, filterConversations } from './conversationFilter'
import ChatThread from './ChatThread.vue'

const route = useRoute()
const router = useRouter()

const list = ref<ChatConversation[]>([])
const loading = ref(false)
const keyword = ref('')
const filter = ref<'all' | 'unread'>('all')
let listTimer: number | undefined
let listFailures = 0
let disposed = false

const activeId = computed(() => Number(route.params.id) || null)
const activeConversation = computed(() => list.value.find(c => c.id === activeId.value) || null)
const unreadTotal = computed(() => countUnreadConversations(list.value))
const filteredList = computed(() => filterConversations(list.value, keyword.value, filter.value))

function threadRoute(id: number) {
  return route.path.startsWith('/teacher') ? `/teacher/messages/${id}` : `/chat/${id}`
}

function selectConversation(c: ChatConversation) {
  router.push({ path: threadRoute(c.id), query: c.peerName ? { name: c.peerName } : {} })
}

function avatarText(name?: string, role?: string) {
  if (name) return name.trim().slice(0, 1)
  return role === 'teacher' ? '师' : '生'
}

function fmtListTime(t?: string | null) {
  if (!t) return ''
  const d = new Date(t.includes('T') ? t : t.replace(' ', 'T'))
  if (Number.isNaN(d.getTime())) return ''
  const now = new Date()
  const hh = `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
  if (d.toDateString() === now.toDateString()) return hh
  const yesterday = new Date(now.getFullYear(), now.getMonth(), now.getDate() - 1)
  if (d.toDateString() === yesterday.toDateString()) return '昨天'
  return `${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

async function load(silent = false) {
  if (!silent) loading.value = true
  try {
    list.value = await fetchChatConversations()
    listFailures = 0
    // 未指定会话时自动打开最近一个会话（企业微信式进入即见聊天）
    if (!activeId.value && list.value.length) {
      router.replace({ path: threadRoute(list.value[0].id), query: route.query })
    }
  } catch (error: unknown) {
    listFailures += 1
    const err = error as { message?: string }
    if (!(err as { isAxiosError?: boolean })?.isAxiosError && err.message) console.error(err.message)
  } finally {
    loading.value = false
  }
}

/** 后台静默刷新列表摘要，连续失败时退避至最多 60s，减少注册中心抖动期请求风暴 */
function scheduleListPoll() {
  if (disposed) return
  listTimer = window.setTimeout(async () => {
    await load(true)
    scheduleListPoll()
  }, pollDelay(10000, 60000, listFailures))
}

function onConversationRead(id?: number | null) {
  if (!id) return
  const target = list.value.find(c => c.id === id)
  if (target) target.unreadCount = 0
  refreshChatUnread()
}

onMounted(async () => {
  await load()
  if (disposed) return
  refreshChatUnread()
  scheduleListPoll()
})

onUnmounted(() => {
  disposed = true
  if (listTimer) window.clearTimeout(listTimer)
})
</script>

<style scoped lang="scss">
/* 配色复用 global.css 的 --wecom-* 变量，对齐企业微信官方色值表 */
.wecom-workspace {
  display: flex;
  height: calc(100vh - 178px);
  min-height: 520px;
  border: 1px solid var(--wecom-line);
  border-radius: 6px;
  background: var(--wecom-side-bg);
  overflow: hidden;
}

.conv-side {
  display: flex;
  flex-direction: column;
  width: 280px;
  flex-shrink: 0;
  border-right: 1px solid var(--wecom-line);
  background: var(--wecom-side-bg);
}

.conv-side__top {
  padding: 16px 14px 0;
}

.conv-side__title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.conv-side__title-row h1 {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
  color: var(--wecom-text);
}

.icon-btn {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border: 0;
  border-radius: 4px;
  background: transparent;
  color: #4e5969;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.icon-btn:hover {
  background: var(--wecom-line);
  color: var(--wecom-blue);
}

.conv-search :deep(.el-input__wrapper) {
  height: 30px;
  padding: 0 10px;
  border: 0;
  border-radius: 5px;
  background: var(--wecom-chat-bg);
  box-shadow: none;
}

.conv-search :deep(.el-input__inner) {
  font-size: 12.5px;
  color: var(--wecom-text);
}

.conv-search :deep(.el-input__inner::placeholder) {
  color: var(--wecom-placeholder);
}

.conv-tabs {
  display: flex;
  align-items: center;
  gap: 18px;
  margin-top: 12px;
  border-bottom: 1px solid var(--wecom-line);
}

.conv-tab {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 0 2px 9px;
  border: 0;
  background: transparent;
  color: var(--wecom-tab);
  font-family: var(--font-sans);
  font-size: 12.5px;
  cursor: pointer;
}

.conv-tab:hover {
  color: var(--wecom-blue);
}

.conv-tab.is-active {
  color: var(--wecom-blue);
  font-weight: 600;
}

.conv-tab.is-active::after {
  content: "";
  position: absolute;
  left: 0;
  right: 0;
  bottom: -1px;
  height: 2px;
  border-radius: 2px;
  background: var(--wecom-blue);
}

.conv-tab__count {
  padding: 0 5px;
  border-radius: 9px;
  background: var(--wecom-red);
  color: #ffffff;
  font-size: 10px;
  line-height: 16px;
}

.conv-items {
  flex: 1;
  overflow-y: auto;
  padding: 4px 0;
}

.conv-item {
  display: flex;
  align-items: center;
  gap: 11px;
  width: 100%;
  padding: 11px 14px;
  border: 0;
  background: transparent;
  font-family: var(--font-sans);
  text-align: left;
  cursor: pointer;
  transition: background-color 0.14s ease;
}

.conv-item:hover {
  background: var(--wecom-hover);
}

.conv-item.is-active {
  background: var(--wecom-active);
}

.conv-avatar {
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  flex-shrink: 0;
  border-radius: 5px;
  font-size: 15px;
  font-weight: 600;
}

.conv-avatar.is-teacher {
  background: var(--wecom-teacher-bg);
  color: var(--wecom-blue);
}

.conv-avatar.is-student {
  background: var(--wecom-student-bg);
  color: var(--wecom-green);
}

.conv-item__main {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 6px;
}

.conv-item__row1 {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.conv-item__row1 strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13.5px;
  font-weight: 500;
  color: var(--wecom-text);
}

.conv-item__row1 time {
  flex-shrink: 0;
  font-size: 11px;
  color: var(--wecom-time);
}

.conv-item__row2 {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.conv-item__preview {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: var(--wecom-muted);
}

.unread-pill {
  min-width: 17px;
  height: 17px;
  padding: 0 5px;
  flex-shrink: 0;
  border-radius: 9px;
  background: var(--wecom-red);
  color: #ffffff;
  font-size: 10.5px;
  font-weight: 500;
  line-height: 17px;
  text-align: center;
}

.conv-empty {
  padding: 40px 16px;
  text-align: center;
  color: var(--wecom-muted);
  font-size: 12.5px;
}

.conv-empty p {
  margin: 0 0 12px;
}

.conv-side__foot {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 10px 14px;
  border-top: 1px solid var(--wecom-line);
  font-size: 11px;
  color: var(--wecom-muted);
}

.conv-side__dot {
  width: 6px;
  height: 6px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--wecom-green);
}

.chat-stage {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  background: var(--wecom-chat-bg);
}

.chat-placeholder {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: var(--wecom-muted);
}

.chat-placeholder__icon {
  display: grid;
  place-items: center;
  width: 72px;
  height: 72px;
  margin-bottom: 16px;
  border-radius: 16px;
  background: #e0e3e8;
  color: #a8b0bc;
}

.chat-placeholder p {
  margin: 0 0 6px;
  font-size: 14px;
  color: var(--wecom-tab);
}

.chat-placeholder span {
  font-size: 12px;
}

@media (max-width: 860px) {
  .wecom-workspace {
    height: calc(100vh - 160px);
  }

  .conv-side {
    width: 240px;
  }
}
</style>
