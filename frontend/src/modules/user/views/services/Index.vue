<template>
  <div class="page-shell">
    <section class="service-panel">
      <div class="service-panel__head">
        <div>
          <h1>服务中心</h1>
          <p class="service-panel__desc">
            提供仓前、下沙两校区教师咨询、设备借用、教室空间与活动报名在线预约服务。
          </p>
        </div>
        <div class="service-stats">
          <div class="service-stat">
            <strong>{{ campusServices.length }}</strong>
            <span>校区服务</span>
          </div>
          <div class="service-stat">
            <strong>{{ availableCount }}</strong>
            <span>当前可预约</span>
          </div>
          <div class="service-stat">
            <strong>{{ categoryCount }}</strong>
            <span>业务分类</span>
          </div>
        </div>
      </div>
    </section>

    <section class="campus-section" aria-label="选择校区">
      <div class="campus-section__head">
        <h2>选择校区</h2>
        <span>当前查看：<strong>{{ activeCampusLabel }}</strong></span>
      </div>
      <div class="campus-toggle">
        <button
          v-for="c in campusOptions"
          :key="c.value"
          type="button"
          class="campus-card"
          :class="{ 'is-active': activeCampus === c.value }"
          :style="campusBg(c.value)"
          :aria-pressed="activeCampus === c.value"
          @click="activeCampus = c.value"
        >
          <span class="campus-count">{{ serviceCountOf(c.value) }} 项服务</span>
          <span
            v-if="activeCampus === c.value"
            class="campus-check"
          >当前校区</span>
          <div class="campus-card__text">
            <strong>{{ c.label }}</strong>
            <span>{{ c.desc }}</span>
          </div>
        </button>
      </div>
    </section>

    <section class="filter-bar">
      <div class="filter-bar__row">
        <div class="filter-bar__cats">
          <span class="filter-bar__label">业务分类</span>
          <el-segmented
            v-model="activeCat"
            :options="catOptions"
            @change="syncCategoryRoute"
          />
        </div>
        <div class="filter-bar__search">
          <el-input
            v-model="keyword"
            placeholder="搜索服务名称或标签"
            clearable
          >
            <template #prefix>
              <el-icon><Search /></el-icon>
            </template>
          </el-input>
          <el-select
            v-model="status"
            placeholder="全部状态"
            style="width: 124px"
          >
            <el-option
              label="全部状态"
              value=""
            />
            <el-option
              label="可预约"
              value="available"
            />
            <el-option
              label="维护中"
              value="maintenance"
            />
          </el-select>
        </div>
      </div>
    </section>

    <section
      v-if="loading"
      class="loading-state"
    >
      <el-icon class="is-loading">
        <Loading />
      </el-icon>
      <span>正在加载服务列表…</span>
    </section>

    <section
      v-else-if="filteredServices.length"
      class="service-grid"
    >
      <article
        v-for="item in filteredServices"
        :key="item.id"
        class="service-card"
        :style="cardStyle(item)"
        @click="goService(item.id)"
      >
        <div class="service-card__banner">
          <img
            v-if="item.imageUrl"
            :src="assetUrl(item.imageUrl)"
            class="service-card__banner-img"
            alt="服务封面"
          >
          <template v-else>
            <span class="service-card__icon">
              <el-icon :size="24">
                <component :is="serviceCategoryIcon(item)" />
              </el-icon>
            </span>
            <span class="service-card__banner-cat">{{ item.category }}</span>
            <el-icon class="service-card__watermark" :size="76" aria-hidden="true">
              <component :is="serviceCategoryIcon(item)" />
            </el-icon>
          </template>
          <el-tag
            class="service-card__status"
            size="small"
            :type="item.status === 'available' ? 'success' : 'warning'"
            effect="light"
          >
            {{ item.status === 'available' ? '可预约' : '维护中' }}
          </el-tag>
        </div>

        <div class="service-card__body">
          <h3 :title="item.name">{{ item.name }}</h3>
          <p class="service-card__desc" :title="item.description">
            {{ item.description || '暂无服务简介' }}
          </p>

          <div class="service-card__tags">
            <span
              v-for="tag in visibleTags(item)"
              :key="tag"
              class="service-tag"
            >
              {{ tag }}
            </span>
            <span v-if="!visibleTags(item).length" class="service-card__campus">
              {{ campusLabel(item.campus) }}
            </span>
          </div>

          <div class="service-card__foot">
            <span class="service-card__loc">
              <el-icon :size="13"><Location /></el-icon>
              {{ item.location || campusLabel(item.campus) }}
            </span>
            <span class="service-card__more">
              查看详情 <el-icon :size="12"><ArrowRight /></el-icon>
            </span>
          </div>
        </div>
      </article>
    </section>

    <section
      v-else
      class="empty-panel"
    >
      <el-empty description="当前筛选条件下暂无服务，请调整校区或分类条件">
        <el-button
          type="primary"
          plain
          @click="resetFilters"
        >
          重置筛选条件
        </el-button>
      </el-empty>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search, Loading, Location, ArrowRight } from '@element-plus/icons-vue'
import cqImg from '@/assets/images/campus/cq-library.jpg'
import xsImg from '@/assets/images/campus/xs-lake.jpg'
import { fetchServiceCards, fetchServiceCategories, type ServiceCategoryOption } from '@/common/campus'
import type { ServiceCard } from '@/common/types'
import { assetUrl } from '@/common/utils/asset'
import { serviceCategoryIcon, serviceCategoryTheme } from '@/common/serviceIcon'

const router = useRouter()
const route = useRoute()
const keyword = ref('')
const status = ref('')
const activeCampus = ref('cq')
const activeCat = ref('')
const services = ref<ServiceCard[]>([])
const loading = ref(false)

const campusOptions = [
  { value: 'cq', label: '仓前校区', desc: '叠书成塔 · 余杭塘河' },
  { value: 'xs', label: '下沙校区', desc: '蕙风湖 · 钱塘江畔' },
]

const activeCampusLabel = computed(() =>
  campusOptions.find(c => c.value === activeCampus.value)?.label || '仓前校区',
)

/** 师大蓝遮罩 + 校园实景图：左侧压蓝保证白字清晰，右侧展示校园建筑与湖景 */
const campusBgs: Record<string, string> = { cq: cqImg, xs: xsImg }
const campusBgPos: Record<string, string> = { cq: 'center 24%', xs: 'center 36%' }
function campusBg(value: string) {
  return {
    backgroundImage: `linear-gradient(95deg, rgba(0, 46, 94, 0.9) 0%, rgba(0, 91, 172, 0.62) 46%, rgba(0, 91, 172, 0.08) 100%), url(${campusBgs[value]})`,
    backgroundSize: 'cover',
    backgroundPosition: campusBgPos[value] || 'center 30%',
  }
}

/** 标签去掉与服务名/分类名重复的项，避免同一张卡里重复出现「设备借用」 */
function visibleTags(item: ServiceCard) {
  return item.tags.filter(tag => tag && tag !== item.name && tag !== item.category).slice(0, 3)
}

function serviceCountOf(campus: string) {
  return services.value.filter(s => !s.campus || s.campus === campus).length
}

/** 当前校区下的服务 */
const campusServices = computed(() => services.value.filter(s => !s.campus || s.campus === activeCampus.value))

/** 业务分类字典（后端 service_category 固定 4 类，展示名库驱动） */
const catDict = ref<ServiceCategoryOption[]>([])

/** 分类筛选选项：全部 + 当前校区真实存在且在后端字典里的分类（中文名来自库） */
const catOptions = computed(() => {
  const present = new Set(campusServices.value.map(s => s.catKey).filter((k): k is string => Boolean(k)))
  const byCode = new Map(catDict.value.map(c => [c.code, c.name]))
  const listed = [...present].filter(k => byCode.has(k)).map(k => ({ label: byCode.get(k)!, value: k }))
  const extra = [...present].filter(k => !byCode.has(k)).map(k => ({ label: k, value: k }))
  return [{ label: '全部', value: '' }, ...listed, ...extra]
})

const filteredServices = computed(() =>
  campusServices.value.filter((item) => {
    const searchTarget = [item.name, item.category, item.description, ...item.tags].join('|')
    const matchKeyword = !keyword.value || searchTarget.toLowerCase().includes(keyword.value.toLowerCase())
    const matchStatus = !status.value || item.status === status.value
    const matchCat = !activeCat.value || item.catKey === activeCat.value
    return matchKeyword && matchStatus && matchCat
  }),
)

const availableCount = computed(() => campusServices.value.filter((item) => item.status === 'available').length)
const categoryCount = computed(() => new Set(campusServices.value.map(s => s.catKey).filter(Boolean)).size)

function cardStyle(item: ServiceCard) {
  const theme = serviceCategoryTheme(item)
  return {
    '--svc-color': theme.color,
    '--svc-bg': theme.bg,
    '--svc-banner': theme.bannerBg,
  }
}

function campusLabel(c?: string) {
  return c === 'xs' ? '下沙校区' : '仓前校区'
}

onMounted(async () => {
  loading.value = true
  try {
    const [svc, cats] = await Promise.all([fetchServiceCards(), fetchServiceCategories()])
    services.value = svc
    catDict.value = cats
    // 支持从分类磁贴 /services?category=xxx 直达
    const q = String(route.query.category || '')
    if (q && catOptions.value.some(o => o.value === q)) {
      activeCat.value = q
    }
  } catch (error: unknown) {
    const err = error as { message?: string }
    ElMessage.error(err.message || '获取服务列表失败')
  } finally {
    loading.value = false
  }
})

function syncCategoryRoute(value: string | number | boolean) {
  const cat = String(value)
  router.replace({ query: cat ? { category: cat } : {} })
}

function goService(id: number) {
  router.push(`/service/${id}`)
}

function resetFilters() {
  keyword.value = ''
  status.value = ''
  activeCat.value = ''
  router.replace({ query: {} })
}
</script>

<style scoped lang="scss">
.service-panel {
  position: relative;
  overflow: hidden;
  padding: 24px 28px;
  border: 1px solid var(--brand-border);
  border-radius: var(--radius-lg);
  background: linear-gradient(112deg, #e7f1fc 0%, #f3f8fe 58%, #ffffff 100%);
  box-shadow: var(--shadow-card);
}

.service-panel::before {
  content: "";
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 4px;
  background: var(--lake);
}

.service-panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  flex-wrap: wrap;
}

.service-panel__head h1 {
  margin: 0;
  font-family: var(--font-sans);
  font-size: 24px;
  font-weight: 700;
  color: var(--ink);
}

.service-panel__desc {
  margin: 8px 0 0;
  color: var(--ink-3);
  font-size: 13px;
}

.service-stats {
  display: flex;
  align-items: center;
  padding: 12px 0;
  border: 1px solid rgba(0, 91, 172, 0.12);
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.85);
}

.service-stat {
  display: grid;
  gap: 3px;
  min-width: 104px;
  padding: 0 20px;
  text-align: center;
  border-left: 1px solid var(--line);
}

.service-stat:first-child {
  border-left: 0;
}

.service-stat strong {
  font-size: 24px;
  font-weight: 700;
  line-height: 1.2;
  color: var(--lake);
}

.service-stat span {
  font-size: 12px;
  color: var(--ink-3);
}

.campus-section {
  display: grid;
  gap: 12px;
}

.campus-section__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 2px;
}

.campus-section__head h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: var(--ink);
}

.campus-section__head > span {
  font-size: 12.5px;
  color: var(--ink-3);
}

.campus-section__head strong {
  color: var(--lake);
  font-weight: 600;
}

.campus-toggle {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
}

.campus-card {
  position: relative;
  display: flex;
  align-items: flex-end;
  min-height: 146px;
  padding: 22px 24px;
  border: 0;
  border-radius: 10px;
  font-family: var(--font-sans);
  text-align: left;
  color: #ffffff;
  cursor: pointer;
  overflow: hidden;
  box-shadow: 0 6px 18px -12px rgba(0, 50, 100, 0.4);
  transition: transform 0.18s ease, box-shadow 0.18s ease, filter 0.18s ease;
}

.campus-card:not(.is-active) {
  filter: saturate(0.88) brightness(0.95);
}

.campus-card:not(.is-active):hover {
  filter: saturate(1) brightness(1);
  transform: translateY(-2px);
  box-shadow: 0 12px 26px -14px rgba(0, 50, 100, 0.5);
}

.campus-card.is-active {
  box-shadow: 0 0 0 3px #ffffff, 0 0 0 5px var(--lake), 0 14px 28px -16px rgba(0, 91, 172, 0.45);
}

.campus-card__text {
  position: relative;
  z-index: 1;
  display: grid;
  gap: 5px;
}

.campus-card__text strong {
  font-size: 23px;
  font-weight: 700;
  letter-spacing: 0.03em;
  text-shadow: 0 1px 6px rgba(0, 30, 60, 0.35);
}

.campus-card__text span {
  font-size: 13px;
  color: rgba(255, 255, 255, 0.9);
  text-shadow: 0 1px 4px rgba(0, 30, 60, 0.3);
}

.campus-count {
  position: absolute;
  top: 14px;
  left: 18px;
  z-index: 2;
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.92);
  color: var(--lake);
  font-size: 12px;
  font-weight: 600;
}

.campus-check {
  position: absolute;
  top: 14px;
  right: 18px;
  z-index: 2;
  padding: 3px 10px;
  border-radius: 4px;
  background: #ffffff;
  color: var(--lake);
  font-size: 12px;
  font-weight: 600;
  box-shadow: 0 2px 8px rgba(0, 30, 60, 0.18);
}

.filter-bar {
  padding: 14px 20px;
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  background: var(--surface);
  box-shadow: var(--shadow-card);
}

.filter-bar__row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.filter-bar__search {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

.filter-bar__search .el-input {
  width: 240px;
}

.filter-bar__cats {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  min-width: 0;
}

.filter-bar__label {
  font-size: 13px;
  color: var(--ink-3);
  flex-shrink: 0;
}

.filter-bar__cats :deep(.el-segmented) {
  max-width: 100%;
  overflow-x: auto;
}

.loading-state {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 9px;
  padding: 72px 20px;
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  background: var(--surface);
  color: var(--ink-3);
  font-size: 13px;
}

.loading-state :deep(.el-icon) {
  color: var(--lake);
}

.service-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
}

.service-card {
  display: flex;
  flex-direction: column;
  border-radius: 10px;
  border: 1px solid var(--line);
  background: var(--surface);
  box-shadow: var(--shadow-card);
  overflow: hidden;
  cursor: pointer;
  transition: border-color 0.18s ease, box-shadow 0.18s ease, transform 0.18s ease;
}

.service-card:hover {
  border-color: var(--svc-color);
  box-shadow: 0 12px 26px -16px rgba(15, 45, 80, 0.28);
  transform: translateY(-2px);
}

.service-card__banner {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 88px;
  padding: 0 20px;
  background: var(--svc-banner);
  overflow: hidden;
}

.service-card__banner-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.service-card__icon {
  position: relative;
  z-index: 1;
  display: grid;
  place-items: center;
  width: 46px;
  height: 46px;
  border-radius: 10px;
  background: #ffffff;
  color: var(--svc-color);
  box-shadow: 0 4px 12px -4px rgba(15, 40, 80, 0.16);
}

.service-card__banner-cat {
  position: relative;
  z-index: 1;
  margin-left: 12px;
  margin-right: auto;
  align-self: flex-end;
  margin-bottom: 14px;
  font-size: 13px;
  font-weight: 600;
  color: var(--svc-color);
}

.service-card__watermark {
  position: absolute;
  right: 22px;
  bottom: -16px;
  color: var(--svc-color);
  opacity: 0.13;
  transform: rotate(-10deg);
  pointer-events: none;
}

.service-card__status {
  position: absolute;
  top: 12px;
  right: 14px;
  z-index: 2;
}

.service-card__body {
  display: flex;
  flex-direction: column;
  flex: 1;
  padding: 16px 20px 16px;
}

.service-card__body h3 {
  margin: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: var(--font-sans);
  font-size: 16px;
  font-weight: 600;
  color: var(--ink);
}

.service-card:hover .service-card__body h3 {
  color: var(--svc-color);
}

.service-card__desc {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 42px;
  margin: 8px 0 0;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--ink-3);
}

.service-card__tags {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  min-height: 24px;
  margin-top: 12px;
}

.service-tag {
  padding: 2px 8px;
  border-radius: 4px;
  background: var(--svc-bg);
  color: var(--svc-color);
  font-size: 11.5px;
  font-weight: 500;
}

.service-card__campus {
  font-size: 12px;
  color: var(--ink-4);
}

.service-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid var(--line);
}

.service-card__loc {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: var(--ink-4);
}

.service-card__more {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  flex-shrink: 0;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--svc-color);
}

.empty-panel {
  padding: 32px 20px;
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  background: var(--surface);
}

@media (max-width: 1180px) {
  .service-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 820px) {
  .campus-toggle {
    grid-template-columns: 1fr;
  }

  .filter-bar__search {
    justify-content: stretch;
    width: 100%;
  }

  .filter-bar__search .el-input {
    flex: 1;
    width: auto;
  }
}

@media (max-width: 720px) {
  .service-panel {
    padding: 20px;
  }

  .service-grid {
    grid-template-columns: 1fr;
  }
}
</style>
