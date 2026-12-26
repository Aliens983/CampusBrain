<template>
  <el-divider content-position="left">
    选择教室与预约时段
  </el-divider>

  <div class="consult-grid">
    <button
      v-for="r in rooms"
      :key="r.id"
      class="consult-card"
      :class="{ 'is-active': selectedRoom?.id === r.id }"
      @click="emit('select', r)"
    >
      <div class="consult-card__avatar room">
        <el-icon><OfficeBuilding /></el-icon>
      </div>
      <div class="consult-card__body">
        <strong>{{ r.name }}</strong>
        <p>{{ r.location || '教学楼' }} · 容纳 {{ r.seats || '-' }} 人</p>
      </div>
    </button>
  </div>
  <p
    v-if="!rooms.length"
    class="muted"
  >
    该服务暂未登记教室。
  </p>

  <div
    v-if="selectedRoom"
    class="slot-panel borrow-panel"
  >
    <div class="borrow-grid">
      <label class="borrow-full">
        <span>预约日期</span>
        <el-date-picker
          v-model="date"
          type="date"
          value-format="YYYY-MM-DD"
          :disabled-date="disablePastDate"
          placeholder="选择日期"
          size="large"
        />
      </label>
      <label>
        <span>开始节次</span>
        <el-select
          v-model="start"
          size="large"
          popper-class="course-period-popper"
        >
          <el-option
            v-for="opt in courseStartOptions"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </label>
      <label>
        <span>结束节次</span>
        <el-select
          v-model="end"
          size="large"
          popper-class="course-period-popper"
        >
          <el-option
            v-for="opt in courseEndOptions"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
            :disabled="opt.value <= start"
          />
        </el-select>
      </label>
    </div>
    <p class="course-range-hint">
      本次预约：{{ describeCourseWindow(start, end) }}
    </p>
    <el-button
      type="primary"
      size="large"
      class="slot-submit"
      :loading="submitting"
      @click="emit('submit')"
    >
      提交预约
    </el-button>
    <p class="borrow-tip">
      按课表节次预约，一间教室同一时段仅可被一人预约；审核通过后占用该时段，到点自动结束。
    </p>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { OfficeBuilding } from '@element-plus/icons-vue'
import { COURSE_PERIODS, courseEndOptions, courseStartOptions, describeCourseWindow } from '@/common/coursePeriods'
import { disablePastDate } from '../composables'
import type { RoomLite } from '../composables'

const props = defineProps<{
  rooms: RoomLite[]
  selectedRoom: RoomLite | null
  submitting: boolean
  date: string
  start: string
  end: string
}>()

const emit = defineEmits<{
  (e: 'select', item: RoomLite): void
  (e: 'update:date', value: string): void
  (e: 'update:start', value: string): void
  (e: 'update:end', value: string): void
  (e: 'submit'): void
}>()

const date = computed({
  get: () => props.date,
  set: (value: string) => emit('update:date', value),
})
const start = computed({
  get: () => props.start,
  set: (value: string) => {
    emit('update:start', value)
    if (props.end <= value) {
      const p = COURSE_PERIODS.find(item => item.start === value)
      if (p) emit('update:end', p.end)
    }
  },
})
const end = computed({
  get: () => props.end,
  set: (value: string) => emit('update:end', value),
})
</script>

<style scoped>
.course-range-hint {
  margin: 10px 0 4px;
  font-size: 13px;
  color: #005bac;
  font-weight: 500;
}
</style>
