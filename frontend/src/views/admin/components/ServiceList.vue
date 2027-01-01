<script setup lang="ts">
import { Edit } from '@element-plus/icons-vue'
import type { ServiceCard } from '@/common/types'
import { serviceCategoryIcon } from '@/common/serviceIcon'

/** 服务列表：卡片 + 空状态 + 分页 */
const props = defineProps<{
  services: ServiceCard[]
  loading: boolean
  total: number
  pageNo: number
  pageSize: number
  assetUrl: (path?: string) => string
}>()

const emit = defineEmits<{
  (e: 'edit', item: ServiceCard): void
  (e: 'page-change', page: number): void
  (e: 'size-change', size: number): void
}>()
</script>

<template>
  <div>
    <div class="service-stack">
      <article v-for="item in props.services" :key="item.id" class="service-item">
        <img
          v-if="item.imageUrl"
          :src="props.assetUrl(item.imageUrl)"
          class="service-item__cover-img"
          alt="封面"
        >
        <div v-else class="service-item__cover">
          <el-icon :size="28"><component :is="serviceCategoryIcon(item)" /></el-icon>
        </div>
        <div class="service-item__main">
          <div class="service-item__head">
            <div class="service-item__title">
              <span class="service-item__code">{{ item.code }}</span>
              <strong>{{ item.name }}</strong>
              <p>{{ item.category }} / {{ item.location }}</p>
            </div>
            <el-tag
              :type="item.status === 'available' ? 'success' : 'warning'"
              effect="light"
            >
              {{ item.status === 'available' ? '可用' : '维护中' }}
            </el-tag>
          </div>
          <p class="service-item__desc">{{ item.description }}</p>
          <div class="service-item__meta">
            <span
              class="service-item__meta-item"
              :class="item.status === 'available' ? 'is-primary' : 'is-maintenance'"
            >{{ item.priceLabel }}</span>
            <span v-if="item.capacity" class="service-item__meta-item">容量 {{ item.capacity }} 人</span>
            <span
              v-for="tag in item.tags.slice(0, 2)"
              :key="tag"
              class="service-item__tag"
            >{{ tag }}</span>
          </div>
        </div>
        <div class="service-item__action">
          <el-button plain :icon="Edit" @click="emit('edit', item)">
            编辑
          </el-button>
        </div>
      </article>

      <el-empty
        v-if="!props.loading && props.services.length === 0"
        description="没有符合条件的服务"
      />
    </div>

    <el-pagination
      v-if="props.total > 0"
      class="list-pagination"
      background
      :current-page="props.pageNo"
      :page-size="props.pageSize"
      :page-sizes="[5, 10, 20]"
      :total="props.total"
      layout="total, sizes, prev, pager, next"
      @current-change="emit('page-change', $event)"
      @size-change="emit('size-change', $event)"
    />
  </div>
</template>

<style scoped lang="scss">
.service-stack {
  display: grid;
  gap: 12px;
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

.service-item {
  position: relative;
  display: grid;
  grid-template-columns: auto 1fr auto;
  gap: 16px;
  align-items: center;
  padding: 16px 18px;
  border: 1px solid var(--line);
  border-left: 3px solid transparent;
  border-radius: var(--radius-md);
  background: var(--surface);
  transition:
    transform 0.18s var(--ease-out),
    border-color 0.18s ease,
    background-color 0.18s ease,
    box-shadow 0.18s ease;
}

.service-item:hover {
  border-color: var(--brand-300);
  border-left-color: var(--gold-deep);
  background: var(--surface);
  box-shadow: var(--shadow-card-hover);
  transform: translateY(-2px);
}

.service-item__cover {
  display: grid;
  place-items: center;
  width: 72px;
  height: 72px;
  flex-shrink: 0;
  border-radius: 3px;
  border: 1px solid var(--brand-border);
  background: linear-gradient(135deg, #f2f8ff 0%, var(--brand-soft) 100%);
  color: var(--lake);
}

.service-item__cover-img {
  width: 72px;
  height: 72px;
  flex-shrink: 0;
  object-fit: cover;
  border: 1px solid var(--line);
  border-radius: 3px;
}

.service-item__main {
  display: grid;
  gap: 8px;
  min-width: 0;
}

.service-item__head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}

.service-item__title {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 8px;
  min-width: 0;
}

.service-item__code {
  padding: 1px 6px;
  border: 1px solid var(--brand-border);
  border-radius: 2px;
  background: var(--brand-soft);
  color: var(--lake);
  font-family: var(--font-latin);
  font-size: 10.5px;
  letter-spacing: 0.04em;
}

.service-item__title strong {
  font-family: var(--font-serif);
  font-size: 16px;
  font-weight: 700;
  color: var(--ink);
}

.service-item__title p {
  flex-basis: 100%;
  margin: 0;
  color: var(--ink-4);
  font-size: 11.5px;
}

.service-item__desc {
  display: -webkit-box;
  margin: 0;
  overflow: hidden;
  color: var(--ink-3);
  font-size: 12.5px;
  line-height: 1.65;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.service-item__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  color: var(--ink-3);
  font-size: 12px;
}

.service-item__meta-item {
  padding: 2px 8px;
  border: 1px solid var(--line);
  border-radius: 2px;
  background: var(--surface-2);
  font-size: 11.5px;
}

.service-item__meta-item.is-primary {
  border-color: #cfe4d6;
  background: #edf6f0;
  color: var(--celadon);
  font-weight: 500;
}

.service-item__meta-item.is-maintenance {
  border-color: #efdac2;
  background: var(--gold-soft);
  color: #a1620d;
  font-weight: 500;
}

.service-item__tag {
  color: var(--ink-4);
  font-size: 11.5px;
}

.service-item__action {
  display: flex;
  align-items: center;
  gap: 10px;
}

@media (max-width: 960px) {
  .service-item,
  .service-item__head,
  .service-item__action {
    display: flex;
    flex-direction: column;
    align-items: stretch;
  }

  .service-item__cover,
  .service-item__cover-img {
    width: 56px;
    height: 56px;
  }
}
</style>
