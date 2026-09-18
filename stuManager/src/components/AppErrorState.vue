<script setup lang="ts">
/**
 * 错误态（分区级）。
 *
 * 用于"一个数据区块失败不影响整页"的分区降级：
 * 错误文案直接展示后端 msg / 网络错误说明，并提供显式"重试"动作。
 *
 * 可访问性：role="alert" 让读屏在区块失败时立即播报；
 * 重试按钮是原生 <button>，键盘可达。
 */
import { computed } from 'vue'

import AppButton from './AppButton.vue'
import AppIcon from './AppIcon.vue'

const props = withDefaults(
  defineProps<{
    error: unknown
    title?: string
    compact?: boolean
  }>(),
  { title: '加载失败', compact: false },
)

const emit = defineEmits<{ retry: [] }>()

/** 只展示可读文案，绝不把堆栈或内部结构丢给用户。 */
const message = computed(() => {
  const error = props.error
  if (error instanceof Error && error.message) return error.message
  if (typeof error === 'string' && error) return error
  return '请求失败，请稍后重试'
})

/** 无权限（403）时用不同标题，避免与真正故障混淆。 */
const code = computed(() => {
  const error = props.error as { code?: unknown } | null
  return typeof error?.code === 'number' ? error.code : null
})

const heading = computed(() => (code.value === 403 ? '无访问权限' : props.title))
</script>

<template>
  <div class="error-state" :class="{ 'error-state--compact': compact }" role="alert">
    <span class="error-state__icon" aria-hidden="true">
      <AppIcon :name="code === 403 ? 'forbidden' : 'warning'" :size="compact ? 24 : 32" />
    </span>
    <div class="error-state__texts">
      <p class="error-state__title">{{ heading }}</p>
      <p class="error-state__message">{{ message }}</p>
    </div>
    <AppButton
      v-if="code !== 403"
      size="s"
      icon="refresh"
      @click="emit('retry')"
    >
      重试
    </AppButton>
  </div>
</template>

<style scoped>
.error-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-7) var(--space-4);
  text-align: center;
}

.error-state--compact {
  padding: var(--space-5) var(--space-4);
}

.error-state__icon {
  color: var(--color-danger-text);
}

.error-state__texts {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
  min-width: 0;
}

.error-state__title {
  margin: 0;
  font-size: var(--font-size-m);
  font-weight: var(--font-weight-medium);
  color: var(--color-text-primary);
}

.error-state__message {
  margin: 0;
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
  line-height: var(--line-height-normal);
  max-width: 42em;
  overflow-wrap: anywhere;
}
</style>
