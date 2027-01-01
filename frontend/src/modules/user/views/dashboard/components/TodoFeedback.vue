<template>
  <el-card
    class="surface-card"
    shadow="never"
  >
    <template #header>
      <div class="card-head">
        <h3>待办提醒</h3>
        <el-button link type="primary" @click="emit('navigate', '/bookings')">
          查看全部 →
        </el-button>
      </div>
    </template>
    <div class="todo-stack">
      <div
        v-for="item in items"
        :key="item.title"
        class="todo-card"
        @click="emit('navigate', item.path)"
      >
        <div class="todo-card__main">
          <strong>{{ item.title }}</strong>
          <p>{{ item.desc }}</p>
        </div>
        <span
          class="todo-card__badge status-pill"
          :class="item.tone"
        >{{ item.badge }}</span>
      </div>
      <p v-if="!items.length" class="todo-empty">
        当前暂无待处理事项
      </p>
    </div>
  </el-card>
</template>

<script setup lang="ts">
import type { DashboardTodo } from '../composables'

defineProps<{
  items: DashboardTodo[]
}>()

const emit = defineEmits<{
  (e: 'navigate', path: string): void
}>()
</script>

<style scoped lang="scss">
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.card-head h3 {
  margin: 0;
  padding-left: 10px;
  border-left: 3px solid var(--lake);
  font-family: var(--font-serif);
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 0.02em;
  color: var(--ink);
}

.todo-stack {
  display: grid;
}

.todo-card {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 14px 0;
  border-bottom: 1px solid var(--line);
  cursor: pointer;
}

.todo-card:first-child {
  padding-top: 2px;
}

.todo-card:last-child {
  padding-bottom: 2px;
  border-bottom: 0;
}

.todo-card:hover .todo-card__main strong {
  color: var(--lake);
}

.todo-card__main {
  flex: 1;
  min-width: 0;
}

.todo-card__main strong {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
}

.todo-card__main p {
  margin: 4px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--ink-3);
}

.todo-card__badge {
  flex-shrink: 0;
}

.todo-empty {
  margin: 0;
  padding: 16px 0 4px;
  font-size: 12.5px;
  color: var(--ink-4);
}
</style>
