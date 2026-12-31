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
const expandable = computed(() => props.status !== 'running' && !webSources.value.length
  && Boolean(props.business || props.summary?.trim()))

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
      <AiChatIcon v-else :name="status === 'error' ? 'failure' : 'tool'" />
      <span class="tool__title">{{ webSources.length ? `搜索到 ${webSources.length} 篇网页` : title }}</span>
      <span v-if="durationMs !== undefined" class="tool__duration">{{ durationMs < 1000 ? durationMs + ' ms' : (durationMs / 1000).toFixed(1) + ' 秒' }}</span>
      <AiChatIcon v-if="expandable || webSources.length" name="chevron" class="tool__chevron" />
    </component>
    <div v-if="expandable" class="tool__body">
      <AiBusinessResultCard v-if="business" :item="business" />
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
  min-height: 34px;
  gap: 6px;
  padding: 0 8px 0 0;
  border: 0;
  list-style: none;
  border-radius: 100px;
  background: transparent;
  color: inherit;
  font: inherit;
}
.tool__row--interactive { cursor: pointer; }
.tool__row--interactive:hover { background: var(--dsw-alias-interactive-bg-hover); }
summary::-webkit-details-marker { display: none; }
.tool__status { flex: 0 0 14px; width: 14px; height: 14px; border-radius: 50%; }
.tool--running .tool__status { background: transparent; border: 2px solid var(--chat-line); border-top-color: var(--chat-accent); animation: spin .8s linear infinite; }
.tool__title { overflow-wrap: anywhere; }
.tool__duration { flex: none; font-size: .75rem; }
.tool__chevron { flex: none; transform: rotate(-90deg); transition: transform .18s ease; }
[open] .tool__chevron { transform: rotate(0); }
.tool__body { padding: 5px 0 5px 22px; margin: 0 0 6px 7px; border-left: 1px solid var(--dsw-alias-label-dimmed); }
[open] .tool__body { animation: reveal .18s ease-out; }
.tool__body > p { margin: 0; overflow-wrap: anywhere; }
@keyframes spin { to { transform: rotate(360deg); } }
@keyframes reveal { from { opacity: 0; transform: translateY(-3px); } }
@media (prefers-reduced-motion: reduce) {
  .tool--running .tool__status, [open] .tool__body { animation: none; }
  .tool__chevron { transition: none; }
}
</style>
