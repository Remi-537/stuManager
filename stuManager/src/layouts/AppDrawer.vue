<script setup lang="ts">
/**
 * 窄屏导航抽屉（<1024px）。
 *
 * 使用原生 `<dialog>` + `showModal()`：
 *   - 焦点陷阱、Esc 关闭、顶层渲染、背景不可交互 —— 全部来自浏览器默认能力；
 *   - 关闭后焦点由浏览器交还给触发元素（汉堡按钮）；
 *   - 点击遮罩（事件目标为 dialog 自身）关闭。
 *
 * 视觉上通过 CSS 把 dialog 定位到左侧并占满高度，形成抽屉形态；
 * 不因此丢失原生行为（这是"系统能力优先"的落点）。
 */
import { nextTick, ref, watch } from 'vue'

import AppSidebar from './AppSidebar.vue'

const props = defineProps<{ open: boolean }>()

const emit = defineEmits<{ close: [] }>()

const dialogRef = ref<HTMLDialogElement | null>(null)

watch(
  () => props.open,
  async (open) => {
    const dialog = dialogRef.value
    if (!dialog) return
    if (open) {
      if (!dialog.open) dialog.showModal()
      await nextTick()
      // 焦点送到第一个可聚焦的导航项，键盘用户可直接开始浏览
      dialog.querySelector<HTMLElement>('a, button')?.focus()
    } else if (dialog.open) {
      dialog.close()
    }
  },
  { flush: 'post' },
)

/** Esc：原生会直接关闭，这里拦下并同步状态，保证 store 与 DOM 一致。 */
function onCancel(event: Event): void {
  event.preventDefault()
  emit('close')
}

function onClick(event: MouseEvent): void {
  if (event.target === dialogRef.value) emit('close')
}

/** 兜底：任何原因导致的关闭都同步回状态机。 */
function onClose(): void {
  if (props.open) emit('close')
}
</script>

<template>
  <dialog
    ref="dialogRef"
    class="drawer"
    aria-label="主导航"
    @cancel="onCancel"
    @click="onClick"
    @close="onClose"
  >
    <div class="drawer__panel">
      <AppSidebar :collapsed="false" @navigate="emit('close')" />
    </div>
  </dialog>
</template>

<style scoped>
.drawer {
  /* 重置 dialog 默认居中与尺寸，改为贴左侧满高 */
  position: fixed;
  inset: 0 auto 0 0;
  width: min(84vw, var(--sidebar-width-expanded));
  max-width: none;
  max-height: none;
  height: 100dvh;
  margin: 0;
  padding: 0;
  border: none;
  border-radius: 0;
  background: transparent;
  overflow: hidden;
}

.drawer::backdrop {
  background: var(--color-bg-overlay);
}

.drawer__panel {
  height: 100%;
  display: flex;
  box-shadow: var(--elevation-3);
}

/* 抽屉内的侧栏不再有"收起"形态，始终展开 */
.drawer__panel :deep(.sidebar) {
  width: var(--sidebar-width-expanded);
  border-right: none;
}

/* 进场：短距离位移。低运动下位移归零，仅保留不透明度变化 */
@media (prefers-reduced-motion: no-preference) {
  .drawer[open] {
    animation: drawer-in var(--duration-move) var(--curve-decelerate);
  }

  .drawer[open]::backdrop {
    animation: drawer-backdrop-in var(--duration-move) var(--curve-decelerate);
  }
}

@keyframes drawer-in {
  from {
    transform: translateX(calc(-1 * var(--distance-l) * 2));
    opacity: 0;
  }
  to {
    transform: translateX(0);
    opacity: 1;
  }
}

@keyframes drawer-backdrop-in {
  from {
    opacity: 0;
  }
  to {
    opacity: 1;
  }
}
</style>
