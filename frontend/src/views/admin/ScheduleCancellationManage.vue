<template>
  <div class="admin-page">
    <header class="page-head">
      <div>
        <span class="page-eyebrow">ADMIN CONSOLE · 排班审批</span>
        <h1>排班调整审批</h1>
        <p>审批教师提交的咨询时段取消排班申请。</p>
      </div>
      <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
    </header>
    <section class="summary">
      <span class="summary__icon">
        <el-icon :size="20"><Calendar /></el-icon>
      </span>
      <div class="summary__text">
        <span>待处理申请</span>
        <strong>{{ requests.length }}</strong>
      </div>
      <span class="summary__hint">仅展示待审批的取消排班申请</span>
    </section>
    <div v-loading="loading" class="request-list">
      <article v-for="item in requests" :key="item.id" class="request-row">
        <span class="request-avatar">{{ (item.teacherName || '教师').slice(0, 1) }}</span>
        <div class="request-main">
          <div class="request-title">
            <strong>{{ item.teacherName || '教师' }}</strong>
            <el-tag size="small" type="info" effect="plain">{{ item.consultantName }}</el-tag>
          </div>
          <div class="request-meta">
            <span>日期 {{ item.date }}</span>
            <span>时段 {{ item.startTime }}–{{ item.endTime }}</span>
            <span>提交 {{ formatTime(item.createTime) }}</span>
          </div>
          <p>{{ item.reason }}</p>
        </div>
        <div class="actions">
          <el-button type="success" :icon="Check" :loading="busyId === item.id" @click="audit(item, true)">通过</el-button>
          <el-button type="danger" plain :loading="busyId === item.id" @click="audit(item, false)">拒绝</el-button>
        </div>
      </article>
      <el-empty v-if="!loading && requests.length === 0" description="当前没有待审批申请" />
    </div>
  </div>
</template>

<script setup lang="ts">
import dayjs from 'dayjs'
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Calendar, Check, Refresh } from '@element-plus/icons-vue'
import request from '@/common/utils/request'

interface ScheduleRequest {
  id: number
  teacherName?: string
  consultantName: string
  date: string
  startTime: string
  endTime: string
  reason: string
  createTime?: string
}
const requests = ref<ScheduleRequest[]>([])
const loading = ref(false)
const busyId = ref<number | null>(null)
function formatTime(value?: string) { return value ? dayjs(value).format('YYYY-MM-DD HH:mm') : '' }
async function load() {
  loading.value = true
  try { requests.value = await request.get('/admin/schedule-cancellations') as ScheduleRequest[] }
  catch (error) { ElMessage.error((error as Error).message || '待审批列表加载失败') }
  finally { loading.value = false }
}
async function audit(item: ScheduleRequest, approve: boolean) {
  let remark: string | undefined
  try {
    const result = await ElMessageBox.prompt(approve ? '审批意见（可选）' : '请填写拒绝原因', approve ? '通过取消排班申请' : '拒绝取消排班申请', {
      inputType: 'textarea', inputPlaceholder: '审批意见',
      inputValidator: (value: string) => approve || Boolean(value.trim()) || '拒绝时请填写原因',
      confirmButtonText: approve ? '确认通过' : '确认拒绝',
      type: approve ? 'success' : 'warning',
    })
    remark = result.value
  } catch { return }
  busyId.value = item.id
  try {
    const suffix = approve ? 'approve' : 'reject'
    await request.patch(`/admin/schedule-cancellations/${item.id}/${suffix}`, { remark })
    ElMessage.success(approve ? '申请已通过，该时段已取消' : '申请已拒绝')
    await load()
  } catch (error) { ElMessage.error((error as Error).message || '审批失败') }
  finally { busyId.value = null }
}
onMounted(load)
</script>

<style scoped lang="scss">
.admin-page {
  display: grid;
  gap: 18px;
}

.page-head .el-button {
  flex-shrink: 0;
}

.summary {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 18px;
  border: 1px solid var(--brand-border);
  border-left: 3px solid var(--gold-deep);
  border-radius: var(--radius-md);
  background: linear-gradient(120deg, #ffffff 0%, #f5faff 100%);
  color: var(--ink-3);
  font-size: 12px;
  box-shadow: var(--shadow-card);
}

.summary__icon {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  flex-shrink: 0;
  border: 1px solid var(--brand-border);
  border-radius: 3px;
  background: var(--brand-soft);
  color: var(--lake);
}

.summary__text {
  display: flex;
  align-items: baseline;
  gap: 12px;
}

.summary__text span {
  font-size: 12.5px;
  color: var(--ink-3);
}

.summary strong {
  font-family: var(--font-serif);
  font-size: 26px;
  font-weight: 700;
  line-height: 1;
  color: var(--lake-deep);
}

.summary__hint {
  margin-left: auto;
  font-size: 11.5px;
  color: var(--ink-4);
}

.request-list {
  display: grid;
  gap: 10px;
  min-height: 180px;
}

.request-row {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 16px 18px;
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

.request-row:hover {
  border-color: var(--brand-300);
  border-left-color: var(--gold-deep);
  background: #fbfdff;
  box-shadow: var(--shadow-card-hover);
  transform: translateY(-2px);
}

.request-avatar {
  display: grid;
  place-items: center;
  width: 46px;
  height: 46px;
  flex-shrink: 0;
  border: 2px solid rgba(238, 187, 124, 0.75);
  border-radius: 50%;
  background: linear-gradient(135deg, var(--lake-deep) 0%, var(--brand-500) 100%);
  color: #ffffff;
  font-family: var(--font-serif);
  font-size: 18px;
  font-weight: 700;
}

.request-main {
  flex: 1;
  min-width: 0;
}

.request-title,
.request-meta,
.actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.request-title strong {
  font-family: var(--font-serif);
  font-size: 16px;
  font-weight: 700;
  color: var(--ink);
}

.request-meta {
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 9px;
  color: var(--ink-4);
  font-size: 11.5px;
}

.request-meta span {
  padding: 2px 8px;
  border: 1px solid var(--line);
  border-radius: 2px;
  background: var(--surface-2);
}

.request-main p {
  margin: 10px 0 0;
  padding: 8px 12px;
  border-left: 3px solid var(--brand-300);
  border-radius: 0 2px 2px 0;
  background: var(--brand-soft);
  color: var(--ink-2);
  font-size: 12.5px;
  line-height: 1.7;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

@media (max-width: 680px) {
  .request-row {
    align-items: flex-start;
    flex-wrap: wrap;
  }

  .request-main {
    flex-basis: calc(100% - 62px);
  }

  .actions {
    width: 100%;
    padding-left: 62px;
  }

  .summary {
    flex-wrap: wrap;
  }

  .summary__hint {
    margin-left: 0;
  }
}
</style>
