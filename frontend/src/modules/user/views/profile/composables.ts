import { computed, onUnmounted, reactive, ref } from 'vue'
import type { Ref } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/common/utils/request'
import { fetchUserProfile } from '@/common/campus'
import { useUserStore } from '@/common/stores/user'
import type { UserRole } from '@/common/types'
import { roleLabel } from '@/common/utils/auth'

/** el-tag 可用类型（角色标签） */
export type RoleTagType = 'danger' | 'warning' | 'success'

/** 修改密码弹窗的响应式状态与提交逻辑（PUT /users/password） */
export function usePasswordChange(visible: Ref<boolean>) {
  const pwdSubmitting = ref(false)
  const pwdFormRef = ref<{ validate: () => Promise<unknown>; resetFields: () => void }>()
  const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
  const pwdRules = {
    oldPassword: [{ required: true, message: '请输入当前密码', trigger: 'blur' }],
    newPassword: [
      { required: true, message: '请输入新密码', trigger: 'blur' },
      { min: 6, message: '新密码至少 6 位', trigger: 'blur' },
    ],
    confirmPassword: [
      { required: true, message: '请再次输入新密码', trigger: 'blur' },
      {
        validator: (_rule: unknown, value: string, callback: (e?: Error) => void) => {
          if (value !== pwdForm.newPassword) callback(new Error('两次输入的新密码不一致'))
          else callback()
        },
        trigger: 'blur',
      },
    ],
  }

  // 新密码强度：长度 + 字符构成综合评分，驱动强度条展示
  const pwdStrength = computed(() => {
    const v = pwdForm.newPassword
    if (!v) return { cells: 0, label: '', color: '' }
    let cells = 1
    if (v.length >= 8) cells++
    if (/[A-Za-z]/.test(v) && /\d/.test(v)) cells++
    if (/[^A-Za-z0-9]/.test(v)) cells++
    cells = Math.min(cells, 4)
    const map = [
      { label: '弱', color: 'var(--seal)' },
      { label: '一般', color: 'var(--warning-500)' },
      { label: '中', color: 'var(--gold)' },
      { label: '强', color: 'var(--celadon-deep)' },
    ]
    return { cells, label: map[cells - 1].label, color: map[cells - 1].color }
  })

  function resetPwdForm() {
    pwdFormRef.value?.resetFields()
    pwdSubmitting.value = false
  }

  async function submitChangePassword() {
    const valid = await pwdFormRef.value?.validate().catch(() => false)
    if (!valid) return
    pwdSubmitting.value = true
    try {
      await request.put('/users/password', {
        oldPassword: pwdForm.oldPassword,
        newPassword: pwdForm.newPassword,
      })
      ElMessage.success('密码修改成功')
      visible.value = false
    } catch (err) {
      // 业务码错误：拦截器按「由组件处理」静默 reject(Error(msg))；
      // HTTP 层错误(4xx/5xx)拦截器已弹过提示(isAxiosError=true)，这里不重复弹
      const e = err as { isAxiosError?: boolean; message?: string }
      if (!e?.isAxiosError) {
        ElMessage.error(e?.message || '密码修改失败，请稍后重试')
      }
    } finally {
      pwdSubmitting.value = false
    }
  }

  return {
    pwdSubmitting,
    pwdFormRef,
    pwdForm,
    pwdRules,
    pwdStrength,
    resetPwdForm,
    submitChangePassword,
  }
}

/** 新邮箱必须与当前邮箱不同（忽略大小写与首尾空白） */
export function isDifferentEmail(next: string | undefined, current: string | undefined): boolean {
  const a = (next || '').trim().toLowerCase()
  const b = (current || '').trim().toLowerCase()
  return Boolean(a) && a !== b
}

/** 自助更改登录邮箱（原邮箱 + 新邮箱双验证码） */
export function useEmailChange(visible: Ref<boolean>, currentEmail: Ref<string | undefined>) {
  const userStore = useUserStore()
  const submitting = ref(false)
  const sendingOld = ref(false)
  const sendingNew = ref(false)
  const oldCountdown = ref(0)
  const newCountdown = ref(0)
  const formRef = ref<{ validate: () => Promise<unknown>; resetFields: () => void }>()
  const form = reactive({ newEmail: '', oldEmailCode: '', newEmailCode: '' })

  let oldTimer: number | undefined
  let newTimer: number | undefined

  const rules = {
    newEmail: [
      { required: true, message: '请输入新邮箱', trigger: 'blur' },
      { type: 'email', message: '邮箱格式不正确', trigger: 'blur' },
      {
        validator: (_rule: unknown, value: string, callback: (e?: Error) => void) => {
          if (isDifferentEmail(value, currentEmail.value)) callback()
          else callback(new Error('新邮箱不能与当前邮箱相同'))
        },
        trigger: 'blur',
      },
    ],
    oldEmailCode: [
      { required: true, message: '请输入原邮箱验证码', trigger: 'blur' },
      { pattern: /^\d{6}$/, message: '验证码为 6 位数字', trigger: 'blur' },
    ],
    newEmailCode: [
      { required: true, message: '请输入新邮箱验证码', trigger: 'blur' },
      { pattern: /^\d{6}$/, message: '验证码为 6 位数字', trigger: 'blur' },
    ],
  }

  function startCountdown(kind: 'old' | 'new') {
    if (kind === 'old') {
      oldCountdown.value = 60
      if (oldTimer) window.clearInterval(oldTimer)
      oldTimer = window.setInterval(() => {
        oldCountdown.value -= 1
        if (oldCountdown.value <= 0 && oldTimer) {
          window.clearInterval(oldTimer)
          oldTimer = undefined
        }
      }, 1000)
    } else {
      newCountdown.value = 60
      if (newTimer) window.clearInterval(newTimer)
      newTimer = window.setInterval(() => {
        newCountdown.value -= 1
        if (newCountdown.value <= 0 && newTimer) {
          window.clearInterval(newTimer)
          newTimer = undefined
        }
      }, 1000)
    }
  }

  function reportError(err: unknown, fallback: string) {
    const e = err as { isAxiosError?: boolean; message?: string }
    if (!e?.isAxiosError) ElMessage.error(e?.message || fallback)
  }

  async function sendOldCode() {
    sendingOld.value = true
    try {
      await request.post('/users/me/email/old-code')
      ElMessage.success('原邮箱验证码已发送，5 分钟内有效')
      startCountdown('old')
    } catch (err) {
      reportError(err, '原邮箱验证码发送失败')
    } finally {
      sendingOld.value = false
    }
  }

  async function sendNewCode() {
    const email = form.newEmail.trim()
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      ElMessage.warning('请先输入有效的新邮箱')
      return
    }
    if (!isDifferentEmail(email, currentEmail.value)) {
      ElMessage.warning('新邮箱不能与当前邮箱相同')
      return
    }
    sendingNew.value = true
    try {
      await request.post('/users/me/email/new-code', { to: email })
      ElMessage.success('新邮箱验证码已发送，5 分钟内有效')
      startCountdown('new')
    } catch (err) {
      reportError(err, '新邮箱验证码发送失败')
    } finally {
      sendingNew.value = false
    }
  }

  async function submitChangeEmail() {
    const valid = await formRef.value?.validate().catch(() => false)
    if (!valid) return
    submitting.value = true
    try {
      await request.put('/users/me/email', {
        newEmail: form.newEmail.trim(),
        oldEmailCode: form.oldEmailCode.trim(),
        newEmailCode: form.newEmailCode.trim(),
      })
      try {
        userStore.setUserInfo(await fetchUserProfile())
      } catch {
        // 个人信息刷新失败不掩盖已成功的邮箱变更，提示重新登录即可同步
      }
      ElMessage.success('邮箱修改成功，请重新登录以同步登录信息')
      visible.value = false
    } catch (err) {
      reportError(err, '邮箱修改失败，请稍后重试')
    } finally {
      submitting.value = false
    }
  }

  function resetEmailForm() {
    if (oldTimer) window.clearInterval(oldTimer)
    if (newTimer) window.clearInterval(newTimer)
    oldTimer = undefined
    newTimer = undefined
    oldCountdown.value = 0
    newCountdown.value = 0
    formRef.value?.resetFields()
    submitting.value = false
  }

  onUnmounted(resetEmailForm)

  return {
    submitting,
    sendingOld,
    sendingNew,
    oldCountdown,
    newCountdown,
    formRef,
    form,
    rules,
    sendOldCode,
    sendNewCode,
    submitChangeEmail,
    resetEmailForm,
  }
}

/** 个人通知偏好（与后端 /users/me/notify 同步） */
interface NotifyPrefsResponse {
  emailOn?: boolean
}

export function useNotifyPrefs() {
  const prefs = reactive({ emailOn: true })

  async function loadPrefs() {
    try {
      const d = (await request.get('/users/me/notify')) as NotifyPrefsResponse | null
      if (d && typeof d.emailOn === 'boolean') {
        prefs.emailOn = d.emailOn
      }
    } catch {
      // 加载失败用默认值
    }
  }

  async function savePrefs() {
    try {
      await request.put('/users/me/notify', { ...prefs })
    } catch {
      // 保存失败由响应拦截器统一提示
    }
  }

  return { prefs, loadPrefs, savePrefs }
}

export function roleLabelOf(role?: UserRole): string {
  return roleLabel(role)
}

export function roleTagTypeOf(role?: UserRole): RoleTagType {
  if (role === 'super_admin' || role === 'admin') return 'danger'
  if (role === 'teacher') return 'warning'
  return 'success'
}
