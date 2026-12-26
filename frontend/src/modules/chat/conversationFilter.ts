import type { ChatConversation } from '@/common/consultChat'

export type ConversationFilter = 'all' | 'unread'

/** 会话列表未读总数：兼容后端未返回 unreadCount 的场景 */
export function countUnreadConversations(list: ChatConversation[]): number {
  return list.reduce((sum, c) => sum + (c.unreadCount || 0), 0)
}

/** 按「全部/未读」分组与关键词过滤会话列表，未读筛选优先于关键词 */
export function filterConversations(
  list: ChatConversation[],
  keyword: string,
  filter: ConversationFilter,
): ChatConversation[] {
  const kw = keyword.trim().toLowerCase()
  return list.filter(c => {
    if (filter === 'unread' && !(c.unreadCount > 0)) return false
    if (!kw) return true
    return (c.peerName || '').toLowerCase().includes(kw)
      || (c.lastMessage || '').toLowerCase().includes(kw)
  })
}
