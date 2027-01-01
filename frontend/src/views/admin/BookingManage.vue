<template>
  <div class="page-shell">
    <section class="admin-hero">
      <div class="admin-hero__main">
        <h1>预约审核</h1>
        <p class="admin-hero__desc">
          按校区查看预约队列，处理审核、异常单据与状态流转。
        </p>
      </div>
      <div class="admin-hero__signal">
        <div class="signal-card">
          <span>全部申请</span><strong>{{ total }}</strong><small>统一接入各类预约业务</small>
        </div>
        <div class="signal-card">
          <span>待审核</span><strong>{{ pendingTotal }}</strong><small>建议优先处理</small>
        </div>
      </div>
    </section>

    <el-card class="panel-card">
      <template #header>
        <div class="section-head">
          <h3 class="section-head__title">
            审核队列
          </h3>
          <div class="section-head__filters">
            <el-input
              v-model="keyword"
              class="service-search"
              placeholder="搜索服务名称"
              clearable
              @keyup.enter="onSearch"
              @clear="onSearch"
            >
              <template #prefix>
                <el-icon><Search /></el-icon>
              </template>
              <template #append>
                <el-button @click="onSearch">
                  搜索
                </el-button>
              </template>
            </el-input>
            <el-segmented
              v-model="filter"
              :options="filters"
            />
          </div>
        </div>
      </template>

      <div class="booking-stack">
        <article
          v-for="item in bookings"
          :key="item.id"
          class="booking-item"
          :class="'is-' + item.status"
          @click="openBookingDrawer(item)"
        >
          <div class="booking-item__main">
            <div class="booking-item__head">
              <div>
                <strong>{{
                  item.equipmentName
                    ? item.serviceName + '（' + item.equipmentName + ' × ' + (item.quantity || 1) + '）'
                    : item.roomName
                      ? item.serviceName + '（' + item.roomName + '）'
                      : item.consultantName
                        ? item.serviceName + '（' + item.consultantName + '）'
                        : item.serviceName
                }}</strong>
                <p>{{ item.bookingNo }} / {{ item.applicant }} / {{ item.department }}</p>
              </div>
              <div class="head-tags">
                <el-tag
                  v-if="item.campus"
                  size="small"
                  type="info"
                  effect="plain"
                >{{ campusName(item.campus) }}</el-tag>
                <el-tag :type="statusTag(item.status)">
                  {{ statusText(item.status) }}
                </el-tag>
              </div>
            </div>
            <div class="booking-item__meta">
              <span v-if="item.location">{{ item.location }}</span>
              <span>{{ item.date }}</span>
              <span>{{ item.timeRange }}</span>
            </div>
          </div>
          <div class="booking-item__action">
            <el-button
              size="small"
              type="success"
              :disabled="!canApprove(item)"
              @click.stop="handleAudit('通过', item)"
            >
              通过
            </el-button>
            <el-button
              size="small"
              type="danger"
              :disabled="!canReject(item)"
              @click.stop="handleAudit('驳回', item)"
            >
              驳回
            </el-button>
          </div>
        </article>

        <el-empty
          v-if="!loading && bookings.length === 0"
          description="没有符合条件的预约申请"
        />
      </div>

      <el-pagination
        v-if="total > 0"
        class="list-pagination"
        background
        :current-page="pageNo"
        :page-size="pageSize"
        :page-sizes="[5, 10, 20]"
        :total="total"
        layout="total, sizes, prev, pager, next"
        @current-change="onPageChange"
        @size-change="onPageSizeChange"
      />
    </el-card>

    <el-dialog
      v-if="overviewVisible"
      :model-value="true"
      :title="overviewTitle"
      width="560px"
      @close="overviewVisible = false"
    >
      <div class="dialog-list">
        <div
          v-for="item in overviewItems"
          :key="item"
          class="dialog-card"
        >
          {{ item }}
        </div>
      </div>
    </el-dialog>

    <el-dialog
      v-if="auditDialogVisible"
      :model-value="true"
      :title="auditDialogTitle"
      width="460px"
      @close="closeAuditDialog"
    >
      <el-input
        v-model="auditReason"
        type="textarea"
        :rows="4"
        :placeholder="auditAction === '驳回' ? '请输入驳回原因（必填）' : '请输入审核意见（选填）'"
      />
      <template #footer>
        <el-button @click="closeAuditDialog">
          取消
        </el-button>
        <el-button
          :type="auditAction === '通过' ? 'success' : 'danger'"
          :loading="auditing"
          @click="confirmAudit"
        >
          确认{{ auditAction }}
        </el-button>
      </template>
    </el-dialog>

    <el-drawer
      v-if="bookingDrawerVisible"
      :model-value="true"
      title="审核详情"
      size="460px"
      @close="closeBookingDrawer"
    >
      <template v-if="selectedBooking">
        <div class="drawer-stack">
          <div class="info-list">
            <div class="info-row">
              <span>编号</span><strong>{{ selectedBooking.bookingNo }}</strong>
            </div>
            <div class="info-row">
              <span>状态</span><strong>{{ statusText(selectedBooking.status) }}</strong>
            </div>
            <div
              v-if="selectedBooking.campus"
              class="info-row"
            >
              <span>校区</span><strong>{{ campusName(selectedBooking.campus) }}</strong>
            </div>
            <div class="info-row">
              <span>申请人</span><strong>{{ selectedBooking.applicant }}</strong>
            </div>
            <div
              v-if="selectedBooking.consultantName"
              class="info-row"
            >
              <span>咨询师</span><strong>{{ selectedBooking.consultantName }}</strong>
            </div>
            <div
              v-if="selectedBooking.equipmentName"
              class="info-row"
            >
              <span>借用设备</span><strong>{{ selectedBooking.equipmentName }} × {{ selectedBooking.quantity || 1 }}</strong>
            </div>
            <div
              v-if="selectedBooking.roomName"
              class="info-row"
            >
              <span>教室</span><strong>{{ selectedBooking.roomName }}</strong>
            </div>
            <div class="info-row">
              <span>部门</span><strong>{{ selectedBooking.department }}</strong>
            </div>
            <div class="info-row">
              <span>预约时间</span><strong>{{ selectedBooking.date }} {{ selectedBooking.timeRange }}</strong>
            </div>
            <div class="info-row">
              <span>用途说明</span><strong>{{ selectedBooking.remarks || '暂无' }}</strong>
            </div>
          </div>
          <el-alert
            v-if="!isAuditable(selectedBooking)"
            type="info"
            :closable="false"
            show-icon
            :title="`该预约${statusText(selectedBooking.status)}，不可再次审核`"
          />
          <el-input
            v-model="auditReason"
            type="textarea"
            :rows="4"
            :disabled="!isAuditable(selectedBooking)"
            :placeholder="'请输入审核意见（驳回时必填）'"
          />
          <div class="button-row">
            <el-button
              type="success"
              :loading="auditing"
              :disabled="!canApprove(selectedBooking)"
              @click="handleAudit('通过')"
            >
              通过
            </el-button>
            <el-button
              type="danger"
              :loading="auditing"
              :disabled="!canReject(selectedBooking)"
              @click="handleAudit('驳回')"
            >
              驳回
            </el-button>
          </div>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { ref, watch, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import request from '@/common/utils/request'
import type { BookingStatus } from '@/common/types'

interface AdminBooking {
  orderId: number
  userId: number
  username: string
  serviceName: string
  serviceDescribe: string
  createTime: string
  updateTime: string
  manageStatus: number
  statusDescription?: string
  reason?: string
  consultantName?: string
  equipmentName?: string
  quantity?: number
  roomName?: string
  campus?: string
  slotDate?: string
  startTime?: string
  endTime?: string
}

interface BookingItem {
  id: number
  bookingNo: string
  serviceName: string
  applicant: string
  department: string
  location: string
  date: string
  timeRange: string
  status: BookingStatus
  createdAt: string
  remarks?: string
  consultantName?: string
  equipmentName?: string
  quantity?: number
  roomName?: string
  campus?: string
}

const filter = ref('all')
const keyword = ref('')
const overviewVisible = ref(false)
const overviewTitle = ref('')
const overviewItems = ref<string[]>([])
const selectedBooking = ref<BookingItem | null>(null)
// 当前服务端返回的一页数据（不再前端 slice），total 为服务端命中总数
const bookings = ref<BookingItem[]>([])
const total = ref(0)
const pendingTotal = ref(0)
const loading = ref(false)
const auditing = ref(false)
const auditDialogVisible = ref(false)
const auditDialogTitle = ref('')
const auditAction = ref<'通过' | '驳回'>('通过')
const auditReason = ref('')
const auditTarget = ref<BookingItem | null>(null)

const filters = [
  { label: '全部', value: 'all' },
  { label: '待审核', value: 'pending' },
  { label: '已通过', value: 'approved' },
  { label: '已完成', value: 'completed' },
  { label: '已驳回', value: 'rejected' },
]

// 前端筛选值 → 后端 manageStatus（不传 = 全部）
const statusCodeByFilter: Record<string, number | undefined> = {
  all: undefined,
  pending: 0,
  approved: 1,
  rejected: 2,
  completed: 4,
}

interface PageResult<T> {
  records?: T[]
  total?: number
}

function mapAdminBooking(item: AdminBooking): BookingItem {
  const statusMap: Record<number, BookingStatus> = { 0: 'pending', 1: 'approved', 2: 'rejected', 3: 'cancelled', 4: 'completed' }
  const dateTime = String(item.createTime || '').replace('T', ' ')
  // 咨询时段 / 设备借用：日期时段以用户选定为准
  const hasWindow = Boolean(item.consultantName || item.equipmentName || item.roomName)
  return {
    id: item.orderId,
    bookingNo: `BOOK-${String(item.orderId).padStart(6, '0')}`,
    serviceName: item.serviceName || '未命名服务',
    consultantName: item.consultantName,
    equipmentName: item.equipmentName,
    quantity: item.quantity,
    roomName: item.roomName,
    campus: item.campus,
    applicant: item.username || '未知用户',
    department: '校园统一预约中心',
    location: item.serviceDescribe || '',
    date: hasWindow ? String(item.slotDate || '').slice(0, 10) || '待定' : dateTime.slice(0, 10) || '待定',
    timeRange: hasWindow
      ? [item.startTime, item.endTime].filter(Boolean).join(' - ') || '待分配时段'
      : dateTime.slice(11, 16) || '待分配时段',
    status: statusMap[item.manageStatus] || 'pending',
    createdAt: dateTime || '待定',
    remarks: item.reason || '',
  }
}

// 2.2.3 / 3.5.1：分页、状态筛选、服务名搜索全部下沉到服务端，前端只渲染当前页
async function loadBookings() {
  loading.value = true
  try {
    const params: Record<string, string | number> = {
      pageNo: pageNo.value,
      pageSize: pageSize.value,
    }
    const code = statusCodeByFilter[filter.value]
    if (code !== undefined) {
      params.manageStatus = code
    }
    const serviceName = keyword.value.trim()
    if (serviceName) {
      params.serviceName = serviceName
    }
    const data = await request.get('/admin/bookings', { params }) as PageResult<AdminBooking>
    bookings.value = (data.records || []).map(mapAdminBooking)
    total.value = Number(data.total || 0)
  } catch (error: unknown) {
    const err = error as { message?: string }
    ElMessage.error(err.message || '获取预约记录失败')
  } finally {
    loading.value = false
  }
}

// 待审核数独立按 manageStatus=0 取总数（页大小 1，只取 total），与当前筛选页解耦
async function loadPendingTotal() {
  try {
    const data = await request.get('/admin/bookings', {
      params: { pageNo: 1, pageSize: 1, manageStatus: 0 },
    }) as PageResult<AdminBooking>
    pendingTotal.value = Number(data.total || 0)
  } catch {
    // 统计数字失败不阻塞主列表
  }
}

// 列表分页：默认每页 5 条，可切换 5 / 10 / 20
const pageNo = ref(1)
const pageSize = ref(5)

async function onPageChange(page: number) {
  pageNo.value = page
  await loadBookings()
}
async function onPageSizeChange(size: number) {
  pageSize.value = size
  pageNo.value = 1
  await loadBookings()
}
async function onSearch() {
  pageNo.value = 1
  await loadBookings()
}
// 切换状态筛选后回到第一页并重新查询
watch(filter, async () => {
  pageNo.value = 1
  await loadBookings()
})

// 审核/刷新后：当前页可能因状态变更而变空，自动回退到有效末页
async function reloadAfterMutation() {
  if (pageNo.value > 1) {
    const maxPage = Math.max(1, Math.ceil(Math.max(total.value - 1, 0) / pageSize.value))
    if (pageNo.value > maxPage) pageNo.value = maxPage
  }
  await Promise.all([loadBookings(), loadPendingTotal()])
}

const bookingDrawerVisible = ref(false)

function openBookingDrawer(item: BookingItem) {
  selectedBooking.value = item
  bookingDrawerVisible.value = true
}

function closeBookingDrawer() {
  bookingDrawerVisible.value = false
  selectedBooking.value = null
  auditReason.value = ''
}

function closeAuditDialog() {
  auditDialogVisible.value = false
  auditReason.value = ''
  auditTarget.value = null
}

onMounted(() => {
  void loadBookings()
  void loadPendingTotal()
})

function canApprove(item: BookingItem): boolean {
  return item.status === 'pending'
}

/** 与后端状态机对齐：待审核可直接驳回，已通过可驳回修正；取消/完成/已驳回为终态 */
function canReject(item: BookingItem): boolean {
  return item.status === 'pending' || item.status === 'approved'
}

function isAuditable(item: BookingItem): boolean {
  return canApprove(item) || canReject(item)
}

function canAudit(action: '通过' | '驳回', item: BookingItem): boolean {
  return action === '通过' ? canApprove(item) : canReject(item)
}

function handleAudit(action: '通过' | '驳回', item?: BookingItem) {
  const target = item || selectedBooking.value
  if (!target) return
  if (!canAudit(action, target)) {
    ElMessage.warning(`该预约${statusText(target.status)}，不可${action}`)
    return
  }
  // 从列表按钮直接点击时，先关闭抽屉防止 dialog 关闭后抽屉闪现
  if (item) {
    closeBookingDrawer()
  }
  auditAction.value = action
  auditTarget.value = target
  auditReason.value = ''
  auditDialogTitle.value = `${action}预约 — ${target.bookingNo}`
  auditDialogVisible.value = true
}

async function confirmAudit() {
  const target = auditTarget.value
  if (!target) return

  if (!canAudit(auditAction.value, target)) {
    ElMessage.warning(`该预约${statusText(target.status)}，不可${auditAction.value}`)
    closeAuditDialog()
    await reloadAfterMutation()
    return
  }

  if (auditAction.value === '驳回' && !auditReason.value.trim()) {
    ElMessage.warning('驳回时必须填写原因')
    return
  }

  auditing.value = true
  try {
    const isApproved = auditAction.value === '通过'
    const path = isApproved
      ? `/admin/bookings/${target.id}/approve`
      : `/admin/bookings/${target.id}/reject`
    await request.patch(path, {
      orderId: target.id,
      status: isApproved ? 1 : 2,
      reason: auditReason.value.trim() || '',
    })
    ElMessage.success(`审核${auditAction.value}成功`)
    // 先关闭弹层，再从服务端重取当前页与待审数（状态机/筛选后该单可能已不在当前视图）
    closeBookingDrawer()
    closeAuditDialog()
    await reloadAfterMutation()
  } catch (error: unknown) {
    const err = error as { message?: string }
    ElMessage.error(err.message || `审核${auditAction.value}失败`)
  } finally {
    auditing.value = false
  }
}

function statusTag(status: BookingStatus) {
  return { pending: 'warning', approved: 'success', rejected: 'danger', completed: 'info', cancelled: 'info' }[status]
}

function statusText(status: BookingStatus) {
  return { pending: '待审核', approved: '已通过', rejected: '已驳回', completed: '已完成', cancelled: '已取消' }[status]
}
function campusName(c?: string) {
  return c === 'cq' ? '仓前' : c === 'xs' ? '下沙' : ''
}
</script>

<style scoped lang="scss">
.booking-stack,
.dialog-list,
.drawer-stack {
  display: grid;
  gap: 12px;
}

.section-head__filters {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
}

.service-search {
  width: 240px;
  max-width: 46vw;
}

.list-pagination {
  display: flex;
  justify-content: flex-start;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px solid var(--line);
}

.booking-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 18px;
  border: 1px solid var(--line);
  border-left: 3px solid var(--brand-300);
  border-radius: var(--radius-md);
  background: var(--surface);
  cursor: pointer;
  transition:
    transform 0.18s var(--ease-out),
    border-color 0.18s ease,
    background-color 0.18s ease,
    box-shadow 0.18s ease;
}

.booking-item.is-pending {
  border-left-color: var(--warning-500);
}

.booking-item.is-approved,
.booking-item.is-completed {
  border-left-color: var(--success-500);
}

.booking-item.is-rejected,
.booking-item.is-cancelled {
  border-left-color: var(--danger-500);
}

.booking-item:hover {
  border-color: var(--brand-300);
  background: #fbfdff;
  box-shadow: var(--shadow-card-hover);
  transform: translateY(-2px);
}

.booking-item__main {
  display: grid;
  flex: 1;
  gap: 8px;
  min-width: 0;
}

.booking-item__head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}

.booking-item__head strong {
  font-family: var(--font-serif);
  font-size: 16px;
  font-weight: 700;
  color: var(--ink);
}

.booking-item:hover .booking-item__head strong {
  color: var(--lake-deep);
}

.head-tags {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.booking-item__head p {
  margin: 4px 0 0;
  color: var(--ink-4);
  font-size: 11.5px;
}

.booking-item__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  color: var(--ink-3);
  font-size: 12px;
}

.booking-item__meta span {
  padding: 2px 8px;
  border: 1px solid var(--line);
  border-radius: 2px;
  background: var(--surface-2);
  font-size: 11.5px;
}

.booking-item__action,
.button-row {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

.dialog-card {
  padding: 16px;
  border: 1px solid var(--line);
  border-radius: var(--radius-md);
  background: var(--surface-2);
}

@media (max-width: 960px) {
  .booking-item,
  .booking-item__head,
  .booking-item__action,
  .button-row {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
