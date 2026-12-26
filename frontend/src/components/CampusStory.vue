<template>
  <section class="campus-story" :class="{ 'campus-story--compact': compact }">
    <header class="campus-story__head">
      <div class="campus-story__title">
        <h2>校园风光</h2>
        <span class="campus-story__motto">校训：勤慎诚恕 · 博雅精进</span>
      </div>
      <p class="campus-story__desc">
        仓前的叠书成塔与慎园廊桥，下沙的蕙风湖与荷塘天鹅，一校两区的日常风景。
      </p>
    </header>

    <div class="campus-story__grid">
      <figure
        v-for="(tile, idx) in tiles"
        :key="tile.title"
        class="story-tile"
        :class="'story-tile--' + idx"
      >
        <img :src="tile.img" :alt="tile.alt" loading="lazy">
        <figcaption>
          <span>{{ tile.campus }}</span>
          <strong>{{ tile.title }}</strong>
        </figcaption>
      </figure>
    </div>
  </section>
</template>

<script setup lang="ts">
import cqLibrary from '@/assets/images/campus/cq-library.jpg'
import cqShenyuan from '@/assets/images/campus/cq-shenyuan.jpg'
import xsLake from '@/assets/images/campus/xs-lake.jpg'
import xsSwan from '@/assets/images/campus/xs-swan.jpg'

withDefaults(defineProps<{
  /** 紧凑模式：图片行高略小，适合放在服务中心等列表页底部 */
  compact?: boolean
}>(), { compact: false })

const tiles = [
  { img: cqLibrary, campus: '仓前校区', title: '叠书成塔 · 图书馆', alt: '杭州师范大学仓前校区图书馆' },
  { img: cqShenyuan, campus: '仓前慎园', title: '红砖与廊桥', alt: '杭州师范大学仓前校区慎园廊桥' },
  { img: xsLake, campus: '下沙校区', title: '蕙风湖景', alt: '杭州师范大学下沙校区蕙风湖' },
  { img: xsSwan, campus: '下沙蕙风湖', title: '黑天鹅一家', alt: '下沙校区蕙风湖的黑天鹅与幼崽' },
]
</script>

<style scoped lang="scss">
.campus-story {
  padding: 22px 24px 24px;
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  background: var(--surface);
  box-shadow: var(--shadow-card);
}

.campus-story__head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.campus-story__title {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.campus-story__title h2 {
  margin: 0;
  padding-left: 10px;
  border-left: 3px solid var(--lake);
  font-family: var(--font-sans);
  font-size: 18px;
  font-weight: 600;
  color: var(--ink);
}

.campus-story__motto {
  padding: 3px 10px;
  border-radius: 4px;
  background: var(--brand-soft);
  color: var(--lake);
  font-size: 12px;
  font-weight: 500;
}

.campus-story__desc {
  margin: 0;
  font-size: 12.5px;
  color: var(--ink-3);
}

.campus-story__grid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  grid-template-rows: repeat(2, 132px);
  gap: 12px;
}

.campus-story--compact .campus-story__grid {
  grid-template-rows: repeat(2, 116px);
}

.story-tile {
  position: relative;
  margin: 0;
  border-radius: 8px;
  overflow: hidden;
  background: #e8eef5;
}

.story-tile--0 { grid-column: span 5; grid-row: span 2; }
.story-tile--1 { grid-column: span 4; }
.story-tile--2 { grid-column: span 3; }
.story-tile--3 { grid-column: span 7; }

.story-tile img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.35s ease;
}

.story-tile:hover img {
  transform: scale(1.04);
}

.story-tile figcaption {
  position: absolute;
  inset: auto 0 0 0;
  display: flex;
  align-items: baseline;
  gap: 8px;
  padding: 22px 12px 10px;
  background: linear-gradient(180deg, rgba(0, 40, 80, 0) 0%, rgba(0, 38, 76, 0.72) 100%);
  color: #ffffff;
}

.story-tile figcaption span {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.82);
  flex-shrink: 0;
}

.story-tile figcaption strong {
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

@media (max-width: 900px) {
  .campus-story__grid,
  .campus-story--compact .campus-story__grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    grid-template-rows: none;
  }

  .story-tile--0,
  .story-tile--1,
  .story-tile--2,
  .story-tile--3 {
    grid-column: span 1;
    grid-row: span 1;
    height: 150px;
  }
}
</style>
