<script setup lang="ts">
/**
 * 全局请求进度条（顶栏细条）。
 *
 * 为什么 `aria-hidden="true"`：
 *   进度条本身是**装饰性**的总体提示。真正的加载状态由各数据分区自己播报
 *   （`aria-busy` + 骨架屏 + 状态文本），提交类操作由按钮的 `aria-busy` 播报。
 *   若这里也参与播报，读屏用户会在每次请求时听到重复且无信息量的提示。
 *
 * 短请求不显示进度条，低运动模式使用静态进度条。
 */
import { onBeforeUnmount, ref } from 'vue'

import { subscribePending } from '@/api/http'

const pending = ref(0)
const unsubscribe = subscribePending((count) => {
  pending.value = count
})

onBeforeUnmount(unsubscribe)
</script>

<template>
  <div class="top-progress" :class="{ 'is-pending': pending > 0 }" aria-hidden="true">
    <span v-if="pending > 0" class="top-progress__bar" />
  </div>
</template>

<style scoped>
.top-progress {
  position: absolute;
  inset: auto 0 0 0;
  height: 2px;
  overflow: hidden;
  background: var(--color-brand-weak);
  opacity: 0;
  pointer-events: none;
  transition: opacity 140ms ease;
}

.top-progress.is-pending {
  opacity: 1;
  transition-delay: 160ms;
}

.top-progress__bar {
  display: block;
  width: 32%;
  height: 100%;
  background: var(--color-brand);
}

@media (prefers-reduced-motion: no-preference) {
  .top-progress__bar {
    animation: top-progress-slide 1.4s linear infinite;
  }
}

@keyframes top-progress-slide {
  from {
    transform: translateX(-100%);
  }
  to {
    transform: translateX(313%);
  }
}

@media (prefers-reduced-motion: reduce) {
  .top-progress__bar {
    width: 100%;
    opacity: 0.7;
  }
}
</style>
