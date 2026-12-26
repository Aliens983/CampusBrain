import { describe, it, expect } from 'vitest'
import { Box, Grid, OfficeBuilding, Printer, Tickets, User } from '@element-plus/icons-vue'
import { serviceCategoryIcon, serviceCategoryTheme } from './serviceIcon'

describe('serviceCategoryIcon', () => {
  it('按 catKey 精确匹配四类固定分类图标', () => {
    expect(serviceCategoryIcon({ catKey: 'teacher' })).toBe(User)
    expect(serviceCategoryIcon({ catKey: 'equipment' })).toBe(Box)
    expect(serviceCategoryIcon({ catKey: 'space' })).toBe(OfficeBuilding)
    expect(serviceCategoryIcon({ catKey: 'activity' })).toBe(Tickets)
  })

  it('catKey 缺失或未知时按种子分类 ID 回退', () => {
    expect(serviceCategoryIcon({ categoryId: 1 })).toBe(User)
    expect(serviceCategoryIcon({ categoryId: 2 })).toBe(Box)
    expect(serviceCategoryIcon({ categoryId: 3 })).toBe(OfficeBuilding)
    expect(serviceCategoryIcon({ categoryId: 4 })).toBe(Tickets)
    expect(serviceCategoryIcon({ catKey: 'unknown', categoryId: 2 })).toBe(Box)
  })

  it('catKey 与 categoryId 不一致时 catKey 优先', () => {
    expect(serviceCategoryIcon({ catKey: 'equipment', categoryId: 1 })).toBe(Box)
    expect(serviceCategoryIcon({ catKey: 'teacher', categoryId: 3 })).toBe(User)
  })

  it('categoryId 优先级高于文本兜底', () => {
    expect(serviceCategoryIcon({ categoryId: 3, category: '教师咨询' })).toBe(OfficeBuilding)
    expect(serviceCategoryIcon({ categoryId: 1, type: 'equipment' })).toBe(User)
  })

  it('无 key 与 ID 时按 type 英文标识匹配（忽略大小写）', () => {
    expect(serviceCategoryIcon({ type: 'consultation' })).toBe(User)
    expect(serviceCategoryIcon({ type: 'equipment' })).toBe(Box)
    expect(serviceCategoryIcon({ type: 'room' })).toBe(OfficeBuilding)
    expect(serviceCategoryIcon({ type: 'ACTIVITY' })).toBe(Tickets)
    expect(serviceCategoryIcon({ type: 'printing' })).toBe(Printer)
  })

  it('无 key 与 ID 时按中文 category / name 子串匹配', () => {
    expect(serviceCategoryIcon({ category: '教师咨询' })).toBe(User)
    expect(serviceCategoryIcon({ category: '设备借用' })).toBe(Box)
    expect(serviceCategoryIcon({ category: '教室空间' })).toBe(OfficeBuilding)
    expect(serviceCategoryIcon({ name: '迎新活动报名' })).toBe(Tickets)
    expect(serviceCategoryIcon({ name: '资料打印服务' })).toBe(Printer)
  })

  it('完全不匹配或空对象时回退通用 Grid 图标', () => {
    expect(serviceCategoryIcon({})).toBe(Grid)
    expect(serviceCategoryIcon({ categoryId: 99, catKey: 'other', name: '自习' })).toBe(Grid)
  })
})

describe('serviceCategoryTheme', () => {
  it('四类固定分类主题色与图标使用同一套分类判定', () => {
    expect(serviceCategoryTheme({ catKey: 'space' }).color).toBe('#005bac')
    expect(serviceCategoryTheme({ catKey: 'teacher' }).key).toBe('teacher')
    expect(serviceCategoryTheme({ catKey: 'equipment' }).key).toBe('equipment')
    expect(serviceCategoryTheme({ catKey: 'activity' }).key).toBe('activity')
  })

  it('主题色解析与图标回退顺序保持一致', () => {
    expect(serviceCategoryTheme({ catKey: 'unknown', categoryId: 2 }).key).toBe('equipment')
    expect(serviceCategoryTheme({ categoryId: 3, category: '教师咨询' }).key).toBe('space')
    expect(serviceCategoryTheme({ name: '资料打印服务' }).key).toBe('print')
    expect(serviceCategoryTheme({}).key).toBe('default')
  })
})
