<template>
  <!-- 自助更改登录邮箱：原邮箱 + 新邮箱双验证码，PUT /users/me/email -->
  <el-dialog
    v-model="visible"
    title="更改登录邮箱"
    width="520px"
    append-to-body
    :lock-scroll="false"
    :close-on-click-modal="false"
    @closed="resetEmailForm"
  >
    <div class="email-banner">
      <div class="email-banner__ico">
        <el-icon :size="18"><Message /></el-icon>
      </div>
      <div class="email-banner__txt">
        <b>账号安全</b>
        <span>邮箱即登录账号，需原邮箱与新邮箱双重验证码确认</span>
      </div>
    </div>

    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
    >
      <el-form-item label="当前邮箱">
        <div class="email-current">
          <el-icon><Message /></el-icon>
          <span>{{ currentEmail || '-' }}</span>
          <el-button
            size="small"
            plain
            :disabled="oldCountdown > 0 || sendingOld"
            :loading="sendingOld"
            @click="sendOldCode"
          >
            {{ oldCountdown > 0 ? `${oldCountdown}s 后重发` : '获取原邮箱验证码' }}
          </el-button>
        </div>
      </el-form-item>

      <el-form-item
        label="原邮箱验证码"
        prop="oldEmailCode"
      >
        <el-input
          v-model="form.oldEmailCode"
          size="large"
          maxlength="6"
          placeholder="请输入原邮箱收到的 6 位验证码"
        />
      </el-form-item>

      <el-form-item
        label="新邮箱"
        prop="newEmail"
      >
        <div class="email-new-row">
          <el-input
            v-model="form.newEmail"
            size="large"
            placeholder="请输入新的登录邮箱"
          >
            <template #prefix>
              <el-icon><EditPen /></el-icon>
            </template>
          </el-input>
          <el-button
            plain
            :disabled="newCountdown > 0 || sendingNew"
            :loading="sendingNew"
            @click="sendNewCode"
          >
            {{ newCountdown > 0 ? `${newCountdown}s` : '获取验证码' }}
          </el-button>
        </div>
      </el-form-item>

      <el-form-item
        label="新邮箱验证码"
        prop="newEmailCode"
      >
        <el-input
          v-model="form.newEmailCode"
          size="large"
          maxlength="6"
          placeholder="请输入新邮箱收到的 6 位验证码"
          @keyup.enter="submitChangeEmail"
        />
      </el-form-item>
    </el-form>

    <p class="email-tip">修改成功后，请使用新邮箱重新登录以同步登录信息</p>

    <template #footer>
      <el-button @click="visible = false">
        取 消
      </el-button>
      <el-button
        type="primary"
        :loading="submitting"
        @click="submitChangeEmail"
      >
        确认修改
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { EditPen, Message } from '@element-plus/icons-vue'
import { useUserStore } from '@/common/stores/user'
import { useEmailChange } from '../composables'

const visible = defineModel<boolean>({ required: true })
const userStore = useUserStore()
const currentEmail = computed(() => userStore.userInfo?.email)

const {
  submitting,
  sendingOld,
  sendingNew,
  oldCountdown,
  newCountdown,
  formRef,
  form,
  rules,
  sendOldCode,
  sendNewCode,
  submitChangeEmail,
  resetEmailForm,
} = useEmailChange(visible, currentEmail)
</script>

<style scoped lang="scss">
.email-banner {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: -2px 0 18px;
  padding: 12px 14px;
  border: 1px solid var(--line);
  border-radius: var(--radius-md);
  background: var(--surface-2);
}

.email-banner__ico {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  border-radius: var(--radius-sm);
  color: #ffffff;
  background: var(--lake);
}

.email-banner__txt {
  display: grid;
  gap: 2px;
}

.email-banner__txt b {
  font-size: 13px;
  color: var(--ink);
}

.email-banner__txt span {
  font-size: 11.5px;
  color: var(--ink-3);
}

.email-current {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 0 12px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  background: var(--surface-2);
  color: var(--ink-3);
  font-size: 13px;
}

.email-current span {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.email-new-row {
  display: flex;
  gap: 8px;
  width: 100%;
}

.email-new-row .el-button {
  flex-shrink: 0;
  padding: 0 14px;
}

.email-tip {
  margin: -4px 0 0;
  color: var(--ink-4);
  font-size: 11.5px;
}
</style>
