<script setup lang="ts">
import { onBeforeUnmount, ref, useId, watch } from 'vue'

import AppButton from './AppButton.vue'
import { DUR, EASE, gsap, motionSkipped } from '@/composables/motion'

const props = defineProps<{ open: boolean; title: string; drawer?: boolean; busy?: boolean }>()
const emit = defineEmits<{ close: [] }>()
const dialog = ref<HTMLDialogElement | null>(null)
const panel = ref<HTMLElement | null>(null)
const titleId = useId()
let trigger: HTMLElement | null = null
let tween: gsap.core.Timeline | undefined

function drawerOrigin(surface: HTMLElement): gsap.TweenVars | null {
  const row = trigger?.closest('tr, .board-card')
  if (!props.drawer || !row?.isConnected) return null
  const from = row.getBoundingClientRect()
  const to = surface.getBoundingClientRect()
  if (!from.width || !from.height || !to.width || !to.height) return null
  return {
    x: from.left - to.left,
    y: from.top - to.top,
    scaleX: from.width / to.width,
    scaleY: from.height / to.height,
    transformOrigin: 'top left',
  }
}

function close(): void {
  if (!props.busy) emit('close')
}

watch(() => [props.open, dialog.value] as const, ([open]) => {
  const element = dialog.value
  const surface = panel.value
  if (!element || !surface) return
  tween?.kill()
  if (open) {
    if (!element.open) {
      trigger = document.activeElement instanceof HTMLElement ? document.activeElement : null
      element.showModal()
    }
    gsap.set(surface, { clearProps: 'opacity,transform' })
    if (motionSkipped()) return
    const origin = drawerOrigin(surface)
    tween = gsap.timeline()
    tween.fromTo(surface, origin ? { ...origin, opacity: 0.25 } : props.drawer
      ? { x: 36, opacity: 0 }
      : { y: 12, scale: 0.94, opacity: 0 }, {
      x: 0,
      y: 0,
      scale: 1,
      opacity: 1,
      duration: origin ? 0.5 : DUR.overlayIn + (props.drawer ? 0.1 : 0.06),
      ease: props.drawer ? EASE.glide : EASE.reveal,
      clearProps: 'transform,transformOrigin,opacity',
    })
    return
  }
  if (!element.open) return
  const finish = () => {
    element.close()
    gsap.set(surface, { clearProps: 'transform,transformOrigin,opacity' })
    if (trigger?.isConnected) trigger.focus({ preventScroll: true })
    trigger = null
  }
  if (motionSkipped()) {
    finish()
    return
  }
  gsap.set(surface, { clearProps: 'transform,transformOrigin' })
  const origin = drawerOrigin(surface)
  tween = gsap.timeline({ onComplete: finish })
  tween.to(surface, {
    ...(origin ?? (props.drawer ? { x: 24 } : { scale: 0.94 })),
    opacity: 0,
    duration: origin ? 0.36 : DUR.overlayOut,
    ease: origin ? EASE.swap : EASE.exit,
  })
}, { flush: 'post', immediate: true })

onBeforeUnmount(() => tween?.kill())
</script>

<template>
  <dialog
    ref="dialog"
    class="app-sheet"
    :class="{ 'app-sheet--drawer': drawer }"
    :aria-labelledby="titleId"
    @cancel.prevent="close"
    @click.self="close"
  >
    <section ref="panel" class="app-sheet__panel m-surface">
      <header class="app-sheet__head">
        <h2 :id="titleId">{{ title }}</h2>
        <AppButton
          variant="ghost"
          icon="close"
          icon-only
          aria-label="关闭"
          :disabled="busy"
          @click="close"
        />
      </header>
      <div class="app-sheet__body"><slot /></div>
      <footer v-if="$slots.footer" class="app-sheet__footer"><slot name="footer" /></footer>
    </section>
  </dialog>
</template>

<style scoped>
.app-sheet {
  width: min(560px, calc(100% - 24px));
  max-width: none;
  max-height: none;
  padding: 0;
  overflow: visible;
  border: 0;
  background: transparent;
  color: var(--ink);
}

.app-sheet::backdrop { background: var(--overlay); }

@media (prefers-reduced-motion: no-preference) {
  .app-sheet[open]::backdrop { animation: app-sheet-backdrop 220ms ease-out; }
}

@keyframes app-sheet-backdrop { from { opacity: 0; } }

.app-sheet--drawer {
  margin: 12px 12px 12px auto;
  inset-inline-end: 0;
}

.app-sheet__panel {
  display: flex;
  flex-direction: column;
  max-height: calc(100dvh - 24px);
  overflow: hidden;
  border-radius: var(--r-xl);
  box-shadow: var(--edge), var(--e3);
}

.app-sheet--drawer .app-sheet__panel { height: calc(100dvh - 24px); }

.app-sheet__head,
.app-sheet__footer {
  display: flex;
  gap: 8px;
  flex: none;
  align-items: center;
  padding: 14px 20px;
}

.app-sheet__head {
  justify-content: space-between;
  border-bottom: 1px solid var(--line);
}

.app-sheet__head h2 { margin: 0; font-size: 18px; }
.app-sheet__body { overflow: auto; padding: 20px; }

.app-sheet__footer {
  justify-content: flex-end;
  border-top: 1px solid var(--line);
}
</style>
