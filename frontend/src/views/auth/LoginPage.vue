<template>
  <div
    class="auth-page"
    :style="{ '--auth-bg': `url(${authBg})` }"
  >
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
import authBg from '@/assets/images/campus/xs-hero.jpg'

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
  position: relative;
  min-height: 100vh;
  padding: 40px 24px;
  display: grid;
  place-items: center;
  overflow: hidden;
  isolation: isolate;
  background-image:
    linear-gradient(106deg, rgba(3, 26, 52, 0.94) 0%, rgba(5, 50, 98, 0.88) 44%, rgba(7, 90, 166, 0.62) 100%),
    var(--auth-bg);
  background-position: center, center 48%;
  background-size: cover, cover;
  background-repeat: no-repeat;
}

.auth-page::before {
  content: "";
  position: absolute;
  inset: 0;
  z-index: -1;
  pointer-events: none;
  background:
    radial-gradient(680px 360px at 16% 88%, rgba(238, 187, 124, 0.18), transparent 70%),
    linear-gradient(180deg, rgba(0, 0, 0, 0.22) 0%, transparent 24%, transparent 76%, rgba(0, 18, 42, 0.4) 100%);
}

.auth-page::after {
  content: "";
  position: absolute;
  left: 8%;
  right: 8%;
  bottom: 0;
  height: 2px;
  background: linear-gradient(90deg, transparent, var(--gold) 26%, var(--gold) 74%, transparent);
  opacity: 0.6;
  pointer-events: none;
}

.auth-shell {
  position: relative;
  z-index: 1;
  width: min(1120px, 100%);
  display: grid;
  grid-template-columns: minmax(0, 1.06fr) minmax(420px, 0.94fr);
  align-items: stretch;
  border-radius: 3px;
  overflow: hidden;
  border: 1px solid rgba(255, 255, 255, 0.22);
  background: rgba(255, 255, 255, 0.08);
  box-shadow: 0 38px 96px -36px rgba(0, 16, 38, 0.78);
  backdrop-filter: blur(3px);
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
