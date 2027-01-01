<template>
  <section
    class="auth-hero"
    :style="{ '--auth-motto': `url(${hznuMottoLight})` }"
  >
    <div class="auth-hero__inner">
      <div class="auth-hero__brand">
        <img
          :src="hznuLogoLight"
          class="auth-hero__logo"
          alt="杭州师范大学"
        >
      </div>

      <div class="auth-hero__copy">
        <p class="auth-hero__tag">
          <span class="auth-hero__tag-dot" />
          杭州师范大学 · 校园服务与知识交互平台
        </p>
        <h1>智汇校园</h1>
        <p class="auth-hero__en">
          CAMPUS BRAIN · INTELLIGENT CAMPUS SERVICE
        </p>
        <p class="auth-hero__lede">
          {{ resetMode ? '通过注册邮箱验证身份并重置登录密码，保障您的账号安全。' : '面向全校师生的一站式校园预约与知识问答服务入口。' }}
        </p>
        <ul class="auth-hero__points">
          <li>双校区教室、设备、咨询与活动统一预约</li>
          <li>在线咨询沟通与预约流程实时查询</li>
          <li>基于校园知识库的智能问答与预约助手</li>
        </ul>
      </div>

      <div class="auth-hero__footer">
        <span>仓前校区 · 下沙校区</span>
        <span class="auth-hero__footer-sep" />
        <span>勤慎诚恕 · 博雅精进</span>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import hznuLogoLight from '@/assets/images/brand/hznu-logo-light.png'
import hznuMottoLight from '@/assets/images/brand/hznu-motto-light.png'

defineProps<{
  resetMode: boolean
}>()
</script>

<style scoped lang="scss">
.auth-hero {
  position: relative;
  display: flex;
  min-height: 580px;
  padding: 46px 48px 34px;
  overflow: hidden;
  color: #ffffff;
  isolation: isolate;
}

.auth-hero::after {
  content: "";
  position: absolute;
  right: 34px;
  bottom: 84px;
  width: 84px;
  height: 174px;
  background-image: var(--auth-motto);
  background-repeat: no-repeat;
  background-position: center;
  background-size: contain;
  opacity: 0.18;
  pointer-events: none;
  z-index: -1;
}

.auth-hero__inner {
  position: relative;
  display: flex;
  flex-direction: column;
  width: 100%;
  min-width: 0;
}

.auth-hero__brand {
  display: flex;
  align-items: center;
  gap: 12px;
}

.auth-hero__logo {
  display: block;
  height: 46px;
  width: auto;
}

.auth-hero__copy {
  margin-top: auto;
  padding: 46px 0 34px;
  max-width: 470px;
}

.auth-hero__tag {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  margin: 0 0 20px;
  padding: 4px 12px 4px 10px;
  border: 1px solid rgba(255, 255, 255, 0.26);
  border-left: 3px solid var(--gold);
  border-radius: 2px;
  background: rgba(255, 255, 255, 0.08);
  font-size: 12px;
  letter-spacing: 0.06em;
  color: rgba(255, 255, 255, 0.92);
}

.auth-hero__tag-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--gold);
  flex-shrink: 0;
}

.auth-hero h1 {
  margin: 0 0 10px;
  font-family: var(--font-serif);
  font-size: 50px;
  font-weight: 700;
  line-height: 1.2;
  letter-spacing: 0.14em;
  color: #ffffff;
  text-shadow: 0 10px 36px rgba(0, 16, 40, 0.45);
}

.auth-hero__en {
  margin: 0 0 18px;
  font-family: var(--font-latin);
  font-size: 11px;
  letter-spacing: 0.24em;
  color: rgba(255, 255, 255, 0.58);
}

.auth-hero__lede {
  margin: 0;
  font-size: 14px;
  line-height: 1.9;
  color: rgba(255, 255, 255, 0.86);
}

.auth-hero__points {
  display: grid;
  gap: 11px;
  margin: 26px 0 0;
  padding: 22px 0 0;
  border-top: 1px solid rgba(255, 255, 255, 0.18);
  list-style: none;
}

.auth-hero__points li {
  position: relative;
  padding-left: 20px;
  font-size: 13.5px;
  line-height: 1.6;
  color: rgba(255, 255, 255, 0.9);
}

.auth-hero__points li::before {
  content: "";
  position: absolute;
  left: 2px;
  top: 8px;
  width: 6px;
  height: 6px;
  background: var(--gold);
  transform: rotate(45deg);
}

.auth-hero__footer {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  padding-top: 16px;
  border-top: 1px solid rgba(255, 255, 255, 0.14);
  font-size: 12px;
  color: rgba(255, 255, 255, 0.62);
}

.auth-hero__footer-sep {
  width: 1px;
  height: 12px;
  background: rgba(255, 255, 255, 0.28);
}

@media (max-width: 960px) {
  .auth-hero {
    min-height: 240px;
    padding: 28px 28px 22px;
  }

  .auth-hero__logo {
    height: 36px;
  }

  .auth-hero__copy {
    padding: 24px 0 18px;
  }

  .auth-hero h1 {
    font-size: 34px;
  }

  .auth-hero__points,
  .auth-hero__footer,
  .auth-hero::after {
    display: none;
  }
}
</style>
