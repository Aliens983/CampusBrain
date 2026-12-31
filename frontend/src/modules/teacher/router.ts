import type { RouteRecordRaw } from 'vue-router'

export const teacherRoutes: RouteRecordRaw[] = [
  {
    path: '/teacher',
    component: () => import('@/layout/TeacherLayoutShell.vue'),
    meta: { requiresAuth: true },
    children: [
      {
        path: '',
        redirect: '/teacher/review',
      },
      {
        path: 'review',
        name: 'teacher-review',
        component: () => import('@/modules/teacher/views/Review.vue'),
        meta: { title: '待我审核', requiresAuth: true },
      },
      {
        path: 'consultations',
        name: 'teacher-consultations',
        component: () => import('@/modules/teacher/views/Consultations.vue'),
        meta: { title: '我的咨询', requiresAuth: true },
      },
      {
        path: 'schedule',
        name: 'teacher-schedule',
        component: () => import('@/modules/teacher/views/Schedule.vue'),
        meta: { title: '我的排班', requiresAuth: true },
      },
      {
        path: 'messages',
        name: 'teacher-chat-list',
        component: () => import('@/modules/chat/ConversationList.vue'),
        meta: { title: '咨询消息', requiresAuth: true },
      },
      {
        path: 'messages/:id',
        name: 'teacher-chat-thread',
        // 与 /teacher/messages 共用双栏 IM 工作台
        component: () => import('@/modules/chat/ConversationList.vue'),
        meta: { title: '咨询沟通', requiresAuth: true },
      },
      {
        path: 'assistant',
        name: 'teacher-assistant',
        component: () => import('@/modules/assistant/views/QaPortal.vue'),
        props: { chatOnly: true },
        meta: { title: 'AI 助手', requiresAuth: true },
      },
      {
        path: 'documents',
        name: 'teacher-documents',
        component: () => import('@/modules/teacher/views/Documents.vue'),
        meta: { title: '我的文档', requiresAuth: true, teacherOnly: true },
      },
      {
        path: 'profile',
        name: 'teacher-profile',
        component: () => import('@/modules/user/views/profile/Index.vue'),
        meta: { title: '个人中心', requiresAuth: true },
      },
    ],
  },
]

export default teacherRoutes
