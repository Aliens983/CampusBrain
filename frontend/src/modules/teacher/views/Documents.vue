<template>
  <div class="teacher-page">
    <section class="page-head">
      <div>
        <span class="page-eyebrow">TEACHER WORKSPACE · 我的文档</span>
        <h1>我的文档</h1>
        <p>上传的私有资料仅本人可见、可在自己的 AI 问答中检索，且仅本人可下载或删除。</p>
      </div>
      <div class="page-head__actions">
        <el-button :loading="loading" @click="onRefresh">刷新</el-button>
        <el-button type="primary" @click="uploadDialogVisible = true">上传文档</el-button>
      </div>
    </section>

    <div class="doc-summary">
      <div class="doc-summary__item" :class="{ 'is-active': statusFilter === '' }" @click="applyStatusCard('')">
        <span>我的文档</span><strong>{{ summary.total }}</strong>
      </div>
      <div class="doc-summary__item" :class="{ 'is-active': statusFilter === 'READY' }" @click="applyStatusCard('READY')">
        <span>已就绪</span><strong>{{ summary.ready }}</strong>
      </div>
      <div class="doc-summary__item" :class="{ 'is-active': statusFilter === 'PROCESSING' }" @click="applyStatusCard('PROCESSING')">
        <span>处理中</span><strong>{{ summary.processing }}</strong>
      </div>
      <div class="doc-summary__item" :class="{ 'is-active': statusFilter === 'FAILED' }" @click="applyStatusCard('FAILED')">
        <span>处理失败</span><strong>{{ summary.failed }}</strong>
      </div>
    </div>

    <el-card class="list-card">
      <template #header>
        <div class="section-head">
          <h3 class="section-head__title">上传记录</h3>
          <div class="section-head__filters">
            <el-input
              v-model="keyword"
              class="doc-search"
              size="small"
              placeholder="搜索文档标题"
              clearable
              @keyup.enter="onSearch"
              @clear="onSearch"
            >
              <template #prefix>
                <el-icon><Search /></el-icon>
              </template>
              <template #append>
                <el-button @click="onSearch">搜索</el-button>
              </template>
            </el-input>
            <el-segmented v-model="statusFilter" :options="statusOptions" size="small" />
          </div>
        </div>
      </template>

      <el-table
        v-loading="loading"
        :data="documents"
        row-key="id"
        class="doc-table"
        @row-click="openDetail"
      >
        <el-table-column prop="title" label="文档标题" min-width="220" show-overflow-tooltip />
        <el-table-column label="类型" width="90">
          <template #default="{ row }">{{ row.fileType ? String(row.fileType).toUpperCase() : '—' }}</template>
        </el-table-column>
        <el-table-column label="大小" width="100">
          <template #default="{ row }">{{ formatFileSize(row.fileSize) }}</template>
        </el-table-column>
        <el-table-column label="可见范围" width="100">
          <template #default="{ row }">
            <el-tag size="small" type="info" effect="plain">{{ visibilityLabel(row.visibility) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.status)" effect="light">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="160">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click.stop="downloadDoc(row)">下载</el-button>
            <el-button link type="primary" @click.stop="openDetail(row)">详情</el-button>
            <el-button link type="danger" @click.stop="confirmDelete(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="还没有上传文档，点击右上角「上传文档」添加私有资料" :image-size="80" />
        </template>
      </el-table>

      <el-pagination
        v-if="total > 0"
        class="list-pagination"
        background
        :current-page="pageNo"
        :page-size="pageSize"
        :page-sizes="[10, 20, 50]"
        :total="total"
        layout="total, sizes, prev, pager, next"
        @current-change="onPageChange"
        @size-change="onPageSizeChange"
      />
    </el-card>

    <el-dialog
      v-model="uploadDialogVisible"
      title="上传私有文档"
      width="520px"
      destroy-on-close
      :close-on-click-modal="!uploading"
      :close-on-press-escape="!uploading"
      :show-close="!uploading"
      @closed="clearPendingFiles"
    >
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="教师上传的资料固定为私有：仅您本人在 AI 助手问答中可检索，学生与其他教师不会检索到；原文件仅您本人可下载。"
        style="margin-bottom: 16px"
      />
      <el-upload
        v-model:file-list="pendingFiles"
        drag
        multiple
        :disabled="uploading"
        :auto-upload="false"
        :limit="10"
        :accept="DOCUMENT_ACCEPT"
        @exceed="onUploadExceed"
      >
        <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
        <div class="el-upload__text">将文件拖到此处，或<em>点击选择文件</em></div>
        <template #tip>
          <div class="el-upload__tip">支持 PDF / Markdown / TXT / Excel，单文件不超过 50MB</div>
        </template>
      </el-upload>
      <template #footer>
        <el-button :disabled="uploading" @click="closeUploadDialog">取消</el-button>
        <el-button
          type="primary"
          :loading="uploading"
          :disabled="uploading || !pendingFiles.length"
          @click="submitUpload"
        >
          开始上传
        </el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="detailVisible" title="文档详情" size="420px">
      <div v-if="selectedDoc" v-loading="detailLoading" class="info-list">
        <div class="info-row"><span>文档标题</span><strong>{{ selectedDoc.title }}</strong></div>
        <div class="info-row"><span>文档 ID</span><strong>{{ selectedDoc.id }}</strong></div>
        <div class="info-row"><span>文件类型</span><strong>{{ selectedDoc.fileType || '—' }}</strong></div>
        <div class="info-row"><span>文件大小</span><strong>{{ formatFileSize(selectedDoc.fileSize) }}</strong></div>
        <div class="info-row"><span>分块数量</span><strong>{{ selectedDoc.chunkCount ?? '—' }}</strong></div>
        <div class="info-row"><span>可见范围</span><strong>{{ visibilityLabel(selectedDoc.visibility) }}</strong></div>
        <div class="info-row"><span>处理状态</span><strong>{{ statusLabel(selectedDoc.status) }}</strong></div>
        <div class="info-row"><span>创建时间</span><strong>{{ formatDateTime(selectedDoc.createdAt) }}</strong></div>
        <div v-if="selectedDoc.errorMsg" class="info-row">
          <span>失败原因</span><strong class="doc-error-text">{{ selectedDoc.errorMsg }}</strong>
        </div>
      </div>
      <div v-if="selectedDoc" class="button-row" style="margin-top: 20px">
        <el-button type="primary" plain @click="downloadDoc(selectedDoc)">下载原文件</el-button>
        <el-button type="danger" plain @click="confirmDelete(selectedDoc)">删除文档</el-button>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { Search, UploadFilled } from '@element-plus/icons-vue'
import {
  DOCUMENT_ACCEPT, formatDateTime, formatFileSize, statusLabel, statusType,
  useDocumentManage, visibilityLabel,
} from '@/views/admin/composables/documentManage'

function onUploadExceed() {
  ElMessage.warning('单次最多选择 10 份文档，超出的文件已忽略')
}

// 教师上传固定私有可见范围（fixedVisibility 强制 PRIVATE，后端同样做二次强校验）
const {
  documents, total, summary, keyword, statusFilter,
  pageNo, pageSize, loading, uploading, uploadDialogVisible,
  pendingFiles, selectedDoc, detailVisible, detailLoading,
  statusOptions,
  onRefresh, onSearch, applyStatusCard, onPageChange, onPageSizeChange,
  submitUpload, confirmDelete, downloadDoc, openDetail,
  closeUploadDialog, clearPendingFiles,
} = useDocumentManage({ fixedVisibility: 'PRIVATE' })
</script>

<style scoped lang="scss">
.teacher-page {
  display: grid;
  gap: 16px;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.page-head h1 {
  margin: 0;
  color: #ffffff;
}

.page-head p {
  margin: 8px 0 0;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.82);
}

.page-head__actions {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

.doc-summary {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.doc-summary__item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 16px 18px;
  border: 1px solid var(--line);
  border-top: 3px solid var(--brand-300);
  border-radius: var(--radius-lg);
  background: var(--surface);
  box-shadow: var(--shadow-card);
  cursor: pointer;
  color: var(--ink-3);
  font-size: 13px;
  transition: transform 0.18s var(--ease-out), border-color 0.18s ease, box-shadow 0.18s ease;
}

.doc-summary__item:hover,
.doc-summary__item.is-active {
  border-color: var(--brand-400);
  border-top-color: var(--gold-deep);
  box-shadow: var(--shadow-card-hover);
  transform: translateY(-2px);
}

.doc-summary__item.is-active {
  background: linear-gradient(135deg, #ffffff 0%, #f3f9ff 100%);
}

.doc-summary__item strong {
  font-family: var(--font-serif);
  font-size: 27px;
  font-weight: 700;
  line-height: 1;
  color: var(--lake-deep);
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.section-head__title {
  margin: 0;
  font-size: 15px;
  color: var(--ink);
}

.section-head__filters {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
}

.doc-search {
  width: 240px;
  max-width: 46vw;
}

.doc-table {
  cursor: pointer;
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

.doc-error-text {
  color: var(--danger-500);
  word-break: break-word;
}

@media (max-width: 900px) {
  .doc-summary {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
