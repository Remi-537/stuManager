<script setup lang="ts">
/** 聊天与审核截图共用全屏灯箱，兼容浏览器本地图片和已授权远程图片。 */
import { nextTick, onBeforeUnmount, ref } from 'vue'

const source = ref('')
const portalTarget = ref<HTMLElement | string>('body')
let localUrl: string | null = null
const name = ref('')
const zoom = ref(1)
const failed = ref(false)
const closeButton = ref<HTMLButtonElement | null>(null)
const root = ref<HTMLElement | null>(null)
let previousFocus: HTMLElement | null = null
let previousOverflow = ''
let background: Array<{ element: HTMLElement; inert: boolean }> = []

function changeZoom(delta: number): void {
  zoom.value = Math.min(4, Math.max(0.25, zoom.value + delta))
}

function onKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape') {
    event.preventDefault()
    event.stopImmediatePropagation()
    close()
  } else if (event.key === 'Tab') {
    const buttons = Array.from(root.value?.querySelectorAll<HTMLButtonElement>('button:not(:disabled)') ?? [])
    if (!buttons.length) return
    const index = buttons.indexOf(document.activeElement as HTMLButtonElement)
    event.preventDefault()
    buttons[(index + (event.shiftKey ? -1 : 1) + buttons.length) % buttons.length]?.focus()
  }
}

async function openImage(url: string, fileName: string, local = false): Promise<void> {
  close()
  portalTarget.value = Array.from(document.querySelectorAll<HTMLDialogElement>('dialog[open]')).at(-1) ?? 'body'
  if (local) localUrl = url
  previousFocus = document.activeElement instanceof HTMLElement ? document.activeElement : null
  previousOverflow = document.body.style.overflow
  document.body.style.overflow = 'hidden'
  source.value = url
  const current = source.value
  name.value = fileName
  zoom.value = 1
  failed.value = false
  document.addEventListener('keydown', onKeydown, true)
  await nextTick()
  if (source.value !== current) return
  // 灯箱挂在当前原生审核弹窗内部，避免被浏览器顶层弹窗遮挡。
  let branch: HTMLElement | null = root.value
  while (branch?.parentElement) {
    for (const element of Array.from(branch.parentElement.children)) {
      if (element instanceof HTMLElement && element !== branch) background.push({ element, inert: element.inert })
    }
    if (branch.parentElement === document.body) break
    branch = branch.parentElement
  }
  background.forEach(({ element }) => { element.inert = true })
  closeButton.value?.focus()
}

function close(): void {
  if (!source.value) return
  if (localUrl) URL.revokeObjectURL(localUrl)
  localUrl = null
  source.value = ''
  document.removeEventListener('keydown', onKeydown, true)
  document.body.style.overflow = previousOverflow
  background.forEach(({ element, inert }) => { element.inert = inert })
  background = []
  if (previousFocus?.isConnected) previousFocus.focus({ preventScroll: true })
  previousFocus = null
}

function openLocal(file: File): Promise<void> {
  return openImage(URL.createObjectURL(file), file.name, true)
}

function openUrl(url: string, fileName: string): Promise<void> {
  return openImage(url, fileName)
}

onBeforeUnmount(close)
defineExpose({ openLocal, openUrl, close })
</script>

<template>
  <Teleport :to="portalTarget">
    <section v-if="source" ref="root" class="image-lightbox" role="dialog" aria-modal="true" :aria-label="`图片预览 ${name}`">
      <header class="image-lightbox__head">
        <span class="image-lightbox__name">{{ name }}</span>
        <button ref="closeButton" type="button" aria-label="关闭图片预览" @click="close">×</button>
      </header>
      <div class="image-lightbox__stage" @click.self="close" @wheel.prevent="changeZoom($event.deltaY < 0 ? 0.25 : -0.25)">
        <p v-if="failed" role="alert">图片无法显示，请检查文件格式或是否损坏。</p>
        <img v-else :src="source" :alt="name" :style="{ transform: `scale(${zoom})` }" @error="failed = true" />
      </div>
      <nav class="image-lightbox__tools" aria-label="图片缩放">
        <button type="button" aria-label="缩小图片" :disabled="failed || zoom <= 0.25" @click="changeZoom(-0.25)">−</button>
        <button type="button" aria-label="重置图片缩放" :disabled="failed" @click="zoom = 1">{{ Math.round(zoom * 100) }}%</button>
        <button type="button" aria-label="放大图片" :disabled="failed || zoom >= 4" @click="changeZoom(0.25)">＋</button>
      </nav>
    </section>
  </Teleport>
</template>

<style scoped>
.image-lightbox {
  position: fixed;
  inset: 0;
  z-index: calc(var(--z-toast) + 1);
  display: flex;
  flex-direction: column;
  background: rgba(0, 0, 0, .9);
  color: #f4f5f4;
}
.image-lightbox__head { display: flex; align-items: center; justify-content: space-between; gap: var(--space-3); padding: var(--space-3) var(--space-4); flex: none; }
.image-lightbox__name { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: var(--font-size-s); }
.image-lightbox button { min-width: 2.75rem; min-height: 2.75rem; border: 0; border-radius: var(--radius-pill); background: rgba(255, 255, 255, .12); color: inherit; font: inherit; cursor: pointer; }
.image-lightbox button:disabled { opacity: .4; cursor: not-allowed; }
.image-lightbox button:focus-visible { outline: var(--focus-ring-width) solid var(--color-brand); outline-offset: var(--focus-ring-offset); }
.image-lightbox__head button { font-size: 1.5rem; flex: none; }
.image-lightbox__stage { display: flex; align-items: center; justify-content: center; flex: 1; min-height: 0; overflow: auto; padding: var(--space-4); }
.image-lightbox__stage img { display: block; max-width: 100%; max-height: 100%; object-fit: contain; flex: none; }
.image-lightbox__tools { display: flex; justify-content: center; gap: var(--space-3); padding: var(--space-3) var(--space-4) max(var(--space-4), env(safe-area-inset-bottom)); flex: none; }
</style>
