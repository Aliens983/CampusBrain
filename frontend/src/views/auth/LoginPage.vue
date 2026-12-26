<template>
  <div class="auth-page">
    <div class="auth-shell">
      <AuthHero :reset-mode="resetMode" />

      <LoginForm
        v-if="!resetMode"
        :form="loginForm"
        :rules="loginRules"
        :loading="loading"
        :captcha-image="captchaImage"
        @submit="handleLogin"
        @refresh-captcha="refreshCaptcha"
        @forgot-password="enterResetMode"
        @go-register="goRegister"
      />

      <ResetPasswordForm
        v-else
        :form="resetForm"
        :rules="resetRules"
        :loading="loading"
        :sending-code="sendingCode"
        @submit="handleReset"
        @send-code="sendResetCode"
        @back-login="backToLogin"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import AuthHero from './components/AuthHero.vue'
import LoginForm from './components/LoginForm.vue'
import ResetPasswordForm from './components/ResetPasswordForm.vue'
import { useAuthPage } from './composables'

const {
  resetMode,
  loginForm,
  loginRules,
  loading,
  captchaImage,
  refreshCaptcha,
  handleLogin,
  resetForm,
  resetRules,
  sendingCode,
  sendResetCode,
  handleReset,
  enterResetMode,
  backToLogin,
  goRegister,
} = useAuthPage()
</script>

<style scoped lang="scss">
.auth-page {
  min-height: 100vh;
  padding: 32px 24px;
  display: grid;
  place-items: center;
  background: #eef2f7;
}

.auth-shell {
  width: min(1080px, 100%);
  display: grid;
  grid-template-columns: minmax(0, 1.08fr) minmax(400px, 0.92fr);
  border-radius: 8px;
  overflow: hidden;
  border: 1px solid #d5dde8;
  background: #ffffff;
  box-shadow: 0 16px 40px -24px rgba(15, 23, 42, 0.22);
}

@media (max-width: 960px) {
  .auth-shell {
    grid-template-columns: 1fr;
    max-width: 560px;
  }
}

@media (max-width: 600px) {
  .auth-page {
    padding: 12px;
  }

  .auth-shell {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
