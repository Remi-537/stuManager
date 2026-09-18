<script setup lang="ts">
/**
 * 数字角标（如未读消息数）。
 *
 * 可访问性要点：**数字本身对读屏不友好**（"18"是孤立数字）。
 * 因此这里始终提供一段视觉隐藏的完整描述（"未读消息 18 条"），
 * 且不把颜色当作唯一信号（角标有形状与文字）。
 */
import { computed } from 'vue'

import { formatBadgeCount } from '@/utils/format'

const props = withDefaults(
  defineProps<{
    count: number | null | undefined
    /** 展示上限，超出显示 "99+" */
    max?: number
    /** 读屏描述模板，{n} 会被替换为真实数字 */
    labelTemplate?: string
    tone?: 'danger' | 'brand'
  }>(),
  { max: 99, labelTemplate: '未读消息 {n} 条', tone: 'danger' },
)

const text = computed(() => formatBadgeCount(props.count, props.max))
const visible = computed(() => text.value !== '')
const accessibleLabel = computed(() =>
  props.labelTemplate.replace('{n}', String(Math.max(0, props.count ?? 0))),
)
</script>

<template>
  <span v-if="visible" class="badge" :class="`badge--${tone}`">
    <span aria-hidden="true">{{ text }}</span>
    <span class="visually-hidden">{{ accessibleLabel }}</span>
  </span>
</template>

<style scoped>
.badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 1.15rem;
  height: 1.15rem;
  padding: 0 var(--space-1);
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-semibold);
  line-height: 1;
  color: var(--color-text-inverse);
  border-radius: var(--radius-pill);
}

.badge--danger {
  background: var(--color-danger-text);
}

.badge--brand {
  background: var(--color-brand);
}
</style>
