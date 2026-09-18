<script setup lang="ts">
/**
 * 骨架屏：形状与真实内容同构，避免"加载完成后布局跳动"。
 *
 * 可访问性：骨架本身对读屏隐藏（aria-hidden），"正在加载"由外层容器用
 * 状态文本/aria-busy 播报，否则读屏用户只会听到一串无意义的空块。
 *
 * 低运动替代：不做位移；允许时用不透明度脉动表达"正在取数"。
 */
withDefaults(
  defineProps<{
    /** 形状：文本行 / 矩形块 / 圆形（头像、图标位） */
    variant?: 'text' | 'block' | 'circle'
    /** 文本行数量（仅 text） */
    lines?: number
    /** 单行/块高度（circular 时为直径）。用 rem 以便随文本缩放同步放大 */
    height?: string
    /** 宽度（text 的最后一行会自动收窄，模拟段落结尾） */
    width?: string
  }>(),
  { variant: 'text', lines: 1, height: '1rem', width: '100%' },
)
</script>

<template>
  <div class="skeleton" aria-hidden="true">
    <template v-if="variant === 'text'">
      <span
        v-for="line in lines"
        :key="line"
        class="skeleton__bar skeleton__bar--text"
        :style="{
          height,
          width: lines > 1 && line === lines ? '62%' : width,
        }"
      />
    </template>
    <span
      v-else
      class="skeleton__bar"
      :class="variant === 'circle' ? 'skeleton__bar--circle' : 'skeleton__bar--block'"
      :style="variant === 'circle' ? { width: height, height } : { height, width }"
    />
  </div>
</template>

<style scoped>
.skeleton {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  width: 100%;
}

.skeleton__bar {
  display: block;
  background: var(--color-bg-sunken);
  border-radius: var(--radius-xs);
}

.skeleton__bar--block {
  border-radius: var(--radius-s);
}

.skeleton__bar--circle {
  border-radius: var(--radius-pill);
}

@media (prefers-reduced-motion: no-preference) {
  .skeleton__bar {
    animation: skeleton-pulse var(--duration-complex) var(--curve-standard) infinite alternate;
  }
}

@keyframes skeleton-pulse {
  from {
    opacity: 1;
  }
  to {
    opacity: 0.55;
  }
}
</style>
