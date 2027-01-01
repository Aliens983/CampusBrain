<template>
  <div class="teacher-page">
    <section class="page-head teacher-hero">
      <div>
        <span class="page-eyebrow">TEACHER WORKSPACE · 我的咨询</span>
        <h1>我的咨询</h1>
        <p>我名下咨询档期被学生预约的情况（可切换查看处理状态）。</p>
      </div>
      <div class="teacher-hero__stats">
        <div class="hero-stat">
          <span>当前展示</span>
          <strong>{{ list.length }}</strong>
          <small>{{ currentStatusLabel }}</small>
        </div>
        <div class="hero-stat">
          <span>可回复学生</span>
          <strong>{{ contactableCount }}</strong>
          <small>支持在线留言</small>
        </div>
      </div>
    </section>

    <el-card class="list-card">
      <template #header>
        <div class="section-head">
          <h3 class="section-head__title">
            咨询预约记录
          </h3>
          <div class="section-head__filters">
            <el-radio-group
              v-model="status"
              size="small"
              @change="load"
            >
              <el-radio-button
                label="all"
                value="all"
              >全部</el-radio-button>
              <el-radio-button
                label="pending"
                value="pending"
              >待我审核</el-radio-button>
              <el-radio-button
                label="approved"
                value="approved"
              >已通过</el-radio-button>
              <el-radio-button
                label="rejected"
                value="rejected"
              >已拒绝</el-radio-button>
              <el-radio-button
                label="completed"
                value="completed"
              >已完成</el-radio-button>
            </el-radio-group>
          </div>
        </div>
      </template>

      <div
        v-loading="loading"
        class="item-list"
      >
        <el-empty
          v-if="!loading && list.length === 0"
          description="暂无相关预约"
        />
        <div
          v-for="b in list"
          :key="b.orderId"
          class="row"
          :class="'is-' + (b.manageStatus ?? 0)"
        >
          <span class="row__avatar">{{ (b.username || '学生').slice(0, 1) }}</span>
          <div class="row__main">
            <div class="row__head">
              <strong>{{ b.username || '学生' }}</strong>
              <el-tag
                :type="tagType(b.manageStatus)"
                size="small"
                effect="light"
              >
                {{ statusText(b.manageStatus) }}
              </el-tag>
              <el-tag
                size="small"
                type="info"
                effect="plain"
              >
                {{ [campusName(b.campus), b.consultantName].filter(Boolean).join(' · ') }}
              </el-tag>
            </div>
            <div class="row__meta">
              <span>{{ b.serviceName || '咨询服务' }}</span>
              <span class="row__time">{{ b.slotDate }} {{ b.startTime }}–{{ b.endTime }}</span>
            </div>
            <p
              v-if="b.reason"
              class="row__reason"
            >
              备注：{{ b.reason }}
            </p>
          </div>
          <div class="row__action">
            <el-button
              size="small"
              plain
              :icon="ChatDotRound"
              :disabled="!b.userId"
              :loading="chatBusyId === b.orderId"
              @click="chatStudent(b)"
            >
              回复
            </el-button>
            <template v-if="b.manageStatus === 0">
              <el-button
                type="primary"
                size="small"
                :icon="Check"
                :loading="busy === b.orderId"
                @click="doApprove(b)"
              >
                通过
              </el-button>
              <el-button
                type="danger"
                plain
                size="small"
                :loading="busy === b.orderId"
                @click="doReject(b)"
              >
                拒绝
              </el-button>
            </template>
          </div>
        </div>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ChatDotRound, Check } from '@element-plus/icons-vue'
import {
  approveBooking,
  campusName,
  fetchTeacherBookings,
  rejectBooking,
  type TeacherBooking,
} from '../composables'
import { openChatWithStudent } from '@/common/consultChat'

const router = useRouter()
const status = ref<'all' | 'pending' | 'approved' | 'rejected' | 'completed'>('all')
const list = ref<TeacherBooking[]>([])
const loading = ref(false)
const busy = ref<number | null>(null)
const chatBusyId = ref<number | null>(null)
const contactableCount = computed(() => list.value.filter(b => b.userId != null).length)
const currentStatusLabel = computed(() => {
  return {
    all: '全部状态',
    pending: '待我审核',
    approved: '已通过',
    rejected: '已拒绝',
    completed: '已完成',
  }[status.value]
})

function toNum(): number | undefined {
  if (status.value === 'pending') return 0
  if (status.value === 'approved') return 1
  if (status.value === 'rejected') return 2
  if (status.value === 'completed') return 4
  return undefined
}

async function load() {
  loading.value = true
  try {
    list.value = await fetchTeacherBookings(toNum())
  } catch (error: unknown) {
    const err = error as { message?: string }
    ElMessage.error(err.message || '获取列表失败')
  } finally {
    loading.value = false
  }
}

function statusText(s?: number): string {
  return s === 0 ? '待我审核' : s === 1 ? '已通过' : s === 2 ? '已拒绝' : s === 3 ? '已取消' : s === 4 ? '已完成' : ''
}

function tagType(s?: number): 'warning' | 'success' | 'danger' | 'info' {
  return s === 0 ? 'warning' : s === 1 ? 'success' : s === 2 ? 'danger' : 'info'
}

async function chatStudent(b: TeacherBooking) {
  if (b.userId == null) return
  chatBusyId.value = b.orderId ?? b.userId
  try {
    const conv = await openChatWithStudent(b.userId)
    router.push({ path: `/teacher/messages/${conv.id}`, query: { name: conv.peerName } })
  } catch (error: unknown) {
    const err = error as { isAxiosError?: boolean; message?: string }
    if (!err?.isAxiosError) ElMessage.error(err?.message || '发起沟通失败，请稍后重试')
  } finally {
    chatBusyId.value = null
  }
}

async function doApprove(b: TeacherBooking) {
  if (b.orderId == null) return
  busy.value = b.orderId
  try {
    await approveBooking(b.orderId)
    await load()
  } catch (error: unknown) {
    const err = error as { message?: string }
    ElMessage.error(err.message || '操作失败')
  } finally {
    busy.value = null
  }
}

async function doReject(b: TeacherBooking) {
  if (b.orderId == null) return
  busy.value = b.orderId
  try {
    await rejectBooking(b.orderId)
    await load()
  } catch (error: unknown) {
    // prompt 取消时 reject 的是字符串 'cancel'/'close'（无 .message），
    // 按 err.message 判断恒为真 → 误报「操作失败」
    if (error === 'cancel' || error === 'close') return
    const err = error as { message?: string }
    ElMessage.error(err?.message || '操作失败')
  } finally {
    busy.value = null
  }
}

onMounted(load)
</script>

<style scoped lang="scss">
.teacher-page {
  display: grid;
  gap: 18px;
}

.teacher-hero {
  align-items: center;
}

.teacher-hero__stats {
  display: flex;
  gap: 12px;
  justify-content: flex-end;
}

.hero-stat {
  display: grid;
  gap: 4px;
  min-width: 122px;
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

.list-card {
  border-radius: var(--radius-lg);
}

.section-head__filters {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.item-list {
  display: grid;
  gap: 10px;
  min-height: 120px;
}

.row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 15px 18px;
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

.row.is-0 {
  border-left-color: var(--warning-500);
}

.row.is-1,
.row.is-4 {
  border-left-color: var(--success-500);
}

.row.is-2 {
  border-left-color: var(--danger-500);
}

.row:hover {
  border-color: var(--brand-300);
  border-left-color: var(--gold-deep);
  background: #fbfdff;
  box-shadow: var(--shadow-card-hover);
  transform: translateY(-2px);
}

.row__avatar {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  flex-shrink: 0;
  border: 2px solid rgba(238, 187, 124, 0.75);
  border-radius: 50%;
  background: linear-gradient(135deg, var(--lake-deep) 0%, var(--brand-500) 100%);
  color: #ffffff;
  font-family: var(--font-serif);
  font-size: 18px;
  font-weight: 700;
}

.row__main {
  display: grid;
  flex: 1;
  gap: 6px;
  min-width: 0;
}

.row__head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.row__head strong {
  font-family: var(--font-serif);
  font-size: 16px;
  font-weight: 700;
  color: var(--ink);
}

.row__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  color: var(--ink-3);
  font-size: 12px;
}

.row__meta span {
  padding: 2px 8px;
  border: 1px solid var(--line);
  border-radius: 2px;
  background: var(--surface-2);
  font-size: 11.5px;
}

.row__meta .row__time {
  border-color: var(--brand-border);
  background: var(--brand-soft);
  color: var(--lake-deep);
  font-weight: 500;
}

.row__reason {
  margin: 0;
  padding: 7px 11px;
  border-left: 3px solid var(--brand-300);
  border-radius: 0 2px 2px 0;
  background: var(--brand-soft);
  color: var(--ink-2);
  font-size: 12px;
  line-height: 1.65;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.row__action {
  display: flex;
  flex-shrink: 0;
  gap: 8px;
}

@media (max-width: 900px) {
  .teacher-hero__stats {
    width: 100%;
    justify-content: flex-start;
  }
}

@media (max-width: 700px) {
  .row {
    flex-wrap: wrap;
  }

  .row__main {
    flex-basis: calc(100% - 58px);
  }

  .row__action {
    width: 100%;
    padding-left: 58px;
    justify-content: flex-end;
  }
}
</style>
