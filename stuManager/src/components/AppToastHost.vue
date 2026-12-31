<script setup lang="ts">
/**
 * 全局消息提示宿主（挂载在 App.vue，全应用唯一实例）。
 *
 * 读屏播报策略（诚实说明其边界）：
 *   - 容器为 `aria-live="polite"`，成功/信息/警告由容器播报；
 *   - 错误项自身带 `role="alert"`（隐式 assertive），插入时立即播报；
 *   - 部分读屏与浏览器组合可能把 alert 也按容器的 polite 处理，
 *     这是已知限制，故关键错误同时会在**页面分区内联展示**（AppErrorState），
 *     不依赖 Toast 作为唯一告知手段。
 *
 * 交互：每个提示有关闭按钮（键盘可达），鼠标悬停不暂停计时（保持实现简单、
 * 行为可预测；错误停留 6s 已足够阅读）。
 */
import AppButton from './AppButton.vue'
import AppIcon from './AppIcon.vue'
import { EASE, gsap, motionSkipped } from '@/composables/motion'
import { useToast, type ToastKind } from '@/composables/useToast'

const toast = useToast()

const ICONS: Record<ToastKind, 'check' | 'warning' | 'info' | 'disc'> = {
  success: 'check',
  info: 'info',
  warning: 'warning',
  error: 'disc',
}

function enter(element: Element, done: () => void): void {
  if (motionSkipped()) { done(); return }
  gsap.fromTo(element, { opacity: 0, y: 16, scale: 0.9 }, {
    opacity: 1, y: 0, scale: 1, duration: 0.5, ease: EASE.settle,
    clearProps: 'opacity,transform', onComplete: done,
  })
}

function leave(element: Element, done: () => void): void {
  gsap.killTweensOf(element)
  if (motionSkipped()) { done(); return }
  gsap.to(element, { opacity: 0, y: 8, scale: 0.96, duration: 0.2, ease: EASE.exit, onComplete: done })
}
</script>

<template>
  <div class="toast-host" aria-live="polite">
    <TransitionGroup :css="false" tag="ul" class="toast-host__list" @enter="enter" @leave="leave">
      <li
        v-for="item in toast.items.value"
        :key="item.id"
        class="toast"
        :class="`toast--${item.kind}`"
        :role="item.kind === 'error' ? 'alert' : 'status'"
      >
        <span class="toast__icon" aria-hidden="true">
          <svg class="toast__countdown" viewBox="0 0 22 22" :style="{ animationDuration: item.durationMs + 'ms' }">
            <circle cx="11" cy="11" r="9" pathLength="100" />
          </svg>
          <AppIcon :name="ICONS[item.kind]" :size="18" />
        </span>
        <p class="toast__message">{{ item.message }}</p>
        <AppButton
          variant="ghost"
          size="s"
          icon-only
          icon="close"
          aria-label="关闭提示"
          @click="toast.dismiss(item.id)"
        />
      </li>
    </TransitionGroup>
  </div>
</template>

<style scoped>
.toast-host {
  position: fixed;
  top: var(--space-4);
  left: 50%;
  transform: translateX(-50%);
  z-index: var(--z-toast);
  display: flex;
  justify-content: center;
  width: min(92vw, 30rem);
  /* 容器不拦截点击，只有提示自身可交互 */
  pointer-events: none;
}

.toast-host__list {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  width: 100%;
  margin: 0;
  padding: 0;
  list-style: none;
}

.toast {
  display: flex;
  align-items: flex-start;
  gap: var(--space-2);
  padding: var(--space-3);
  pointer-events: auto;
  background: var(--float-bg);
  border: 1px solid var(--color-border-subtle);
  border-left: 3px solid var(--color-info-text);
  border-radius: var(--r-lg);
  box-shadow: var(--e3), var(--float-inset);
  backdrop-filter: blur(28px);
}

.toast--success {
  border-left-color: var(--color-success);
}

.toast--warning {
  border-left-color: var(--color-warning);
}

.toast--error {
  border-left-color: var(--color-danger);
}

.toast__icon {
  position: relative;
  display: flex;
  margin-top: 2px;
  color: var(--color-info-text);
}

.toast__countdown {
  position: absolute;
  inset: -3px;
  width: 24px;
  height: 24px;
  rotate: -90deg;
  fill: none;
  stroke: currentColor;
  stroke-width: 1;
  stroke-dasharray: 100;
  opacity: .45;
  animation: toast-countdown linear forwards;
}

@keyframes toast-countdown { to { stroke-dashoffset: 100; } }
@media (prefers-reduced-motion: reduce) { .toast__countdown { animation: none; } }

.toast--success .toast__icon {
  color: var(--color-success-text);
}

.toast--warning .toast__icon {
  color: var(--color-warning-text);
}

.toast--error .toast__icon {
  color: var(--color-danger-text);
}

.toast__message {
  flex: 1 1 auto;
  margin: 0;
  font-size: var(--font-size-m);
  line-height: var(--line-height-normal);
  color: var(--color-text-primary);
  overflow-wrap: anywhere;
}

</style>
