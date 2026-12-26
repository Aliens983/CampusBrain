<template>
  <div class="shell">
    <header class="shell__header">
      <div
        class="brand"
        @click="router.push('/dashboard')"
      >
        <span class="brand__crest">
          <img
            :src="hznuCrest"
            alt="杭州师范大学校徽"
          >
        </span>
        <span class="brand__text">
          <strong>杭州师范大学</strong>
          <span>智汇校园服务平台</span>
        </span>
      </div>

      <nav
        class="nav"
        aria-label="主导航"
      >
        <button
          v-for="item in navItems"
          :key="item.path"
          class="nav__item"
          :class="{ 'is-active': isNavActive(item) }"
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
              <span class="user-name">{{ userStore.userInfo?.username || '校园用户' }}</span>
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
      <span>杭州师范大学 · 智汇校园</span>
      <span>校训：勤慎诚恕 博雅精进</span>
      <span>仓前校区 / 下沙校区</span>
    </footer>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/common/stores/user'
import request from '@/common/utils/request'
import { useChatUnread, refreshChatUnread } from '@/common/consultChat'
import { roleLabel } from '@/common/utils/auth'
import hznuCrest from '@/assets/images/brand/hznu-crest.png'

const route = useRoute()
const router = useRouter()
const weather = ref<{ shi: string; weather1: string; temp: string } | null>(null)

let unreadTimer: number | undefined

onMounted(async () => {
  try {
    weather.value = (await request.get('/weather/local')) as { shi: string; weather1: string; temp: string } | null
  } catch { /* 静默 */ }
  refreshChatUnread()
  unreadTimer = window.setInterval(refreshChatUnread, 20000)
})
onUnmounted(() => {
  if (unreadTimer) window.clearInterval(unreadTimer)
})

function weatherIcon(d: string) {
  if (!d) return 'Sunny'
  if (d.includes('晴')) return 'Sunny'
  if (d.includes('云')) return 'Cloudy'
  if (d.includes('雨')) return 'Drizzling'
  if (d.includes('雪')) return 'Cloudy'
  return 'PartlyCloudy'
}
const userStore = useUserStore()

interface NavItem {
  label: string
  path: string
  chat?: boolean
  match?: string[]
}

const navItems: NavItem[] = [
  { label: '工作台', path: '/dashboard' },
  { label: '服务中心', path: '/services', match: ['/services', '/service'] },
  { label: '我的预约', path: '/bookings' },
  { label: '消息', path: '/chat', chat: true },
  { label: 'AI 助手', path: '/assistant' },
  { label: '个人中心', path: '/profile' },
]

function isNavActive(item: NavItem) {
  return (item.match ?? [item.path]).some(path => route.path.startsWith(path))
}

const unread = useChatUnread()

const initial = computed(() => (userStore.userInfo?.username?.slice(0, 1) || 'U').toUpperCase())
const roleText = computed(() => roleLabel(userStore.userInfo?.role))

function handleCommand(command: string) {
  if (command === 'profile') {
    router.push('/profile')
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
  height: 68px;
  padding: 0 max(24px, calc((100vw - 1360px) / 2));
  background: #ffffff;
  border-bottom: 1px solid var(--line);
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.03);
}

.brand {
  display: flex;
  align-items: center;
  gap: 11px;
  cursor: pointer;
  flex-shrink: 0;
}

.brand__crest {
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  flex-shrink: 0;
}

.brand__crest img {
  width: 40px;
  height: 40px;
  object-fit: contain;
}

.brand__text {
  display: grid;
  line-height: 1.25;
}

.brand__text strong {
  font-family: var(--font-sans);
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 0.04em;
  color: var(--lake);
}

.brand__text span {
  margin-top: 3px;
  font-family: var(--font-sans);
  font-size: 11px;
  color: var(--ink-3);
  white-space: nowrap;
}

.nav {
  display: flex;
  align-items: stretch;
  gap: 4px;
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
  padding: 0 16px;
  border: 0;
  background: transparent;
  color: var(--ink-2);
  font-family: var(--font-sans);
  font-size: 14px;
  white-space: nowrap;
  cursor: pointer;
  transition: color 0.16s ease, background-color 0.16s ease;
}

.nav__item::after {
  content: "";
  position: absolute;
  left: 16px;
  right: 16px;
  bottom: 0;
  height: 3px;
  background: var(--lake);
  transform: scaleX(0);
  transition: transform 0.18s ease;
}

.nav__item:hover {
  color: var(--lake);
  background: #f8fafc;
}

.nav__item:hover::after,
.nav__item.is-active::after {
  transform: scaleX(1);
}

.nav__item.is-active {
  color: var(--lake);
  font-weight: 600;
}

.nav__badge {
  display: inline-grid;
  place-items: center;
  min-width: 17px;
  height: 17px;
  padding: 0 5px;
  border-radius: 9px;
  background: var(--seal);
  color: #ffffff;
  font-size: 11px;
  font-weight: 500;
  line-height: 1;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-shrink: 0;
}

.weather {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: var(--ink-3);
  white-space: nowrap;
}

.weather__icon {
  font-size: 15px;
  color: var(--lake);
}

.header-rule {
  width: 1px;
  height: 20px;
  background: var(--line);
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
  background: var(--brand-soft);
  border: 1px solid var(--brand-border);
  color: var(--lake);
  font-family: var(--font-sans);
  font-size: 14px;
  font-weight: 600;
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
  color: var(--ink);
}

.user-role {
  margin-top: 2px;
  font-size: 11px;
  color: var(--ink-4);
}

.user-caret {
  font-size: 12px;
  color: var(--ink-4);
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
  justify-content: center;
  gap: 12px 28px;
  width: 100%;
  margin: 40px 0 0;
  padding: 18px 24px;
  border-top: 1px solid var(--line);
  background: #ffffff;
  color: var(--ink-3);
  font-size: 12px;
}

@media (max-width: 1120px) {
  .nav__item {
    padding: 0 11px;
  }

  .nav__item::after {
    left: 11px;
    right: 11px;
  }

  .brand__text span {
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

  .header-right {
    gap: 10px;
  }

  .weather,
  .header-rule,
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
}
</style>
