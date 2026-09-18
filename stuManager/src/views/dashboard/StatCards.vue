<script setup lang="ts">
/**
 * 仪表盘统计卡。
 *
 * 【口径必须可见 ≠ 可选】`/dashboard/summary` 的 4 个统计值是**全校全局口径**，
 * 对任何登录角色返回相同数字（已实测）。因此每张卡都显式写出统计口径，
 * 且**不编造同比/环比**（后端没有提供这类字段）。
 *
 * 错峰入场：仅首次加载时启用，最多前 4 张，`reduced-motion` 下自动取消
 * （位移与步长在 tokens.css 中已归零）。
 */
import AppCard from '@/components/AppCard.vue'
import AppIcon from '@/components/AppIcon.vue'
import type { StatCardItem } from './types'

defineProps<{
  cards: StatCardItem[]
  /** 是否播放错峰入场（仅首次进入时为 true） */
  animate: boolean
}>()

function formatNumber(value: number): string {
  return value.toLocaleString('zh-CN')
}
</script>

<template>
  <ul class="stats">
    <li
      v-for="(card, index) in cards"
      :key="card.key"
      class="stats__item"
      :class="{ 'stats__item--animate': animate }"
      :style="{ '--stagger-index': Math.min(index, 3) }"
    >
      <AppCard compact>
        <div class="stats__head">
          <span class="stats__icon" aria-hidden="true"><AppIcon :name="card.icon" :size="20" /></span>
          <p class="stats__label">{{ card.label }}</p>
          <span class="stats__scope">全校</span>
        </div>
        <p class="stats__value">{{ formatNumber(card.value) }}<small>人</small></p>
        <p class="stats__hint">{{ card.hint }}</p>
      </AppCard>
    </li>
  </ul>
</template>

<style scoped>
.stats {
  display: grid;
  /* 下限用 rem：随"默认字号"放大而变大，200% 文本缩放下自动降列；
     min(100%, …) 保证不超出容器宽度（320px 时自然单列）。 */
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 14rem), 1fr));
  gap: var(--space-4);
  margin: 0;
  padding: 0;
  list-style: none;
}

.stats__item {
  display: flex;
  min-width: 0;
}

.stats__item > :deep(.card) {
  width: 100%;
  height: 100%;
  overflow: hidden;
  border-top: 3px solid var(--color-brand);
}

.stats__head {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.stats__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  flex: none;
  color: var(--color-brand);
  background: var(--color-brand-weak);
  border-radius: var(--radius-s);
}

.stats__label {
  flex: 1 1 auto;
  margin: 0;
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
}

.stats__scope {
  flex: none;
  padding: 2px var(--space-2);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-pill);
}

.stats__value {
  margin: var(--space-4) 0 0;
  font-size: calc(var(--font-size-3xl) * 1.25);
  font-weight: var(--font-weight-semibold);
  line-height: var(--line-height-tight);
  color: var(--color-text-primary);
  /* 数字等宽，避免刷新时宽度跳动 */
  font-variant-numeric: tabular-nums;
}

.stats__value small {
  margin-left: var(--space-1);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-regular);
  color: var(--color-text-tertiary);
}

.stats__hint {
  margin: var(--space-2) 0 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
  line-height: var(--line-height-normal);
  overflow-wrap: anywhere;
}

@media (prefers-reduced-motion: no-preference) {
  .stats__item--animate {
    animation: stat-enter var(--duration-local) var(--curve-decelerate) both;
    animation-delay: calc(var(--stagger-index, 0) * var(--stagger-step));
  }
}

@keyframes stat-enter {
  from {
    opacity: 0;
    transform: translateY(var(--distance-m));
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}
</style>
