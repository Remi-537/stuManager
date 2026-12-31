<script setup lang="ts">
/**
 * 按钮。基于原生 `<button>`，因此自带键盘、焦点与读屏语义。
 *
 * 状态覆盖（设计基线 §7.1）：正常 / hover（仅 (hover:hover)）/ **按下即反馈** /
 * focus-visible / disabled / loading（内含防重复提交语义）。
 *
 * loading 时按钮保持 disabled + aria-busy="true"，宽度不塌陷（标签仍在），
 * 避免布局跳动导致误点。
 */
import { computed } from 'vue'

import AppIcon from './AppIcon.vue'
import type { IconName } from './icons'

const props = withDefaults(
  defineProps<{
    variant?: 'primary' | 'secondary' | 'ghost' | 'danger'
    size?: 's' | 'm' | 'l'
    type?: 'button' | 'submit' | 'reset'
    loading?: boolean
    disabled?: boolean
    /** 占满父容器宽度（移动端表单按钮） */
    block?: boolean
    icon?: IconName
    /** 只显示图标 —— 此时必须提供 ariaLabel，否则读屏用户无从得知用途 */
    iconOnly?: boolean
    /** iconOnly 时的可读名称（必填，见下方开发期护栏） */
    ariaLabel?: string
    /** 半宽按钮（"取消/确定"并排） */
    half?: boolean
  }>(),
  {
    variant: 'secondary',
    size: 'm',
    type: 'button',
    loading: false,
    disabled: false,
    block: false,
    icon: undefined,
    iconOnly: false,
    ariaLabel: undefined,
    half: false,
  },
)

const isDisabled = computed(() => props.disabled || props.loading)
const iconSize = computed(() => (props.size === 'l' ? 20 : 18))

if (import.meta.env.DEV) {
  // 开发期护栏：图标按钮缺可读名称是最常见的可访问性回归
  if (props.iconOnly && !props.ariaLabel) {
    console.warn('[AppButton] iconOnly 按钮缺少 aria-label，读屏用户无法识别其用途')
  }
}
</script>

<template>
  <button
    class="btn"
    :class="[
      `btn--${variant}`,
      `btn--${size}`,
      iconOnly ? 'btn--icon-only' : null,
      block ? 'btn--block' : null,
      half ? 'btn--half' : null,
    ]"
    :type="type"
    :disabled="isDisabled"
    :aria-busy="loading ? 'true' : undefined"
    :aria-label="ariaLabel"
  >
    <span v-if="loading" class="btn__spinner" aria-hidden="true" />
    <AppIcon v-else-if="icon" :name="icon" :size="iconSize" />
    <span v-if="!iconOnly" class="btn__label"><slot /></span>
  </button>
</template>

<style scoped>
.btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
  font-weight: var(--font-weight-medium);
  line-height: var(--line-height-tight);
  position: relative;
  isolation: isolate;
  border-radius: var(--r-xs);
  border: 1px solid transparent;
  /* 颜色由 CSS 渐变，按压位移交给公共动效。 */
  transition:
    background-color var(--duration-instant) var(--curve-standard),
    border-color var(--duration-instant) var(--curve-standard),
    color var(--duration-instant) var(--curve-standard),
    box-shadow 0.2s ease;
  /* 触摸设备上避免长按弹出选中/菜单 */
  user-select: none;
  -webkit-tap-highlight-color: transparent;
}

/* --- 尺寸 --- */
.btn--s {
  min-height: var(--control-h-sm);
  padding: var(--space-1) var(--space-3);
  font-size: var(--font-size-s);
}

.btn--m {
  min-height: var(--control-h);
  padding: var(--space-2) var(--space-4);
  font-size: var(--font-size-m);
}

.btn--l {
  min-height: 44px;
  padding: var(--space-3) var(--space-5);
  font-size: var(--font-size-l);
}

.btn--icon-only {
  padding: var(--space-2);
  aspect-ratio: 1;
}

.btn--block {
  display: flex;
  width: 100%;
}

.btn--half {
  flex: 1 1 0;
}

/* --- 变体 --- */
.btn--primary {
  background: var(--color-brand);
  color: var(--color-text-inverse);
  border-color: var(--color-brand);
  box-shadow: var(--e-accent);
}

.btn--secondary {
  background: var(--pill-bg);
  color: var(--color-text-primary);
  border-color: var(--glass-line);
  box-shadow: var(--edge), var(--e1), var(--pill-inset);
}

.btn--ghost {
  background: transparent;
  color: var(--color-text-secondary);
  border-color: transparent;
}

.btn--danger {
  background: var(--color-danger);
  color: var(--color-danger-inverse);
  border-color: var(--color-danger);
}

/* --- 悬停：仅精确指针设备（触摸设备不套用） --- */
@media (hover: hover) {
  .btn--primary:hover:not(:disabled) {
    background: var(--color-brand-hover);
    border-color: var(--color-brand-hover);
  }

  .btn--secondary:hover:not(:disabled),
  .btn--ghost:hover:not(:disabled) {
    background: var(--color-bg-hover);
  }

  .btn--danger:hover:not(:disabled) {
    background: var(--color-danger-text);
    border-color: var(--color-danger-text);
  }
}

/* --- 按下：立即反馈，不等抬起 --- */
.btn--primary:active:not(:disabled) {
  background: var(--color-brand-pressed);
  border-color: var(--color-brand-pressed);
}

.btn--secondary:active:not(:disabled),
.btn--ghost:active:not(:disabled) {
  background: var(--color-bg-pressed);
}

/* --- 禁用 --- */
.btn:disabled {
  cursor: not-allowed;
  opacity: 1; /* 不用整体透明度：保持文字对比度可判定 */
  background: var(--color-bg-sunken);
  color: var(--color-text-disabled);
  border-color: var(--color-border-subtle);
  box-shadow: none;
}

@media (pointer: coarse) {
  .btn--m,
  .btn--icon-only { min-height: 40px; }
}

/* --- 加载指示器 --- */
.btn__spinner {
  width: 1em;
  height: 1em;
  flex: none;
  border: 2px solid currentColor;
  border-top-color: transparent;
  border-radius: var(--radius-pill);
  animation: btn-spin var(--duration-complex) linear infinite;
}

@keyframes btn-spin {
  to {
    transform: rotate(360deg);
  }
}

@media (prefers-reduced-motion: reduce) {
  /* 低运动替代：不旋转，改为不透明度脉动（保留"正在进行"的反馈） */
  .btn__spinner {
    animation: none;
    border-top-color: currentColor;
    opacity: 0.55;
  }
}

.btn__label {
  white-space: nowrap;
}
</style>
