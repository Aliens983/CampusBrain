<template>
  <section class="metric-grid">
    <article
      v-for="(stat, index) in stats"
      :key="stat.label"
      class="metric-card"
      @click="emit('select', stat.label)"
    >
      <span class="metric-card__icon" :class="iconTone(index)">
        <el-icon :size="22">
          <component :is="iconOf(index)" />
        </el-icon>
      </span>
      <div class="metric-card__body">
        <span class="metric-card__label">{{ stat.label }}</span>
        <div class="metric-card__row">
          <strong class="metric-card__value">{{ stat.value }}</strong>
          <span
            class="metric-card__trend status-pill"
            :class="toneClass(stat.tone)"
          >{{ stat.trend }}</span>
        </div>
      </div>
    </article>
  </section>
</template>

<script setup lang="ts">
import type { DashboardStat } from '@/common/types'
import { Calendar, CircleCheck, DataAnalysis, DocumentChecked } from '@element-plus/icons-vue'

defineProps<{
  stats: DashboardStat[]
}>()

const emit = defineEmits<{
  (e: 'select', label: string): void
}>()

const icons = [Calendar, DocumentChecked, CircleCheck, DataAnalysis]
function iconOf(index: number) {
  return icons[index % icons.length]
}

function iconTone(index: number) {
  return ['is-blue', 'is-amber', 'is-green', 'is-slate'][index % 4]
}

function toneClass(tone: DashboardStat['tone']) {
  return { brand: 'is-brand', success: 'is-success', warning: 'is-warning', danger: 'is-danger' }[tone]
}
</script>

<style scoped lang="scss">
.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}

.metric-card {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 20px 22px;
  border-radius: var(--radius-lg);
  border: 1px solid var(--line);
  background: var(--surface);
  box-shadow: var(--shadow-card);
  cursor: pointer;
  transition: border-color 0.16s ease, box-shadow 0.16s ease;
}

.metric-card:hover {
  border-color: var(--brand-300);
  box-shadow: var(--shadow-card-hover);
}

.metric-card__icon {
  display: grid;
  place-items: center;
  width: 46px;
  height: 46px;
  border-radius: 6px;
  flex-shrink: 0;
}

.metric-card__icon.is-blue {
  background: var(--brand-soft);
  color: var(--lake);
}

.metric-card__icon.is-amber {
  background: #fbf5eb;
  color: var(--warning-500);
}

.metric-card__icon.is-green {
  background: #edf6f0;
  color: var(--success-500);
}

.metric-card__icon.is-slate {
  background: #eef2ff;
  color: #4f46e5;
}

.metric-card__body {
  display: grid;
  gap: 6px;
  min-width: 0;
  flex: 1;
}

.metric-card__label {
  font-size: 13px;
  color: var(--ink-3);
}

.metric-card__row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}

.metric-card__value {
  font-family: var(--font-sans);
  font-size: 28px;
  font-weight: 700;
  line-height: 1.15;
  color: var(--ink);
}

.metric-card__trend {
  font-size: 11.5px;
  white-space: nowrap;
}

@media (max-width: 1100px) {
  .metric-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 560px) {
  .metric-grid {
    grid-template-columns: 1fr;
  }
}
</style>
