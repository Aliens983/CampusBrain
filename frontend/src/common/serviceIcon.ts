import type { Component } from 'vue'
import { Box, Grid, OfficeBuilding, Printer, Tickets, User } from '@element-plus/icons-vue'

export type CategoryThemeKey = 'teacher' | 'equipment' | 'space' | 'activity' | 'print' | 'default'

export interface ServiceCategoryTheme {
  key: CategoryThemeKey
  color: string
  bg: string
  border: string
  bannerBg: string
}

interface ServiceIconSource {
  catKey?: string
  categoryId?: number
  category?: string
  type?: string
  name?: string
}

const KEY_BY_CATEGORY_ID: Record<number, CategoryThemeKey> = {
  // 对应后端 service_category 固定种子主键：1 教师咨询 / 2 设备借用 / 3 教室空间 / 4 活动报名
  1: 'teacher',
  2: 'equipment',
  3: 'space',
  4: 'activity',
}

const ICON_BY_KEY: Record<CategoryThemeKey, Component> = {
  teacher: User,
  equipment: Box,
  space: OfficeBuilding,
  activity: Tickets,
  print: Printer,
  default: Grid,
}

/** 分类主题色：与图标共用同一解析入口，保证图标与色彩始终对应同一业务分类 */
const THEME_BY_KEY: Record<CategoryThemeKey, ServiceCategoryTheme> = {
  teacher: {
    key: 'teacher',
    color: '#4f46e5',
    bg: '#eef2ff',
    border: '#e0e7ff',
    bannerBg: 'linear-gradient(125deg, #eef2ff 0%, #e0e7ff 60%, #f7f8ff 100%)',
  },
  equipment: {
    key: 'equipment',
    color: '#0d9488',
    bg: '#f0fdfa',
    border: '#ccfbf1',
    bannerBg: 'linear-gradient(125deg, #effcf9 0%, #ccfbf1 60%, #f4fcfa 100%)',
  },
  space: {
    key: 'space',
    color: '#005bac',
    bg: '#eef5fc',
    border: '#cfe2f5',
    bannerBg: 'linear-gradient(125deg, #eef5fc 0%, #d6e8fa 60%, #f5faff 100%)',
  },
  activity: {
    key: 'activity',
    color: '#d97706',
    bg: '#fffbeb',
    border: '#fde68a',
    bannerBg: 'linear-gradient(125deg, #fffbeb 0%, #fde9b8 60%, #fffaf0 100%)',
  },
  print: {
    key: 'print',
    color: '#475569',
    bg: '#f1f5f9',
    border: '#e2e8f0',
    bannerBg: 'linear-gradient(125deg, #f1f5f9 0%, #e2e8f0 60%, #f8fafc 100%)',
  },
  default: {
    key: 'default',
    color: '#005bac',
    bg: '#eef5fc',
    border: '#cfe2f5',
    bannerBg: 'linear-gradient(125deg, #eef5fc 0%, #d6e8fa 60%, #f5faff 100%)',
  },
}

const VALID_CAT_KEYS: Record<string, CategoryThemeKey> = {
  teacher: 'teacher',
  equipment: 'equipment',
  space: 'space',
  activity: 'activity',
}

function resolveCategoryKey(service: ServiceIconSource): CategoryThemeKey {
  const key = service.catKey || ''
  if (key && VALID_CAT_KEYS[key]) {
    return VALID_CAT_KEYS[key]
  }

  if (service.categoryId != null && KEY_BY_CATEGORY_ID[service.categoryId]) {
    return KEY_BY_CATEGORY_ID[service.categoryId]
  }

  const text = `${service.type || ''} ${service.category || ''} ${service.name || ''}`.toLowerCase()
  if (text.includes('咨询') || text.includes('consult')) return 'teacher'
  if (text.includes('设备') || text.includes('equip')) return 'equipment'
  if (text.includes('教室') || text.includes('空间') || text.includes('room') || text.includes('space')) return 'space'
  if (text.includes('活动') || text.includes('报名') || text.includes('act')) return 'activity'
  if (text.includes('打印') || text.includes('print')) return 'print'
  return 'default'
}

/** 按业务分类 key、分类 ID、文本信息依次匹配图标，无封面时替代服务编号色块 */
export function serviceCategoryIcon(service: ServiceIconSource): Component {
  return ICON_BY_KEY[resolveCategoryKey(service)]
}

/** 与分类图标同源的主题色（图标色、浅底色、边框色与横幅渐变） */
export function serviceCategoryTheme(service: ServiceIconSource): ServiceCategoryTheme {
  return THEME_BY_KEY[resolveCategoryKey(service)]
}
