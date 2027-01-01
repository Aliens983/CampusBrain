<template>
  <el-card
    class="surface-card"
    shadow="never"
  >
    <template #header>
      <div class="card-head">
        <div class="card-head__title">
          <h3>常用服务</h3>
          <p>点击查看服务详情并提交预约</p>
        </div>
        <el-button
          link
          type="primary"
          @click="emit('view-all')"
        >
          全部服务 →
        </el-button>
      </div>
    </template>
    <div class="service-grid">
      <article
        v-for="service in services.slice(0, 4)"
        :key="service.id"
        class="service-card"
        @click="emit('select', service)"
      >
        <img
          v-if="service.imageUrl"
          :src="assetUrl(service.imageUrl)"
          class="service-card__cover-img"
          alt="服务封面"
        >
        <div
          v-else
          class="service-card__icon"
          :style="{ background: serviceCategoryTheme(service).bg, color: serviceCategoryTheme(service).color }"
        >
          <el-icon :size="24">
            <component :is="serviceCategoryIcon(service)" />
          </el-icon>
        </div>
        <div class="service-card__content">
          <div class="service-card__head">
            <strong>{{ service.name }}</strong>
            <el-tag
              size="small"
              :type="service.status === 'available' ? 'success' : 'warning'"
            >
              {{ service.status === 'available' ? '可预约' : '维护中' }}
            </el-tag>
          </div>
          <p>{{ service.description }}</p>
          <div class="service-card__meta">
            <span>{{ service.category }}</span>
            <span v-if="service.location">{{ service.location }}</span>
          </div>
        </div>
      </article>
      <el-empty
        v-if="!services.length"
        class="service-empty"
        description="暂无可推荐服务"
        :image-size="64"
      />
    </div>
  </el-card>
</template>

<script setup lang="ts">
import type { ServiceCard } from '@/common/types'
import { assetUrl } from '../composables'
import { serviceCategoryIcon, serviceCategoryTheme } from '@/common/serviceIcon'

defineProps<{
  services: ServiceCard[]
}>()

const emit = defineEmits<{
  (e: 'select', service: ServiceCard): void
  (e: 'view-all'): void
}>()
</script>

<style scoped lang="scss">
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.card-head__title {
  display: flex;
  align-items: baseline;
  gap: 12px;
  flex-wrap: wrap;
}

.card-head h3 {
  margin: 0;
  padding-left: 10px;
  border-left: 3px solid var(--lake);
  font-family: var(--font-serif);
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 0.02em;
  color: var(--ink);
}

.card-head p {
  margin: 0;
  font-size: 12px;
  color: var(--ink-4);
}

.service-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12px;
}

.service-card {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 16px;
  border-radius: 3px;
  border: 1px solid var(--line);
  background: var(--surface);
  cursor: pointer;
  transition: border-color 0.18s ease, background-color 0.18s ease, transform 0.18s ease, box-shadow 0.18s ease;
}

.service-card:hover {
  border-color: var(--brand-400);
  background: #fbfdff;
  transform: translateY(-2px);
  box-shadow: var(--shadow-card-hover);
}

.service-card:hover .service-card__head strong {
  color: var(--lake);
}

.service-card__icon {
  width: 46px;
  height: 46px;
  border-radius: 2px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--brand-soft);
  color: var(--lake);
  flex-shrink: 0;
}

.service-card__cover-img {
  width: 46px;
  height: 46px;
  border-radius: 2px;
  object-fit: cover;
  border: 1px solid var(--line);
  flex-shrink: 0;
}

.service-card__content {
  flex: 1;
  min-width: 0;
}

.service-card__head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 8px;
}

.service-card__head strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 14px;
  font-weight: 600;
  color: var(--ink);
}

.service-card__content p {
  margin: 5px 0 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: var(--ink-3);
}

.service-card__meta {
  display: flex;
  gap: 12px;
  margin-top: 8px;
  font-size: 11.5px;
  color: var(--ink-4);
}

.service-card__meta span + span::before {
  content: "·";
  margin-right: 12px;
  color: var(--ink-4);
}

.service-empty {
  grid-column: 1 / -1;
  padding: 8px 0;
}

@media (max-width: 860px) {
  .service-grid {
    grid-template-columns: 1fr;
  }

  .card-head p {
    display: none;
  }
}
</style>
