import { describe, expect, it } from 'vitest'
import { pollDelay } from './pollBackoff'

describe('pollDelay', () => {
  it('无失败时保持基础周期', () => {
    expect(pollDelay(10000, 60000, 0)).toBe(10000)
    expect(pollDelay(10000, 60000, -1)).toBe(10000)
  })

  it('连续失败按指数退避且不越过上限', () => {
    expect(pollDelay(3000, 24000, 1)).toBe(6000)
    expect(pollDelay(3000, 24000, 2)).toBe(12000)
    expect(pollDelay(3000, 24000, 3)).toBe(24000)
    expect(pollDelay(3000, 24000, 8)).toBe(24000)
  })

  it('异常大的失败次数也不会溢出', () => {
    expect(pollDelay(10000, 60000, 9999)).toBe(60000)
  })
})
