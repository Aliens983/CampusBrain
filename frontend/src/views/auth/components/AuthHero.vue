<template>
  <section class="auth-hero">
    <img
      class="auth-hero__photo"
      :src="xsImg"
      alt="杭州师范大学校园风光"
      loading="eager"
    >
    <div class="auth-hero__veil" />

    <div class="auth-hero__inner">
      <div class="auth-hero__brand">
        <span class="auth-hero__crest">
          <img
            :src="hznuCrest"
            alt="杭州师范大学校徽"
          >
        </span>
        <span class="auth-hero__brand-text">
          <strong>杭州师范大学</strong>
          <span>智汇校园服务平台</span>
        </span>
      </div>

      <div class="auth-hero__copy">
        <p class="auth-hero__tag">
          校园服务与知识交互平台
        </p>
        <h1>智汇校园</h1>
        <p class="auth-hero__lede">
          {{ resetMode ? '通过注册邮箱验证身份并重置登录密码，保障您的账号安全。' : '面向全校师生的一站式校园预约与知识问答服务入口。' }}
        </p>
        <ul class="auth-hero__points">
          <li>双校区教室、设备、咨询与活动统一预约</li>
          <li>在线咨询沟通与预约进度实时查询</li>
          <li>基于校园知识库的智能问答与预约助手</li>
        </ul>
      </div>

      <div class="auth-hero__footer">
        <span>仓前校区 · 下沙校区</span>
        <span>勤慎诚恕 · 博雅精进</span>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import xsImg from '@/assets/images/campus/xs-hero.jpg'
import hznuCrest from '@/assets/images/brand/hznu-crest.png'

defineProps<{
  resetMode: boolean
}>()
</script>

<style scoped lang="scss">
.auth-hero {
  position: relative;
  display: flex;
  min-height: 580px;
  padding: 38px 42px;
  overflow: hidden;
  color: #ffffff;
  isolation: isolate;
}

.auth-hero__photo {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: center 50%;
  z-index: -2;
}

.auth-hero__veil {
  position: absolute;
  inset: 0;
  z-index: -1;
  background:
    linear-gradient(160deg, rgba(0, 62, 120, 0.88) 0%, rgba(0, 91, 172, 0.78) 52%, rgba(0, 56, 112, 0.88) 100%);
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

.auth-hero__crest {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  flex-shrink: 0;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.94);
  padding: 3px;
}

.auth-hero__crest img {
  width: 38px;
  height: 38px;
  object-fit: contain;
}

.auth-hero__brand-text {
  display: grid;
  line-height: 1.3;
}

.auth-hero__brand-text strong {
  font-family: var(--font-sans);
  font-size: 20px;
  font-weight: 700;
  letter-spacing: 0.05em;
  color: #ffffff;
}

.auth-hero__brand-text span {
  margin-top: 2px;
  font-family: var(--font-sans);
  font-size: 12px;
  color: rgba(255, 255, 255, 0.78);
}

.auth-hero__copy {
  margin-top: auto;
  padding: 48px 0 32px;
  max-width: 460px;
}

.auth-hero__tag {
  display: inline-block;
  margin: 0 0 16px;
  padding: 4px 10px;
  border: 1px solid rgba(255, 255, 255, 0.32);
  border-radius: 4px;
  background: rgba(255, 255, 255, 0.1);
  font-size: 12px;
  color: rgba(255, 255, 255, 0.92);
}

.auth-hero h1 {
  margin: 0 0 14px;
  font-family: var(--font-sans);
  font-size: 38px;
  font-weight: 700;
  line-height: 1.25;
  letter-spacing: 0.06em;
  color: #ffffff;
}

.auth-hero__lede {
  margin: 0;
  font-size: 14px;
  line-height: 1.8;
  color: rgba(255, 255, 255, 0.86);
}

.auth-hero__points {
  display: grid;
  gap: 11px;
  margin: 26px 0 0;
  padding: 20px 0 0;
  border-top: 1px solid rgba(255, 255, 255, 0.2);
  list-style: none;
}

.auth-hero__points li {
  position: relative;
  padding-left: 18px;
  font-size: 13px;
  line-height: 1.6;
  color: rgba(255, 255, 255, 0.9);
}

.auth-hero__points li::before {
  content: "";
  position: absolute;
  left: 0;
  top: 9px;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #ffffff;
  opacity: 0.85;
}

.auth-hero__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-top: auto;
  padding-top: 18px;
  border-top: 1px solid rgba(255, 255, 255, 0.2);
  font-size: 12px;
  color: rgba(255, 255, 255, 0.76);
}

@media (max-width: 960px) {
  .auth-hero {
    padding: 28px 28px;
    min-height: 300px;
  }

  .auth-hero__copy {
    padding: 28px 0 12px;
  }

  .auth-hero__points,
  .auth-hero__footer {
    display: none;
  }

  .auth-hero h1 {
    font-size: 30px;
  }
}
</style>
