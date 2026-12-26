import { describe, expect, it } from 'vitest'
import type { ChatConversation } from '@/common/consultChat'
import { countUnreadConversations, filterConversations } from './conversationFilter'

function conv(overrides: Partial<ChatConversation> = {}): ChatConversation {
  return {
    id: 1,
    peerUserId: 2,
    peerRole: 'teacher',
    peerName: '王老师',
    lastMessage: '你好',
    unreadCount: 0,
    ...overrides,
  }
}

describe('会话列表筛选', () => {
  const list = [
    conv({ id: 1, peerName: '王老师', lastMessage: '明天见', unreadCount: 2 }),
    conv({ id: 2, peerName: '李老师', lastMessage: '教室已预约', unreadCount: 0 }),
    conv({ id: 3, peerName: '张老师', lastMessage: '请问设备归还了吗', unreadCount: undefined as unknown as number }),
  ]

  it('统计未读数时忽略 undefined 与 0', () => {
    expect(countUnreadConversations(list)).toBe(2)
    expect(countUnreadConversations([])).toBe(0)
  })

  it('全部模式仅按关键词匹配联系人或消息内容', () => {
    expect(filterConversations(list, '  王  ', 'all').map(c => c.id)).toEqual([1])
    expect(filterConversations(list, '设备', 'all').map(c => c.id)).toEqual([3])
    expect(filterConversations(list, '', 'all')).toHaveLength(3)
  })

  it('未读模式与关键词组合时同时满足两个条件', () => {
    expect(filterConversations(list, '', 'unread').map(c => c.id)).toEqual([1])
    expect(filterConversations(list, '明天', 'unread').map(c => c.id)).toEqual([1])
    expect(filterConversations(list, '设备', 'unread')).toEqual([])
  })
})
