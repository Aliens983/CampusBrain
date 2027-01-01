<template>
  <div class="schedule-page">
    <header class="page-head teacher-hero">
      <div>
        <span class="page-eyebrow">TEACHER WORKSPACE · 我的排班</span>
        <h1>我的排班</h1>
        <p>教师咨询固定时段 · 工作日</p>
      </div>
      <div class="teacher-hero__stats">
        <div class="hero-stat">
          <span>可预约时段</span>
          <strong>{{ availableCount }}</strong>
          <small>{{ selectedDate }}</small>
        </div>
        <div class="hero-stat">
          <span>已预约</span>
          <strong>{{ bookedCount }}</strong>
          <small>学生已占位</small>
        </div>
        <div class="hero-stat">
          <span>待审批申请</span>
          <strong>{{ pendingCount }}</strong>
          <small>取消排班申请</small>
        </div>
      </div>
    </header>

    <section class="date-board">
      <div class="date-board__head">
        <div class="date-board__current">
          <span class="date-board__label">当前日期</span>
          <strong>{{ selectedDate }} · {{ weekday(selectedDate) }}</strong>
        </div>
        <el-date-picker
          v-model="selectedDate"
          class="schedule-date"
          type="date"
          value-format="YYYY-MM-DD"
          :disabled-date="disableDate"
          @change="loadSchedule"
        />
      </div>
      <nav class="date-strip" aria-label="选择日期">
        <button
          v-for="day in dates"
          :key="day"
          type="button"
          class="date-button"
          :class="{ 'is-active': selectedDate === day, 'is-weekend': isWeekend(day), 'is-today': day === today }"
          :disabled="isWeekend(day)"
          @click="selectedDate = day; loadSchedule()"
        >
          <span>{{ weekday(day) }}</span>
          <strong>{{ day.slice(5) }}</strong>
          <small v-if="day === today">今天</small>
        </button>
      </nav>
    </section>

    <el-card class="panel-card schedule-panel">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="排班时段" name="schedule">
          <div v-loading="loading" class="slot-grid">
            <article
              v-for="slot in slots"
              :key="slot.slotId"
              class="slot-row"
            >
              <div class="slot-time">
                <strong>{{ slot.startTime }}</strong>
                <span>至 {{ slot.endTime }}</span>
              </div>
              <div class="slot-info">
                <strong>{{ slot.consultantName }}</strong>
                <span>{{ selectedDate }} · {{ statusLabel(slot) }}</span>
              </div>
              <el-tag
                :type="statusType(slot)"
                effect="light"
              >{{ statusLabel(slot) }}</el-tag>
              <el-button
                v-if="canApply(slot)"
                type="primary"
                plain
                @click="openApply(slot)"
              >申请取消排班</el-button>
            </article>
            <el-empty
              v-if="!loading && slots.length === 0"
              :description="isWeekend(selectedDate) ? '周末不排班' : '该日期没有工作日排班'"
            />
          </div>
        </el-tab-pane>
        <el-tab-pane label="申请记录" name="requests">
          <div v-loading="requestsLoading" class="request-list">
            <article
              v-for="item in requests"
              :key="item.id"
              class="request-row"
              :class="'is-' + item.status"
            >
              <div class="request-row__main">
                <strong>{{ item.date }} {{ item.startTime }}–{{ item.endTime }}</strong>
                <p>{{ item.consultantName }} · {{ item.reason }}</p>
                <small v-if="item.auditRemark">审批意见：{{ item.auditRemark }}</small>
              </div>
              <el-tag
                :type="requestType(item.status)"
                effect="light"
              >{{ requestLabel(item.status) }}</el-tag>
            </article>
            <el-empty
              v-if="!requestsLoading && requests.length === 0"
              description="暂无排班调整申请记录"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-dialog v-model="applyVisible" title="申请取消排班" width="460px">
      <p v-if="selectedSlot" class="dialog-meta">{{ selectedDate }} {{ selectedSlot.startTime }}–{{ selectedSlot.endTime }}</p>
      <el-input v-model="reason" type="textarea" :rows="4" maxlength="255" show-word-limit placeholder="请填写取消排班原因" />
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitApply">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import dayjs from 'dayjs'
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/common/utils/request'

interface ScheduleSlot {
  slotId: number
  consultantId: number
  consultantName: string
  date: string
  startTime: string
  endTime: string
  availability: number
  pendingRequestId?: number | null
}
interface CancelRequest {
  id: number
  consultantName: string
  date: string
  startTime: string
  endTime: string
  reason: string
  status: number
  auditRemark?: string
}

/** 默认落到最近的工作日：周末不排班，避免一进页面就是空白态 */
function nearestWeekday(from = dayjs()) {
  let d = from
  while (d.day() === 0 || d.day() === 6) d = d.add(1, 'day')
  return d.format('YYYY-MM-DD')
}
const selectedDate = ref(nearestWeekday())
const slots = ref<ScheduleSlot[]>([])
const requests = ref<CancelRequest[]>([])
const loading = ref(false)
const requestsLoading = ref(false)
const activeTab = ref('schedule')
const applyVisible = ref(false)
const submitting = ref(false)
const selectedSlot = ref<ScheduleSlot | null>(null)
const reason = ref('')
const dates = computed(() => Array.from({ length: 14 }, (_, i) => dayjs().add(i, 'day').format('YYYY-MM-DD')))
const availableCount = computed(() => slots.value.filter(s => !s.pendingRequestId && s.availability === 1).length)
const bookedCount = computed(() => slots.value.filter(s => s.availability === 0).length)
const pendingCount = computed(() => slots.value.filter(s => Boolean(s.pendingRequestId)).length)

const today = dayjs().format('YYYY-MM-DD')
function isWeekend(value: string) { const day = dayjs(value).day(); return day === 0 || day === 6 }
/** 与后端规则一致：仅未来工作日、可预约且无待审批申请时才能申请取消排班 */
function canApply(slot: ScheduleSlot) {
  return slot.availability === 1 && !slot.pendingRequestId && slot.date > today && !isWeekend(slot.date)
}
function disableDate(date: Date) {
  const value = dayjs(date).format('YYYY-MM-DD')
  return value < dates.value[0] || value > dates.value[13] || isWeekend(value)
}
function weekday(value: string) { return ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][dayjs(value).day()] }
function statusLabel(slot: ScheduleSlot) {
  if (slot.pendingRequestId) return '取消排班待审批'
  return ({ 1: '可预约', 0: '已预约', '-1': '已取消' } as Record<number, string>)[slot.availability] || '不可用'
}
function statusType(slot: ScheduleSlot) {
  if (slot.pendingRequestId) return 'warning'
  return ({ 1: 'success', 0: 'info', '-1': 'danger' } as Record<number, 'success' | 'info' | 'danger'>)[slot.availability] || 'info'
}
function requestLabel(status: number) { return ['待审批', '已通过', '已拒绝'][status] || '未知' }
function requestType(status: number) { return (['warning', 'success', 'danger'][status] || 'info') as 'warning' | 'success' | 'danger' | 'info' }

async function loadSchedule() {
  loading.value = true
  try {
    slots.value = await request.get('/teacher/schedule', { params: { from: selectedDate.value, to: selectedDate.value } }) as ScheduleSlot[]
  } catch (error) { ElMessage.error((error as Error).message || '排班加载失败') }
  finally { loading.value = false }
}
async function loadRequests() {
  requestsLoading.value = true
  try { requests.value = await request.get('/teacher/schedule/requests') as CancelRequest[] }
  catch (error) { ElMessage.error((error as Error).message || '申请记录加载失败') }
  finally { requestsLoading.value = false }
}
function openApply(slot: ScheduleSlot) { selectedSlot.value = slot; reason.value = ''; applyVisible.value = true }
async function submitApply() {
  if (!selectedSlot.value || !reason.value.trim()) { ElMessage.warning('请填写取消排班原因'); return }
  submitting.value = true
  try {
    await request.post('/teacher/schedule/requests', { slotId: selectedSlot.value.slotId, reason: reason.value.trim() })
    ElMessage.success('取消排班申请已提交')
    applyVisible.value = false
    await Promise.all([loadSchedule(), loadRequests()])
  } catch (error) { ElMessage.error((error as Error).message || '提交失败') }
  finally { submitting.value = false }
}
onMounted(() => { void loadSchedule(); void loadRequests() })
</script>

<style scoped lang="scss">
.schedule-page {
  display: grid;
  gap: 18px;
}

.teacher-hero__stats {
  display: flex;
  gap: 12px;
  justify-content: flex-end;
}

.hero-stat {
  display: grid;
  gap: 4px;
  min-width: 116px;
  padding: 12px 16px;
  border: 1px solid rgba(255, 255, 255, 0.24);
  border-radius: 3px;
  background: rgba(255, 255, 255, 0.12);
  backdrop-filter: blur(8px);
}

.hero-stat span {
  font-size: 11.5px;
  color: rgba(255, 255, 255, 0.78);
}

.hero-stat strong {
  font-family: var(--font-serif);
  font-size: 26px;
  font-weight: 700;
  line-height: 1.1;
  color: var(--gold);
}

.hero-stat small {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.62);
}

.date-board {
  display: grid;
  gap: 14px;
  padding: 16px 20px 18px;
  border: 1px solid var(--line);
  border-left: 3px solid var(--brand-300);
  border-radius: var(--radius-lg);
  background: var(--surface);
  box-shadow: var(--shadow-card);
}

.date-board__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.date-board__current {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.date-board__label {
  font-size: 12px;
  color: var(--ink-4);
}

.date-board__current strong {
  font-family: var(--font-serif);
  font-size: 18px;
  font-weight: 700;
  color: var(--ink);
}

.schedule-date {
  width: 180px;
  flex-shrink: 0;
}

.date-strip {
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding: 2px 2px 6px;
  scrollbar-width: none;
}

.date-strip::-webkit-scrollbar {
  display: none;
}

.date-button {
  position: relative;
  display: grid;
  gap: 4px;
  min-width: 78px;
  padding: 10px 8px 12px;
  border: 1px solid var(--line);
  border-top: 3px solid transparent;
  border-radius: 3px;
  background: var(--surface);
  color: var(--ink-3);
  font-family: var(--font-sans);
  cursor: pointer;
  transition:
    border-color 0.16s ease,
    background-color 0.16s ease,
    color 0.16s ease,
    transform 0.16s ease;
}

.date-button span {
  font-size: 10.5px;
  color: var(--ink-4);
}

.date-button strong {
  font-family: var(--font-latin);
  font-size: 14.5px;
  font-weight: 600;
  color: var(--ink);
}

.date-button small {
  justify-self: start;
  padding: 1px 5px;
  border-radius: 2px;
  background: var(--gold-soft);
  color: #8a5a1f;
  font-size: 9.5px;
  line-height: 1.5;
}

.date-button:hover {
  border-color: var(--brand-400);
  border-top-color: var(--gold);
  transform: translateY(-1px);
}

.date-button.is-active {
  border-color: var(--lake);
  border-top-color: var(--gold);
  background: linear-gradient(135deg, var(--lake-deep) 0%, var(--lake) 100%);
  color: #ffffff;
  box-shadow: 0 10px 20px -14px rgba(7, 90, 166, 0.65);
}

.date-button.is-active strong {
  color: #ffffff;
}

.date-button.is-active span {
  color: rgba(255, 255, 255, 0.85);
}

.date-button.is-active small {
  background: rgba(255, 255, 255, 0.18);
  color: var(--gold);
}

.date-button.is-weekend {
  opacity: 0.42;
  cursor: not-allowed;
  background: var(--surface-2);
  transform: none;
}

.schedule-panel {
  padding-bottom: 6px;
}

.slot-grid,
.request-list {
  display: grid;
  gap: 10px;
  min-height: 160px;
}

.slot-row,
.request-row {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 14px 18px;
  border: 1px solid var(--line);
  border-left: 3px solid var(--brand-300);
  border-radius: var(--radius-md);
  background: var(--surface);
  transition:
    transform 0.18s var(--ease-out),
    border-color 0.16s ease,
    background-color 0.16s ease,
    box-shadow 0.18s ease;
}

.slot-row:hover,
.request-row:hover {
  border-color: var(--brand-300);
  border-left-color: var(--gold-deep);
  background: #fbfdff;
  box-shadow: var(--shadow-card-hover);
  transform: translateY(-2px);
}

.request-row.is-0 {
  border-left-color: var(--warning-500);
}

.request-row.is-1 {
  border-left-color: var(--success-500);
}

.request-row.is-2 {
  border-left-color: var(--danger-500);
}

.slot-time {
  display: grid;
  gap: 2px;
  min-width: 104px;
  padding: 8px 12px;
  border-left: 3px solid var(--lake);
  border-radius: 0 2px 2px 0;
  background: var(--brand-soft);
}

.slot-time strong {
  font-family: var(--font-serif);
  font-size: 19px;
  font-weight: 700;
  line-height: 1.1;
  color: var(--lake-deep);
}

.slot-time span {
  color: var(--ink-3);
  font-size: 11px;
}

.slot-info {
  display: grid;
  flex: 1;
  gap: 4px;
  min-width: 0;
}

.slot-info strong {
  font-family: var(--font-serif);
  font-size: 15.5px;
  font-weight: 700;
  color: var(--ink);
}

.slot-info span {
  color: var(--ink-4);
  font-size: 11.5px;
}

.request-row__main {
  flex: 1;
  min-width: 0;
}

.request-row__main strong {
  font-family: var(--font-serif);
  font-size: 15px;
  font-weight: 700;
  color: var(--ink);
}

.request-row__main p {
  margin: 6px 0;
  padding: 6px 10px;
  border-left: 3px solid var(--brand-300);
  border-radius: 0 2px 2px 0;
  background: var(--brand-soft);
  color: var(--ink-2);
  font-size: 12px;
  line-height: 1.65;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.request-row__main small {
  color: var(--ink-4);
  font-size: 11.5px;
}

.dialog-meta {
  margin-top: 0;
  color: var(--ink-3);
}

@media (max-width: 900px) {
  .teacher-hero__stats {
    width: 100%;
    justify-content: flex-start;
    flex-wrap: wrap;
  }
}

@media (max-width: 640px) {
  .schedule-date {
    width: 100%;
  }

  .date-board__head {
    flex-direction: column;
    align-items: stretch;
  }

  .slot-row {
    flex-wrap: wrap;
  }

  .slot-info {
    min-width: 45%;
  }
}
</style>
