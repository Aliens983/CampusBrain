import { describe, expect, it } from 'vitest'
import { canUseConsultChat } from './auth'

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
