import { describe, expect, it } from 'vitest'
import { isDifferentEmail } from './composables'

describe('isDifferentEmail', () => {
  it('新邮箱为空或缺失时判定为无效', () => {
    expect(isDifferentEmail('', 'old@campus.com')).toBe(false)
    expect(isDifferentEmail(undefined, 'old@campus.com')).toBe(false)
    expect(isDifferentEmail('new@campus.com', undefined)).toBe(true)
  })

  it('忽略大小写与首尾空白比较邮箱', () => {
    expect(isDifferentEmail('  OLD@CAMPUS.COM ', 'old@campus.com')).toBe(false)
    expect(isDifferentEmail(' new@campus.com ', 'old@campus.com')).toBe(true)
  })
})
