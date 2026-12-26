<template>
  <div class="register-page">
    <div class="register-card">
      <header class="register-hero">
        <div class="register-hero__brand">
          <img
            :src="hznuCrest"
            alt="杭州师范大学校徽"
            class="register-hero__crest"
          >
          <div>
            <h1>注册校园账号</h1>
            <p>杭州师范大学 · 智汇校园服务平台</p>
          </div>
        </div>
        <p class="register-hero__desc">
          使用邮箱验证码完成注册，注册后即可预约教室、设备、咨询与活动，并使用 AI 知识助手。
        </p>
      </header>

      <div class="register-body">
        <h2 class="register-body__title">
          填写账号信息
        </h2>

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
        >
          <el-row :gutter="18">
            <el-col
              :md="12"
              :xs="24"
            >
              <el-form-item
                label="姓名"
                prop="name"
              >
                <el-input
                  v-model="form.name"
                  placeholder="请输入真实姓名"
                />
              </el-form-item>
            </el-col>
            <el-col
              :md="12"
              :xs="24"
            >
              <el-form-item
                label="邮箱"
                prop="email"
              >
                <el-input
                  v-model="form.email"
                  placeholder="请输入常用邮箱"
                />
              </el-form-item>
            </el-col>
            <el-col
              :md="12"
              :xs="24"
            >
              <el-form-item
                label="图形验证码"
                prop="captcha"
              >
                <div class="captcha-row">
                  <el-input
                    v-model="form.captcha"
                    placeholder="输入右侧字符"
                  />
                  <div
                    class="captcha-box"
                    title="点击刷新验证码"
                    @click="refreshCaptcha"
                  >
                    <img
                      v-if="captchaImage"
                      :src="captchaImage"
                      alt="验证码"
                    >
                    <span v-else>获取验证码</span>
                  </div>
                </div>
              </el-form-item>
            </el-col>
            <el-col
              :md="12"
              :xs="24"
            >
              <el-form-item
                label="年级 / 部门"
                prop="grade"
              >
                <el-input
                  v-model="form.grade"
                  placeholder="如：2024 级 / 信息学院"
                />
              </el-form-item>
            </el-col>
            <el-col
              :md="12"
              :xs="24"
            >
              <el-form-item
                label="邮箱验证码"
                prop="code"
              >
                <div class="verify-row">
                  <el-input
                    v-model="form.code"
                    placeholder="6 位验证码"
                  />
                  <el-button
                    :loading="sending"
                    @click="sendCode"
                  >
                    发送验证码
                  </el-button>
                </div>
              </el-form-item>
            </el-col>
            <el-col
              :md="12"
              :xs="24"
            >
              <el-form-item
                label="密码"
                prop="password"
              >
                <el-input
                  v-model="form.password"
                  type="password"
                  show-password
                  placeholder="请设置登录密码"
                />
              </el-form-item>
            </el-col>
            <el-col
              :md="12"
              :xs="24"
            >
              <el-form-item
                label="确认密码"
                prop="confirmPassword"
              >
                <el-input
                  v-model="form.confirmPassword"
                  type="password"
                  show-password
                  placeholder="请再次输入密码"
                />
              </el-form-item>
            </el-col>
            <el-col
              :md="12"
              :xs="24"
            >
              <el-alert
                class="register-alert"
                type="info"
                :closable="false"
                show-icon
                title="注册默认为学生账号，教师与管理员权限由管理员分配"
              />
            </el-col>
          </el-row>
        </el-form>

        <div class="actions">
          <el-button @click="router.push('/login')">
            返回登录
          </el-button>
          <el-button
            type="primary"
            :loading="loading"
            @click="submit"
          >
            提交注册
          </el-button>
        </div>

        <div class="register-foot">
          杭州师范大学 · 智汇校园
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import request from '@/common/utils/request'
import hznuCrest from '@/assets/images/brand/hznu-crest.png'

const router = useRouter()
const formRef = ref<FormInstance>()
const loading = ref(false)
const sending = ref(false)
const captchaImage = ref('')

const form = reactive({
  name: '',
  email: '',
  grade: '',
  code: '',
  password: '',
  confirmPassword: '',
  captcha: '',
})

const rules: FormRules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  email: [{ required: true, message: '请输入邮箱', trigger: 'blur' }],
  grade: [{ required: true, message: '请输入年级或部门', trigger: 'blur' }],
  code: [{ required: true, message: '请输入验证码', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  confirmPassword: [{ required: true, message: '请再次输入密码', trigger: 'blur' }],
  captcha: [{ required: true, message: '请输入图形验证码', trigger: 'blur' }],
}

async function sendCode() {
  if (!form.email) {
    ElMessage.warning('请先输入邮箱')
    return
  }
  sending.value = true
  try {
    await request.post('/auth/verification-code', { to: form.email })
    ElMessage.success('验证码已发送')
  } catch (error: unknown) {
    const err = error as { message?: string }
    ElMessage.error(err.message || '验证码发送失败')
  } finally {
    sending.value = false
  }
}

async function refreshCaptcha() {
  try {
    const response = await request.get('/captcha') as unknown as { uuid: string; imageUrl: string }
    // 与登录页保持一致：将 /api/v1 映射为 /api，交由 dev proxy 与网关转发，避免裸路径被 SPA 兜底成 HTML 导致破图
    const path = new URL(response.imageUrl).pathname.replace(/^\/api\/v1/, '/api')
    captchaImage.value = path
  } catch {
    captchaImage.value = ''
    ElMessage.warning('验证码加载失败，点击刷新重试')
  }
}

async function submit() {
  await formRef.value?.validate()
  if (form.password !== form.confirmPassword) {
    ElMessage.warning('两次密码输入不一致')
    return
  }

  loading.value = true
  try {
    await request.post('/auth/register', {
      name: form.name,
      grade: form.grade,
      email: form.email,
      code: form.code,
      password: form.password,
      role: 0,
    })
    ElMessage.success('注册成功，请返回登录')
    router.push('/login')
  } catch (error: unknown) {
    const err = error as { message?: string }
    ElMessage.error(err.message || '注册失败，请稍后重试')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void refreshCaptcha()
})
</script>

<style scoped lang="scss">
.register-page {
  min-height: 100vh;
  padding: 32px 20px;
  display: grid;
  place-items: center;
  background: #eef2f7;
}

.register-card {
  width: min(920px, 100%);
  border-radius: 8px;
  overflow: hidden;
  border: 1px solid #d5dde8;
  background: #ffffff;
  box-shadow: 0 16px 40px -24px rgba(15, 23, 42, 0.22);
}

.register-hero {
  padding: 26px 36px 22px;
  background: var(--brand-soft);
  border-bottom: 1px solid var(--brand-border);
}

.register-hero__brand {
  display: flex;
  align-items: center;
  gap: 14px;
}

.register-hero__crest {
  width: 46px;
  height: 46px;
  object-fit: contain;
  flex-shrink: 0;
}

.register-hero h1 {
  margin: 0;
  font-family: var(--font-sans);
  font-size: 24px;
  font-weight: 600;
  color: var(--ink);
}

.register-hero__brand p {
  margin: 3px 0 0;
  font-size: 12.5px;
  color: var(--lake);
}

.register-hero__desc {
  margin: 14px 0 0;
  font-size: 13px;
  color: var(--ink-3);
}

.register-body {
  padding: 26px 36px 24px;
}

.register-body__title {
  margin: 0 0 18px;
  font-family: var(--font-sans);
  font-size: 16px;
  font-weight: 600;
  color: var(--ink);
}

.register-body :deep(.el-form-item) {
  margin-bottom: 15px;
}

.register-body :deep(.el-form-item__label) {
  padding-bottom: 5px;
  font-size: 13px;
  font-weight: 500;
  color: var(--ink-2);
}

.register-body :deep(.el-input__wrapper) {
  min-height: 40px;
  background: #ffffff;
}

.verify-row {
  display: grid;
  grid-template-columns: 1fr auto;
  gap: 10px;
  width: 100%;
}

.captcha-row {
  display: grid;
  grid-template-columns: 1fr 116px;
  gap: 10px;
  width: 100%;
}

.captcha-box {
  height: 40px;
  display: grid;
  place-items: center;
  border-radius: 4px;
  border: 1px solid #d5dde8;
  background: #ffffff;
  overflow: hidden;
  cursor: pointer;
}

.captcha-box:hover {
  border-color: var(--lake);
}

.captcha-box img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.captcha-box span {
  font-size: 12px;
  color: var(--ink-4);
}

.register-alert {
  margin-top: 25px;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 8px;
}

.register-foot {
  margin-top: 24px;
  padding-top: 16px;
  border-top: 1px solid var(--line);
  text-align: center;
  font-size: 12px;
  color: var(--ink-4);
}

@media (max-width: 700px) {
  .register-page {
    padding: 12px;
  }

  .register-hero,
  .register-body {
    padding: 22px 20px;
  }

  .register-alert {
    margin-top: 0;
  }
}
</style>
