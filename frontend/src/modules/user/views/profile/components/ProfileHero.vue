<template>
  <section class="dashboard-hero">
    <div class="dashboard-hero__main">
      <h1>个人中心</h1>
      <p class="dashboard-hero__desc">
        查看与管理个人账号信息、通知偏好与登录安全设置。
      </p>
    </div>
    <div class="dashboard-hero__panel">
      <div class="hero-panel__label">
        快捷操作
      </div>
      <div
        v-if="isTeacher"
        class="hero-panel__item hero-panel__item--action"
        @click="emit('navigate', '/teacher/review')"
      >
        <strong>待我审核</strong><span>处理学生咨询申请 →</span>
      </div>
      <div
        v-else
        class="hero-panel__item hero-panel__item--action"
        @click="emit('navigate', '/bookings')"
      >
        <strong>我的预约</strong><span>查看预约记录 →</span>
      </div>
      <div
        class="hero-panel__item hero-panel__item--action"
        @click="emit('openQuick')"
      >
        <strong>全部功能</strong><span>打开快捷操作面板 →</span>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
defineProps<{ isTeacher: boolean }>()

const emit = defineEmits<{
  navigate: [to: string]
  openQuick: []
}>()
</script>
