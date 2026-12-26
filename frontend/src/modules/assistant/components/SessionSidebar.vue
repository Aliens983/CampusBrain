<template>
  <aside class="session-sidebar">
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
      >
        <span class="session-item__title">{{ s.title || '未命名对话' }}</span>
        <span class="session-item__time">{{ props.formatSessionDate(s.updatedAt) }}</span>
      </button>
      <p v-if="!props.sessions.length" class="session-empty">暂无历史对话</p>
    </div>

    <div class="session-sidebar__foot">
      <el-icon :size="14"><MagicStick /></el-icon>
      <span>基于知识库与实时预约数据</span>
    </div>
  </aside>
</template>

<script setup lang="ts">
import { Plus, MagicStick } from '@element-plus/icons-vue'
import type { SessionMeta } from '../composables'

const props = defineProps<{
  sessions: SessionMeta[]
  currentSessionId: string
  formatSessionDate: (value: string) => string
  streaming: boolean
}>()

const emit = defineEmits<{
  (e: 'switch', id: string): void
  (e: 'new'): void
}>()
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

.session-sidebar__top {
  padding: 14px 14px 10px;
}

.new-chat-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: 100%;
  height: 40px;
  border: 1px solid #cfe2f5;
  border-radius: 9px;
  background: #eef5fc;
  color: #005bac;
  font-family: var(--font-sans);
  font-size: 14px;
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
  padding: 6px 18px 8px;
  font-size: 12px;
  color: #8a94a6;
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
</style>
