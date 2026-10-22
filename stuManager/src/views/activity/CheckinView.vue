<script setup lang="ts">
/**
 * H5 扫码签到 / 签退页（/checkin?t=token）。
 *
 * 手机相机或微信扫码后直接落地，因此不挂管理外壳，窄屏优先。
 * 未登录时由路由守卫送去登录，登录成功后回到本页，token 保留在 redirect 里。
 *
 * 二维码 token 只回答"哪张码"，签到身份始终由 Sa-Token 登录态认定：
 * 页面不接收也不缓存学号，替别人扫码无效。
 */
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  previewCheckin,
  submitCheckin,
  submitCheckout,
  type CheckinPreviewVO,
  type CheckinResultVO,
} from '@/api/endpoints/activity'
import { BizError } from '@/api/http'
import { useUserStore } from '@/stores/user'
import { formatDateTime } from '@/utils/format'
import { formatPu } from './utils'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const token = computed(() => {
  const raw = route.query.t
  return (Array.isArray(raw) ? raw[0] : raw)?.trim() ?? ''
})

const preview = ref<CheckinPreviewVO | null>(null)
const result = ref<CheckinResultVO | null>(null)
const loading = ref(false)
const error = ref<Error | null>(null)
const submitting = ref(false)
const submitError = ref('')
const tokenInvalid = ref(false)

const isCheckout = computed(() => preview.value?.purpose === 2)
const actionLabel = computed(() => (isCheckout.value ? '确认签退' : '确认签到'))

/** 不能签的原因；空串 = 可以签。状态文案以后端 myStatusText 为准，这里只决定按钮能不能点。 */
const blockedReason = computed(() => {
  const data = preview.value
  if (!data) return ''
  if (data.purpose === 2) {
    if (!data.needCheckout) return '本活动未开启签退。'
    if (data.myStatus === null) return '你还没有报名该活动，请先在「我的活动」中报名。'
    if (data.myStatus === 2) return '你的报名已取消，不能签退。'
    if (data.myStatus === 1) return '请先扫描签到码完成签到，再进行签退。'
    if (data.myStatus === 4) return '你已经签退过了。'
    if (data.myStatus !== 3) return '当前报名状态不可签退。'
    return ''
  }
  if (data.myStatus === null) return '你还没有报名该活动，请先在「我的活动」中报名。'
  if (data.myStatus === 2) return '你的报名已取消，不能签到。'
  if (data.myStatus === 3) return '你已经签到过了。'
  if (data.myStatus === 4) return '你已完成签到与签退。'
  if (data.myStatus !== 1) return '当前报名状态不可签到。'
  return ''
})

function describeError(caught: unknown): string {
  if (caught instanceof BizError) return caught.message
  if (caught instanceof Error && caught.message) return caught.message
  return '操作失败，请稍后重试'
}

async function load(): Promise<void> {
  result.value = null
  submitError.value = ''
  tokenInvalid.value = false
  if (!token.value) {
    preview.value = null
    error.value = new Error('签到链接缺少凭证，请重新扫描活动现场二维码。')
    return
  }
  loading.value = true
  error.value = null
  try {
    preview.value = await previewCheckin(token.value)
  } catch (caught) {
    preview.value = null
    error.value = caught instanceof Error ? caught : new Error('签到信息加载失败')
    tokenInvalid.value = describeError(caught).includes('二维码')
  } finally {
    loading.value = false
  }
}

async function doSubmit(): Promise<void> {
  if (!preview.value || submitting.value || blockedReason.value) return
  submitting.value = true
  submitError.value = ''
  try {
    const data = isCheckout.value
      ? await submitCheckout(token.value)
      : await submitCheckin(token.value)
    result.value = data
    preview.value = {
      ...preview.value,
      myStatus: isCheckout.value ? 4 : 3,
      myStatusText: data.statusText,
    }
  } catch (caught) {
    submitError.value = describeError(caught)
    if (submitError.value.includes('二维码')) tokenInvalid.value = true
  } finally {
    submitting.value = false
  }
}

function goHome(): void {
  void router.replace('/dashboard')
}

function goMyActivities(): void {
  void router.replace('/my-activity')
}

async function switchAccount(): Promise<void> {
  try {
    await userStore.logout()
  } catch {
    // 退出接口失败也要清掉本地态（store.logout 已在 finally 中处理）
  } finally {
    void router.replace({ path: '/login', query: { redirect: route.fullPath } })
  }
}

// 同一页面内扫描新码只改 hash query，组件不会重建，必须跟着 token 重新拉预览。
watch(token, () => void load(), { immediate: true })
</script>

<template>
  <div class="checkin-page">
    <header class="checkin-brand">
      <span class="checkin-brand__logo" aria-hidden="true">
        <AppIcon name="student" :size="22" />
      </span>
      <div>
        <p class="checkin-brand__name">学工管理系统</p>
        <p class="checkin-brand__sub">活动签到</p>
      </div>
    </header>

    <main class="checkin-main">
      <section v-if="loading" class="checkin-card" aria-busy="true" aria-label="正在加载签到信息">
        <AppSkeleton :lines="5" height="1.5rem" />
      </section>

      <section v-else-if="error" class="checkin-card">
        <span class="checkin-state-icon is-danger" aria-hidden="true">
          <AppIcon name="warning" :size="30" />
        </span>
        <h1 class="checkin-title">无法打开签到</h1>
        <p class="checkin-message" role="alert">{{ error.message }}</p>
        <p v-if="tokenInvalid" class="checkin-hint">
          二维码 10 秒内有效。过期后请重新扫描现场最新二维码。
        </p>
        <AppButton variant="primary" size="l" block :loading="loading" @click="load">重新加载</AppButton>
        <AppButton variant="ghost" size="l" block @click="goHome">返回首页</AppButton>
      </section>

      <section v-else-if="preview" class="checkin-card">
        <span class="checkin-pill" :class="isCheckout ? 'is-checkout' : 'is-checkin'">
          {{ isCheckout ? '签退码' : '签到码' }}
        </span>
        <h1 class="checkin-title">{{ preview.title }}</h1>

        <p class="checkin-meta">
          <AppIcon name="clock" :size="16" />
          <span>{{ formatDateTime(preview.startTime) }} 至 {{ formatDateTime(preview.endTime) }}</span>
        </p>
        <p class="checkin-meta">
          <AppIcon name="apartment" :size="16" />
          <span>{{ preview.location || '地点待定' }}</span>
        </p>

        <dl class="checkin-facts">
          <div>
            <dt>我的报名</dt>
            <dd>{{ preview.myStatusText }}</dd>
          </div>
          <div>
            <dt>参加身份</dt>
            <dd>{{ preview.myRoleName || '未选择' }}</dd>
          </div>
          <div>
            <dt>本次 PU</dt>
            <dd>{{ preview.myPuScore ? `${formatPu(preview.myPuScore)} 分` : '—' }}</dd>
          </div>
        </dl>

        <p v-if="preview.needCheckout" class="checkin-note">
          本活动需要签退：签退成功后才产生 PU 待发放，签到后请记得扫描签退码。
        </p>

        <div v-if="result" class="checkin-result" role="status" aria-live="polite">
          <span class="checkin-state-icon is-success" aria-hidden="true">
            <AppIcon name="check" :size="28" />
          </span>
          <p class="checkin-result__title">{{ result.statusText }}</p>
          <p v-if="result.roleName || result.puScore" class="checkin-result__meta">
            身份：{{ result.roleName || '—' }} · PU：{{ result.puScore ? `${formatPu(result.puScore)} 分` : '0 分' }}
          </p>
          <p v-if="result.puNote" class="checkin-hint">{{ result.puNote }}</p>
        </div>

        <template v-else>
          <p v-if="blockedReason" class="checkin-message" role="status">{{ blockedReason }}</p>
          <AppButton
            v-else
            variant="primary"
            size="l"
            block
            :loading="submitting"
            @click="doSubmit"
          >
            {{ actionLabel }}
          </AppButton>
        </template>

        <p v-if="submitError" class="checkin-error" role="alert">{{ submitError }}</p>
        <p v-if="submitError && tokenInvalid" class="checkin-hint">
          二维码已失效，请联系活动组织者刷新后重新扫码。
        </p>

        <div class="checkin-links">
          <AppButton v-if="userStore.hasPerm('activity:signup')" variant="ghost" @click="goMyActivities">
            我的活动
          </AppButton>
          <AppButton variant="ghost" @click="goHome">返回首页</AppButton>
          <AppButton v-if="preview.myStatus === null" variant="ghost" @click="switchAccount">
            切换账号
          </AppButton>
        </div>
      </section>
    </main>

    <footer class="checkin-footer">
      签到二维码 10 秒内有效 · 身份以登录账号为准，不能替他人签到
    </footer>
  </div>
</template>

<style scoped>
.checkin-page {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-5);
  min-height: 100dvh;
  padding: var(--space-5) var(--space-4) calc(var(--space-6) + env(safe-area-inset-bottom));
  background: var(--color-bg-canvas);
}

.checkin-brand {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  width: 100%;
  max-width: 30rem;
}

.checkin-brand__logo {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 2.5rem;
  height: 2.5rem;
  flex: none;
  color: var(--color-text-inverse);
  background: var(--color-brand);
  border-radius: var(--radius-m);
}

.checkin-brand__name {
  margin: 0;
  font-weight: var(--font-weight-semibold);
}

.checkin-brand__sub {
  margin: 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.checkin-main {
  width: 100%;
  max-width: 30rem;
  flex: 1 1 auto;
}

.checkin-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  padding: var(--space-5);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-2);
}

.checkin-pill {
  align-self: flex-start;
  padding: 2px var(--space-2);
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-medium);
  border-radius: var(--radius-pill);
}

.checkin-pill.is-checkin {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.checkin-pill.is-checkout {
  color: var(--color-info-text);
  background: var(--color-info-weak);
}

.checkin-title {
  margin: 0;
  font-size: var(--font-size-xl);
  line-height: var(--line-height-tight);
  overflow-wrap: anywhere;
}

.checkin-meta {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.checkin-facts {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--space-2);
  margin: 0;
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.checkin-facts dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.checkin-facts dd {
  margin: var(--space-1) 0 0;
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  overflow-wrap: anywhere;
}

.checkin-note {
  margin: 0;
  padding: var(--space-3);
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
  border: 1px solid var(--color-warning-border);
  border-radius: var(--radius-s);
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
}

.checkin-result {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-2);
  padding: var(--space-4);
  text-align: center;
  background: var(--color-success-weak);
  border: 1px solid var(--color-success-border);
  border-radius: var(--radius-m);
}

.checkin-result__title {
  margin: 0;
  color: var(--color-success-text);
  font-size: var(--font-size-l);
  font-weight: var(--font-weight-semibold);
}

.checkin-result__meta {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.checkin-message {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-m);
  line-height: var(--line-height-relaxed);
}

.checkin-error {
  margin: 0;
  color: var(--color-danger-text);
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
}

.checkin-hint {
  margin: 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: var(--line-height-normal);
}

.checkin-state-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  align-self: center;
  width: 3rem;
  height: 3rem;
  border-radius: var(--radius-pill);
}

.checkin-state-icon.is-danger {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.checkin-state-icon.is-success {
  color: var(--color-success-text);
  background: var(--color-bg-surface);
}

.checkin-links {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: var(--space-1);
  padding-top: var(--space-2);
  border-top: 1px solid var(--color-border-subtle);
}

.checkin-footer {
  max-width: 30rem;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  text-align: center;
  line-height: var(--line-height-normal);
}

@media (max-width: 359px) {
  .checkin-facts {
    grid-template-columns: 1fr;
  }
}
</style>
