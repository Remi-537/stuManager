<script setup lang="ts">
/**
 * 登录页。
 *
 * 认证契约（实测）：
 *   - POST /auth/login  body {username, password}；username 支持 用户名 或 学号/工号；
 *   - 成功由服务端下发 Set-Cookie（HttpOnly + SameSite=Lax），**前端读不到也不需要 token**；
 *   - 错误分支（HTTP 状态码恒为 200，必须看 body.code）：
 *       401「账号或密码错误」   ← 密码错与账号不存在共用同一句，防账号枚举
 *       403「账号已停用」
 *       400「登录账号不能为空」等参数校验
 *       网络失败 / 超时 → 前端生成的网络错误说明
 *   - 「你的账号已在别处登录…」是**其它页面**请求时的 401 文案（会话被顶替），
 *     由全局 401 处理统一提示，不在此表单内出现。
 *
 * "记住账号"：只把账号写入 localStorage，**绝不存任何 token / 会话标识**。
 */
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { BizError, NetError } from '@/api/http'
import AppButton from '@/components/AppButton.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppInput from '@/components/AppInput.vue'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { sanitizeRedirect } from '@/router/guard'
import { useUserStore } from '@/stores/user'
import { STORAGE_KEYS, readString, writeString } from '@/utils/localStore'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const { pending, guard } = useSubmitGuard()

const accountInput = ref<InstanceType<typeof AppInput> | null>(null)
const formErrorRef = ref<HTMLElement | null>(null)

const username = ref('')
const password = ref('')
const remember = ref(false)

/** 字段级校验（前端即时提示） */
const usernameError = ref<string | null>(null)
const passwordError = ref<string | null>(null)
/** 表单级错误（服务端返回的 msg 或网络错误说明） */
const formError = ref<string | null>(null)

const canSubmit = computed(() => !pending.value)

function readRemembered(): string {
  return readString(STORAGE_KEYS.rememberedUsername)
}

function persistRemembered(value: string): void {
  writeString(STORAGE_KEYS.rememberedUsername, value)
}

/**
 * 首屏自动聚焦：仅在**精确指针设备**（桌面鼠标）上执行。
 * 移动端强行聚焦会立刻弹出软键盘并遮挡品牌区与说明，反而妨碍阅读。
 */
function focusFirstFieldIfPointerFine(): void {
  if (typeof window.matchMedia !== 'function') return
  if (!window.matchMedia('(hover: hover) and (pointer: fine)').matches) return
  accountInput.value?.focus()
}

onMounted(() => {
  const remembered = readRemembered()
  if (remembered) {
    username.value = remembered
    remember.value = true
  }
  focusFirstFieldIfPointerFine()
})

function clearErrors(): void {
  usernameError.value = null
  passwordError.value = null
  formError.value = null
}

/** 前端必填校验：避免明显无效的请求打到后端。 */
function validate(): boolean {
  clearErrors()
  if (!username.value.trim()) usernameError.value = '请输入账号'
  if (!password.value) passwordError.value = '请输入密码'
  if (usernameError.value) {
    accountInput.value?.focus()
    return false
  }
  if (passwordError.value) return false
  return true
}

/** 把异常翻译成用户可读文案；服务端文案直接透出，不自造。 */
function describeError(error: unknown): string {
  if (error instanceof BizError) return error.message
  if (error instanceof NetError) return error.message
  return '登录失败，请稍后重试'
}

async function onSubmit(): Promise<void> {
  if (!validate()) return

  await guard(async () => {
    try {
      await userStore.login({ username: username.value.trim(), password: password.value, rememberMe: remember.value })
      persistRemembered(remember.value ? username.value.trim() : '')
      const target = sanitizeRedirect(route.query.redirect) ?? '/dashboard'
      await router.replace(target)
    } catch (error) {
      password.value = ''
      formError.value = describeError(error)
      // 让读屏播报并把焦点送到错误处，键盘用户无需重新 Tab 一遍
      await nextTick()
      formErrorRef.value?.focus()
    }
  })
}
</script>

<template>
  <div class="login">
    <!-- 品牌区：宽屏为左侧面板，窄屏折叠为顶部标题 -->
    <section class="login__brand" aria-labelledby="brand-title">
      <div class="login__brand-inner">
        <span class="login__logo" aria-hidden="true">
          <AppIcon name="student" :size="28" />
        </span>
        <h1 id="brand-title" class="login__brand-title">学工管理系统</h1>
        <p class="login__brand-desc">
          请假、违纪、资助、党团、综测、评奖、组织社团与就业征兵，学生工作一站式办理。
        </p>
        <ul class="login__brand-points">
          <li>统一身份，一次登录</li>
          <li>按角色呈现待办与数据</li>
          <li>全程留痕，操作可追溯</li>
        </ul>
      </div>
    </section>

    <!-- 表单区 -->
    <section class="login__panel" aria-labelledby="login-title">
      <form class="login__form" novalidate @submit.prevent="onSubmit">
        <h2 id="login-title" class="login__title">登录</h2>
        <p class="login__subtitle">请使用学校统一账号登录</p>

        <!-- 服务端 / 网络错误：可聚焦的 alert，便于键盘与读屏用户定位 -->
        <div
          v-if="formError"
          ref="formErrorRef"
          class="login__form-error"
          role="alert"
          tabindex="-1"
        >
          <AppIcon name="warning" :size="18" />
          <span>{{ formError }}</span>
        </div>

        <AppInput
          ref="accountInput"
          v-model="username"
          label="账号"
          icon="account"
          placeholder="学生=学号 / 教师=工号 / 管理员=账号"
          hint="支持用户名、学号或工号"
          autocomplete="username"
          :error="usernameError"
          :disabled="pending"
          required
        />

        <AppInput
          v-model="password"
          label="密码"
          type="password"
          icon="lock"
          placeholder="请输入密码"
          autocomplete="current-password"
          revealable
          :error="passwordError"
          :disabled="pending"
          required
          @enter="onSubmit"
        />

        <label class="login__remember">
          <input v-model="remember" type="checkbox" :disabled="pending" />
          <span>记住账号</span>
          <span class="login__remember-hint">（仅保存账号，不保存密码）</span>
        </label>

        <AppButton
          type="submit"
          variant="primary"
          size="l"
          block
          :loading="pending"
          :disabled="!canSubmit"
        >
          {{ pending ? '正在登录…' : '登录' }}
        </AppButton>

        <p class="login__footer">
          忘记密码请联系学院管理员重置；账号停用请与学工办核实。
        </p>
      </form>
    </section>
  </div>
</template>

<style scoped>
.login {
  display: flex;
  flex-direction: column;
  min-height: 100dvh;
  background: var(--color-bg-canvas);
}

/* ---- 品牌区 ----
   窄屏：压缩为顶部品牌条（**不隐藏**，让页面始终保留唯一的 h1 与品牌识别）
   宽屏：展开为左侧面板 */
.login__brand {
  background: var(--color-brand);
  color: var(--color-text-inverse);
  padding: var(--space-5);
}

.login__brand-inner {
  max-width: 26em;
  margin: 0 auto;
}

.login__logo {
  display: inline-flex;
  padding: var(--space-2);
  margin-bottom: var(--space-3);
  border: 1px solid currentColor;
  border-radius: var(--radius-m);
  opacity: 0.9;
}

.login__brand-title {
  margin: 0;
  font-size: var(--font-size-xl);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-inverse);
}

.login__brand-desc {
  margin: var(--space-2) 0 0;
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
  opacity: 0.92;
}

.login__brand-points {
  display: none;
  margin: var(--space-6) 0 0;
  flex-direction: column;
  gap: var(--space-3);
  font-size: var(--font-size-m);
}

.login__brand-points li {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.login__brand-points li::before {
  content: '';
  width: 6px;
  height: 6px;
  flex: none;
  border-radius: var(--radius-pill);
  background: currentColor;
  opacity: 0.8;
}

/* ---- 表单区 ---- */
.login__panel {
  flex: 1 1 auto;
  display: flex;
  /* 关键：顶端对齐 + 可滚动，避免移动端软键盘弹出时输入框被顶出视口 */
  align-items: flex-start;
  justify-content: center;
  padding: var(--space-5) var(--space-4) var(--space-8);
  overflow-y: auto;
}

.login__form {
  width: 100%;
  max-width: 380px;
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  margin-block: auto;
  padding: var(--space-6);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-1);
}

.login__title {
  margin: 0;
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-semibold);
}

.login__subtitle {
  margin: calc(-1 * var(--space-2)) 0 0;
  font-size: var(--font-size-m);
  color: var(--color-text-secondary);
}

.login__form-error {
  display: flex;
  align-items: flex-start;
  gap: var(--space-2);
  padding: var(--space-3);
  font-size: var(--font-size-m);
  line-height: var(--line-height-normal);
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
  border: 1px solid var(--color-danger-border);
  border-radius: var(--radius-s);
  overflow-wrap: anywhere;
}

.login__remember {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
  cursor: pointer;
}

.login__remember input {
  width: 16px;
  height: 16px;
  accent-color: var(--color-brand);
  cursor: pointer;
}

.login__remember-hint {
  color: var(--color-text-tertiary);
}

.login__footer {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
  line-height: var(--line-height-normal);
}

/* ≥1024px：左右分栏，品牌区展开为左面板 */
@media (min-width: 1024px) {
  .login {
    flex-direction: row;
  }

  .login__brand {
    flex: 1 1 46%;
    display: flex;
    align-items: center;
    padding: var(--space-8);
  }

  .login__brand-title {
    font-size: var(--font-size-3xl);
  }

  .login__brand-desc {
    font-size: var(--font-size-l);
    line-height: var(--line-height-relaxed);
    margin-top: var(--space-4);
  }

  .login__brand-points {
    display: flex;
  }

  .login__logo {
    padding: var(--space-3);
    margin-bottom: var(--space-5);
  }

  .login__panel {
    flex: 1 1 54%;
    align-items: center;
    padding: var(--space-8);
  }
}
</style>
