import type { ChatMessage } from '@/common/consultChat'

/**
 * 按消息 id 合并增量消息并去重（防止轮询与手动发送并发时重复插入）
 * 返回新数组按 id 升序排列；若没有任何新增消息则原样返回 current 引用避免无意义重渲染
 */
export function mergeMessagesById(current: ChatMessage[], incoming: ChatMessage[]): ChatMessage[] {
  if (!incoming.length) return current
  const byId = new Map<number, ChatMessage>()
  for (const m of current) byId.set(m.id, m)
  let added = false
  for (const m of incoming) {
    if (!byId.has(m.id)) {
      byId.set(m.id, m)
      added = true
    }
  }
  if (!added) return current
  return [...byId.values()].sort((a, b) => a.id - b.id)
}
