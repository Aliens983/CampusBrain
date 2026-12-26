<template>
  <div class="dash-top">
    <section class="dash-banner-head">
      <div class="dash-banner-head__text">
        <div class="dash-hero__badge">
          杭州师范大学 · 校园综合服务平台
        </div>
        <h1>欢迎使用智汇校园</h1>
        <p class="dash-hero__lede">
          今天是 {{ dateLabel }} · 提供教室空间、设备借用、教师咨询、活动报名与 AI 问答一站式服务
        </p>
      </div>
      <div class="hero-actions">
        <button
          type="button"
          class="hero-btn hero-btn--solid"
          @click="emit('navigate', '/services')"
        >
          前往服务中心
        </button>
        <button
          type="button"
          class="hero-btn hero-btn--outline"
          @click="emit('navigate', '/assistant')"
        >
          AI 智能助手
        </button>
        <button
          type="button"
          class="hero-link"
          @click="emit('navigate', '/bookings')"
        >
          我的预约 →
        </button>
      </div>
    </section>

    <section class="hero-visual">
      <div
        v-if="banners.length"
        class="banner-strip"
        aria-label="校园轮播横幅"
      >
        <el-carousel
          class="banner-carousel"
          :autoplay="banners.length > 1"
          :interval="5000"
          :arrow="banners.length > 1 ? 'hover' : 'never'"
          :indicator-position="banners.length > 1 ? '' : 'none'"
          trigger="click"
        >
          <el-carousel-item
            v-for="(img, i) in banners"
            :key="i"
          >
            <img
              :src="img"
              class="banner-photo"
              :style="{ objectPosition: bannerObjectPosition(img) }"
              :alt="'校园横幅 ' + (i + 1)"
              draggable="false"
            >
          </el-carousel-item>
        </el-carousel>
      </div>

      <div class="schedule-card">
        <div class="schedule-card__head">
          <span class="schedule-card__label">今日预约安排</span>
          <span class="schedule-card__date">{{ dateShort }}</span>
        </div>
        <ul class="schedule-list">
          <li
            v-for="item in todayBookings"
            :key="item.id"
            class="schedule-item"
            @click="emit('open-booking', item.id)"
          >
            <span class="schedule-item__time">{{ item.timeRange || '全天' }}</span>
            <span class="schedule-item__main">
              <strong>{{ item.serviceName }}</strong>
              <small>{{ item.location || '校园内' }}</small>
            </span>
            <el-icon class="schedule-item__arrow">
              <ArrowRight />
            </el-icon>
          </li>
          <li
            v-if="todayBookings.length === 0"
            class="schedule-empty"
          >
            <p>今日暂无预约安排</p>
            <el-button link type="primary" @click="emit('navigate', '/services')">
              去服务中心预约 →
            </el-button>
          </li>
        </ul>
        <div
          v-if="todayBookings.length"
          class="schedule-card__foot"
        >
          <el-button link type="primary" @click="emit('navigate', '/bookings')">
            查看全部预约记录 →
          </el-button>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import type { BookingRecord } from '@/common/types'
import { ArrowRight } from '@element-plus/icons-vue'
import { bannerObjectPosition } from '@/common/bannerPosition'

defineProps<{
  banners: string[]
  todayBookings: BookingRecord[]
}>()

const emit = defineEmits<{
  (e: 'navigate', path: string): void
  (e: 'open-booking', id: number): void
}>()

const now = new Date()
const dateLabel = new Intl.DateTimeFormat('zh-CN', {
  year: 'numeric',
  month: 'long',
  day: 'numeric',
  weekday: 'long',
}).format(now)
const dateShort = `${now.getMonth() + 1}月${now.getDate()}日`
</script>

<style scoped lang="scss">
.dash-top {
  display: grid;
  gap: 16px;
}

.dash-banner-head {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  flex-wrap: wrap;
  padding: 22px 28px;
  border-radius: 10px;
  background: linear-gradient(118deg, #004a8c 0%, #005bac 58%, #1e79c9 100%);
  color: #ffffff;
  box-shadow: var(--shadow-card);
}

.dash-banner-head::after {
  content: "";
  position: absolute;
  right: 12%;
  top: -120px;
  width: 300px;
  height: 300px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(255, 255, 255, 0.14) 0%, rgba(255, 255, 255, 0) 68%);
  pointer-events: none;
}

.dash-banner-head__text {
  position: relative;
  z-index: 1;
}

.dash-hero__badge {
  width: fit-content;
  padding: 2px 9px;
  border-radius: 4px;
  background: rgba(255, 255, 255, 0.15);
  border: 1px solid rgba(255, 255, 255, 0.28);
  font-size: 11.5px;
  color: #ffffff;
}

.dash-banner-head h1 {
  margin: 8px 0 6px;
  font-family: var(--font-sans);
  font-size: 25px;
  font-weight: 700;
  color: #ffffff;
}

.dash-hero__lede {
  margin: 0;
  color: rgba(255, 255, 255, 0.88);
  font-size: 13px;
}

.hero-actions {
  position: relative;
  z-index: 1;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
}

.hero-btn {
  height: 36px;
  padding: 0 18px;
  border-radius: 4px;
  font-family: var(--font-sans);
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  transition: background-color 0.16s ease, border-color 0.16s ease;
}

.hero-btn--solid {
  border: 1px solid #ffffff;
  background: #ffffff;
  color: #005bac;
}

.hero-btn--solid:hover {
  background: #eef5fc;
}

.hero-btn--outline {
  border: 1px solid rgba(255, 255, 255, 0.5);
  background: rgba(255, 255, 255, 0.12);
  color: #ffffff;
}

.hero-btn--outline:hover {
  background: rgba(255, 255, 255, 0.22);
}

.hero-link {
  padding: 0 4px;
  border: 0;
  background: transparent;
  color: #ffffff;
  font-family: var(--font-sans);
  font-size: 13px;
  cursor: pointer;
}

.hero-link:hover {
  text-decoration: underline;
}

.hero-visual {
  display: grid;
  grid-template-columns: minmax(0, 1.85fr) minmax(300px, 1fr);
  gap: 16px;
}

.banner-strip {
  border: 1px solid var(--line);
  border-radius: 10px;
  background: var(--surface);
  box-shadow: var(--shadow-card);
  overflow: hidden;
}

.banner-carousel,
.banner-carousel :deep(.el-carousel__container),
.banner-carousel :deep(.el-carousel__item) {
  height: 360px;
}

.banner-photo {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.schedule-card {
  display: flex;
  flex-direction: column;
  height: 360px;
  padding: 18px 22px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: var(--surface);
  box-shadow: var(--shadow-card);
  overflow: hidden;
}

.schedule-card__head {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 12px;
  border-bottom: 2px solid var(--brand-soft);
}

.schedule-card__label {
  padding-left: 8px;
  border-left: 3px solid var(--lake);
  font-size: 15px;
  font-weight: 600;
  color: var(--ink);
}

.schedule-card__date {
  font-size: 12.5px;
  color: var(--ink-3);
}

.schedule-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  margin: 0;
  padding: 0;
  list-style: none;
}

.schedule-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 11px 0;
  border-bottom: 1px solid var(--line);
  cursor: pointer;
}

.schedule-item:last-child {
  border-bottom: 0;
}

.schedule-item:hover strong {
  color: var(--lake);
}

.schedule-item__time {
  min-width: 84px;
  font-size: 12px;
  color: var(--lake);
  font-weight: 500;
}

.schedule-item__main {
  display: grid;
  flex: 1;
  min-width: 0;
  line-height: 1.4;
}

.schedule-item__main strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
}

.schedule-item__main small {
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--ink-4);
}

.schedule-item__arrow {
  font-size: 13px;
  color: var(--ink-4);
}

.schedule-empty {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  justify-content: center;
  gap: 4px;
  padding: 20px 0 10px;
}

.schedule-empty p {
  margin: 0;
  font-size: 13px;
  color: var(--ink-3);
}

.schedule-card__foot {
  flex-shrink: 0;
  padding-top: 8px;
  border-top: 1px solid var(--line);
  text-align: right;
}

@media (max-width: 980px) {
  .hero-visual {
    grid-template-columns: 1fr;
  }

  .banner-carousel,
  .banner-carousel :deep(.el-carousel__container),
  .banner-carousel :deep(.el-carousel__item) {
    height: 260px;
  }

  .schedule-card {
    height: auto;
    min-height: 220px;
  }
}
</style>
