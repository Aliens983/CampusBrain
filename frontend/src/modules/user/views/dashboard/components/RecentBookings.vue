<template>
  <el-card
    class="surface-card"
    shadow="never"
  >
    <template #header>
      <div class="card-head">
        <h3>最近预约</h3>
        <el-button link type="primary" @click="emit('view-all')">
          全部记录 →
        </el-button>
      </div>
    </template>
    <div class="booking-stack">
      <div
        v-for="item in bookings"
        :key="item.id"
        class="booking-card"
        @click="emit('open-booking', item.id)"
      >
        <div class="booking-card__main">
          <strong>{{ item.serviceName }}</strong>
          <p>{{ item.date }} {{ item.timeRange }}</p>
        </div>
        <el-tag size="small" :type="bookingTag(item.status)">
          {{ statusText(item.status) }}
        </el-tag>
      </div>
      <p v-if="!bookings.length" class="booking-empty">
        暂无预约记录
      </p>
    </div>
  </el-card>
</template>

<script setup lang="ts">
import type { BookingRecord, BookingStatus } from '@/common/types'

defineProps<{
  bookings: BookingRecord[]
}>()

const emit = defineEmits<{
  (e: 'open-booking', id: number): void
  (e: 'view-all'): void
}>()

function bookingTag(status: BookingStatus) {
  return { pending: 'warning', approved: 'success', rejected: 'danger', completed: 'info', cancelled: 'info' }[status]
}

function statusText(status: BookingStatus) {
  return { pending: '处理中', approved: '已通过', rejected: '已驳回', completed: '已完成', cancelled: '已取消' }[status]
}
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

.booking-stack {
  display: grid;
}

.booking-card {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 12px 0;
  border-bottom: 1px solid var(--line);
  cursor: pointer;
}

.booking-card:first-child {
  padding-top: 2px;
}

.booking-card:last-child {
  border-bottom: 0;
  padding-bottom: 2px;
}

.booking-card:hover strong {
  color: var(--lake);
}

.booking-card__main {
  min-width: 0;
}

.booking-card strong {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
}

.booking-card p {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--ink-4);
}

.booking-empty {
  margin: 0;
  padding: 14px 0 4px;
  font-size: 12.5px;
  color: var(--ink-4);
}
</style>
