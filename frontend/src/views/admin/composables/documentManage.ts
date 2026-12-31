import { computed, getCurrentInstance, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { UploadRawFile, UploadUserFile } from 'element-plus'
import request from '@/common/utils/request'

/** 文档可见范围 */
export type UploadVisibility = 'PUBLIC' | 'STUDENT' | 'TEACHER' | 'PRIVATE'

/** 管理员上传可选范围（不提供「仅本人」；教师上传固定为 PRIVATE） */
export const ADMIN_UPLOAD_VISIBILITY_OPTIONS: { label: string; value: UploadVisibility; hint: string }[] = [
  { label: '全员公开', value: 'PUBLIC', hint: '学生、教师与管理员均可检索' },
  { label: '仅学生', value: 'STUDENT', hint: '仅学生端 AI 助手可检索' },
  { label: '仅教师', value: 'TEACHER', hint: '仅教师端 AI 助手可检索' },
]

/** 文档管理列表项（与后端 DocumentDTO 对齐） */
export interface DocumentItem {
  id: number
  title: string
  fileType?: string
  fileSize?: number
  status?: string
  chunkCount?: number
  visibility?: UploadVisibility
  createdAt?: string
  errorMsg?: string
}

/** 后端分页响应 */
export interface DocumentPage {
  records: DocumentItem[]
  total: number
  page: number
  size: number
}

/** 顶部统计卡口径 */
export interface DocumentSummary {
  total: number
  ready: number
  processing: number
  failed: number
}

export type DocumentTagType = 'success' | 'warning' | 'danger' | 'info'

/** 与后端 ParserRegistry 注册项保持一致 */
export const DOCUMENT_EXTENSIONS = ['pdf', 'md', 'markdown', 'txt', 'xlsx', 'xls']
export const DOCUMENT_ACCEPT = '.pdf,.md,.markdown,.txt,.xlsx,.xls'
export const DOCUMENT_MAX_BYTES = 50 * 1024 * 1024
export const PROCESSING_STATUSES = ['UPLOADED', 'PARSING', 'CHUNKING', 'EMBEDDING']
export const KB_BASE = '/api/v1/kb'

const STATUS_TYPE_MAP: Record<string, DocumentTagType> = {
  READY: 'success',
  UPLOADED: 'info',
  PARSING: 'warning',
  CHUNKING: 'warning',
  EMBEDDING: 'warning',
  FAILED: 'danger',
}

const STATUS_LABEL_MAP: Record<string, string> = {
  READY: '就绪',
  UPLOADED: '已上传',
  PARSING: '解析中',
  CHUNKING: '分块中',
  EMBEDDING: '向量化中',
  FAILED: '失败',
}

export function statusType(status?: string): DocumentTagType {
  return STATUS_TYPE_MAP[status || ''] || 'info'
}

export function statusLabel(status?: string): string {
  return STATUS_LABEL_MAP[status || ''] || status || '未知'
}

export function visibilityLabel(visibility?: string): string {
  switch (visibility) {
    case 'PUBLIC': return '全员公开'
    case 'STUDENT': return '仅学生'
    case 'TEACHER': return '仅教师'
    case 'PRIVATE': return '仅本人'
    default: return '—'
  }
}

export function visibilityTagType(visibility?: string): DocumentTagType | 'primary' {
  switch (visibility) {
    case 'PUBLIC': return 'success'
    case 'STUDENT': return 'primary'
    case 'TEACHER': return 'warning'
    default: return 'info'
  }
}

/** 是否处于异步解析入库的中间态 */
export function isProcessingStatus(status?: string): boolean {
  return PROCESSING_STATUSES.includes(status || '')
}

/** 字节数转可读大小 */
export function formatFileSize(bytes?: number): string {
  if (bytes == null || bytes < 0) return '—'
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`
}

/** 兼容 Jackson 的 yyyy-MM-dd HH:mm:ss 与 ISO 时间串 */
export function formatDateTime(value?: string): string {
  if (!value) return '—'
  const normalized = value.includes('T') ? value : value.replace(' ', 'T')
  const date = new Date(normalized)
  if (Number.isNaN(date.getTime())) return '—'
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} `
    + `${pad(date.getHours())}:${pad(date.getMinutes())}`
}

/** 上传前校验扩展名与大小，返回错误文案或 null */
export function validateDocumentFile(file: File): string | null {
  const ext = (file.name.split('.').pop() || '').toLowerCase()
  if (!DOCUMENT_EXTENSIONS.includes(ext)) {
    return `${file.name}：不支持的文件类型，仅支持 PDF、Markdown、TXT、Excel`
  }
  if (file.size > DOCUMENT_MAX_BYTES) {
    return `${file.name}：文件大小超过 50MB 上限`
  }
  return null
}

interface KbRequestOptions {
  method?: 'GET' | 'POST' | 'DELETE'
  body?: FormData
}

/** KB 接口统一请求：复用全局 axios 拦截器的 Bearer 注入与 401 自动登出 */
export function kbFetch<T>(path: string, options: KbRequestOptions = {}): Promise<T> {
  return request.request({
    url: path,
    baseURL: KB_BASE,
    method: options.method || 'GET',
    data: options.body,
    timeout: options.method === 'POST' ? 60000 : 15000,
  }) as unknown as Promise<T>
}

export interface DocumentQuery {
  keyword?: string
  status?: string
  visibility?: string
  page?: number
  size?: number
}

export function buildDocumentQuery(params: DocumentQuery): string {
  const search = new URLSearchParams()
  if (params.keyword) search.set('keyword', params.keyword)
  if (params.status) search.set('status', params.status)
  if (params.visibility) search.set('visibility', params.visibility)
  search.set('page', String(Math.max(0, params.page ?? 0)))
  search.set('size', String(params.size ?? 20))
  return search.toString()
}

export function fetchDocuments(params: DocumentQuery = {}): Promise<DocumentPage> {
  return kbFetch<DocumentPage>(`/documents?${buildDocumentQuery(params)}`)
}

export function fetchDocumentSummary(): Promise<DocumentSummary> {
  return kbFetch<DocumentSummary>('/documents/summary')
}

export function fetchDocumentDetail(id: number): Promise<DocumentItem> {
  return kbFetch<DocumentItem>(`/documents/${id}`)
}

export function uploadDocument(file: File, visibility: UploadVisibility): Promise<unknown> {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('visibility', visibility)
  return kbFetch('/documents/upload', { method: 'POST', body: formData })
}

export function deleteDocumentById(id: number): Promise<void> {
  return kbFetch<void>(`/documents/${id}`, { method: 'DELETE' })
}

/** 下载上传时保存的原文件：复用鉴权拦截器，blob 下载后延迟释放 URL */
export async function downloadDocumentFile(doc: DocumentItem): Promise<void> {
  const blob = await request.get(`/documents/${doc.id}/download`, {
    baseURL: KB_BASE,
    responseType: 'blob',
    timeout: 60000,
  }) as unknown as Blob
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = doc.title || `document-${doc.id}`
  document.body.appendChild(link)
  link.click()
  link.remove()
  // 部分浏览器在 click() 后才异步读取 blob，延迟释放避免下载被中断
  window.setTimeout(() => URL.revokeObjectURL(url), 1000)
}

export interface DocumentManageApi {
  fetchDocuments: typeof fetchDocuments
  fetchDocumentSummary: typeof fetchDocumentSummary
  uploadDocument: typeof uploadDocument
}

export interface UseDocumentManageOptions {
  fixedVisibility?: UploadVisibility
  /** 可选接口注入（默认取模块内真实请求函数，便于单测替换） */
  api?: Partial<DocumentManageApi>
}

export function useDocumentManage(options: UseDocumentManageOptions = {}) {
  const fixedVisibility = options.fixedVisibility
  const fetchListApi = options.api?.fetchDocuments ?? fetchDocuments
  const fetchSummaryApi = options.api?.fetchDocumentSummary ?? fetchDocumentSummary
  const uploadApi = options.api?.uploadDocument ?? uploadDocument
  const documents = ref<DocumentItem[]>([])
  const total = ref(0)
  const summary = ref<DocumentSummary>({ total: 0, ready: 0, processing: 0, failed: 0 })
  const keyword = ref('')
  const appliedKeyword = ref('')
  const statusFilter = ref('')
  const visibilityFilter = ref('')
  const pageNo = ref(1)
  const pageSize = ref(10)
  const loading = ref(false)
  const uploading = ref(false)
  const uploadDialogVisible = ref(false)
  const uploadVisibility = ref<UploadVisibility>('PUBLIC')
  const pendingFiles = ref<UploadUserFile[]>([])
  const selectedDoc = ref<DocumentItem | null>(null)
  const detailVisible = ref(false)
  const detailLoading = ref(false)

  const statusOptions = [
    { label: '全部', value: '' },
    { label: '就绪', value: 'READY' },
    { label: '处理中', value: 'PROCESSING' },
    { label: '失败', value: 'FAILED' },
  ]
  const visibilityOptions = [
    { label: '全部可见范围', value: '' },
    { label: '全员公开', value: 'PUBLIC' },
    { label: '仅学生', value: 'STUDENT' },
    { label: '仅教师', value: 'TEACHER' },
    { label: '仅本人（私有）', value: 'PRIVATE' },
  ]

  const hasDocuments = computed(() => documents.value.length > 0)
  let manualSeq = 0
  let manualInFlight = false
  let suppressFilterWatch = false
  let pollTimer: number | undefined
  let pollBusy = false

  function currentQuery() {
    return {
      keyword: appliedKeyword.value || undefined,
      status: statusFilter.value || undefined,
      visibility: visibilityFilter.value || undefined,
      page: pageNo.value - 1,
      size: pageSize.value,
    }
  }

  async function loadDocuments(silent = false) {
    // 静默轮询发起前记录手动序号快照：若返回前用户已发起新的搜索/翻页/筛选，
    // 则序号已推进，直接丢弃慢轮询结果，防止旧筛选条件下的列表覆盖新结果
    if (silent) {
      if (manualInFlight) return
      const seqAtStart = manualSeq
      try {
        const result = await fetchListApi(currentQuery())
        if (manualInFlight || seqAtStart !== manualSeq) return
        documents.value = result.records || []
        total.value = result.total || 0
      } catch {
        // 轮询失败静默忽略，下次周期重试
      }
      return
    }
    const seq = ++manualSeq
    manualInFlight = true
    loading.value = true
    try {
      const result = await fetchListApi(currentQuery())
      if (seq !== manualSeq) return
      documents.value = result.records || []
      total.value = result.total || 0
    } catch (e) {
      if (seq === manualSeq) ElMessage.error((e as Error).message || '获取文档列表失败')
    } finally {
      if (seq === manualSeq) {
        loading.value = false
        manualInFlight = false
      }
    }
  }

  /** 四张统计卡口径独立于搜索与筛选，由后端一次返回 */
  async function loadSummary(silent = false) {
    try {
      summary.value = await fetchSummaryApi()
    } catch (e) {
      if (!silent) ElMessage.error((e as Error).message || '获取文档统计失败')
    }
  }

  async function onRefresh() {
    await Promise.all([loadDocuments(), loadSummary()])
  }

  async function onSearch() {
    appliedKeyword.value = keyword.value.trim()
    pageNo.value = 1
    await loadDocuments()
  }

  function applyStatusCard(status: string) {
    statusFilter.value = status
  }

  function onPageChange(page: number) {
    pageNo.value = page
    void loadDocuments()
  }

  function onPageSizeChange(size: number) {
    pageSize.value = size
    pageNo.value = 1
    void loadDocuments()
  }

  function clearPendingFiles() {
    pendingFiles.value = []
  }

  function closeUploadDialog() {
    if (uploading.value) return
    uploadDialogVisible.value = false
    clearPendingFiles()
  }

  /** 复位全部筛选与关键词并回到第 1 页（抑制筛选 watch 额外触发查询，由调用方统一刷新一次） */
  async function resetFiltersAndPage() {
    suppressFilterWatch = true
    try {
      pageNo.value = 1
      statusFilter.value = ''
      visibilityFilter.value = ''
      keyword.value = ''
      appliedKeyword.value = ''
      await nextTick()
    } finally {
      suppressFilterWatch = false
    }
  }

  async function submitUpload() {
    const files = pendingFiles.value
      .map(f => f.raw)
      .filter((f): f is UploadRawFile => Boolean(f))
    if (!files.length) return
    uploading.value = true
    const failures: string[] = []
    const failedRaws = new Set<File>()
    let successCount = 0
    try {
      for (const file of files) {
        const invalid = validateDocumentFile(file)
        if (invalid) {
          failures.push(invalid)
          failedRaws.add(file)
          continue
        }
        try {
          await uploadApi(file, fixedVisibility ?? uploadVisibility.value)
          successCount += 1
        } catch (e) {
          failures.push(`${file.name}：${(e as Error).message || '上传失败'}`)
          failedRaws.add(file)
        }
      }
      if (successCount > 0) {
        // 只移除本轮快照中已成功的文件：保留失败项，同时保留非本轮快照的新增待传文件
        pendingFiles.value = pendingFiles.value.filter(
          f => Boolean(f.raw && (!files.includes(f.raw) || failedRaws.has(f.raw))),
        )
        // 清空旧筛选（如 FAILED）并回到第 1 页，确保刚上传成功的文档可见
        await resetFiltersAndPage()
        await onRefresh()
        if (failures.length === 0 && pendingFiles.value.length === 0) {
          ElMessage.success(`已上传 ${successCount} 份文档，正在后台解析入库`)
          uploadDialogVisible.value = false
          clearPendingFiles()
        } else if (failures.length > 0) {
          ElMessage.warning(`已上传 ${successCount} 份，${failures.length} 份失败已保留在待传列表`)
        } else {
          ElMessage.success(`已上传 ${successCount} 份文档，其余待传文件已保留在列表中`)
        }
      }
      if (failures.length) {
        ElMessage.error(failures.slice(0, 3).join('；'))
      }
    } finally {
      uploading.value = false
    }
  }

  async function confirmDelete(doc: DocumentItem) {
    try {
      await ElMessageBox.confirm(
        `删除「${doc.title}」后，其分块、ES 索引、Qdrant 向量与本地文件将一并清除，且不可恢复。是否继续？`,
        '删除文档',
        { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
      )
    } catch {
      return
    }
    try {
      await deleteDocumentById(doc.id)
      ElMessage.success('已删除')
      if (detailVisible.value && selectedDoc.value?.id === doc.id) {
        detailVisible.value = false
      }
      await onRefresh()
    } catch (e) {
      ElMessage.error((e as Error).message || '删除失败')
    }
  }

  async function downloadDoc(doc: DocumentItem) {
    try {
      await downloadDocumentFile(doc)
    } catch (e) {
      ElMessage.error((e as Error).message || '下载失败')
    }
  }

  async function openDetail(doc: DocumentItem) {
    selectedDoc.value = doc
    detailVisible.value = true
    detailLoading.value = true
    try {
      selectedDoc.value = await fetchDocumentDetail(doc.id)
    } catch {
      // 详情拉取失败时保留行内已有数据，不影响抽屉查看
    } finally {
      detailLoading.value = false
    }
  }

  function stopPolling() {
    if (pollTimer !== undefined) {
      if (typeof window !== 'undefined') window.clearInterval(pollTimer)
      pollTimer = undefined
    }
  }

  function startPolling() {
    if (pollTimer !== undefined || typeof window === 'undefined') return
    pollTimer = window.setInterval(async () => {
      if (pollBusy || (typeof document !== 'undefined' && document.visibilityState === 'hidden')) return
      pollBusy = true
      try {
        await loadDocuments(true)
        await loadSummary(true)
      } finally {
        pollBusy = false
      }
    }, 5000)
  }

  watch([statusFilter, visibilityFilter], () => {
    if (suppressFilterWatch) return
    pageNo.value = 1
    void loadDocuments()
  })

  watch(() => summary.value.processing, (count) => {
    if (count > 0) startPolling()
    else stopPolling()
  }, { immediate: true })

  if (getCurrentInstance()) {
    onMounted(() => {
      void onRefresh()
    })
    onUnmounted(stopPolling)
  }

  return {
    documents, total, summary, keyword, appliedKeyword, statusFilter, visibilityFilter,
    pageNo, pageSize, loading, uploading, uploadDialogVisible, uploadVisibility,
    pendingFiles, selectedDoc, detailVisible, detailLoading, hasDocuments,
    statusOptions, visibilityOptions,
    loadDocuments, loadSummary, onRefresh, onSearch, applyStatusCard,
    onPageChange, onPageSizeChange, submitUpload, confirmDelete, downloadDoc, openDetail,
    clearPendingFiles, closeUploadDialog,
  }
}