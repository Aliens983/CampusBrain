import type { RouteRecordRaw } from 'vue-router'

export const userRoutes: RouteRecordRaw[] = [
  {
    path: '/',
    component: () => import('@/layout/UserLayoutShell.vue'),
    meta: { requiresAuth: true },
    children: [
      {
        path: '',
        name: 'user-home',
        redirect: () => '/dashboard',
      },
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('@/modules/user/views/dashboard/Index.vue'),
        meta: { title: '工作台', requiresAuth: true, audience: 'user' },
      },
      {
        path: 'services',
        name: 'services',
        component: () => import('@/modules/user/views/services/Index.vue'),
        meta: { title: '服务中心', requiresAuth: true, audience: 'user' },
      },
      {
        path: 'service/:id',
        name: 'service-detail',
        component: () => import('@/modules/user/views/services/Detail.vue'),
        meta: { title: '服务详情', requiresAuth: true, audience: 'user' },
      },
      {
        path: 'bookings',
        name: 'bookings',
        component: () => import('@/modules/user/views/bookings/Index.vue'),
        meta: { title: '我的预约', requiresAuth: true, audience: 'user' },
      },
      {
        path: 'bookings/:id',
        name: 'booking-detail',
        component: () => import('@/modules/user/views/bookings/Detail.vue'),
        meta: { title: '预约详情', requiresAuth: true, audience: 'user' },
      },
      {
        path: 'chat',
        name: 'chat-list',
        component: () => import('@/modules/chat/ConversationList.vue'),
        meta: { title: '咨询消息', requiresAuth: true, audience: 'user' },
      },
      {
        path: 'chat/:id',
        name: 'chat-thread',
        // 与 /chat 共用双栏 IM 工作台：切换会话只改路由参数，不卸载左侧会话列表
        component: () => import('@/modules/chat/ConversationList.vue'),
        meta: { title: '咨询沟通', requiresAuth: true, audience: 'user' },
      },
      {
        path: 'profile',
        name: 'profile',
        component: () => import('@/modules/user/views/profile/Index.vue'),
        meta: { title: '个人中心', requiresAuth: true },
      },
      {
        path: 'assistant',
        name: 'assistant',
        component: () => import('@/modules/assistant/views/QaPortal.vue'),
        meta: { title: 'AI 助手', requiresAuth: true, audience: 'user' },
      },
    ],
  },
]

export default userRoutes