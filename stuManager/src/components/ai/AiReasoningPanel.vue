<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{
  text: string
  status: 'running' | 'done' | 'error' | 'stopped'
  durationMs: number
}>()

const label = computed(() => ({
  running: '正在深度思考',
  done: '已深度思考',
  error: '思考中断',
  stopped: '已停止思考',
})[props.status])
</script>

<template>
  <details class="reasoning" :open="status === 'running'">
    <summary>
      <svg viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <path d="M9 18h6m-5 4h4M8.5 15.5l-1-1.5a6.5 6.5 0 1 1 9 0l-1 1.5" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" />
      </svg>
      <span>{{ label }}</span>
      <span v-if="durationMs > 0" class="reasoning__duration">用时 {{ (durationMs / 1000).toFixed(1) }} 秒</span>
      <span class="reasoning__chevron" aria-hidden="true">⌄</span>
    </summary>
    <div class="reasoning__body">
      <span v-if="text">{{ text }}</span>
      <span v-else-if="status === 'done'">本轮未返回公开思考摘要。</span>
      <span v-else>{{ label }}</span>
      <span v-if="status === 'running'" class="reasoning__cursor" aria-hidden="true"></span>
    </div>
  </details>
</template>

<style scoped>
.reasoning { color: var(--chat-muted); margin-bottom: 12px; font-size: .875rem; }
summary { list-style: none; cursor: pointer; display: flex; align-items: center; gap: 7px; min-height: 32px; width: fit-content; transition: color .18s ease; }
summary:hover { color: var(--chat-ink); }
summary::-webkit-details-marker { display: none; }
summary svg { width: 17px; height: 17px; }
.reasoning__duration { font-size: .75rem; }
.reasoning__chevron { transition: transform .18s ease; }
[open] .reasoning__chevron { transform: rotate(180deg); }
.reasoning__body { white-space: pre-wrap; overflow-wrap: anywhere; border-left: 2px solid var(--chat-line); padding-left: 12px; margin: 4px 0 4px 8px; line-height: 1.65; }
[open] .reasoning__body { animation: reveal .18s ease-out; }
.reasoning__cursor { display: inline-block; width: 6px; height: 12px; margin-left: 4px; border-radius: 2px; background: var(--chat-accent); animation: cursor 1s ease infinite alternate; }
@keyframes cursor { to { opacity: .2; } }
@keyframes reveal { from { opacity: 0; transform: translateY(-3px); } }
@media (prefers-reduced-motion: reduce) { .reasoning__cursor, [open] .reasoning__body { animation: none; } }
</style>
