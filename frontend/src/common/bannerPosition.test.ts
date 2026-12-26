import { describe, expect, it } from 'vitest'
import { bannerObjectPosition } from './bannerPosition'

describe('bannerObjectPosition 轮播对焦点', () => {
  it('按文件名关键词匹配最佳垂直取景位置', () => {
    expect(bannerObjectPosition('/uploads/carousel/cq_gateway.JPG')).toBe('center 58%')
    expect(bannerObjectPosition('/uploads/carousel/xs_gateway.jpg')).toBe('center 54%')
    expect(bannerObjectPosition('/uploads/carousel/xs_xilin.jpg')).toBe('center 60%')
    expect(bannerObjectPosition('/uploads/carousel/xs_library.jpg')).toBe('center 46%')
    expect(bannerObjectPosition('/uploads/campus/xs.jpg')).toBe('center 42%')
    expect(bannerObjectPosition('/uploads/campus/cq.jpg')).toBe('center 50%')
    expect(bannerObjectPosition('')).toBe('center 50%')
  })
})
