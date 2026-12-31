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
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { BizError, NetError } from '@/api/http'
import AppButton from '@/components/AppButton.vue'
import AppThemeToggle from '@/components/AppThemeToggle.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppInput from '@/components/AppInput.vue'
import NeuralNet from '@/components/NeuralNet.vue'
import { EASE, afterTwoFrames, gsap, motionSkipped, prefersReducedMotion, trackGlow } from '@/composables/motion'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { sanitizeRedirect } from '@/router/guard'
import { useUserStore } from '@/stores/user'
import { STORAGE_KEYS, readString, writeString } from '@/utils/localStore'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const { pending, guard } = useSubmitGuard()

const root = ref<HTMLElement | null>(null)
const formCard = ref<HTMLElement | null>(null)
const successOrb = ref<HTMLElement | null>(null)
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

/** 只在用户还没把焦点放到任何控件时才自动聚焦，避免开场结束抢走焦点。 */
function focusAccountIfIdle(): void {
  const active = document.activeElement
  if (active && active !== document.body && active !== document.documentElement) return
  focusFirstFieldIfPointerFine()
}

/* ── 入场编排：品牌先落定，表单元素按阅读序显现；本次会话只完整播一次 ── */
const INTRO_KEY = 'stumanager.login-intro'
let intro: gsap.core.Timeline | null = null

function fastForward(): void {
  intro?.timeScale(6)
}

function playIntro(): void {
  const el = root.value
  if (!el) return
  if (prefersReducedMotion() || document.hidden) {
    el.classList.add('login--ready')
    focusFirstFieldIfPointerFine()
    return
  }
  let seen = false
  try { seen = sessionStorage.getItem(INTRO_KEY) === '1' } catch { /* 忽略 */ }
  const q = (selector: string) => [...el.querySelectorAll(selector)]
  const units = [...q('.login__brand-inner'), ...q('.login__orbit'), ...q('.login__form')]
  const rows = q('.login__form > *:not(.login__glow)')
  intro = gsap.timeline({ paused: true, onComplete: () => { intro = null; focusAccountIfIdle() } })
  intro.set(units, { opacity: 0, y: 16 })
  intro.set(rows, { opacity: 0, y: 10 })
  intro.add(() => el.classList.add('login--ready'))
  intro.to(q('.login__brand-inner'), { opacity: 1, y: 0, duration: 0.7, ease: EASE.reveal }, 0)
  intro.to(q('.login__orbit'), { opacity: 1, y: 0, duration: 0.9, ease: EASE.reveal }, 0.2)
  intro.to(q('.login__form'), { opacity: 1, y: 0, duration: 0.8, ease: EASE.glide }, 0.22)
  intro.fromTo(q('.login__tick'), { opacity: 0 }, { opacity: 1, duration: 0.3, stagger: 0.008, clearProps: 'opacity' }, 0.3)
  intro.to(rows, { opacity: 1, y: 0, duration: 0.6, ease: EASE.reveal, stagger: 0.05 }, 0.32)
  intro.add(() => gsap.set([...units, ...rows], { clearProps: 'transform,opacity' }))
  if (seen) intro.timeScale(2.4)
  try { sessionStorage.setItem(INTRO_KEY, '1') } catch { /* 忽略 */ }
  afterTwoFrames(() => intro?.play(0))
}

/* 页面切到后台时直接走完编排，避免停在隐藏帧 */
function onVisibility(): void {
  if (document.hidden && intro) intro.progress(1, false)
}

/* ── 登录成功：按钮收拢成圆（放）→ 圆环与对勾描出（结）→ 进入主界面 ── */
const succeeded = ref(false)
const netBurst = ref(0)
const clock = ref(new Date())
const clockText = computed(() => clock.value.toLocaleTimeString('zh-CN', { hour12: false }))
const dateText = computed(() => clock.value.toLocaleDateString('zh-CN', { month: 'long', day: 'numeric' }))
const ticks = Array.from({ length: 60 }, (_, index) => {
  const angle = index * Math.PI / 30
  const inner = index % 5 === 0 ? 40 : 43
  return {
    x1: 50 + Math.sin(angle) * inner, y1: 50 - Math.cos(angle) * inner,
    x2: 50 + Math.sin(angle) * 47, y2: 50 - Math.cos(angle) * 47,
  }
})
let clockTimer: number | undefined

function resetSuccess(): void {
  if (!succeeded.value) return
  succeeded.value = false
  netBurst.value = 0
}

async function playSuccess(): Promise<void> {
  succeeded.value = true
  netBurst.value += 1
  await nextTick()
  const orb = successOrb.value
  if (!orb || motionSkipped()) return
  const ring = orb.querySelector<SVGCircleElement>('circle')
  const check = orb.querySelector<SVGPathElement>('path')
  await new Promise<void>((resolve) => {
    const tl = gsap.timeline({ onComplete: resolve })
    tl.fromTo(orb, { width: orb.parentElement!.clientWidth }, { width: 46, duration: 0.42, ease: EASE.swap })
    if (ring) tl.fromTo(ring, { strokeDashoffset: 126 }, { strokeDashoffset: 0, duration: 0.5, ease: EASE.reveal }, '-=0.08')
    if (check) tl.fromTo(check, { strokeDashoffset: 24 }, { strokeDashoffset: 0, duration: 0.32, ease: EASE.settle }, '-=0.22')
    tl.to(orb, { scale: 1.06, duration: 0.16, ease: 'power1.out' }).to(orb, { scale: 1, duration: 0.3, ease: EASE.settle })
  })
}

/* ── 桌面卡片：随指针 ±4°/-3° 轻倾，并让光斑跟随指针 ── */
let tiltX: ((value: number) => void) | null = null
let tiltY: ((value: number) => void) | null = null

function onTilt(event: PointerEvent): void {
  if (!formCard.value || !tiltX || !tiltY || motionSkipped()) return
  const rect = formCard.value.getBoundingClientRect()
  const px = (event.clientX - rect.left) / rect.width - 0.5
  const py = (event.clientY - rect.top) / rect.height - 0.5
  tiltY(Math.max(-1, Math.min(1, px * 2)) * 4)
  tiltX(Math.max(-1, Math.min(1, py * 2)) * -3)
}

function resetTilt(): void {
  tiltX?.(0)
  tiltY?.(0)
}

onMounted(() => {
  const remembered = readRemembered()
  if (remembered) {
    username.value = remembered
    remember.value = true
  }
  if (formCard.value && window.matchMedia('(hover: hover) and (pointer: fine)').matches && !prefersReducedMotion()) {
    tiltX = gsap.quickTo(formCard.value, 'rotationX', { duration: 0.6, ease: 'power3.out' })
    tiltY = gsap.quickTo(formCard.value, 'rotationY', { duration: 0.6, ease: 'power3.out' })
  }
  playIntro()
  clockTimer = window.setInterval(() => {
    if (!document.hidden) clock.value = new Date()
  }, 1000)
  window.addEventListener('pointerdown', fastForward, { once: true })
  window.addEventListener('keydown', fastForward, { once: true })
  document.addEventListener('visibilitychange', onVisibility)
})

onBeforeUnmount(() => {
  window.clearInterval(clockTimer)
  window.removeEventListener('pointerdown', fastForward)
  window.removeEventListener('keydown', fastForward)
  document.removeEventListener('visibilitychange', onVisibility)
  intro?.kill()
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
      await playSuccess()
      const target = sanitizeRedirect(route.query.redirect) ?? '/dashboard'
      const failure = await router.replace(target)
      // 导航被取消（如进入外壳时又落回登录页）时恢复表单，否则页面停在成功球上
      if (failure || router.currentRoute.value.name === 'login') resetSuccess()
    } catch (error) {
      resetSuccess()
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
  <div ref="root" class="login">
    <div class="login__appearance"><AppThemeToggle /></div>
    <!-- 品牌区：宽屏为左侧面板，窄屏折叠为顶部标题 -->
    <section class="login__brand" aria-labelledby="brand-title">
      <div class="login__net"><NeuralNet :burst-key="netBurst" /></div>
      <div class="login__brand-inner">
        <span class="login__logo" aria-hidden="true">
          <AppIcon name="student" :size="28" />
        </span>
        <h1 id="brand-title" class="login__brand-title">学工管理系统</h1>
      </div>
      <div class="login__orbit" aria-hidden="true">
        <svg viewBox="0 0 100 100">
          <line
            v-for="(tick, index) in ticks"
            :key="index"
            class="login__tick"
            :class="{ 'is-on': index <= clock.getSeconds() }"
            v-bind="tick"
          />
        </svg>
        <div class="login__orbit-core"><b>{{ clockText }}</b><small>{{ dateText }}</small></div>
      </div>
    </section>

    <!-- 表单区 -->
    <section class="login__panel" aria-labelledby="login-title" @pointermove="onTilt" @pointerleave="resetTilt">
      <form ref="formCard" class="login__form m-float" novalidate @submit.prevent="onSubmit" @pointermove="trackGlow">
        <span class="login__glow" aria-hidden="true" />
        <h2 id="login-title" class="login__title">登录</h2>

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
          v-if="!succeeded"
          type="submit"
          variant="primary"
          size="l"
          block
          :loading="pending"
          :disabled="!canSubmit"
        >
          {{ pending ? '正在登录…' : '登录' }}
        </AppButton>
        <div v-else class="login__success" role="status" aria-label="登录成功，正在进入">
          <span ref="successOrb" class="login__success-orb">
            <svg width="30" height="30" viewBox="0 0 46 46" aria-hidden="true">
              <circle cx="23" cy="23" r="20" stroke-dasharray="126" />
              <path d="m15 23.5 5.5 5.5L31.5 18" stroke-dasharray="24" />
            </svg>
          </span>
        </div>

        <p class="login__footer">
          忘记密码请联系学院管理员重置；账号停用请与学工办核实。
        </p>
      </form>
    </section>
  </div>
</template>

<style scoped>
.login__appearance { position: absolute; top: var(--space-4); right: var(--space-4); z-index: var(--z-sticky); background: var(--color-bg-surface); border: 1px solid var(--color-border-subtle); border-radius: var(--radius-pill); }

.login {
  display: flex;
  flex-direction: column;
  min-height: 100dvh;
  background: var(--canvas);
}

/* JS 接管前先藏住编排目标，避免首帧闪一下完整布局 */
.login:not(.login--ready) .login__brand-inner,
.login:not(.login--ready) .login__orbit,
.login:not(.login--ready) .login__form { opacity: 0; }

/* ---- 品牌区 ----
   窄屏：压缩为顶部品牌条（**不隐藏**，让页面始终保留唯一的 h1 与品牌识别）
   宽屏：展开为左侧面板 */
.login__brand {
  position: relative;
  isolation: isolate;
  overflow: hidden;
  background: radial-gradient(50% 50% at 70% 45%, rgba(130, 221, 45, .17), transparent 70%), #0f1214;
  color: #f2f5f4;
  border-bottom: 1px solid var(--line);
  padding: var(--space-5);
}

.login__brand-inner {
  position: relative;
  z-index: 1;
  max-width: 26em;
  margin: 0 auto;
}

.login__logo {
  color: var(--color-brand);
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
  color: #f2f5f4;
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
  perspective: 1200px;
}

.login__form {
  position: relative;
  width: 100%;
  max-width: 404px;
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  margin-block: auto;
  padding: var(--space-6);
  border-radius: var(--r-xl);
  transform-style: preserve-3d;
}

/* 光斑：坐标由 pointermove 写进 --px/--py，只做低对比的余光 */
.login__glow {
  position: absolute;
  inset: 0;
  z-index: 0;
  border-radius: inherit;
  pointer-events: none;
  opacity: 0.55;
  background: radial-gradient(240px circle at var(--px, 72%) var(--py, 0%), var(--color-brand-weak), transparent 72%);
}

.login__form > :not(.login__glow) {
  position: relative;
  z-index: 1;
}

.login__title {
  margin: 0;
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-semibold);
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

/* ---- 成功态：按钮收拢成圆形，圆环与对勾随后描出 ---- */
.login__success {
  display: flex;
  justify-content: center;
}

.login__success-orb {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 46px;
  border-radius: var(--radius-pill);
  color: var(--color-text-inverse);
  background: var(--color-brand);
}

.login__success-orb circle {
  fill: none;
  stroke: currentColor;
  stroke-width: 2.4;
  opacity: 0.55;
  transform: rotate(-90deg);
  transform-origin: 50% 50%;
}

.login__success-orb path {
  fill: none;
  stroke: currentColor;
  stroke-width: 3;
  stroke-linecap: round;
  stroke-linejoin: round;
}

/* ≥1024px：左右分栏，品牌区展开为左面板 */
@media (min-width: 1024px) {
  .login {
    display: grid;
    grid-template-columns: minmax(0, 1.35fr) minmax(400px, 1fr);
    padding: 14px;
    background: var(--stage);
  }

  .login__brand {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    justify-content: center;
    min-height: calc(100dvh - 28px);
    border-radius: 30px;
    box-shadow: 0 24px 70px rgba(17, 23, 27, .28);
    padding: var(--space-8);
    border-right: 1px solid var(--color-accent-border);
    border-bottom: 0;
  }

  .login__brand-title {
    font-size: clamp(2.5rem, 4vw, 4rem);
    line-height: 1.14;
    white-space: nowrap;
  }

  .login__logo {
    padding: var(--space-3);
    margin-bottom: var(--space-5);
  }

  .login__panel {
    align-items: center;
    background: radial-gradient(ellipse at 50% 47%, var(--ambient-b), transparent 65%), var(--canvas);
    border-radius: 0 30px 30px 0;
    padding: var(--space-8);
  }
}
/* 仅装饰品牌画布，不改变登录/认证流程；低动态偏好下只保留静态刻度 */
.login__net { display: none; }
.login__orbit { display: none; }
@media (min-width: 1024px) {
  .login__brand { border-right: 1px solid var(--color-accent-border); border-bottom: 0; }
  .login__brand::before { content: ''; position: absolute; inset: 0; opacity: .55; background-image: radial-gradient(var(--color-grid-dot) 1px, transparent 1px); background-size: 1.5rem 1.5rem; pointer-events: none; }
  .login__net { position: absolute; inset: 0; display: block; }
  .login__brand-inner { margin: 0; }
  .login__orbit { position: absolute; inset-inline-end: 5%; top: 50%; display: grid; place-items: center; width: min(22vw, 18rem); aspect-ratio: 1; translate: 0 -50%; pointer-events: none; }
  .login__orbit svg { width: 100%; }
  .login__orbit-core { position: absolute; display: grid; justify-items: center; font-family: var(--font-mono); }
  .login__orbit-core b { font-size: clamp(1rem, 3vw, 2.5rem); }
  .login__orbit-core small { color: var(--plate-soft); }
  .login__tick { stroke: rgba(255, 255, 255, .18); stroke-linecap: round; stroke-width: .75; transition: stroke .35s ease; }
  .login__tick.is-on { stroke: var(--lime); }
}

@media (prefers-reduced-motion: reduce) {
  /* 低动态不播收拢，直接用终态圆形 */
  .login__success-orb { width: 46px; }
}

</style>
