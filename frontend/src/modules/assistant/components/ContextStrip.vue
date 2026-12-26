<template>
  <div v-if="chips.length" class="ctx-wrap">
    <div class="ctx-strip">
      <span class="ctx-strip__label">已记住条件</span>
      <span v-for="chip in chips" :key="chip.key" class="ctx-chip">{{ chip.text }}</span>
      <button type="button" class="ctx-strip__reset" @click="emit('reset')">清空</button>
    </div>
  </div>
</template>

<script setup lang="ts">
/** 多轮上下文提示条：展示 AI 当前记住的预约条件 */
defineProps<{ chips: Array<{ key: string; text: string }> }>()
const emit = defineEmits<{ (e: 'reset'): void }>()
</script>

<style scoped>
.ctx-wrap {
  flex-shrink: 0;
  display: flex;
  justify-content: center;
  padding: 8px 24px 2px;
  background: #ffffff;
}

.ctx-strip {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  max-width: 800px;
  padding: 5px 10px;
  border-radius: 8px;
  background: #f4f8fd;
  border: 1px solid #e3eefb;
}

.ctx-strip__label {
  color: #64748b;
  font-size: 11.5px;
  margin-right: 2px;
}

.ctx-chip {
  padding: 1px 8px;
  border-radius: 5px;
  background: #e6f0fc;
  color: #005bac;
  font-size: 11.5px;
}

.ctx-strip__reset {
  border: 0;
  background: transparent;
  color: #94a3b8;
  font-size: 11.5px;
  cursor: pointer;
  padding: 1px 4px;
}

.ctx-strip__reset:hover {
  color: #005bac;
}
</style>
