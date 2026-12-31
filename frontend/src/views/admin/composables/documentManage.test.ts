import { describe, expect, it, vi } from 'vitest'
import { nextTick } from 'vue'
import type { UploadRawFile, UploadUserFile } from 'element-plus'
import {
  ADMIN_UPLOAD_VISIBILITY_OPTIONS, buildDocumentQuery, formatDateTime, formatFileSize, isProcessingStatus,
  statusLabel, statusType, useDocumentManage, validateDocumentFile, visibilityLabel, visibilityTagType,
} from './documentManage'
import type { DocumentItem, DocumentPage } from './documentManage'

vi.mock('element-plus', () => ({
  ElMessage: { success: vi.fn(), error: vi.fn(), warning: vi.fn() },
  ElMessageBox: { confirm: vi.fn() },
}))

function rawFile(name: string): UploadRawFile {
  return { name, size: 1024, type: 'application/pdf' } as UploadRawFile
}

function userFile(name: string): UploadUserFile {
  return { name, raw: rawFile(name) } as UploadUserFile
}

function pageOf(records: DocumentItem[]): DocumentPage {
  return { records, total: records.length, page: 0, size: 10 }
}

function makeApi(overrides: Partial<Parameters<typeof useDocumentManage>[0]> = {}) {
  const fetchDocumentsMock = vi.fn().mockResolvedValue(pageOf([]))
  const fetchDocumentSummaryMock = vi.fn().mockResolvedValue({ total: 0, ready: 0, processing: 0, failed: 0 })
  const uploadDocumentMock = vi.fn().mockResolvedValue({})
  return {
    api: {
      fetchDocuments: fetchDocumentsMock,
      fetchDocumentSummary: fetchDocumentSummaryMock,
      uploadDocument: uploadDocumentMock,
      ...(overrides.api || {}),
    },
    fetchDocumentsMock,
    uploadDocumentMock,
  }
}

describe('文档管理纯函数', () => {
  it('状态映射与文案对齐后端枚举', () => {
    expect(statusType('READY')).toBe('success')
    expect(statusLabel('READY')).toBe('就绪')
    expect(statusType('FAILED')).toBe('danger')
    expect(statusLabel('CHUNKING')).toBe('分块中')
    expect(statusType('UNKNOWN')).toBe('info')
    expect(statusLabel(undefined)).toBe('未知')
    expect(visibilityLabel('PUBLIC')).toBe('全员公开')
    expect(visibilityLabel('STUDENT')).toBe('仅学生')
    expect(visibilityLabel('TEACHER')).toBe('仅教师')
    expect(visibilityLabel('PRIVATE')).toBe('仅本人')
    expect(visibilityLabel('SECRET')).toBe('—')
    expect(visibilityTagType('PUBLIC')).toBe('success')
    expect(visibilityTagType('STUDENT')).toBe('primary')
    expect(visibilityTagType('TEACHER')).toBe('warning')
    expect(visibilityTagType('PRIVATE')).toBe('info')
    // 管理员上传下拉只提供三档群体范围，不再包含 PRIVATE
    expect(ADMIN_UPLOAD_VISIBILITY_OPTIONS.map(o => o.value)).toEqual(['PUBLIC', 'STUDENT', 'TEACHER'])
  })

  it('仅四个中间态判定为处理中', () => {
    expect(isProcessingStatus('UPLOADED')).toBe(true)
    expect(isProcessingStatus('PARSING')).toBe(true)
    expect(isProcessingStatus('CHUNKING')).toBe(true)
    expect(isProcessingStatus('EMBEDDING')).toBe(true)
    expect(isProcessingStatus('READY')).toBe(false)
    expect(isProcessingStatus('FAILED')).toBe(false)
  })

  it('格式化文件大小与创建时间', () => {
    expect(formatFileSize(undefined)).toBe('—')
    expect(formatFileSize(512)).toBe('512 B')
    expect(formatFileSize(2048)).toBe('2.0 KB')
    expect(formatFileSize(3 * 1024 * 1024)).toBe('3.0 MB')
    expect(formatDateTime(undefined)).toBe('—')
    expect(formatDateTime('invalid')).toBe('—')
    expect(formatDateTime('2026-12-27T10:05:00')).toContain('10:05')
  })

  it('校验扩展名白名单与 50MB 上限', () => {
    const file = (name: string, size = 1024) => ({ name, size }) as File
    expect(validateDocumentFile(file('培养方案.pdf'))).toBeNull()
    expect(validateDocumentFile(file('手册.MARKDOWN'))).toBeNull()
    expect(validateDocumentFile(file('表格.xlsx'))).toBeNull()
    expect(validateDocumentFile(file('报告.docx'))).toContain('不支持的文件类型')
    expect(validateDocumentFile(file('大文件.pdf', 50 * 1024 * 1024 + 1))).toContain('50MB')
    expect(validateDocumentFile(file('边界.pdf', 50 * 1024 * 1024))).toBeNull()
  })

  it('查询参数仅携带非空筛选条件并规范化页码', () => {
    const query = buildDocumentQuery({ keyword: ' 手册 ', status: 'READY', visibility: '', page: 0, size: 20 })
    expect(new URLSearchParams(query).get('keyword')).toBe(' 手册 ')
    expect(query).toContain('status=READY')
    expect(query).not.toContain('visibility')
    expect(query).toContain('page=0')
    expect(query).toContain('size=20')
    expect(buildDocumentQuery({ page: -3 })).toContain('page=0')
  })
})

describe('useDocumentManage 交互与竞态', () => {
  it('上传成功后清空筛选与关键词并回到第 1 页，且不触发筛选 watch 重复请求', async () => {
    const { api, fetchDocumentsMock } = makeApi()
    const m = useDocumentManage({ api })

    m.statusFilter.value = 'FAILED'
    m.visibilityFilter.value = 'PRIVATE'
    m.pageNo.value = 2
    m.keyword.value = '旧关键词'
    m.appliedKeyword.value = '旧关键词'
    await nextTick()
    await m.loadDocuments()
    fetchDocumentsMock.mockClear()

    m.pendingFiles.value = [userFile('新规范.pdf')]
    m.uploadDialogVisible.value = true
    await m.submitUpload()

    expect(m.uploadDialogVisible.value).toBe(false)
    expect(m.pendingFiles.value).toEqual([])
    expect(m.statusFilter.value).toBe('')
    expect(m.visibilityFilter.value).toBe('')
    expect(m.keyword.value).toBe('')
    expect(m.pageNo.value).toBe(1)
    expect(fetchDocumentsMock).toHaveBeenCalledTimes(1)
    expect(fetchDocumentsMock.mock.calls[0][0]).toMatchObject({
      status: undefined, visibility: undefined, keyword: undefined, page: 0,
    })
  })

  it('取消上传与弹窗关闭均清空 pendingFiles', () => {
    const { api } = makeApi()
    const m = useDocumentManage({ api })

    m.pendingFiles.value = [userFile('a.pdf')]
    m.uploadDialogVisible.value = true
    m.closeUploadDialog()
    expect(m.uploadDialogVisible.value).toBe(false)
    expect(m.pendingFiles.value).toEqual([])

    m.pendingFiles.value = [userFile('b.pdf')]
    m.clearPendingFiles()
    expect(m.pendingFiles.value).toEqual([])
  })

  it('部分上传失败：保留弹窗与失败项、移除成功项，并刷新列表', async () => {
    const { api, fetchDocumentsMock, uploadDocumentMock } = makeApi()
    uploadDocumentMock.mockImplementation((file: { name: string }) =>
      file.name === 'ok.pdf' ? Promise.resolve({}) : Promise.reject(new Error('格式损坏')),
    )
    const m = useDocumentManage({ api })

    const okItem = userFile('ok.pdf')
    const badItem = userFile('bad.pdf')
    m.pendingFiles.value = [okItem, badItem]
    m.uploadDialogVisible.value = true
    await m.submitUpload()

    expect(m.uploadDialogVisible.value).toBe(true)
    expect(m.pendingFiles.value).toHaveLength(1)
    expect(m.pendingFiles.value[0].raw?.name).toBe('bad.pdf')
    expect(fetchDocumentsMock).toHaveBeenCalled()
    expect(uploadDocumentMock).toHaveBeenCalledTimes(2)
  })

  it('全部上传失败：弹窗与待传文件均保留', async () => {
    const { api, uploadDocumentMock } = makeApi()
    uploadDocumentMock.mockRejectedValue(new Error('服务异常'))
    const m = useDocumentManage({ api })

    m.pendingFiles.value = [userFile('bad.exe')]
    m.uploadDialogVisible.value = true
    await m.submitUpload()

    expect(m.uploadDialogVisible.value).toBe(true)
    expect(m.pendingFiles.value).toHaveLength(1)
  })

  it('上传过程中新追加的待传文件不被过滤丢弃，且弹窗保持打开', async () => {
    const { api, uploadDocumentMock } = makeApi()
    const m = useDocumentManage({ api })
    uploadDocumentMock.mockImplementation(() => {
      m.pendingFiles.value = [...m.pendingFiles.value, userFile('later.pdf')]
      return Promise.resolve({})
    })

    m.pendingFiles.value = [userFile('first.pdf')]
    m.uploadDialogVisible.value = true
    await m.submitUpload()

    expect(m.uploadDialogVisible.value).toBe(true)
    expect(m.pendingFiles.value.map(f => f.raw?.name)).toEqual(['later.pdf'])
  })

  it('上传进行中 closeUploadDialog 不关闭弹窗也不清空待传列表', async () => {
    const { api, uploadDocumentMock } = makeApi()
    let release!: () => void
    const gate = new Promise<void>((resolve) => { release = resolve })
    uploadDocumentMock.mockReturnValue(gate.then(() => ({})))
    const m = useDocumentManage({ api })

    m.pendingFiles.value = [userFile('slow.pdf')]
    m.uploadDialogVisible.value = true
    const uploadPromise = m.submitUpload()

    m.closeUploadDialog()
    expect(m.uploadDialogVisible.value).toBe(true)
    expect(m.pendingFiles.value).toHaveLength(1)

    release()
    await uploadPromise
    expect(m.uploadDialogVisible.value).toBe(false)
    expect(m.pendingFiles.value).toEqual([])
  })

  it('轮询竞态：慢静默轮询不得覆盖其后发起的手动搜索结果', async () => {
    let resolveSlowPoll!: (p: DocumentPage) => void
    const slowPoll = new Promise<DocumentPage>((resolve) => { resolveSlowPoll = resolve })
    const fetchDocumentsMock = vi.fn()
      .mockReturnValueOnce(slowPoll)
      .mockResolvedValueOnce(pageOf([{ id: 2, title: '新搜索结果' }]))
    const m = useDocumentManage({
      api: {
        fetchDocuments: fetchDocumentsMock,
        fetchDocumentSummary: vi.fn().mockResolvedValue({ total: 0, ready: 0, processing: 0, failed: 0 }),
      },
    })

    const pollPromise = m.loadDocuments(true)
    m.keyword.value = '新搜索'
    await m.onSearch()
    expect(m.documents.value.map(d => d.title)).toEqual(['新搜索结果'])

    resolveSlowPoll(pageOf([{ id: 1, title: '过期轮询结果' }]))
    await pollPromise
    expect(m.documents.value.map(d => d.title)).toEqual(['新搜索结果'])
  })
})
