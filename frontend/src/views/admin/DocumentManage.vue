<template>
  <div class="page-shell">
    <section class="admin-hero">
      <div class="admin-hero__main">
        <h1>文档管理</h1>
        <p class="admin-hero__desc">
          维护校园知识库文档，查看解析入库进度与可见范围，支持批量上传与删除。
        </p>
        <p class="doc-format-hint">
          支持 PDF / Markdown / TXT / Excel（.xlsx、.xls），单文件不超过 50MB；上传后自动解析、分块并建立检索索引
        </p>
      </div>
      <div class="admin-hero__signal">
        <div class="signal-card is-clickable" @click="applyStatusCard('')">
          <span>文档总数</span><strong>{{ summary.total }}</strong><small>点击查看全部</small>
        </div>
        <div class="signal-card is-clickable" @click="applyStatusCard('READY')">
          <span>已就绪</span><strong>{{ summary.ready }}</strong><small>可参与知识检索</small>
        </div>
        <div class="signal-card is-clickable" @click="applyStatusCard('PROCESSING')">
          <span>处理中</span><strong>{{ summary.processing }}</strong><small>解析 / 分块 / 向量化</small>
        </div>
        <div class="signal-card is-clickable" @click="applyStatusCard('FAILED')">
          <span>处理失败</span><strong>{{ summary.failed }}</strong><small>需核查后重新上传</small>
        </div>
      </div>
    </section>

    <el-card class="panel-card">
      <template #header>
        <div class="section-head">
          <h3 class="section-head__title">文档列表</h3>
          <div class="section-head__filters">
            <el-input
              v-model="keyword"
              class="doc-search"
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
            <el-segmented v-model="statusFilter" :options="statusOptions" />
            <el-select
              v-model="visibilityFilter"
              class="doc-filter-select"
              placeholder="全部可见范围"
              aria-label="可见范围筛选"
            >
              <el-option
                v-for="opt in visibilityOptions"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
            <el-button :loading="loading" @click="onRefresh">刷新</el-button>
            <el-button type="primary" @click="uploadDialogVisible = true">上传文档</el-button>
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
        <el-table-column prop="title" label="文档标题" min-width="240" show-overflow-tooltip />
        <el-table-column label="类型" width="96">
          <template #default="{ row }">
            {{ row.fileType ? String(row.fileType).toUpperCase() : '—' }}
          </template>
        </el-table-column>
        <el-table-column label="大小" width="104">
          <template #default="{ row }">{{ formatFileSize(row.fileSize) }}</template>
        </el-table-column>
        <el-table-column label="分块" width="84">
          <template #default="{ row }">{{ row.chunkCount ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="可见范围" width="104">
          <template #default="{ row }">
            <el-tag size="small" :type="visibilityTagType(row.visibility)" effect="plain">
              {{ visibilityLabel(row.visibility) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="116">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.status)" effect="light">
              {{ statusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="164">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="176" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click.stop="downloadDoc(row)">下载</el-button>
            <el-button link type="primary" @click.stop="openDetail(row)">详情</el-button>
            <el-button link type="danger" @click.stop="confirmDelete(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无符合条件的知识库文档" :image-size="80" />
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
      title="上传知识库文档"
      width="540px"
      destroy-on-close
      :close-on-click-modal="!uploading"
      :close-on-press-escape="!uploading"
      :show-close="!uploading"
      @closed="clearPendingFiles"
    >
      <div class="upload-form">
        <div class="upload-visibility">
          <span>可见范围</span>
          <el-radio-group v-model="uploadVisibility" :disabled="uploading">
            <el-radio-button
              v-for="opt in ADMIN_UPLOAD_VISIBILITY_OPTIONS"
              :key="opt.value"
              :value="opt.value"
            >
              {{ opt.label }}
            </el-radio-button>
          </el-radio-group>
          <p class="upload-visibility__hint">
            {{ ADMIN_UPLOAD_VISIBILITY_OPTIONS.find(o => o.value === uploadVisibility)?.hint || '' }}；AI 问答会严格按提问人角色过滤资料
          </p>
        </div>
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
            <div class="el-upload__tip">
              支持 PDF / Markdown / TXT / Excel，单文件不超过 50MB；上传后自动后台解析入库
            </div>
          </template>
        </el-upload>
      </div>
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

    <el-drawer v-model="detailVisible" title="文档详情" size="440px">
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
      <el-alert
        v-if="selectedDoc?.status === 'FAILED'"
        class="doc-failed-alert"
        type="warning"
        :closable="false"
        show-icon
        title="文档处理失败，请核对内容与格式后删除并重新上传"
      />
      <div v-if="selectedDoc" class="button-row">
        <el-button type="primary" plain @click="downloadDoc(selectedDoc)">下载原文件</el-button>
        <el-button type="danger" plain @click="confirmDelete(selectedDoc)">删除文档</el-button>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import {
  ADMIN_UPLOAD_VISIBILITY_OPTIONS, DOCUMENT_ACCEPT, formatDateTime, formatFileSize, statusLabel, statusType,
  useDocumentManage, visibilityLabel, visibilityTagType,
} from './composables/documentManage'

function onUploadExceed() {
  ElMessage.warning('单次最多选择 10 份文档，超出的文件已忽略')
}

const {
  documents, total, summary, keyword, statusFilter, visibilityFilter,
  pageNo, pageSize, loading, uploading, uploadDialogVisible, uploadVisibility,
  pendingFiles, selectedDoc, detailVisible, detailLoading,
  statusOptions, visibilityOptions,
  onRefresh, onSearch, applyStatusCard, onPageChange, onPageSizeChange,
  submitUpload, confirmDelete, downloadDoc, openDetail,
  closeUploadDialog, clearPendingFiles,
} = useDocumentManage()
</script>

<style scoped lang="scss">
.admin-hero__signal {
  flex-wrap: wrap;
}

.upload-visibility__hint {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--ink-3);
}

.signal-card.is-clickable {
  cursor: pointer;
  transition: border-color 0.16s ease, box-shadow 0.16s ease;

  &:hover {
    border-color: rgba(238, 187, 124, 0.85);
    background: rgba(255, 255, 255, 0.2);
    box-shadow: 0 16px 32px -22px rgba(0, 0, 0, 0.45);
  }
}

.doc-format-hint {
  margin: 8px 0 0;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.68);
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

.doc-filter-select {
  width: 140px;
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

.upload-form {
  display: grid;
  gap: 16px;
}

.upload-visibility {
  display: grid;
  gap: 10px;
  font-size: 13px;
  color: var(--ink-3);
}

.doc-failed-alert {
  margin-top: 16px;
}

.doc-error-text {
  color: var(--danger-500);
  font-weight: 500;
  word-break: break-word;
}
</style>