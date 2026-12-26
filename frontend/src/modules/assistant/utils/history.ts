import type { ChatMsg, CitationRef } from '../composables'

/** 后端 GET /qa/conversation/{sessionId} 返回的单条消息结构 */
export interface HistoryRow {
  id?: number
  role?: string
  content?: string
  /** 后端 Conversation.references 字段：历史引用快照 */
  references?: CitationRef[] | null
}

/**
 * 将历史消息接口返回映射为前端 ChatMsg（恢复参考来源引用卡片）.
 * 只保留 user / assistant 消息，references 缺失或非数组时回退为空数组.
 */
export function mapHistoryMessages(rows: HistoryRow[] | null | undefined): ChatMsg[] {
  if (!Array.isArray(rows)) return []
  const out: ChatMsg[] = []
  for (const row of rows) {
    if (row.role === 'user' || row.role === 'assistant') {
      out.push({
        id: row.id,
        role: row.role,
        content: row.content || '',
        citations: Array.isArray(row.references) ? row.references : [],
      })
    }
  }
  return out
}
