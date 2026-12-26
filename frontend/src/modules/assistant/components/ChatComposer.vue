<template>
  <footer class="chat-composer">
    <div class="composer-inner">
      <div class="composer-box" :class="{ 'is-disabled': props.streaming }">
        <el-input
          :model-value="props.modelValue"
          type="textarea"
          :autosize="{ minRows: 2, maxRows: 6 }"
          resize="none"
          :disabled="props.streaming"
          placeholder="给 AI 助手发送消息，例如：帮我预约勤园6号楼明天第一节课…"
          @update:model-value="emit('update:modelValue', $event as string)"
          @keydown.enter.exact.prevent="onEnter"
        />
        <div class="composer-bar">
          <div class="composer-tags">
            <span class="cap-pill">知识库问答</span>
            <span class="cap-pill">实时预约</span>
          </div>
          <button
            v-if="props.streaming"
            type="button"
            class="send-circle is-stop"
            title="停止生成"
            @click="emit('stop')"
          >
            <span class="stop-square" />
          </button>
          <button
            v-else
            type="button"
            class="send-circle"
            :disabled="!props.modelValue.trim()"
            title="发送"
            @click="emit('send')"
          >
            <el-icon :size="17"><Top /></el-icon>
          </button>
        </div>
      </div>
      <p class="composer-hint">内容由 AI 生成，重要信息请核对 · Enter 发送，Shift+Enter 换行</p>
    </div>
  </footer>
</template>

<script setup lang="ts">
import { Top } from '@element-plus/icons-vue'

const props = defineProps<{
  modelValue: string
  streaming: boolean
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: string): void
  (e: 'send'): void
  (e: 'stop'): void
}>()

function onEnter() {
  if (!props.modelValue.trim() || props.streaming) return
  emit('send')
}
</script>

<style scoped>
.chat-composer {
  flex-shrink: 0;
  padding: 8px 24px 14px;
  background: #ffffff;
}

.composer-inner {
  max-width: 800px;
  margin: 0 auto;
}

.composer-box {
  padding: 10px 14px 8px;
  border: 1px solid #dfe6ef;
  border-radius: 16px;
  background: #ffffff;
  box-shadow: 0 4px 18px -10px rgba(15, 45, 80, 0.14);
  transition: border-color 0.16s ease, box-shadow 0.16s ease;
}

.composer-box:focus-within {
  border-color: #005bac;
  box-shadow: 0 6px 22px -10px rgba(0, 91, 172, 0.28);
}

.composer-box.is-disabled {
  background: #fafbfc;
}

.composer-box :deep(.el-textarea__inner) {
  padding: 2px 0;
  border: 0;
  outline: none;
  /* global.css 的 .el-textarea__inner:focus 带 !important，这里必须同级覆盖才能去掉内层蓝框 */
  box-shadow: none !important;
  background: transparent;
  font-family: var(--font-sans);
  font-size: 14.5px;
  line-height: 1.65;
  color: #1f2937;
}

.composer-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 6px;
}

.composer-tags {
  display: flex;
  gap: 6px;
}

.cap-pill {
  padding: 3px 9px;
  border-radius: 5px;
  background: #f2f7fd;
  color: #6b89ad;
  font-size: 11px;
}

.send-circle {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border: 0;
  border-radius: 9px;
  background: #005bac;
  color: #ffffff;
  cursor: pointer;
  transition: background-color 0.16s ease, transform 0.16s ease;
}

.send-circle:hover:not(:disabled) {
  background: #004b8d;
}

.send-circle:active:not(:disabled) {
  transform: scale(0.96);
}

.send-circle:disabled {
  background: #ccd7e4;
  cursor: not-allowed;
}

.send-circle.is-stop {
  background: #1f2937;
}

.stop-square {
  width: 10px;
  height: 10px;
  border-radius: 2px;
  background: #ffffff;
}

.composer-hint {
  margin: 7px 0 0;
  text-align: center;
  font-size: 11px;
  color: #a0a8b8;
}
</style>
