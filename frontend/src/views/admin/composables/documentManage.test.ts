import { describe, expect, it } from 'vitest'
import {
  buildDocumentQuery, formatDateTime, formatFileSize, isProcessingStatus,
  statusLabel, statusType, validateDocumentFile, visibilityLabel,
} from './documentManage'

describe('文档管理纯函数', () => {
  it('状态映射与文案对齐后端枚举', () => {
    expect(statusType('READY')).toBe('success')
    expect(statusLabel('READY')).toBe('就绪')
    expect(statusType('FAILED')).toBe('danger')
    expect(statusLabel('CHUNKING')).toBe('分块中')
    expect(statusType('UNKNOWN')).toBe('info')
    expect(statusLabel(undefined)).toBe('未知')
    expect(visibilityLabel('PUBLIC')).toBe('公开')
    expect(visibilityLabel('PRIVATE')).toBe('私有')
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
