<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import AppIcon from './AppIcon.vue'

withDefaults(defineProps<{ label?: string }>(), { label: '更多操作' })
const menu = ref<HTMLDetailsElement | null>(null)
const trigger = ref<HTMLElement | null>(null)

function onPointerDown(event: PointerEvent): void {
  if (menu.value?.open && !menu.value.contains(event.target as Node)) menu.value.open = false
}
onMounted(() => document.addEventListener('pointerdown', onPointerDown))
onBeforeUnmount(() => document.removeEventListener('pointerdown', onPointerDown))

function onClick(event: MouseEvent): void {
  if ((event.target as HTMLElement).closest('button, a')) menu.value?.removeAttribute('open')
}
function onEscape(event: KeyboardEvent): void {
  if (!menu.value?.open) return
  event.preventDefault()
  event.stopPropagation()
  menu.value.open = false
  trigger.value?.focus()
}
function onFocusOut(event: FocusEvent): void {
  if (event.relatedTarget && !menu.value?.contains(event.relatedTarget as Node)) menu.value?.removeAttribute('open')
}
</script>

<template>
  <details ref="menu" class="action-menu" @click="onClick" @keydown.esc="onEscape" @focusout="onFocusOut">
    <summary ref="trigger" class="action-menu__trigger"><span>{{ label }}</span><AppIcon name="chevronDown" :size="16" /></summary>
    <div class="action-menu__panel" role="group" :aria-label="label"><slot /></div>
  </details>
</template>

<style scoped>
.action-menu { position:relative; display:inline-block; }
.action-menu__trigger { display:flex; align-items:center; justify-content:center; gap:var(--space-2); min-height:2.5rem; padding:var(--space-2) var(--space-3); color:var(--color-text-primary); border:1px solid var(--color-border-control); border-radius:var(--radius-m); cursor:pointer; list-style:none; }
.action-menu__trigger::-webkit-details-marker { display:none; }
.action-menu__trigger:hover, .action-menu[open] .action-menu__trigger { background:var(--color-bg-hover); border-color:var(--color-accent-border); }
.action-menu__trigger:focus-visible { outline:var(--focus-ring-width) solid var(--color-border-focus); outline-offset:var(--focus-ring-offset); }
.action-menu__panel { position:absolute; z-index:var(--z-dropdown); top:calc(100% + var(--space-2)); right:0; display:flex; flex-direction:column; gap:var(--space-1); min-width:11rem; max-width:min(21rem,calc(100vw - 2rem)); padding:var(--space-2); background:var(--color-bg-surface); border:1px solid var(--color-border-subtle); border-radius:var(--radius-l); box-shadow:var(--elevation-3); }
.action-menu__panel :deep(.btn) { justify-content:flex-start; width:100%; white-space:nowrap; }
@media(max-width:500px) { .action-menu__panel { right:0; } }
</style>
