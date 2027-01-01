<template>
  <section
    class="dash-hero"
    aria-label="智汇校园欢迎横幅"
  >
    <div class="dash-hero__media">
      <el-carousel
        v-if="slides.length > 1"
        ref="carouselRef"
        class="dash-hero__carousel"
        height="100%"
        :autoplay="true"
        :interval="5500"
        arrow="never"
        indicator-position="none"
        trigger="click"
        @change="onCarouselChange"
      >
        <el-carousel-item
          v-for="(img, i) in slides"
          :key="i"
        >
          <img
            :src="img"
            class="dash-hero__photo"
            :style="{ objectPosition: bannerObjectPosition(img) }"
            :alt="'校园横幅 ' + (i + 1)"
            draggable="false"
          >
        </el-carousel-item>
      </el-carousel>
      <img
        v-else
        :src="slides[0]"
        class="dash-hero__photo dash-hero__photo--single"
        :style="{ objectPosition: bannerObjectPosition(slides[0]) }"
        alt="杭州师范大学校园风光"
        draggable="false"
      >
    </div>
    <div class="dash-hero__veil" />

    <div
      v-if="slides.length > 1"
      class="dash-hero__dots"
      role="group"
      aria-label="横幅切换"
    >
      <button
        v-for="(_, i) in slides"
        :key="i"
        type="button"
        class="dash-hero__dot"
        :class="{ 'is-active': i === activeSlide }"
        :aria-label="'切换到第 ' + (i + 1) + ' 张校园横幅'"
        :aria-current="i === activeSlide ? 'true' : undefined"
        @click="goSlide(i)"
      />
    </div>

    <div class="dash-hero__inner">
      <div class="dash-hero__copy">
        <p class="dash-hero__eyebrow">
          <span class="dash-hero__eyebrow-mark" />
          杭州师范大学 · 校园综合服务平台
        </p>
        <h1>智汇校园</h1>
        <p class="dash-hero__en">CAMPUS BRAIN · ONE-STOP INTELLIGENT CAMPUS SERVICE</p>
        <p class="dash-hero__lede">
          今天是 {{ dateLabel }} · 提供教室空间、设备借用、教师咨询、活动报名与 AI 问答一站式服务
        </p>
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
      </div>

      <aside
        class="schedule-card"
        aria-label="今日预约安排"
      >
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
      </aside>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import type { BookingRecord } from '@/common/types'
import { ArrowRight } from '@element-plus/icons-vue'
import { bannerObjectPosition } from '@/common/bannerPosition'
import cqHero from '@/assets/images/campus/cq-hero.jpg'
import xsHero from '@/assets/images/campus/xs-hero.jpg'

const props = defineProps<{
  banners: string[]
  todayBookings: BookingRecord[]
}>()

const emit = defineEmits<{
  (e: 'navigate', path: string): void
  (e: 'open-booking', id: number): void
}>()

// 接口未返回轮播图时使用校方实景图兜底，保证首屏始终有校园影像
const fallbackBanners = [xsHero, cqHero]
const slides = computed(() => (props.banners.length ? props.banners : fallbackBanners))

const carouselRef = ref<{ setActiveItem: (index: number) => void } | null>(null)
const activeSlide = ref(0)

function goSlide(index: number) {
  carouselRef.value?.setActiveItem(index)
}

function onCarouselChange(index: number) {
  activeSlide.value = index
}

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
.dash-hero {
  position: relative;
  min-height: 414px;
  border-radius: 4px;
  overflow: hidden;
  isolation: isolate;
  background: var(--hz-blue-deep);
  box-shadow: 0 26px 60px -34px rgba(4, 40, 80, 0.7);
}

.dash-hero__media {
  position: absolute;
  inset: 0;
  z-index: -2;
}

.dash-hero__carousel,
.dash-hero__carousel :deep(.el-carousel__container),
.dash-hero__carousel :deep(.el-carousel__item) {
  height: 100%;
}

.dash-hero__photo {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  animation: heroDrift 18s ease-in-out infinite alternate;
}

.dash-hero__photo--single {
  object-fit: cover;
}

@keyframes heroDrift {
  from {
    transform: scale(1.02);
  }
  to {
    transform: scale(1.08);
  }
}

.dash-hero__veil {
  position: absolute;
  inset: 0;
  z-index: -1;
  pointer-events: none;
  background:
    linear-gradient(92deg, rgba(3, 26, 52, 0.92) 0%, rgba(5, 48, 94, 0.72) 44%, rgba(7, 90, 166, 0.24) 100%),
    linear-gradient(180deg, rgba(0, 0, 0, 0.12) 0%, transparent 26%, transparent 72%, rgba(0, 20, 45, 0.36) 100%);
}

.dash-hero__dots {
  position: absolute;
  left: 48px;
  bottom: 20px;
  z-index: 2;
  display: flex;
  align-items: center;
  gap: 6px;
}

.dash-hero__dot {
  width: 9px;
  height: 9px;
  padding: 0;
  border: 0;
  border-radius: 5px;
  background: rgba(255, 255, 255, 0.6);
  cursor: pointer;
  transition: width 0.24s ease, background-color 0.24s ease;
}

.dash-hero__dot:hover {
  background: #ffffff;
}

.dash-hero__dot.is-active {
  width: 26px;
  background: var(--gold);
}

.dash-hero__inner {
  position: relative;
  z-index: 1;
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(300px, 340px);
  align-items: center;
  gap: 40px;
  padding: 44px 48px 52px;
}

.dash-hero__copy {
  max-width: 580px;
  color: #ffffff;
}

.dash-hero__eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  margin: 0 0 18px;
  padding: 4px 12px 4px 10px;
  border: 1px solid rgba(255, 255, 255, 0.26);
  border-left: 3px solid var(--gold);
  border-radius: 2px;
  background: rgba(255, 255, 255, 0.09);
  font-size: 12px;
  letter-spacing: 0.08em;
  color: rgba(255, 255, 255, 0.92);
}

.dash-hero__eyebrow-mark {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--gold);
  flex-shrink: 0;
}

.dash-hero__copy h1 {
  margin: 0;
  font-family: var(--font-serif);
  font-size: 46px;
  font-weight: 700;
  line-height: 1.18;
  letter-spacing: 0.16em;
  color: #ffffff;
  text-shadow: 0 12px 40px rgba(0, 16, 40, 0.5);
}

.dash-hero__en {
  margin: 10px 0 0;
  font-family: var(--font-latin);
  font-size: 10.5px;
  letter-spacing: 0.24em;
  color: rgba(255, 255, 255, 0.58);
}

.dash-hero__lede {
  margin: 16px 0 0;
  max-width: 520px;
  font-size: 14px;
  line-height: 1.85;
  color: rgba(255, 255, 255, 0.86);
}

.hero-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  margin-top: 24px;
}

.hero-btn {
  height: 40px;
  padding: 0 22px;
  border-radius: 2px;
  font-family: var(--font-sans);
  font-size: 13.5px;
  font-weight: 600;
  letter-spacing: 0.04em;
  cursor: pointer;
  transition: background-color 0.18s ease, border-color 0.18s ease, color 0.18s ease, transform 0.18s ease;
}

.hero-btn--solid {
  border: 1px solid #ffffff;
  background: #ffffff;
  color: var(--lake-deep);
  box-shadow: 0 12px 26px -18px rgba(0, 0, 0, 0.55);
}

.hero-btn--solid:hover {
  background: #f3f9ff;
  transform: translateY(-1px);
}

.hero-btn--outline {
  border: 1px solid rgba(255, 255, 255, 0.56);
  background: rgba(255, 255, 255, 0.1);
  color: #ffffff;
}

.hero-btn--outline:hover {
  background: rgba(255, 255, 255, 0.2);
  border-color: rgba(238, 187, 124, 0.9);
}

.hero-link {
  padding: 0 4px;
  border: 0;
  background: transparent;
  color: rgba(255, 255, 255, 0.92);
  font-family: var(--font-sans);
  font-size: 13px;
  cursor: pointer;
}

.hero-link:hover {
  color: var(--gold);
  text-decoration: underline;
  text-underline-offset: 4px;
}

.schedule-card {
  display: flex;
  flex-direction: column;
  width: 100%;
  max-height: 320px;
  padding: 18px 20px 14px;
  border: 1px solid rgba(255, 255, 255, 0.55);
  border-top: 3px solid var(--gold);
  border-radius: 3px;
  background: rgba(255, 255, 255, 0.94);
  box-shadow: 0 24px 54px -30px rgba(0, 20, 45, 0.7);
  backdrop-filter: blur(10px);
  color: var(--ink);
  overflow: hidden;
}

.schedule-card__head {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--line);
}

.schedule-card__label {
  padding-left: 9px;
  border-left: 3px solid var(--lake);
  font-family: var(--font-serif);
  font-size: 16px;
  font-weight: 700;
  letter-spacing: 0.02em;
  color: var(--ink);
}

.schedule-card__date {
  font-size: 12px;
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
  min-width: 82px;
  font-size: 12px;
  font-weight: 600;
  color: var(--lake);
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

@media (max-width: 1100px) {
  .dash-hero__inner {
    grid-template-columns: minmax(0, 1fr) minmax(280px, 310px);
    gap: 28px;
    padding: 36px 34px 46px;
  }

  .dash-hero__copy h1 {
    font-size: 38px;
  }
}

@media (max-width: 900px) {
  .dash-hero {
    min-height: 0;
  }

  .dash-hero__inner {
    grid-template-columns: 1fr;
    gap: 22px;
    padding: 32px 26px 42px;
  }

  .dash-hero__copy {
    max-width: 100%;
  }

  .dash-hero__dots {
    left: 26px;
    bottom: 14px;
  }

  .schedule-card {
    max-height: none;
  }
}

@media (max-width: 640px) {
  .dash-hero__inner {
    padding: 28px 20px 38px;
  }

  .dash-hero__copy h1 {
    font-size: 32px;
    letter-spacing: 0.12em;
  }

  .dash-hero__en {
    display: none;
  }

  .schedule-card {
    max-height: 240px;
    padding: 14px 16px 12px;
  }

  .dash-hero__dots {
    left: 20px;
    bottom: 12px;
  }
}
</style>
