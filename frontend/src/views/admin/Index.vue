<template>
  <div class="admin-page">
    <section class="admin-hero">
      <div class="admin-hero__main">
        <p class="admin-eyebrow">
          <span class="admin-eyebrow__dot" />
          ADMIN CONSOLE · 管理控制台
        </p>
        <h1>管理概览</h1>
        <p class="admin-hero__desc">
          平台运行状态、待办事项与常用管理入口。
        </p>
        <div class="hero-actions">
          <el-button type="primary" @click="router.push('/admin/bookings')">
            处理待审核预约
          </el-button>
          <el-button @click="router.push('/admin/services')">
            服务治理
          </el-button>
        </div>
      </div>

      <div class="admin-hero__signal">
        <div
          class="signal-card"
          @click="router.push('/admin/bookings')"
        >
          <span>待审核预约</span>
          <strong>{{ adminSummary.pendingBookings }}</strong>
          <small>前往预约审核处理</small>
        </div>
        <div class="signal-card">
          <span>审批通过率</span>
          <strong>{{ adminSummary.approvalRate }}</strong>
          <small>全部申请通过占比</small>
        </div>
        <div class="signal-card is-static-card">
          <span>平台状态</span>
          <strong class="is-status">运行中</strong>
          <small>{{ todayLabel }}</small>
        </div>
      </div>
    </section>

    <section class="admin-metrics">
      <article
        v-for="item in metrics"
        :key="item.label"
        class="metric-panel"
        :class="{ 'is-static': !item.path }"
        @click="item.path && router.push(item.path)"
      >
        <span class="metric-panel__icon">
          <el-icon :size="22">
            <component :is="item.icon" />
          </el-icon>
        </span>
        <div class="metric-panel__body">
          <span class="metric-panel__label">{{ item.label }}</span>
          <strong>{{ adminSummary[item.field] }}</strong>
          <small>{{ item.small }}</small>
        </div>
        <el-icon v-if="item.path" class="metric-panel__arrow">
          <ArrowRight />
        </el-icon>
      </article>
    </section>

    <el-card class="panel-card">
      <template #header>
        <div class="section-head">
          <h3 class="section-head__title">
            快捷操作
          </h3>
          <span class="section-head__hint">常用管理入口，一键直达</span>
        </div>
      </template>
      <div class="quick-grid">
        <button
          v-for="item in quickActions"
          :key="item.title"
          type="button"
          class="quick-box"
          @click="router.push(item.path)"
        >
          <span class="quick-box__icon">
            <el-icon :size="20">
              <component :is="item.icon" />
            </el-icon>
          </span>
          <span class="quick-box__copy">
            <strong>{{ item.title }}</strong>
            <span>{{ item.desc }}</span>
          </span>
          <el-icon class="quick-box__arrow">
            <ArrowRight />
          </el-icon>
        </button>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  ArrowRight,
  Calendar,
  DataAnalysis,
  Document,
  DocumentChecked,
  Grid,
  Setting,
  User,
} from '@element-plus/icons-vue'
import { fetchAdminSummary } from '@/common/campus'
import type { AdminSummary } from '@/common/types'

type MetricField = keyof Pick<AdminSummary, 'totalUsers' | 'totalServices' | 'activeBookings' | 'approvalRate'>

const router = useRouter()
const todayLabel = new Intl.DateTimeFormat('zh-CN', {
  month: 'long',
  day: 'numeric',
  weekday: 'short',
}).format(new Date())

const adminSummary = ref<AdminSummary>({
  totalUsers: 0,
  totalServices: 0,
  activeBookings: 0,
  approvalRate: '—',
  pendingBookings: 0,
})
onMounted(async () => {
  try {
    adminSummary.value = await fetchAdminSummary()
  } catch (error: unknown) {
    const err = error as { message?: string }
    ElMessage.error(err.message || '获取管理数据失败')
  }
})

const metrics: Array<{ label: string; field: MetricField; small: string; path: string; icon: typeof User }> = [
  { label: '平台用户数', field: 'totalUsers', small: '已注册账号总数', path: '/admin/users', icon: User },
  { label: '服务模块数', field: 'totalServices', small: '已纳管业务域', path: '/admin/services', icon: Grid },
  { label: '进行中预约', field: 'activeBookings', small: '待审与进行中的申请', path: '/admin/bookings', icon: DocumentChecked },
  { label: '审批通过率', field: 'approvalRate', small: '全部申请通过占比', path: '', icon: DataAnalysis },
]

const quickActions = [
  { title: '服务治理', desc: '维护服务目录与开放状态', path: '/admin/services', icon: Grid },
  { title: '预约审核', desc: '集中处理待审申请', path: '/admin/bookings', icon: DocumentChecked },
  { title: '排班调整审批', desc: '审核教师取消排班申请', path: '/admin/schedule-cancellations', icon: Calendar },
  { title: '用户与权限', desc: '账号、角色与授权管理', path: '/admin/users', icon: User },
  { title: '文档管理', desc: '知识库文档与可见范围', path: '/admin/documents', icon: Document },
  { title: '系统设置', desc: '预约规则与通知策略', path: '/admin/system', icon: Setting },
]
</script>

<style scoped lang="scss">
.admin-page {
  display: grid;
  gap: 20px;
}

.admin-eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  width: fit-content;
  margin: 0 0 12px;
  padding: 3px 11px;
  border: 1px solid rgba(255, 255, 255, 0.26);
  border-left: 3px solid var(--gold);
  border-radius: 2px;
  background: rgba(255, 255, 255, 0.09);
  font-size: 11.5px;
  letter-spacing: 0.12em;
  color: rgba(255, 255, 255, 0.9);
}

.admin-eyebrow__dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--gold);
}

.signal-card.is-static-card {
  cursor: default;
}

.signal-card .is-status {
  font-size: 18px;
  letter-spacing: 0.02em;
  white-space: nowrap;
}

.admin-metrics {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}

.metric-panel {
  position: relative;
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 20px 22px;
  border: 1px solid var(--line);
  border-top: 3px solid var(--brand-300);
  border-radius: var(--radius-lg);
  background: var(--surface);
  box-shadow: var(--shadow-card);
  overflow: hidden;
  cursor: pointer;
  transition: transform 0.18s var(--ease-out), box-shadow 0.18s var(--ease-out), border-color 0.18s ease;
}

.metric-panel:hover {
  border-color: var(--brand-400);
  border-top-color: var(--gold-deep);
  box-shadow: var(--shadow-card-hover);
  transform: translateY(-2px);
}

/* 无对应落地页的指标（如通过率）不显示可点样式 */
.metric-panel.is-static {
  cursor: default;
}

.metric-panel.is-static:hover {
  transform: none;
  box-shadow: var(--shadow-card);
  border-color: var(--line);
  border-top-color: var(--brand-300);
}

.metric-panel__icon {
  display: grid;
  place-items: center;
  width: 46px;
  height: 46px;
  flex-shrink: 0;
  border: 1px solid var(--brand-border);
  border-radius: 3px;
  background: var(--brand-soft);
  color: var(--lake);
}

.metric-panel__body {
  display: grid;
  gap: 5px;
  min-width: 0;
  flex: 1;
}

.metric-panel__label,
.metric-panel small {
  color: var(--text-secondary);
}

.metric-panel__label {
  font-size: 13px;
}

.metric-panel strong {
  font-family: var(--font-serif);
  font-size: 32px;
  font-weight: 700;
  line-height: 1.05;
  color: var(--lake-deep);
}

.metric-panel small {
  font-size: 11.5px;
}

.metric-panel__arrow {
  flex-shrink: 0;
  font-size: 14px;
  color: var(--ink-4);
  transition: color 0.18s ease, transform 0.18s ease;
}

.metric-panel:hover .metric-panel__arrow {
  color: var(--lake);
  transform: translateX(3px);
}

.section-head__hint {
  font-size: 12px;
  color: var(--ink-4);
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 14px;
}

.quick-box {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 18px;
  border: 1px solid var(--line);
  border-left: 3px solid transparent;
  border-radius: 3px;
  background: var(--surface-2);
  font-family: var(--font-sans);
  text-align: left;
  cursor: pointer;
  transition:
    transform 0.18s var(--ease-out),
    border-color 0.18s ease,
    background-color 0.18s ease,
    box-shadow 0.18s ease;
}

.quick-box:hover {
  border-color: var(--brand-300);
  border-left-color: var(--gold-deep);
  background: var(--surface);
  box-shadow: var(--shadow-card-hover);
  transform: translateY(-2px);
}

.quick-box__icon {
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  flex-shrink: 0;
  border: 1px solid var(--brand-border);
  border-radius: 2px;
  background: var(--brand-soft);
  color: var(--lake);
}

.quick-box__copy {
  display: grid;
  gap: 3px;
  flex: 1;
  min-width: 0;
}

.quick-box__copy strong {
  font-family: var(--font-serif);
  font-size: 15.5px;
  font-weight: 700;
  color: var(--ink);
}

.quick-box__copy span {
  color: var(--text-secondary);
  font-size: 12px;
  line-height: 1.5;
}

.quick-box__arrow {
  flex-shrink: 0;
  font-size: 13px;
  color: var(--ink-4);
  transition: color 0.18s ease, transform 0.18s ease;
}

.quick-box:hover .quick-box__arrow {
  color: var(--lake);
  transform: translateX(3px);
}

@media (max-width: 1200px) {
  .admin-metrics {
    grid-template-columns: repeat(2, 1fr);
  }

  .quick-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 760px) {
  .admin-metrics {
    grid-template-columns: 1fr;
  }

  .quick-grid {
    grid-template-columns: 1fr;
  }
}
</style>
