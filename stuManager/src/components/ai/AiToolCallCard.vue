<script setup lang="ts">
import { computed } from 'vue'

import AiBusinessResultCard from '@/components/ai/AiBusinessResultCard.vue'
import AiChatIcon from '@/components/ai/AiChatIcon.vue'
import type { AiBusinessResult, AiWebSearchSource } from '@/api/endpoints/ai'

const props = defineProps<{
  name: string
  label: string
  status: 'running' | 'done' | 'error' | 'stopped'
  summary?: string
  durationMs?: number
  result?: unknown
  business?: AiBusinessResult
}>()
const emit = defineEmits<{ sources: [items: AiWebSearchSource[]] }>()
const title = computed(() => ({
  running: `正在调用：${props.label}`,
  done: props.label.startsWith('查询') ? `已${props.label}` : `${props.label}完成`,
  error: `${props.label}失败`,
  stopped: `${props.label}已停止`,
})[props.status])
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
const failureReason = computed(() => {
  if (props.status !== 'error') return ''
  const result = props.business?.result ?? props.result
  const message = result && typeof result === 'object' ? (result as Record<string, unknown>).message : undefined
  return (typeof message === 'string' && message.trim()) || props.summary?.trim() || '工具暂时不可用，请稍后再试'
})
const expandable = computed(() => props.status !== 'running' && !webSources.value.length
  && Boolean(failureReason.value || props.business || props.summary?.trim()))

function openSources(): void {
  if (webSources.value.length) emit('sources', webSources.value)
}
</script>

<template>
  <component :is="expandable ? 'details' : 'div'" class="tool" :class="`tool--${status}`">
    <component
      :is="expandable ? 'summary' : webSources.length ? 'button' : 'div'"
      class="tool__row"
      :class="{ 'tool__row--interactive': expandable || webSources.length }"
      :type="webSources.length ? 'button' : undefined"
      @click="openSources"
    >
      <span v-if="status === 'running'" class="tool__status" aria-hidden="true" />
      <AiChatIcon v-else :name="status === 'error' ? 'failure' : 'tool'" class="tool__marker" />
      <span class="tool__title">{{ webSources.length ? `搜索到 ${webSources.length} 篇网页` : title }}</span>
      <span v-if="durationMs !== undefined" class="tool__duration">{{ durationMs < 1000 ? durationMs + ' ms' : (durationMs / 1000).toFixed(1) + ' 秒' }}</span>
      <span v-if="expandable || webSources.length" class="tool__arrow" aria-hidden="true">
        <AiChatIcon name="chevron" class="tool__chevron" />
      </span>
    </component>
    <div v-if="expandable" class="tool__body">
      <div v-if="failureReason" class="tool__error">
        <strong>失败原因</strong>
        <p>{{ failureReason }}</p>
      </div>
      <AiBusinessResultCard v-else-if="business" :item="business" />
      <p v-else>{{ summary }}</p>
    </div>
  </component>
</template>

<style scoped>
.tool { color: var(--dsw-alias-label-secondary); font: var(--dsw-font-markdown-small); }
.tool__row {
  display: flex;
  align-items: center;
  width: fit-content;
  max-width: 100%;
  min-height: 36px;
  gap: 8px;
  padding: 0 4px;
  border: 0;
  list-style: none;
  border-radius: 100px;
  background: transparent;
  color: inherit;
  font: inherit;
}
.tool__row--interactive { cursor: pointer; }
.tool__row--interactive:is(:hover, :focus-visible) { background: var(--dsw-alias-interactive-bg-hover); }
summary::-webkit-details-marker { display: none; }
.tool__status { flex: 0 0 14px; width: 14px; height: 14px; border-radius: 50%; }
.tool--running .tool__status { background: transparent; border: 2px solid var(--chat-line); border-top-color: var(--chat-accent); animation: spin .8s linear infinite; }
.tool__title { overflow-wrap: anywhere; color: var(--dsw-alias-label-primary); }
.tool--error :is(.tool__marker, .tool__title) { color: var(--dsw-alias-state-error-primary); }
.tool__duration { flex: none; color: var(--dsw-alias-label-secondary); font-size: .75rem; font-variant-numeric: tabular-nums; }
.tool__arrow {
  flex: none;
  display: grid;
  place-items: center;
  inline-size: 24px;
  block-size: 24px;
  border-radius: 6px;
  color: var(--dsw-alias-label-secondary);
}
.tool__row:is(:hover, :focus-visible) .tool__arrow,
.tool[open] .tool__arrow { color: var(--dsw-alias-label-primary); background: var(--dsw-alias-interactive-bg-hover); }
.tool__chevron { transition: transform .18s ease; }
.tool[open] .tool__chevron { transform: rotate(180deg); }
button.tool__row .tool__chevron { transform: rotate(-90deg); }
.tool__body { padding: 4px 0 4px 15px; margin: 2px 0 8px 12px; border-inline-start: 1px solid var(--dsw-alias-label-dimmed); }
[open] .tool__body { animation: reveal .18s ease-out; }
.tool__body > p { margin: 0; overflow-wrap: anywhere; }
.tool__error {
  padding: 8px 12px;
  border-radius: 8px;
  background: var(--dsw-alias-interactive-bg-hover-danger);
  color: var(--dsw-alias-label-primary);
}
.tool__error strong { font-size: .75rem; color: var(--dsw-alias-state-error-primary); }
.tool__error p { margin: 2px 0 0; overflow-wrap: anywhere; }
@keyframes spin { to { transform: rotate(360deg); } }
@keyframes reveal { from { opacity: 0; transform: translateY(-3px); } }
@media (prefers-reduced-motion: reduce) {
  .tool--running .tool__status, [open] .tool__body { animation: none; }
  .tool__chevron { transition: none; }
}
</style>
