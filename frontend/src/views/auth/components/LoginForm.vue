<template>
  <section class="auth-card">
    <div class="auth-card__head">
      <h2>用户登录</h2>
      <p class="auth-card__lede">
        请使用注册邮箱登录智汇校园服务平台
      </p>
    </div>

    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
      size="large"
    >
      <el-form-item
        label="邮箱"
        prop="email"
      >
        <el-input
          v-model="form.email"
          placeholder="请输入注册邮箱"
        />
      </el-form-item>
      <el-form-item
        label="密码"
        prop="password"
      >
        <el-input
          v-model="form.password"
          type="password"
          show-password
          placeholder="请输入登录密码"
        />
      </el-form-item>
      <el-form-item
        label="图形验证码"
        prop="captcha"
      >
        <div class="captcha-row">
          <el-input
            v-model="form.captcha"
            placeholder="请输入右侧验证码"
          />
          <div
            class="captcha-box"
            title="点击刷新验证码"
            @click="emit('refresh-captcha')"
          >
            <img
              v-if="captchaImage"
              :src="captchaImage"
              alt="验证码"
            >
            <span v-else>点击获取</span>
          </div>
        </div>
      </el-form-item>

      <div class="auth-card__links">
        <el-link
          :underline="false"
          @click="emit('forgot-password')"
        >
          忘记密码？
        </el-link>
      </div>

      <el-button
        type="primary"
        class="submit-btn"
        :loading="loading"
        @click="handleSubmit"
      >
        登 录
      </el-button>

      <div class="auth-card__switch">
        <span>还没有账号？</span>
        <el-link
          type="primary"
          :underline="false"
          @click="emit('go-register')"
        >
          立即注册
        </el-link>
      </div>
    </el-form>

    <div class="auth-card__foot">
      杭州师范大学 · 智汇校园
    </div>
  </section>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import type { LoginFormState } from '../composables'

defineProps<{
  form: LoginFormState
  rules: FormRules
  loading: boolean
  captchaImage: string
}>()

const emit = defineEmits<{
  submit: []
  'refresh-captcha': []
  'forgot-password': []
  'go-register': []
}>()

const formRef = ref<FormInstance>()

async function handleSubmit() {
  await formRef.value?.validate()
  emit('submit')
}
</script>

<style scoped lang="scss">
.auth-card {
  position: relative;
  display: flex;
  flex-direction: column;
  padding: 46px 44px 28px;
  border-top: 3px solid var(--lake);
  background: #ffffff;
}

.auth-card__head {
  margin-bottom: 28px;
}

.auth-card__head h2 {
  margin: 0 0 10px;
  font-family: var(--font-serif);
  font-size: 29px;
  font-weight: 700;
  letter-spacing: 0.06em;
  color: var(--ink);
}

.auth-card__head h2::after {
  content: "";
  display: block;
  width: 36px;
  height: 3px;
  margin-top: 12px;
  background: var(--gold);
}

.auth-card__lede {
  margin: 0;
  color: var(--ink-3);
  font-size: 13px;
  line-height: 1.7;
}

.auth-card :deep(.el-form-item) {
  margin-bottom: 18px;
}

.auth-card :deep(.el-form-item__label) {
  padding-bottom: 6px;
  font-size: 13px;
  font-weight: 500;
  color: var(--ink-2);
}

.auth-card :deep(.el-input__wrapper) {
  min-height: 46px;
  padding: 1px 13px;
  background: #ffffff;
}

.captcha-row {
  display: grid;
  grid-template-columns: 1fr 116px;
  gap: 10px;
  width: 100%;
}

.captcha-box {
  height: 46px;
  display: grid;
  place-items: center;
  border-radius: 2px;
  border: 1px solid #d5dde8;
  background: #ffffff;
  overflow: hidden;
  cursor: pointer;
  transition: border-color 0.16s ease;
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

.auth-card__links {
  display: flex;
  justify-content: flex-end;
  margin: -6px 0 16px;
}

.auth-card__links :deep(.el-link),
.auth-card__switch :deep(.el-link) {
  font-size: 13px;
  color: var(--lake);
}

.submit-btn {
  width: 100%;
  height: 47px;
  margin-top: 4px;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.2em;
  background-image: linear-gradient(96deg, var(--lake) 0%, #0e6ab8 100%);
  box-shadow: 0 12px 24px -14px rgba(7, 90, 166, 0.8);
}

.auth-card__switch {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-top: 16px;
  font-size: 13px;
  color: var(--ink-3);
}

.auth-card__foot {
  margin-top: auto;
  padding-top: 22px;
  border-top: 1px solid var(--line);
  text-align: center;
  font-size: 12px;
  letter-spacing: 0.04em;
  color: var(--ink-4);
}

@media (max-width: 700px) {
  .auth-card {
    padding: 28px 24px 24px;
  }
}
</style>
