<template>
  <el-card
    class="surface-card"
    shadow="never"
  >
    <template #header>
      <div class="card-head">
        <div class="card-head__title">
          <h3>快捷入口</h3>
          <p>常用校园预约业务分类直达</p>
        </div>
        <el-button
          link
          type="primary"
          @click="emit('view-all')"
        >
          全部服务 →
        </el-button>
      </div>
    </template>
    <div class="shortcut-grid">
      <button
        v-for="item in shortcuts"
        :key="item.title"
        class="shortcut-card"
        type="button"
        @click="emit('navigate', item)"
      >
        <span
          class="shortcut-card__icon"
          :class="item.tone"
        >
          <el-icon :size="22"><component :is="item.icon" /></el-icon>
        </span>
        <span class="shortcut-card__copy">
          <strong>{{ item.title }}</strong>
          <small>{{ item.desc }}</small>
        </span>
      </button>
    </div>
  </el-card>
</template>

<script setup lang="ts">
import type { DashboardShortcut } from '../composables'

defineProps<{
  shortcuts: DashboardShortcut[]
}>()

const emit = defineEmits<{
  (e: 'navigate', item: DashboardShortcut): void
  (e: 'view-all'): void
}>()
</script>

<style scoped lang="scss">
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.card-head__title {
  display: flex;
  align-items: baseline;
  gap: 12px;
  flex-wrap: wrap;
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

.card-head p {
  margin: 0;
  font-size: 12px;
  color: var(--ink-4);
}

.shortcut-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
}

.shortcut-card {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 12px;
  padding: 16px;
  border-radius: 3px;
  border: 1px solid var(--line);
  background: var(--surface);
  font-family: var(--font-sans);
  text-align: left;
  cursor: pointer;
  transition: border-color 0.18s ease, background-color 0.18s ease, transform 0.18s ease, box-shadow 0.18s ease;
}

.shortcut-card:hover {
  border-color: var(--brand-400);
  background: #fbfdff;
  transform: translateY(-2px);
  box-shadow: var(--shadow-card-hover);
}

.shortcut-card:hover .shortcut-card__copy strong {
  color: var(--lake);
}

.shortcut-card__icon {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  border-radius: 2px;
  border: 1px solid transparent;
  flex-shrink: 0;
}

.tone-blue { background: var(--brand-soft); color: var(--lake); border-color: var(--brand-border); }
.tone-teal { background: #edf6f0; color: var(--celadon); border-color: #cfe4d6; }
.tone-amber { background: var(--gold-soft); color: #a1620d; border-color: #f0d9bd; }
.tone-slate { background: #f0f2fb; color: #5158b6; border-color: #dfe2f4; }

.shortcut-card__copy {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.shortcut-card__copy strong {
  font-size: 14px;
  font-weight: 600;
  color: var(--ink);
}

.shortcut-card__copy small {
  font-size: 12px;
  color: var(--ink-3);
  line-height: 1.4;
}

@media (max-width: 1200px) {
  .shortcut-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 520px) {
  .shortcut-grid {
    grid-template-columns: 1fr;
  }
}
</style>
