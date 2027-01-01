<template>
  <div class="shell">
    <header class="shell__header">
      <div
        class="brand"
        @click="router.push('/teacher/review')"
      >
        <img
          :src="hznuLogoLight"
          class="brand__logo"
          alt="杭州师范大学"
        >
        <span class="brand__divider" />
        <span class="brand__platform">教师工作台</span>
      </div>

      <nav
        class="nav"
        aria-label="教师端导航"
      >
        <button
          v-for="item in visibleNavItems"
          :key="item.path"
          class="nav__item"
          :class="{ 'is-active': route.path.startsWith(item.path) }"
          @click="router.push(item.path)"
        >
          <span>{{ item.label }}</span>
          <span
            v-if="item.chat && unread > 0"
            class="nav__badge"
          >{{ unread }}</span>
        </button>
      </nav>

      <div class="header-right">
        <div
          v-if="weather"
          class="weather"
        >
          <el-icon class="weather__icon">
            <component :is="weatherIcon(weather.weather1)" />
          </el-icon>
          <span>杭州 · {{ weather.weather1 }} {{ weather.temp }}</span>
        </div>

        <span class="header-rule" />

        <el-dropdown
          class="user-dropdown"
          @command="handleCommand"
        >
          <span class="user-trigger">
            <span class="user-avatar">{{ initial }}</span>
            <span class="user-meta">
              <span class="user-name">{{ userStore.userInfo?.username || '教师' }}</span>
              <span class="user-role">{{ roleText }}</span>
            </span>
            <el-icon class="user-caret">
              <ArrowDown />
            </el-icon>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="profile">
                个人中心
              </el-dropdown-item>
              <el-dropdown-item
                command="logout"
                divided
              >
                退出登录
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </header>

    <main class="shell__content">
      <router-view />
    </main>

    <footer class="shell__footer">
      <div class="footer__brand">
        <img
          :src="hznuLogoLight"
          class="footer__logo"
          alt="杭州师范大学"
        >
        <span class="footer__name">智汇校园 · 教师工作台</span>
      </div>
      <div class="footer__meta">
        <span>仓前校区 · 下沙校区</span>
        <span>校训：勤慎诚恕 · 博雅精进</span>
      </div>
    </footer>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/common/stores/user'
import request from '@/common/utils/request'
import { useChatUnread, refreshChatUnread } from '@/common/consultChat'
import { isTeacherRole, roleLabel } from '@/common/utils/auth'
import hznuLogoLight from '@/assets/images/brand/hznu-logo-light.png'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const weather = ref<{ shi: string; weather1: string; temp: string } | null>(null)

function weatherIcon(d: string) {
  if (!d) return 'Sunny'
  if (d.includes('晴')) return 'Sunny'
  if (d.includes('云')) return 'Cloudy'
  if (d.includes('雨')) return 'Drizzling'
  if (d.includes('雪')) return 'Cloudy'
  return 'PartlyCloudy'
}

const navItems = [
  { label: '待我审核', path: '/teacher/review' },
  { label: '我的咨询', path: '/teacher/consultations' },
  { label: '我的排班', path: '/teacher/schedule' },
  { label: '消息', path: '/teacher/messages', chat: true },
  { label: 'AI 助手', path: '/teacher/assistant' },
  { label: '我的文档', path: '/teacher/documents' },
  { label: '个人中心', path: '/teacher/profile' },
]

// 管理员进入 /teacher/* 工作台时不展示「我的文档」（其文档入口在管理端 /admin/documents）
const visibleNavItems = computed(() =>
  navItems.filter(item => item.path !== '/teacher/documents' || isTeacherRole(userStore.userInfo?.role)),
)

const unread = useChatUnread()

let unreadTimer: number | undefined
async function loadWeather() {
  try {
    weather.value = (await request.get('/weather/local')) as { shi: string; weather1: string; temp: string } | null
  } catch { /* 静默 */ }
}

onMounted(() => {
  void loadWeather()
  refreshChatUnread()
  unreadTimer = window.setInterval(refreshChatUnread, 20000)
})
onUnmounted(() => {
  if (unreadTimer) window.clearInterval(unreadTimer)
})

const initial = computed(() => (userStore.userInfo?.username?.slice(0, 1) || 'T').toUpperCase())
const roleText = computed(() => roleLabel(userStore.userInfo?.role))

function handleCommand(command: string) {
  if (command === 'profile') {
    router.push('/teacher/profile')
    return
  }
  userStore.logout()
  router.push('/login')
}
</script>

<style scoped lang="scss">
.shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.shell__header {
  position: sticky;
  top: 0;
  z-index: 40;
  display: flex;
  align-items: center;
  gap: 24px;
  height: 70px;
  padding: 0 max(24px, calc((100vw - 1360px) / 2));
  background:
    radial-gradient(620px 160px at 78% -40px, rgba(255, 255, 255, 0.14), transparent 70%),
    linear-gradient(96deg, #064a88 0%, #075aa6 52%, #0b63b0 100%);
  border-bottom: 1px solid rgba(238, 187, 124, 0.4);
  box-shadow: 0 12px 30px -20px rgba(4, 40, 80, 0.65);
  color: #ffffff;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  cursor: pointer;
  flex-shrink: 0;
}

.brand__logo {
  display: block;
  height: 38px;
  width: auto;
}

.brand__divider {
  width: 1px;
  height: 24px;
  background: rgba(255, 255, 255, 0.3);
}

.brand__platform {
  font-family: var(--font-serif);
  font-size: 16px;
  font-weight: 700;
  letter-spacing: 0.14em;
  color: #ffffff;
  white-space: nowrap;
}

.nav {
  display: flex;
  align-items: stretch;
  gap: 2px;
  flex: 1;
  justify-content: center;
  height: 100%;
  min-width: 0;
}

.nav__item {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 0 15px;
  border: 0;
  background: transparent;
  color: rgba(255, 255, 255, 0.82);
  font-family: var(--font-sans);
  font-size: 14px;
  font-weight: 500;
  white-space: nowrap;
  cursor: pointer;
  transition: color 0.18s ease, background-color 0.18s ease;
}

.nav__item::after {
  content: "";
  position: absolute;
  left: 15px;
  right: 15px;
  bottom: 0;
  height: 3px;
  background: var(--gold);
  transform: scaleX(0);
  transform-origin: center;
  transition: transform 0.2s var(--ease-out);
}

.nav__item:hover {
  color: #ffffff;
  background: rgba(255, 255, 255, 0.08);
}

.nav__item:hover::after,
.nav__item.is-active::after {
  transform: scaleX(1);
}

.nav__item.is-active {
  color: #ffffff;
  font-weight: 700;
}

.nav__badge {
  display: inline-grid;
  place-items: center;
  min-width: 17px;
  height: 17px;
  padding: 0 5px;
  border-radius: 9px;
  background: var(--gold);
  color: var(--lake-deep);
  font-size: 11px;
  font-weight: 700;
  line-height: 1;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-shrink: 0;
}

.weather {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border: 1px solid rgba(255, 255, 255, 0.24);
  border-radius: 2px;
  background: rgba(255, 255, 255, 0.1);
  font-size: 12.5px;
  color: rgba(255, 255, 255, 0.92);
  white-space: nowrap;
}

.weather__icon {
  font-size: 15px;
  color: var(--gold);
}

.header-rule {
  width: 1px;
  height: 20px;
  background: rgba(255, 255, 255, 0.28);
}

.user-dropdown {
  cursor: pointer;
}

.user-trigger {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 4px 0;
}

.user-avatar {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: #ffffff;
  border: 2px solid rgba(238, 187, 124, 0.9);
  color: var(--lake-deep);
  font-family: var(--font-serif);
  font-size: 15px;
  font-weight: 700;
  text-transform: uppercase;
}

.user-meta {
  display: grid;
  line-height: 1.3;
}

.user-name {
  max-width: 92px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 500;
  color: #ffffff;
}

.user-role {
  margin-top: 2px;
  font-size: 11px;
  color: rgba(255, 255, 255, 0.68);
}

.user-caret {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.72);
}

.shell__content {
  flex: 1;
  width: 100%;
  max-width: 1360px;
  margin: 0 auto;
  padding: 24px 24px 0;
}

.shell__footer {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px 28px;
  width: 100%;
  margin: 44px 0 0;
  padding: 20px max(24px, calc((100vw - 1360px) / 2));
  background: linear-gradient(96deg, #063e75 0%, #064a88 55%, #075aa6 100%);
  border-top: 2px solid var(--gold);
  color: rgba(255, 255, 255, 0.78);
  font-size: 12px;
}

.footer__brand {
  display: flex;
  align-items: center;
  gap: 14px;
}

.footer__logo {
  display: block;
  height: 28px;
  width: auto;
}

.footer__name {
  font-family: var(--font-serif);
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 0.1em;
  color: rgba(255, 255, 255, 0.92);
}

.footer__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 24px;
}

@media (max-width: 1240px) {
  .nav__item {
    padding: 0 10px;
  }

  .nav__item::after {
    left: 10px;
    right: 10px;
  }

  .weather,
  .header-rule {
    display: none;
  }
}

@media (max-width: 960px) {
  .brand__platform,
  .brand__divider {
    display: none;
  }
}

@media (max-width: 900px) {
  .shell__header {
    height: auto;
    flex-wrap: wrap;
    gap: 10px;
    padding: 12px 20px 0;
  }

  .brand {
    flex: 1;
  }

  .brand__logo {
    height: 32px;
  }

  .header-right {
    gap: 10px;
  }

  .user-meta {
    display: none;
  }

  .nav {
    order: 3;
    flex-basis: 100%;
    height: 46px;
    justify-content: flex-start;
    overflow-x: auto;
    scrollbar-width: none;
  }

  .nav::-webkit-scrollbar {
    display: none;
  }

  .nav__item {
    flex-shrink: 0;
    padding: 0 10px;
  }

  .nav__item::after {
    left: 10px;
    right: 10px;
  }

  .shell__content {
    padding: 18px 20px 0;
  }

  .shell__footer {
    justify-content: center;
    padding: 18px 20px;
  }
}
</style>
