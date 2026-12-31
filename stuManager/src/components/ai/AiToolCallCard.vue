<script setup lang="ts">
import { computed } from 'vue'

import AiBusinessResultCard from '@/components/ai/AiBusinessResultCard.vue'
import AiChatIcon from '@/components/ai/AiChatIcon.vue'
import { useToast } from '@/composables/useToast'
import type { AiBusinessResult, AiWebSearchSource } from '@/api/endpoints/ai'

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
const emit = defineEmits<{ sources: [items: AiWebSearchSource[]] }>()
const toast = useToast()
const title = computed(() => ({
  running: `正在调用：${props.label}`,
  done: props.label.startsWith('查询') ? `已${props.label}` : `${props.label}完成`,
  error: `${props.label}失败`,
  stopped: `${props.label}已停止`,
})[props.status])
const output = computed(() => props.result ?? props.business?.result ?? props.summary)
const webSources = computed<AiWebSearchSource[]>(() => {
  if (props.name !== 'web_search' || !props.result || typeof props.result !== 'object') return []
  const results = (props.result as Record<string, unknown>).results
  if (!Array.isArray(results)) return []
  return results.filter((item): item is AiWebSearchSource => {
    if (!item || typeof item !== 'object') return false
    const { title, url, snippet } = item as Record<string, unknown>
    return typeof title === 'string' && typeof snippet === 'string'
      && typeof url === 'string' && /^https?:\/\//i.test(url)
  })
})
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
  <button v-if="webSources.length" type="button" class="tool tool__search-row" @click="emit('sources', webSources)">
    <AiChatIcon name="tool" />
    <span>搜索到 {{ webSources.length }} 篇网页</span>
    <AiChatIcon name="chevron" />
  </button>
  <details v-else class="tool" :class="`tool--${status}`">
    <summary>
      <span v-if="status === 'running'" class="tool__status" aria-hidden="true"></span>
      <AiChatIcon v-else :name="status === 'error' ? 'failure' : 'tool'" />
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
.tool { color: var(--dsw-alias-label-secondary); font: var(--dsw-font-markdown-small); }
summary { display: flex; align-items: center; width: fit-content; max-width: 100%; min-height: 34px; gap: 6px; padding: 0 8px 0 0; list-style: none; cursor: pointer; border-radius: 100px; }
summary:hover { background: var(--dsw-alias-interactive-bg-hover); }
.tool__search-row { display: flex; align-items: center; gap: 6px; min-height: 34px; padding: 0 8px 0 0; border: 0; background: transparent; border-radius: 100px; }
.tool__search-row:hover { background: var(--dsw-alias-interactive-bg-hover); }
summary::-webkit-details-marker { display: none; }
.tool__status { flex: 0 0 14px; width: 14px; height: 14px; border-radius: 50%; }
.tool--running .tool__status { background: transparent; border: 2px solid var(--chat-line); border-top-color: var(--chat-accent); animation: spin .8s linear infinite; }
.tool__title { overflow-wrap: anywhere; }
.tool__duration, .tool__label { font-size: .75rem; }
.tool__chevron { transition: transform .2s ease; }
[open] .tool__chevron { transform: rotate(180deg); }
.tool__body { padding: 5px 0 5px 22px; margin: 0 0 6px 7px; border-left: 1px solid var(--dsw-alias-label-dimmed); }
[open] .tool__body { animation: reveal .18s ease-out; }
header { display: flex; justify-content: space-between; align-items: center; gap: 6px; margin-bottom: 6px; overflow-wrap: anywhere; }
header button { border: 0; border-radius: 5px; padding: 3px 7px; background: var(--chat-soft); cursor: pointer; color: inherit; flex: none; }
pre { max-height: 220px; overflow: auto; white-space: pre-wrap; overflow-wrap: anywhere; background: var(--chat-soft); color: var(--chat-ink); border-radius: 8px; margin: 4px 0 8px; padding: 9px; font-family: var(--font-family-mono, monospace); }
@keyframes spin { to { transform: rotate(360deg); } }
@keyframes reveal { from { opacity: 0; transform: translateY(-3px); } }
@media (prefers-reduced-motion: reduce) { .tool--running .tool__status, [open] .tool__body { animation: none; } }
</style>
