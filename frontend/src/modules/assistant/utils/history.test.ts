import { describe, expect, it } from 'vitest'
import { mapHistoryMessages } from './history'

describe('mapHistoryMessages 历史消息与引用恢复', () => {
  it('把后端 references 映射为 citations，刷新/切换会话后参考来源不丢失', () => {
    const refs = [
      { documentId: '1', documentTitle: '培养方案 2023版.pdf', chunkId: 'c7', chunkIndex: 7, snippet: '最低毕业学分166' },
    ]
    const msgs = mapHistoryMessages([
      { id: 1, role: 'user', content: '毕业要多少学分' },
      { id: 2, role: 'assistant', content: '最低166学分', references: refs },
    ])

    expect(msgs).toHaveLength(2)
    expect(msgs[0].citations).toEqual([])
    expect(msgs[1].citations).toEqual(refs)
  })

  it('references 为 null/undefined/非数组时回退空数组，并过滤非对话角色', () => {
    const msgs = mapHistoryMessages([
      { id: 1, role: 'user', content: '你好', references: null },
      { id: 2, role: 'assistant', content: '回复', references: undefined },
      { id: 3, role: 'system', content: '系统消息' },
      { id: 4, role: 'assistant', content: '第二条回复', references: 'bad' as never },
    ])

    expect(msgs).toHaveLength(3)
    expect(msgs.map(m => m.citations)).toEqual([[], [], []])
    expect(mapHistoryMessages(null)).toEqual([])
  })
})
