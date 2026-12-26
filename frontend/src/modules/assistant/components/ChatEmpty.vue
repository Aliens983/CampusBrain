<template>
  <div class="chat-empty">
    <div class="chat-empty__icon">
      <el-icon :size="28"><ChatDotRound /></el-icon>
    </div>
    <h2>你好，我是智汇校园 AI 助手</h2>
    <p class="chat-empty__desc">
      可以帮你查空教室、借设备、约老师，也能解答校园服务规则与预约流程
    </p>

    <div class="chat-empty__cards">
      <button
        v-for="item in suggestions"
        :key="item.title"
        type="button"
        class="suggestion-card"
        @click="emit('ask', item.q)"
      >
        <span class="suggestion-card__title">
          <el-icon :size="14"><component :is="item.icon" /></el-icon>
          {{ item.title }}
        </span>
        <span class="suggestion-card__q">{{ item.q }}</span>
      </button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ChatDotRound, OfficeBuilding, User, Box, Tickets } from '@element-plus/icons-vue'

const emit = defineEmits<{ (e: 'ask', question: string): void }>()

const suggestions = [
  { title: '查空闲教室', q: '仓前校区明天上午有哪些空教室？', icon: OfficeBuilding },
  { title: '预约教师咨询', q: '仓前校区有哪些老师可以预约咨询？', icon: User },
  { title: '借用校园设备', q: '仓前校区现在有哪些设备可以借用？', icon: Box },
  { title: '查看我的预约', q: '我目前有哪些预约记录？', icon: Tickets },
]
</script>

<style scoped>
.chat-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 32px 20px 16px;
  text-align: center;
  min-height: 100%;
}

.chat-empty__icon {
  display: grid;
  place-items: center;
  width: 58px;
  height: 58px;
  margin-bottom: 18px;
  border-radius: 16px;
  background: linear-gradient(135deg, #005bac 0%, #2b82d9 100%);
  color: #ffffff;
  box-shadow: 0 8px 20px -8px rgba(0, 91, 172, 0.4);
}

.chat-empty h2 {
  margin: 0 0 10px;
  font-family: var(--font-sans);
  font-size: 25px;
  font-weight: 600;
  color: #1f2937;
}

.chat-empty__desc {
  margin: 0;
  color: #64748b;
  font-size: 14px;
  max-width: 520px;
  line-height: 1.7;
}

.chat-empty__cards {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  width: 100%;
  max-width: 640px;
  margin-top: 30px;
}

.suggestion-card {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 7px;
  padding: 14px 16px;
  border: 1px solid #e5eaf2;
  border-radius: 12px;
  background: #ffffff;
  font-family: var(--font-sans);
  text-align: left;
  cursor: pointer;
  transition: border-color 0.16s ease, background-color 0.16s ease, box-shadow 0.16s ease;
}

.suggestion-card:hover {
  border-color: #b5d4f4;
  background: #f7fbff;
  box-shadow: 0 4px 14px -8px rgba(0, 91, 172, 0.2);
}

.suggestion-card__title {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 13.5px;
  font-weight: 600;
  color: #005bac;
}

.suggestion-card__q {
  font-size: 12.5px;
  color: #64748b;
  line-height: 1.5;
}

@media (max-width: 640px) {
  .chat-empty__cards {
    grid-template-columns: 1fr;
  }
}
</style>
