<script setup lang="ts">
/**
 * 空态。
 *
 * 与"加载中"在视觉上必须明显不同（图标 + 文案 + 可选动作），
 * 与"无权限"也不同（后者用 forbidden 图标与不同文案），避免用户把"没数据"误判为"没权限"。
 */
import AppIcon from './AppIcon.vue'
import type { IconName } from './icons'

withDefaults(
  defineProps<{
    title?: string
    description?: string
    icon?: IconName
    /** 紧凑模式：放在卡片内部的小空态 */
    compact?: boolean
  }>(),
  { title: '暂无数据', description: undefined, icon: 'inbox', compact: false },
)
</script>

<template>
  <div class="empty" :class="{ 'empty--compact': compact }">
    <span class="empty__icon" aria-hidden="true">
      <AppIcon :name="icon" :size="compact ? 28 : 40" />
    </span>
    <p class="empty__title">{{ title }}</p>
    <p v-if="description" class="empty__description">{{ description }}</p>
    <div v-if="$slots.action" class="empty__action"><slot name="action" /></div>
  </div>
</template>

<style scoped>
.empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
  padding: var(--space-7) var(--space-4);
  text-align: center;
}

.empty--compact {
  padding: var(--space-5) var(--space-4);
}

.empty__icon {
  color: var(--color-text-tertiary);
  margin-bottom: var(--space-1);
}

.empty__title {
  margin: 0;
  font-size: var(--font-size-m);
  font-weight: var(--font-weight-medium);
  color: var(--color-text-secondary);
}

.empty__description {
  margin: 0;
  font-size: var(--font-size-s);
  color: var(--color-text-tertiary);
  max-width: 36em;
  line-height: var(--line-height-normal);
}

.empty__action {
  margin-top: var(--space-2);
}
</style>
