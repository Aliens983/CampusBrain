<template>
  <div class="wecom-workspace">
    <aside class="conv-side">
      <div class="conv-side__top">
        <div class="conv-side__title-row">
          <h1>咨询消息</h1>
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
          placeholder="搜索联系人或聊天内容"
          clearable
          :prefix-icon="Search"
        />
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
          <template v-else>
            <p>暂无咨询会话</p>
            <el-button type="primary" size="small" plain @click="router.push('/services?category=teacher')">
              去找咨询老师
            </el-button>
          </template>
        </div>
      </div>

      <div class="conv-side__foot">
        仅「教师咨询」业务开放师生在线沟通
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
import ChatThread from './ChatThread.vue'

const route = useRoute()
const router = useRouter()

const list = ref<ChatConversation[]>([])
const loading = ref(false)
const keyword = ref('')
let listTimer: number | undefined

const activeId = computed(() => Number(route.params.id) || null)
const activeConversation = computed(() => list.value.find(c => c.id === activeId.value) || null)

const filteredList = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return list.value
  return list.value.filter(c =>
    (c.peerName || '').toLowerCase().includes(kw) || (c.lastMessage || '').toLowerCase().includes(kw),
  )
})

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
    // 未指定会话时自动打开最近一个会话（企业微信式进入即见聊天）
    if (!activeId.value && list.value.length) {
      router.replace({ path: threadRoute(list.value[0].id), query: route.query })
    }
  } catch (error: unknown) {
    const err = error as { message?: string }
    if (!(err as { isAxiosError?: boolean })?.isAxiosError && err.message) console.error(err.message)
  } finally {
    loading.value = false
  }
}

function onConversationRead(id?: number | null) {
  if (!id) return
  const target = list.value.find(c => c.id === id)
  if (target) target.unreadCount = 0
  refreshChatUnread()
}

onMounted(async () => {
  await load()
  refreshChatUnread()
  // 后台静默刷新列表摘要与未读数，不闪 loading 也不改变当前选中
  listTimer = window.setInterval(() => load(true), 10000)
})

onUnmounted(() => {
  if (listTimer) window.clearInterval(listTimer)
})
</script>

<style scoped lang="scss">
.wecom-workspace {
  display: flex;
  height: calc(100vh - 178px);
  min-height: 520px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: #ffffff;
  box-shadow: var(--shadow-card);
  overflow: hidden;
}

.conv-side {
  display: flex;
  flex-direction: column;
  width: 292px;
  flex-shrink: 0;
  border-right: 1px solid #e5e7eb;
  background: #f7f8fa;
}

.conv-side__top {
  padding: 14px 14px 12px;
  border-bottom: 1px solid #eceef1;
}

.conv-side__title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.conv-side__title-row h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: #1f2329;
}

.icon-btn {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border: 1px solid #dfe3e8;
  border-radius: 6px;
  background: #ffffff;
  color: #4e5969;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.icon-btn:hover {
  background: #e8f2fe;
  color: #0082ef;
}

.conv-search :deep(.el-input__wrapper) {
  border-radius: 6px;
  background: #ffffff;
}

.conv-items {
  flex: 1;
  overflow-y: auto;
  padding: 6px 0;
}

.conv-item {
  display: flex;
  align-items: center;
  gap: 12px;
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
  background: #eef1f5;
}

.conv-item.is-active {
  background: #dcebfb;
}

.conv-avatar {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  flex-shrink: 0;
  border-radius: 7px;
  font-size: 16px;
  font-weight: 600;
}

.conv-avatar.is-teacher {
  background: #e0edff;
  color: #1677ff;
}

.conv-avatar.is-student {
  background: #e2f5ec;
  color: #16a34a;
}

.conv-item__main {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 5px;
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
  font-size: 14px;
  font-weight: 500;
  color: #1f2329;
}

.conv-item__row1 time {
  flex-shrink: 0;
  font-size: 11.5px;
  color: #8f959e;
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
  color: #8f959e;
}

.unread-pill {
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  flex-shrink: 0;
  border-radius: 9px;
  background: #f54a45;
  color: #ffffff;
  font-size: 11px;
  font-weight: 600;
  line-height: 18px;
  text-align: center;
}

.conv-empty {
  padding: 40px 16px;
  text-align: center;
  color: #8f959e;
  font-size: 13px;
}

.conv-empty p {
  margin: 0 0 12px;
}

.conv-side__foot {
  padding: 10px 14px;
  border-top: 1px solid #eceef1;
  font-size: 11px;
  color: #a0a6b1;
  text-align: center;
}

.chat-stage {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  background: #f3f5f8;
}

.chat-placeholder {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #a0a6b1;
}

.chat-placeholder__icon {
  display: grid;
  place-items: center;
  width: 84px;
  height: 84px;
  margin-bottom: 18px;
  border-radius: 20px;
  background: #e8ecf2;
  color: #b7bec9;
}

.chat-placeholder p {
  margin: 0 0 8px;
  font-size: 15px;
  color: #6b7280;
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
