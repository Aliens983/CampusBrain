import { describe, expect, it } from 'vitest'
import type { ChatMessage } from '@/common/consultChat'
import { mergeMessagesById } from './messageMerge'

function msg(id: number, content = 'm' + id): ChatMessage {
  return { id, senderId: 1, content, isMine: true, createdAt: '2026-12-26T10:00:00' }
}

describe('mergeMessagesById 聊天增量合并去重', () => {
  it('模拟轮询在途期间手动发送成功：先后到达同一 id 只保留一条', () => {
    const afterSend = mergeMessagesById([msg(10)], [msg(11, '刚发出的消息')])
    const afterPoll = mergeMessagesById(afterSend, [msg(11, '刚发出的消息'), msg(12, '对方新回复')])
    expect(afterPoll).toHaveLength(3)
    expect(afterPoll.map(m => m.id)).toEqual([10, 11, 12])
    expect(afterPoll[1].content).toBe('刚发出的消息')
  })

  it('完全没有新增消息时返回原数组引用', () => {
    const current = [msg(1), msg(2)]
    expect(mergeMessagesById(current, [])).toBe(current)
    expect(mergeMessagesById(current, [msg(2)])).toBe(current)
  })

  it('乱序到达的增量按 id 升序稳定排列', () => {
    const merged = mergeMessagesById([msg(3)], [msg(5), msg(2), msg(4)])
    expect(merged.map(m => m.id)).toEqual([2, 3, 4, 5])
  })
})
