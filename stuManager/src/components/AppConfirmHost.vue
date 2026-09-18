<script setup lang="ts">
/**
 * 全局确认弹窗宿主。
 *
 * 使用原生 `<dialog>` + `showModal()`：焦点陷阱、Esc 关闭、顶层渲染与背景隔离
 * 全部由浏览器提供，不自绘遮罩、不手写焦点循环 —— 这是"系统能力优先"的直接应用。
 *
 * 键盘与焦点：
 *   - 打开时焦点默认落在**取消**（破坏性最小的动作），避免误触删除；
 *   - Esc 视为取消（`cancel` 事件被拦截后统一走 resolve(false)）；
 *   - 关闭后焦点由浏览器交还到打开它的元素。
 */
import { nextTick, ref, watch, type ComponentPublicInstance } from 'vue'

import AppButton from './AppButton.vue'
import { useConfirm } from '@/composables/useConfirm'

const confirm = useConfirm()
const dialogRef = ref<HTMLDialogElement | null>(null)
const cancelRef = ref<ComponentPublicInstance | null>(null)

watch(
  () => confirm.state.value,
  async (state) => {
    const dialog = dialogRef.value
    if (!dialog) return
    if (state) {
      if (!dialog.open) dialog.showModal()
      await nextTick()
      const cancelEl = cancelRef.value?.$el as HTMLElement | undefined
      cancelEl?.focus()
    } else if (dialog.open) {
      dialog.close()
    }
  },
  { flush: 'post' },
)

/** Esc：原生行为会直接关闭，这里拦下并交给状态机统一结算。 */
function onCancel(event: Event): void {
  event.preventDefault()
  confirm.resolve(false)
}

/** 点击遮罩（事件目标就是 dialog 本身）视为取消。 */
function onClick(event: MouseEvent): void {
  if (event.target === dialogRef.value) confirm.resolve(false)
}

/** 兜底：任何原因导致 dialog 关闭而状态未结算时，按取消处理，避免 Promise 悬挂。 */
function onClose(): void {
  if (confirm.state.value) confirm.resolve(false)
}
</script>

<template>
  <dialog
    ref="dialogRef"
    class="confirm"
    aria-labelledby="confirm-title"
    :aria-describedby="confirm.state.value ? 'confirm-message' : undefined"
    @cancel="onCancel"
    @click="onClick"
    @close="onClose"
  >
    <template v-if="confirm.state.value">
      <h2 id="confirm-title" class="confirm__title">{{ confirm.state.value.title }}</h2>
      <p id="confirm-message" class="confirm__message">{{ confirm.state.value.message }}</p>
      <div class="confirm__actions">
        <AppButton ref="cancelRef" half @click="confirm.resolve(false)">
          {{ confirm.state.value.cancelText }}
        </AppButton>
        <AppButton
          half
          :variant="confirm.state.value.tone === 'danger' ? 'danger' : 'primary'"
          @click="confirm.resolve(true)"
        >
          {{ confirm.state.value.confirmText }}
        </AppButton>
      </div>
    </template>
  </dialog>
</template>

<style scoped>
.confirm {
  width: min(92vw, 26rem);
  padding: var(--space-5);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-3);
}

.confirm::backdrop {
  background: var(--color-bg-overlay);
}

.confirm__title {
  margin: 0;
  font-size: var(--font-size-l);
  font-weight: var(--font-weight-semibold);
  line-height: var(--line-height-tight);
}

.confirm__message {
  margin: var(--space-2) 0 0;
  font-size: var(--font-size-m);
  color: var(--color-text-secondary);
  line-height: var(--line-height-normal);
  overflow-wrap: anywhere;
}

.confirm__actions {
  display: flex;
  gap: var(--space-2);
  margin-top: var(--space-5);
}
</style>
