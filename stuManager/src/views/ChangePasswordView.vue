<script setup lang="ts">
/**
 * 修改密码页（首次登录强制改密 / 日常自助改密）。
 *
 * 后端契约（AuthController#changePassword）：
 *   - 原密码错误、新旧密码相同 → 400，文案直接透出；
 *   - 成功 → 清除 mustChangePassword 并注销该用户**全部会话**（StpUtil.logout(userId)），
 *     所以改完必须回登录页，用新密码重新登录，不能假装还处于登录态。
 *
 * 强制改密期间（mustChangePassword=1）后端只放行 /auth/change-password、/auth/logout、/auth/me，
 * 本页因此不挂管理外壳（外壳的待办/消息请求会被 1002 拦截）。
 */
import { computed, nextTick, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { changePassword } from '@/api/endpoints/auth'
import { BizError, NetError } from '@/api/http'
import AppButton from '@/components/AppButton.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppInput from '@/components/AppInput.vue'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { sanitizeRedirect } from '@/router/guard'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const toast = useToast()
const { pending, guard } = useSubmitGuard()

const forced = computed(() => userStore.user?.mustChangePassword === 1)

const oldPassword = ref('')
const newPassword = ref('')
const confirmPassword = ref('')

const oldError = ref<string | null>(null)
const newError = ref<string | null>(null)
const confirmError = ref<string | null>(null)
const formError = ref<string | null>(null)
const formErrorRef = ref<HTMLElement | null>(null)

function clearErrors(): void {
  oldError.value = null
  newError.value = null
  confirmError.value = null
  formError.value = null
}

function validate(): boolean {
  clearErrors()
  if (!oldPassword.value) oldError.value = '请输入原密码'
  if (!newPassword.value) newError.value = '请输入新密码'
  else if (newPassword.value.length < 8 || newPassword.value.length > 100) {
    newError.value = '新密码长度需在 8~100 位之间'
  } else if (newPassword.value === oldPassword.value) {
    newError.value = '新密码不能与原密码相同'
  }
  if (!confirmPassword.value) confirmError.value = '请再次输入新密码'
  else if (confirmPassword.value !== newPassword.value) confirmError.value = '两次输入的新密码不一致'
  return !oldError.value && !newError.value && !confirmError.value
}

function describeError(error: unknown): string {
  if (error instanceof BizError) return error.message
  if (error instanceof NetError) return error.message
  return '修改失败，请稍后重试'
}

/** 改密成功：会话已全部失效，只能回登录页重新认证。 */
function backToLogin(): void {
  const target = sanitizeRedirect(route.query.redirect)
  void router.replace({ path: '/login', query: target ? { redirect: target } : undefined })
}

async function onSubmit(): Promise<void> {
  if (!validate()) return
  await guard(async () => {
    try {
      await changePassword({ oldPassword: oldPassword.value, newPassword: newPassword.value })
      userStore.clear()
      toast.success('密码已修改，请使用新密码重新登录')
      backToLogin()
    } catch (error) {
      formError.value = describeError(error)
      await nextTick()
      formErrorRef.value?.focus()
    }
  })
}

async function onLogout(): Promise<void> {
  // 强制改密阶段也允许退出：换个人登录，或稍后再处理
  try {
    await userStore.logout()
  } finally {
    await router.replace('/login')
  }
}
</script>

<template>
  <div class="password-page">
    <section class="password-card" aria-labelledby="password-title">
      <span class="password-card__logo" aria-hidden="true">
        <AppIcon name="lock" :size="26" />
      </span>
      <h1 id="password-title" class="password-card__title">
        {{ forced ? '请修改初始密码' : '修改密码' }}
      </h1>
      <p class="password-card__subtitle">
        <template v-if="forced">
          你的账号由管理员创建或管理员刚刚重置了密码。为保障账号安全，请先设置新密码再进入系统。
        </template>
        <template v-else>修改成功后需要重新登录，其它设备上的登录状态也会一并失效。</template>
      </p>

      <div
        v-if="formError"
        ref="formErrorRef"
        class="password-card__error"
        role="alert"
        tabindex="-1"
      >
        <AppIcon name="warning" :size="18" />
        <span>{{ formError }}</span>
      </div>

      <form class="password-card__form" novalidate @submit.prevent="onSubmit">
        <AppInput
          v-model="oldPassword"
          label="原密码"
          type="password"
          icon="lock"
          autocomplete="current-password"
          revealable
          :error="oldError"
          :disabled="pending"
          required
        />
        <AppInput
          v-model="newPassword"
          label="新密码"
          type="password"
          icon="lock"
          hint="8~100 位，不能与原密码相同"
          autocomplete="new-password"
          revealable
          :error="newError"
          :disabled="pending"
          required
        />
        <AppInput
          v-model="confirmPassword"
          label="确认新密码"
          type="password"
          icon="lock"
          autocomplete="new-password"
          revealable
          :error="confirmError"
          :disabled="pending"
          required
          @enter="onSubmit"
        />

        <AppButton type="submit" variant="primary" size="l" block :loading="pending" :disabled="pending">
          {{ pending ? '正在提交…' : '确认修改' }}
        </AppButton>
      </form>

      <div class="password-card__actions">
        <AppButton v-if="!forced" variant="ghost" :disabled="pending" @click="router.back()">返回</AppButton>
        <AppButton variant="ghost" :disabled="pending" @click="onLogout">退出登录</AppButton>
      </div>
    </section>
  </div>
</template>

<style scoped>
.password-page {
  display: flex;
  align-items: flex-start;
  justify-content: center;
  min-height: 100dvh;
  padding: var(--space-5) var(--space-4) var(--space-8);
  overflow-y: auto;
  background: var(--color-bg-canvas);
}

.password-card {
  width: 100%;
  max-width: 420px;
  margin-block: auto;
  padding: var(--space-6);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-1);
}

.password-card__logo {
  display: inline-flex;
  padding: var(--space-2);
  color: var(--color-brand);
  background: var(--color-brand-weak);
  border-radius: var(--radius-m);
}

.password-card__title {
  margin: var(--space-3) 0 0;
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-semibold);
}

.password-card__subtitle {
  margin: var(--space-2) 0 var(--space-5);
  font-size: var(--font-size-m);
  line-height: var(--line-height-normal);
  color: var(--color-text-secondary);
}

.password-card__error {
  display: flex;
  align-items: flex-start;
  gap: var(--space-2);
  padding: var(--space-3);
  margin-bottom: var(--space-4);
  font-size: var(--font-size-m);
  line-height: var(--line-height-normal);
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
  border: 1px solid var(--color-danger-border);
  border-radius: var(--radius-s);
  overflow-wrap: anywhere;
}

.password-card__form {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.password-card__actions {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-2);
  margin-top: var(--space-4);
}
</style>
