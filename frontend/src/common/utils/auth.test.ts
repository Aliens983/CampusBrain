import { describe, expect, it } from 'vitest'
import {
  canAccessTeacherDocuments, canUseConsultChat, teacherDocumentsFallback,
} from './auth'
import { teacherRoutes } from '@/modules/teacher/router'

describe('canUseConsultChat 咨询未读接口角色守卫', () => {
  it('学生(user / 0)与教师(teacher / 3)允许查询未读', () => {
    expect(canUseConsultChat('user')).toBe(true)
    expect(canUseConsultChat(0)).toBe(true)
    expect(canUseConsultChat('teacher')).toBe(true)
    expect(canUseConsultChat(3)).toBe(true)
  })

  it('管理员(admin / super_admin / 1 / 2)禁止查询未读，避免 403', () => {
    expect(canUseConsultChat('admin')).toBe(false)
    expect(canUseConsultChat('super_admin')).toBe(false)
    expect(canUseConsultChat(1)).toBe(false)
    expect(canUseConsultChat(2)).toBe(false)
  })

  it('未登录或角色未知时不发起请求，避免 401', () => {
    expect(canUseConsultChat(null)).toBe(false)
    expect(canUseConsultChat(undefined)).toBe(false)
    expect(canUseConsultChat('')).toBe(false)
  })
})

describe('教师「我的文档」访问守卫', () => {
  it('仅教师角色（teacher / 3）可访问，管理员/学生/空角色均不可访问', () => {
    expect(canAccessTeacherDocuments('teacher')).toBe(true)
    expect(canAccessTeacherDocuments(3)).toBe(true)
    expect(canAccessTeacherDocuments(0)).toBe(false)
    expect(canAccessTeacherDocuments('user')).toBe(false)
    expect(canAccessTeacherDocuments(1)).toBe(false)
    expect(canAccessTeacherDocuments(2)).toBe(false)
    expect(canAccessTeacherDocuments('admin')).toBe(false)
    expect(canAccessTeacherDocuments('super_admin')).toBe(false)
    expect(canAccessTeacherDocuments(null)).toBe(false)
    expect(canAccessTeacherDocuments(undefined)).toBe(false)
  })

  it('非教师回退路由：管理员去 /admin/documents，学生回 /dashboard', () => {
    expect(teacherDocumentsFallback(1)).toBe('/admin/documents')
    expect(teacherDocumentsFallback(2)).toBe('/admin/documents')
    expect(teacherDocumentsFallback('admin')).toBe('/admin/documents')
    expect(teacherDocumentsFallback(0)).toBe('/dashboard')
  })

  it('teacher-documents 路由声明 requiresAuth 与 teacherOnly 标记', () => {
    const root = teacherRoutes[0]
    const docRoute = root.children?.find(r => r.path === 'documents')
    expect(docRoute).toBeDefined()
    expect(docRoute?.meta?.requiresAuth).toBe(true)
    expect(docRoute?.meta?.teacherOnly).toBe(true)
  })
})
