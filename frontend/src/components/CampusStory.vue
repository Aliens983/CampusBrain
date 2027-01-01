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
  padding: 26px 28px 28px;
  border: 1px solid var(--line);
  border-top: 3px solid var(--lake);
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
  padding-left: 12px;
  border-left: 4px solid var(--lake);
  font-family: var(--font-serif);
  font-size: 21px;
  font-weight: 700;
  letter-spacing: 0.04em;
  color: var(--ink);
}

.campus-story__motto {
  padding: 3px 11px;
  border: 1px solid #f0d9bd;
  border-left: 3px solid var(--gold-deep);
  border-radius: 2px;
  background: var(--gold-soft);
  color: #8a5a1f;
  font-size: 12px;
  font-weight: 500;
  letter-spacing: 0.04em;
}

.campus-story__desc {
  margin: 0;
  font-size: 13px;
  color: var(--ink-3);
}

.campus-story__grid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  grid-template-rows: repeat(2, 156px);
  gap: 14px;
}

.campus-story--compact .campus-story__grid {
  grid-template-rows: repeat(2, 124px);
}

.story-tile {
  position: relative;
  margin: 0;
  border-radius: 3px;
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
  transition: transform 0.5s var(--ease-out);
}

.story-tile:hover img {
  transform: scale(1.06);
}

.story-tile::after {
  content: "";
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(3, 26, 52, 0) 45%, rgba(3, 28, 56, 0.78) 100%);
  pointer-events: none;
}

.story-tile figcaption {
  position: absolute;
  z-index: 1;
  inset: auto 0 0 0;
  display: flex;
  align-items: baseline;
  gap: 8px;
  padding: 18px 14px 12px;
  border-left: 3px solid transparent;
  transition: border-color 0.24s ease, padding-left 0.24s ease;
  color: #ffffff;
}

.story-tile:hover figcaption {
  border-left-color: var(--gold);
  padding-left: 17px;
}

.story-tile figcaption span {
  font-size: 11px;
  letter-spacing: 0.04em;
  color: rgba(255, 255, 255, 0.78);
  flex-shrink: 0;
}

.story-tile figcaption strong {
  font-family: var(--font-serif);
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 0.02em;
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
    height: 156px;
  }
}
</style>
