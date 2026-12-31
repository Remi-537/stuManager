<script setup lang="ts">
import { computed, ref, watch } from 'vue'

import AiChatIcon from '@/components/ai/AiChatIcon.vue'
import { renderReasoningMarkdown } from '@/utils/markdown'

const props = defineProps<{
  text: string
  status?: 'waiting' | 'running' | 'done' | 'error' | 'stopped'
  durationMs: number
  hasSteps: boolean
}>()

const labels = {
  waiting: '深度思考已开启',
  running: '正在深度思考',
  done: '已深度思考',
  error: '思考中断',
  stopped: '已停止思考',
}

const open = ref(true)
const elapsedMs = ref(0)
const html = computed(() => props.text.trim() ? renderReasoningMarkdown(props.text) : '')
const expandable = computed(() => Boolean(props.status && (html.value || props.hasSteps)))
const duration = computed(() => props.durationMs + (props.status === 'running' ? elapsedMs.value : 0))

watch(() => props.status, (status, _previous, cleanup) => {
  if (status !== 'running') return
  const start = performance.now()
  elapsedMs.value = 0
  const timer = window.setInterval(() => { elapsedMs.value = performance.now() - start }, 200)
  cleanup(() => window.clearInterval(timer))
}, { immediate: true })

function updateOpen(event: Event): void {
  if (event.target === event.currentTarget && event.target instanceof HTMLDetailsElement) {
    open.value = event.target.open
  }
}
</script>

<template>
  <component :is="expandable ? 'details' : 'div'" class="reasoning" :open="expandable ? open : undefined" @toggle="updateOpen">
    <component v-if="status" :is="expandable ? 'summary' : 'div'" class="reasoning__title">
      <AiChatIcon name="think" class="reasoning__icon" />
      <span :class="{ 'reasoning__active': status === 'waiting' || status === 'running' }">{{ labels[status] }}</span>
      <span v-if="duration > 0" class="reasoning__duration">用时 {{ (duration / 1000).toFixed(1) }} 秒</span>
      <AiChatIcon v-if="expandable" name="chevron" class="reasoning__chevron" />
    </component>
    <div v-if="html" class="reasoning__body">
      <div class="md" v-html="html" />
      <span v-if="status === 'running'" class="reasoning__cursor" aria-hidden="true" />
    </div>
    <div v-if="hasSteps" class="reasoning__steps" :class="{ 'reasoning__steps--nested': status }">
      <slot />
    </div>
  </component>
</template>

<style scoped>
.reasoning { color: var(--dsw-alias-label-secondary); margin-bottom: 10px; }
.reasoning__title { display: flex; align-items: center; gap: 6px; min-height: 34px; width: fit-content; font: var(--dsw-font-markdown-base); }
summary.reasoning__title { list-style: none; cursor: pointer; transition: color .18s ease; }
summary:hover { color: var(--dsw-alias-label-primary); }
summary::-webkit-details-marker { display: none; }
.reasoning__icon { flex: none; color: var(--dsw-alias-brand-primary); }
.reasoning__duration { padding-inline-start: 3px; font-size: .75rem; font-variant-numeric: tabular-nums; }
.reasoning__steps--nested { margin-block-start: 8px; margin-inline-start: 16px; }
.reasoning__chevron { flex: none; transform: rotate(-90deg); transition: transform .18s ease; }
[open] > .reasoning__title .reasoning__chevron { transform: rotate(0); }
.reasoning__body {
  position: relative;
  margin: 2px 0 4px 7px;
  padding: 4px 0 4px 14px;
  border-inline-start: 1px solid var(--dsw-alias-label-dimmed);
  overflow-wrap: anywhere;
}
.reasoning__body .md { font: var(--dsw-font-markdown-small); }
.reasoning__body :deep(.md > :first-child) { margin-block-start: 0; }
.reasoning__body :deep(.md > :last-child) { margin-block-end: 0; }
.reasoning__cursor {
  position: absolute;
  inset: 12px auto auto -3px;
  inline-size: 5px;
  block-size: 5px;
  border-radius: 50%;
  background: var(--dsw-alias-brand-primary);
  animation: pulse 1s ease-in-out infinite alternate;
}
.reasoning__active {
  color: transparent;
  background: linear-gradient(90deg, var(--dsw-alias-label-secondary) 40%, var(--dsw-alias-label-caption) 50%, var(--dsw-alias-label-secondary) 60%) 100% 0 / 300% 100%;
  background-clip: text;
  animation: shimmer 2s ease-out infinite;
}
@keyframes pulse { to { opacity: .52; } }
@keyframes shimmer { to { background-position: 0 0; } }
@media (prefers-reduced-motion: reduce) {
  .reasoning__cursor, .reasoning__active { animation: none; }
  .reasoning__active { color: inherit; background: none; }
  .reasoning__chevron { transition: none; }
}
</style>
