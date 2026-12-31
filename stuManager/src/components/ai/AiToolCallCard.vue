<script setup lang="ts">
import { computed } from 'vue'

import AiBusinessResultCard from '@/components/ai/AiBusinessResultCard.vue'
import { useToast } from '@/composables/useToast'
import type { AiBusinessResult } from '@/api/endpoints/ai'

const props = defineProps<{
  name: string
  label: string
  status: 'running' | 'done' | 'error' | 'stopped'
  summary?: string
  durationMs?: number
  args?: unknown
  result?: unknown
  business?: AiBusinessResult
}>()
const toast = useToast()
const title = computed(() => ({
  running: `正在调用：${props.label}`,
  done: props.label.startsWith('查询') ? `已${props.label}` : `${props.label}完成`,
  error: `${props.label}失败`,
  stopped: `${props.label}已停止`,
})[props.status])
const output = computed(() => props.result ?? props.business?.result ?? props.summary)
const json = (value: unknown): string => typeof value === 'string' ? value : JSON.stringify(value, null, 2) ?? ''

async function copy(): Promise<void> {
  try {
    await navigator.clipboard.writeText(JSON.stringify({
      name: props.name, arguments: props.args, result: output.value,
    }, null, 2))
    toast.info('已复制工具详情')
  } catch {
    toast.error('复制失败')
  }
}
</script>

<template>
  <details class="tool" :class="`tool--${status}`">
    <summary>
      <span class="tool__status" aria-hidden="true">{{ status === 'done' ? '✓' : status === 'error' ? '×' : status === 'stopped' ? '–' : '' }}</span>
      <span class="tool__title">{{ title }}</span>
      <span v-if="durationMs !== undefined" class="tool__duration">{{ durationMs < 1000 ? durationMs + ' ms' : (durationMs / 1000).toFixed(1) + ' 秒' }}</span>
      <span class="tool__chevron" aria-hidden="true">⌄</span>
    </summary>
    <div class="tool__body">
      <header>
        <code>{{ name }}</code>
        <button type="button" @click="copy">复制</button>
      </header>
      <template v-if="args !== undefined">
        <span class="tool__label">入参</span>
        <pre>{{ json(args) }}</pre>
      </template>
      <AiBusinessResultCard v-if="business" :item="business" />
      <template v-if="output !== undefined && output !== ''">
        <span class="tool__label">结果</span>
        <pre>{{ json(output) }}</pre>
      </template>
    </div>
  </details>
</template>

<style scoped>
.tool { border: 1px solid var(--chat-line); background: var(--chat-surface); border-radius: 12px; margin: 7px 0; color: var(--chat-muted); font-size: .8125rem; }
summary { display: flex; align-items: center; gap: 8px; padding: 8px 11px; list-style: none; cursor: pointer; }
summary::-webkit-details-marker { display: none; }
.tool__status { display: grid; place-items: center; flex: 0 0 16px; width: 16px; height: 16px; font-weight: 700; border-radius: 50%; background: var(--chat-soft); }
.tool--running .tool__status { background: transparent; border: 2px solid var(--chat-line); border-top-color: var(--chat-accent); animation: spin .8s linear infinite; }
.tool--done .tool__status { color: var(--color-success-text, #087a52); }
.tool--error .tool__status { color: var(--color-danger-text, #b42318); }
.tool__title { flex: 1; color: var(--chat-ink); overflow-wrap: anywhere; }
.tool__duration, .tool__label { font-size: .75rem; }
.tool__chevron { transition: transform .2s ease; }
[open] .tool__chevron { transform: rotate(180deg); }
.tool__body { padding: 10px 12px; border-top: 1px solid var(--chat-line); }
[open] .tool__body { animation: reveal .18s ease-out; }
header { display: flex; justify-content: space-between; align-items: center; gap: 6px; margin-bottom: 6px; overflow-wrap: anywhere; }
header button { border: 0; border-radius: 5px; padding: 3px 7px; background: var(--chat-soft); cursor: pointer; color: inherit; flex: none; }
pre { max-height: 220px; overflow: auto; white-space: pre-wrap; overflow-wrap: anywhere; background: var(--chat-soft); color: var(--chat-ink); border-radius: 8px; margin: 4px 0 8px; padding: 9px; font-family: var(--font-family-mono, monospace); }
@keyframes spin { to { transform: rotate(360deg); } }
@keyframes reveal { from { opacity: 0; transform: translateY(-3px); } }
@media (prefers-reduced-motion: reduce) { .tool--running .tool__status, [open] .tool__body { animation: none; } }
</style>
