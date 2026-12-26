<template>
  <section v-if="!props.compact" class="knowledge-strip">
    <div class="knowledge-strip__title">
      <span class="strip-icon">
        <el-icon :size="16"><Document /></el-icon>
      </span>
      <strong>知识库文档</strong>
      <span class="doc-count">{{ props.documents.length }} 份</span>
    </div>
    <div class="knowledge-strip__actions">
      <input
        ref="fileInput"
        type="file"
        multiple
        accept=".md,.markdown,.pdf,.txt,.xlsx,.xls"
        hidden
        @change="onFileSelected"
      >
      <span class="knowledge-strip__hint">支持 PDF、Markdown、TXT、Excel</span>
      <el-select v-model="visibilityModel" size="small" class="visibility-select" aria-label="文档可见范围">
        <el-option label="公开" value="PUBLIC" />
        <el-option label="私有" value="PRIVATE" />
      </el-select>
      <el-button size="small" @click="emit('update:visible', true)">文档管理</el-button>
      <el-button size="small" @click="emit('refresh')">刷新</el-button>
      <el-button size="small" type="primary" :disabled="props.uploading" @click="triggerUpload">
        <el-icon v-if="props.uploading" class="is-loading"><Loading /></el-icon>
        <span>{{ props.uploading ? '上传中…' : '上传文档' }}</span>
      </el-button>
    </div>
  </section>

  <div v-else class="knowledge-inline">
    <input
      ref="compactFileInput"
      type="file"
      multiple
      accept=".md,.markdown,.pdf,.txt,.xlsx,.xls"
      hidden
      @change="onCompactFileSelected"
    >
    <el-select v-model="visibilityModel" size="small" class="visibility-select" aria-label="文档可见范围">
      <el-option label="公开" value="PUBLIC" />
      <el-option label="私有" value="PRIVATE" />
    </el-select>
    <el-button size="small" plain @click="emit('update:visible', true)">文档管理（{{ props.documents.length }}）</el-button>
    <el-button size="small" type="primary" plain :disabled="props.uploading" @click="triggerCompactUpload">
      <el-icon v-if="props.uploading" class="is-loading"><Loading /></el-icon>
      <span>{{ props.uploading ? '上传中…' : '上传文档' }}</span>
    </el-button>
  </div>

  <el-dialog
    :model-value="props.visible"
    title="知识库文档管理"
    width="720px"
    @update:model-value="emit('update:visible', $event)"
  >
    <el-table v-if="props.documents.length" :data="props.documents" size="small">
      <el-table-column prop="title" label="文档" min-width="220" />
      <el-table-column prop="fileType" label="类型" width="100" />
      <el-table-column label="可见" width="80">
        <template #default="{ row }">
          <el-tag size="small" :type="row.visibility === 'PRIVATE' ? 'info' : 'success'">
            {{ row.visibility === 'PRIVATE' ? '私有' : '公开' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="props.statusType(row.status)">{{ props.statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="90">
        <template #default="{ row }">
          <el-button type="danger" link @click="emit('delete', row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-else description="暂无知识库文档" :image-size="70" />
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { Document, Loading } from '@element-plus/icons-vue'
import type { DocumentItem, UploadVisibility } from '../composables'

const props = withDefaults(defineProps<{
  documents: DocumentItem[]
  uploading: boolean
  visible: boolean
  uploadVisibility: UploadVisibility
  statusType: (status?: string) => 'success' | 'warning' | 'danger' | 'info'
  statusLabel: (status?: string) => string
  compact?: boolean
}>(), { compact: false })

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'update:uploadVisibility', value: UploadVisibility): void
  (e: 'refresh'): void
  (e: 'pick', files: FileList): void
  (e: 'delete', doc: DocumentItem): void
}>()

const visibilityModel = computed({
  get: () => props.uploadVisibility,
  set: (value: UploadVisibility) => emit('update:uploadVisibility', value),
})

const fileInput = ref<HTMLInputElement | null>(null)
const compactFileInput = ref<HTMLInputElement | null>(null)

function triggerUpload() { fileInput.value?.click() }
function triggerCompactUpload() { compactFileInput.value?.click() }

function onFileSelected(event: Event) {
  const target = event.target as HTMLInputElement
  if (target.files) emit('pick', target.files)
  target.value = ''
}

function onCompactFileSelected(event: Event) {
  onFileSelected(event)
}
</script>

<style scoped>
.knowledge-strip {
  flex: 0 0 auto;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 10px 14px;
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  background: var(--surface);
  box-shadow: var(--shadow-card);
}

.knowledge-strip__title,
.knowledge-strip__actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.knowledge-strip__title strong {
  font-family: var(--font-sans);
  font-size: 14px;
  font-weight: 600;
  color: var(--ink);
}

.strip-icon {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border-radius: 4px;
  background: var(--brand-soft);
  color: var(--lake);
}

.doc-count {
  padding: 1px 8px;
  border: 1px solid var(--brand-border);
  border-radius: 4px;
  background: var(--brand-soft);
  color: var(--lake);
  font-family: var(--font-sans);
  font-size: 12px;
}

.knowledge-strip__hint {
  color: var(--ink-4);
  font-size: 12px;
}

.knowledge-strip__actions :deep(.el-button + .el-button),
.knowledge-inline :deep(.el-button + .el-button) {
  margin-left: 0;
}

.visibility-select {
  width: 76px;
}

.knowledge-inline {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.knowledge-inline :deep(.el-button .el-icon + span),
.knowledge-strip__actions :deep(.el-button .el-icon + span) {
  margin-left: 4px;
}

@media (max-width: 720px) {
  .knowledge-strip {
    align-items: flex-start;
    flex-direction: column;
    gap: 8px;
  }

  .knowledge-strip__hint {
    display: none;
  }
}
</style>
