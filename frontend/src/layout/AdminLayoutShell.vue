<template>
  <div class="admin-shell">
    <aside class="sidebar">
      <div class="sidebar__brand">
        <img
          :src="hznuLogoLight"
          class="sidebar__logo"
          alt="杭州师范大学"
        >
        <span class="sidebar__brand-sub">智汇校园 · 管理控制台</span>
      </div>

      <nav class="sidebar__nav">
        <button
          v-for="item in navItems"
          :key="item.path"
          class="sidebar__item"
          :class="{ 'is-active': route.path === item.path }"
          @click="router.push(item.path)"
        >
          <el-icon class="sidebar__icon">
            <component :is="item.icon" />
          </el-icon>
          <span>{{ item.label }}</span>
        </button>
      </nav>

      <div class="sidebar__foot">
        <span>杭州师范大学</span>
        <span>勤慎诚恕 · 博雅精进</span>
      </div>
    </aside>

    <div class="workspace">
      <header class="workspace__header">
        <div class="workspace__title">
          <strong>{{ currentTitle }}</strong>
          <span>杭州师范大学 · 智汇校园管理控制台</span>
        </div>

        <div class="workspace__header-right">
          <div
            v-if="weather"
            class="weather"
          >
            <el-icon class="weather__icon">
              <component :is="weatherIcon(weather.weather1)" />
            </el-icon>
            <span class="weather__text">杭州 · {{ weather.weather1 }} {{ weather.temp }}</span>
          </div>
          <div class="workspace__user">
            <span class="workspace__avatar">{{ initial }}</span>
            <span class="workspace__user-meta">
              <strong>{{ userStore.userInfo?.username || '管理员' }}</strong>
              <small>{{ roleText }}</small>
            </span>
          </div>
          <el-button
            class="workspace__logout"
            @click="logout"
          >
            退出登录
          </el-button>
        </div>
      </header>

      <main class="workspace__content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/common/stores/user'
import { roleLabel } from '@/common/utils/auth'
import request from '@/common/utils/request'
import hznuLogoLight from '@/assets/images/brand/hznu-logo-light.png'

const weather = ref<{ shi: string; weather1: string; temp: string } | null>(null)

onMounted(async () => {
  try {
    weather.value = (await request.get('/weather/local')) as { shi: string; weather1: string; temp: string } | null
  } catch { /* 静默 */ }
})

function weatherIcon(d: string) {
  if (!d) return 'Sunny'
  if (d.includes('晴')) return 'Sunny'
  if (d.includes('云')) return 'Cloudy'
  if (d.includes('雨')) return 'Drizzling'
  if (d.includes('雪')) return 'Cloudy'
  return 'PartlyCloudy'
}

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const initial = computed(() => (userStore.userInfo?.username?.slice(0, 1) || 'A').toUpperCase())
const roleText = computed(() => roleLabel(userStore.userInfo?.role))

const navItems = [
  { label: '管理概览', path: '/admin', icon: 'Odometer' },
  { label: '服务治理', path: '/admin/services', icon: 'Grid' },
  { label: '预约审核', path: '/admin/bookings', icon: 'DocumentChecked' },
  { label: '排班调整审批', path: '/admin/schedule-cancellations', icon: 'Calendar' },
  { label: '用户与权限', path: '/admin/users', icon: 'User' },
  { label: '系统设置', path: '/admin/system', icon: 'Setting' },
  { label: '工具箱', path: '/admin/tools', icon: 'Tools' },
  { label: '文档管理', path: '/admin/documents', icon: 'Document' },
  { label: 'AI 助手', path: '/admin/assistant', icon: 'ChatDotRound' },
]

const currentTitle = computed(() => {
  const matched = navItems.find(item => item.path === route.path)
  return matched?.label || String(route.meta.title || '管理后台')
})

function logout() {
  userStore.logout()
  router.push('/login')
}
</script>

<style scoped lang="scss">
.admin-shell {
  height: 100vh;
  overflow: hidden;
  display: grid;
  grid-template-columns: 228px 1fr;
  background: var(--paper);
}

.sidebar {
  position: relative;
  display: flex;
  flex-direction: column;
  padding: 0 12px 16px;
  color: rgba(255, 255, 255, 0.82);
  background:
    radial-gradient(340px 220px at 50% -70px, rgba(255, 255, 255, 0.16), transparent 70%),
    linear-gradient(180deg, #064a88 0%, #075aa6 54%, #064a88 100%);
  border-right: 1px solid rgba(4, 40, 80, 0.35);
  overflow-y: auto;
}

.sidebar__brand {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 5px;
  height: 86px;
  margin: 0 -12px 4px;
  padding: 0 20px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.16);
  flex-shrink: 0;
}

.sidebar__logo {
  display: block;
  height: 34px;
  width: auto;
}

.sidebar__brand-sub {
  font-size: 11px;
  letter-spacing: 0.08em;
  color: rgba(255, 255, 255, 0.68);
}

.sidebar__nav {
  display: grid;
  gap: 3px;
  margin-top: 16px;
}

.sidebar__item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 11px 14px;
  border: 0;
  border-radius: 2px;
  background: transparent;
  color: rgba(255, 255, 255, 0.82);
  font-family: var(--font-sans);
  font-size: 14px;
  font-weight: 400;
  text-align: left;
  cursor: pointer;
  transition: background-color 0.16s ease, color 0.16s ease;
}

.sidebar__icon {
  font-size: 17px;
  flex-shrink: 0;
  color: rgba(255, 255, 255, 0.62);
  transition: color 0.16s ease;
}

.sidebar__item:hover {
  color: #ffffff;
  background: rgba(255, 255, 255, 0.1);
}

.sidebar__item:hover .sidebar__icon {
  color: var(--gold);
}

.sidebar__item.is-active {
  color: #ffffff;
  font-weight: 700;
  background: rgba(255, 255, 255, 0.16);
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.1);
}

.sidebar__item.is-active .sidebar__icon {
  color: var(--gold);
}

.sidebar__item.is-active::before {
  content: "";
  position: absolute;
  left: 0;
  top: 9px;
  bottom: 9px;
  width: 3px;
  border-radius: 0;
  background: var(--gold);
}

.sidebar__foot {
  display: grid;
  gap: 4px;
  margin-top: auto;
  padding: 16px 10px 0;
  border-top: 1px solid rgba(255, 255, 255, 0.16);
  font-size: 11.5px;
  color: rgba(255, 255, 255, 0.6);
}

.workspace {
  height: 100vh;
  display: flex;
  flex-direction: column;
  min-width: 0;
  overflow: hidden;
}

.workspace__header {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  height: 72px;
  padding: 0 24px;
  border-bottom: 1px solid var(--line);
  background: #ffffff;
  box-shadow: 0 8px 22px -24px rgba(7, 90, 166, 0.45);
}

.workspace__title {
  display: grid;
  line-height: 1.3;
  padding-left: 12px;
  border-left: 3px solid var(--lake);
}

.workspace__title strong {
  font-family: var(--font-serif);
  font-size: 19px;
  font-weight: 700;
  letter-spacing: 0.02em;
  color: var(--ink);
}

.workspace__title span {
  margin-top: 2px;
  font-size: 12px;
  color: var(--ink-4);
}

.workspace__header-right {
  display: flex;
  align-items: center;
  gap: 16px;
}

.weather {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border: 1px solid var(--brand-border);
  border-radius: 2px;
  background: var(--brand-soft);
  font-size: 12.5px;
  color: var(--ink-3);
  white-space: nowrap;
}

.weather__icon {
  font-size: 15px;
  color: var(--lake);
}

.workspace__user {
  display: flex;
  align-items: center;
  gap: 9px;
}

.workspace__avatar {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: linear-gradient(135deg, var(--lake) 0%, var(--brand-500) 100%);
  border: 2px solid rgba(238, 187, 124, 0.85);
  color: #ffffff;
  font-family: var(--font-serif);
  font-size: 15px;
  font-weight: 700;
}

.workspace__user-meta {
  display: grid;
  line-height: 1.3;
}

.workspace__user-meta strong {
  max-width: 96px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
}

.workspace__user-meta small {
  margin-top: 2px;
  font-size: 11px;
  color: var(--ink-4);
}

.workspace__logout {
  height: 34px;
  padding: 0 14px;
  font-size: 13px;
}

.workspace__content {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 20px 24px 24px;
}

@media (max-width: 960px) {
  .admin-shell {
    grid-template-columns: 1fr;
  }

  .sidebar {
    display: none;
  }

  .workspace__header {
    height: auto;
    padding: 14px 18px;
    flex-wrap: wrap;
  }

  .workspace__content {
    padding: 16px;
  }

  .weather,
  .workspace__user-meta {
    display: none;
  }
}
</style>
