<template>
  <aside class="session-sidebar">
    <div class="session-sidebar__brand">
      <span class="brand-mark"><el-icon :size="16"><MagicStick /></el-icon></span>
      <span class="brand-text">
        <strong>智汇校园 AI</strong>
        <small>知识增强智能助手</small>
      </span>
    </div>

    <div class="session-sidebar__top">
      <button
        type="button"
        class="new-chat-btn"
        :disabled="props.streaming"
        @click="emit('new')"
      >
        <el-icon :size="16"><Plus /></el-icon>
        <span>新对话</span>
      </button>
    </div>

    <div class="session-sidebar__label">历史对话</div>

    <div class="session-list">
      <button
        v-for="s in props.sessions"
        :key="s.id"
        type="button"
        class="session-item"
        :class="{ 'is-active': s.id === props.currentSessionId }"
        :title="s.title"
        @click="emit('switch', s.id)"
        @contextmenu.prevent="openMenu($event, s.id)"
      >
        <span class="session-item__title">{{ s.title || '未命名对话' }}</span>
        <span class="session-item__time">{{ props.formatSessionDate(s.updatedAt) }}</span>
        <span
          class="session-item__more"
          title="更多操作"
          @click.stop="openMenu($event, s.id)"
        >
          <el-icon :size="14"><MoreFilled /></el-icon>
        </span>
      </button>
      <p v-if="!props.sessions.length" class="session-empty">暂无历史对话</p>
    </div>

    <div class="session-sidebar__foot">
      <el-icon :size="14"><MagicStick /></el-icon>
      <span>基于知识库与实时预约数据</span>
    </div>

    <Teleport to="body">
      <div
        v-if="menu"
        class="session-menu"
        :style="{ left: `${menu.x}px`, top: `${menu.y}px` }"
        @click.stop
      >
        <button type="button" class="session-menu__item" @click="chooseOpen">
          <el-icon :size="14"><ChatLineRound /></el-icon>
          <span>打开对话</span>
        </button>
        <button type="button" class="session-menu__item is-danger" @click="chooseDelete">
          <el-icon :size="14"><Delete /></el-icon>
          <span>删除对话</span>
        </button>
      </div>
    </Teleport>
  </aside>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { Plus, MagicStick, MoreFilled, ChatLineRound, Delete } from '@element-plus/icons-vue'
import type { SessionMeta } from '../composables'

const props = defineProps<{
  sessions: SessionMeta[]
  currentSessionId: string
  formatSessionDate: (value: string) => string
  streaming: boolean
}>()

const emit = defineEmits<{
  (e: 'switch', id: string): void
  (e: 'delete', id: string): void
  (e: 'new'): void
}>()

const menu = ref<{ id: string; x: number; y: number } | null>(null)

function openMenu(event: MouseEvent, id: string) {
  const width = 148
  const height = 82
  menu.value = {
    id,
    x: Math.max(8, Math.min(event.clientX, window.innerWidth - width - 8)),
    y: Math.max(8, Math.min(event.clientY, window.innerHeight - height - 8)),
  }
}

function closeMenu() {
  menu.value = null
}

function chooseOpen() {
  const id = menu.value?.id
  closeMenu()
  if (id) emit('switch', id)
}

function chooseDelete() {
  const id = menu.value?.id
  closeMenu()
  if (id) emit('delete', id)
}

function onEscape(event: KeyboardEvent) {
  if (event.key === 'Escape') closeMenu()
}

onMounted(() => {
  document.addEventListener('click', closeMenu)
  document.addEventListener('keydown', onEscape)
  window.addEventListener('resize', closeMenu)
  window.addEventListener('scroll', closeMenu, true)
})

onUnmounted(() => {
  document.removeEventListener('click', closeMenu)
  document.removeEventListener('keydown', onEscape)
  window.removeEventListener('resize', closeMenu)
  window.removeEventListener('scroll', closeMenu, true)
})
</script>

<style scoped>
.session-sidebar {
  display: flex;
  flex-direction: column;
  width: 248px;
  flex-shrink: 0;
  border-right: 1px solid var(--line);
  background: #f7f9fc;
}

.session-sidebar__brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 16px 16px 14px;
  border-bottom: 1px solid #edf0f4;
}

.brand-mark {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  flex-shrink: 0;
  border-radius: 9px;
  background: linear-gradient(135deg, #005bac 0%, #2b82d9 100%);
  color: #ffffff;
  box-shadow: 0 4px 10px -4px rgba(0, 91, 172, 0.45);
}

.brand-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.brand-text strong {
  font-size: 14px;
  font-weight: 600;
  color: #1f2937;
}

.brand-text small {
  font-size: 11px;
  color: #8a94a6;
}

.session-sidebar__top {
  padding: 14px 14px 8px;
}

.new-chat-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: 100%;
  height: 38px;
  border: 1px solid #cfe2f5;
  border-radius: 8px;
  background: #eef5fc;
  color: #005bac;
  font-family: var(--font-sans);
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  transition: background-color 0.16s ease, border-color 0.16s ease;
}

.new-chat-btn:hover:not(:disabled) {
  background: #e0eefb;
  border-color: #a8cdf0;
}

.new-chat-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.session-sidebar__label {
  padding: 8px 18px 8px;
  font-size: 11.5px;
  color: #98a2b3;
}

.session-list {
  flex: 1;
  overflow-y: auto;
  padding: 0 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.session-item {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  width: 100%;
  padding: 9px 12px;
  border: 0;
  border-radius: 7px;
  background: transparent;
  font-family: var(--font-sans);
  text-align: left;
  cursor: pointer;
  transition: background-color 0.14s ease;
}

.session-item:hover {
  background: #edf1f7;
}

.session-item.is-active {
  background: #e4eefb;
}

.session-item.is-active::before {
  content: "";
  position: absolute;
  left: 0;
  top: 9px;
  bottom: 9px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: #005bac;
}

.session-item__title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  color: #1f2937;
}

.session-item.is-active .session-item__title {
  color: #005bac;
  font-weight: 500;
}

.session-item__time {
  flex-shrink: 0;
  font-size: 11px;
  color: #98a2b3;
}

.session-item__more {
  display: grid;
  place-items: center;
  width: 20px;
  height: 20px;
  flex-shrink: 0;
  margin-right: -4px;
  border-radius: 4px;
  color: #8a94a6;
  opacity: 0;
  transition: opacity 0.14s ease, background-color 0.14s ease;
}

.session-item:hover .session-item__more,
.session-item.is-active .session-item__more,
.session-item__more:focus-within {
  opacity: 1;
}

.session-item__more:hover {
  background: #dbe7f5;
  color: #005bac;
}

.session-empty {
  margin: 24px 0;
  text-align: center;
  font-size: 12px;
  color: #a0a8b8;
}

.session-sidebar__foot {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 12px 16px;
  border-top: 1px solid var(--line);
  font-size: 11.5px;
  color: #8a94a6;
}

/* 菜单 Teleport 到 body，避免被侧栏 overflow 与弹窗容器裁剪 */
.session-menu {
  position: fixed;
  z-index: 3000;
  width: 140px;
  padding: 5px;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  background: #ffffff;
  box-shadow: 0 8px 24px rgba(15, 45, 80, 0.14);
}

.session-menu__item {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  height: 32px;
  padding: 0 10px;
  border: 0;
  border-radius: 5px;
  background: transparent;
  color: #334155;
  font-family: var(--font-sans);
  font-size: 12.5px;
  text-align: left;
  cursor: pointer;
}

.session-menu__item:hover {
  background: #f1f5f9;
  color: #005bac;
}

.session-menu__item.is-danger {
  color: #d93025;
}

.session-menu__item.is-danger:hover {
  background: #fef2f2;
  color: #c9362b;
}
</style>
