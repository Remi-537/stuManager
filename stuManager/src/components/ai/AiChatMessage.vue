<script setup lang="ts">
import { computed, ref } from 'vue'

import { useToast } from '@/composables/useToast'
import { renderMarkdown } from '@/utils/markdown'

const props = defineProps<{
  role: 'user' | 'assistant'
  content: string
  citationCount: number
  streaming?: boolean
  retryAvailable?: boolean
}>()
const emit = defineEmits<{ retry: [] }>()
const toast = useToast()
const vote = ref<'up' | 'down' | null>(null)
const html = computed(() => props.role === 'assistant' ? renderMarkdown(props.content, props.citationCount) : '')

async function copy(text: string): Promise<void> {
  try {
    await navigator.clipboard.writeText(text)
    toast.info('已复制')
  } catch {
    toast.error('复制失败')
  }
}

function copyCode(event: MouseEvent): void {
  const button = (event.target as HTMLElement | null)?.closest('[data-copy-code]')
  const code = button?.closest('.md-code')?.querySelector('code')?.textContent
  if (code !== undefined && code !== null) void copy(code)
}
</script>

<template>
  <div class="reply">
    <slot />
    <p v-if="content && role === 'user'" class="reply__user">{{ content }}</p>
    <div v-else-if="content" class="md" v-html="html" @click="copyCode"></div>
    <slot name="after" />
    <div v-if="role === 'assistant' && !streaming && (content || retryAvailable)" class="reply__actions">
      <button v-if="content" type="button" aria-label="复制回答" title="复制回答" @click="copy(content)">
        <svg viewBox="0 0 24 24" fill="none" aria-hidden="true"><rect x="8" y="8" width="12" height="12" rx="2" /><path d="M16 8V6a2 2 0 0 0-2-2H6a2 2 0 0 0-2 2v8a2 2 0 0 0 2 2h2" /></svg>
      </button>
      <button v-if="retryAvailable" type="button" aria-label="重新生成" title="重新生成" @click="emit('retry')">
        <svg viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="M20 11a8 8 0 1 0-2 6m2-11v5h-5" /></svg>
      </button>
      <template v-if="content">
        <button type="button" aria-label="点赞" title="点赞" :aria-pressed="vote === 'up'" @click="vote = vote === 'up' ? null : 'up'">
          <svg viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="M8 19H5a1 1 0 0 1-1-1v-7a1 1 0 0 1 1-1h3m0 9h9a2 2 0 0 0 2-1.7l1-6A2 2 0 0 0 18 9h-5l.7-3.2A2.3 2.3 0 0 0 11.5 3L8 10m0 9v-9" /></svg>
        </button>
        <button type="button" aria-label="点踩" title="点踩" :aria-pressed="vote === 'down'" @click="vote = vote === 'down' ? null : 'down'">
          <svg viewBox="0 0 24 24" fill="none" aria-hidden="true" class="reply__down"><path d="M8 19H5a1 1 0 0 1-1-1v-7a1 1 0 0 1 1-1h3m0 9h9a2 2 0 0 0 2-1.7l1-6A2 2 0 0 0 18 9h-5l.7-3.2A2.3 2.3 0 0 0 11.5 3L8 10m0 9v-9" /></svg>
        </button>
      </template>
    </div>
  </div>
</template>

<style scoped>
.reply { min-width: 0; }
.reply__user { margin: 0; white-space: pre-wrap; overflow-wrap: anywhere; }
.reply__actions { display: flex; gap: 4px; margin-top: 10px; opacity: .68; transition: opacity .18s ease; }
.reply:hover .reply__actions, .reply:focus-within .reply__actions { opacity: 1; }
.reply__actions button { display: grid; place-items: center; padding: 5px; color: var(--chat-muted); background: transparent; border: 0; border-radius: 6px; cursor: pointer; }
.reply__actions button:hover, .reply__actions button[aria-pressed='true'] { color: var(--chat-accent-ink); background: var(--chat-blue-soft); }
.reply__actions svg { width: 17px; height: 17px; stroke: currentColor; stroke-width: 1.6; stroke-linejoin: round; stroke-linecap: round; }
.reply__down { transform: rotate(180deg); }
.md { overflow-wrap: anywhere; line-height: 1.7; }
.md :deep(> :first-child) { margin-top: 0; }
.md :deep(> :last-child) { margin-bottom: 0; }
.md :deep(blockquote) { margin: 10px 0; border-left: 2px solid var(--chat-line); padding-left: 12px; color: var(--chat-muted); }
.md :deep(a) { color: var(--chat-accent-ink); }
.md :deep(.md-cite) { border: 0; cursor: pointer; background: var(--chat-blue-soft); color: var(--chat-accent-ink); border-radius: 999px; font-size: .75em; padding: 1px 5px; }
.md :deep(code) { font-family: var(--font-family-mono, monospace); }
.md :deep(:not(pre) > code) { background: var(--chat-soft); padding: 2px 4px; border-radius: 4px; font-size: .9em; }
.md :deep(.md-code) { overflow: hidden; background: var(--chat-soft); border: 1px solid var(--chat-line); border-radius: 12px; margin: 12px 0; }
.md :deep(.md-code__header) { display: flex; align-items: center; justify-content: space-between; padding: 6px 12px; color: var(--chat-muted); font-size: .75rem; border-bottom: 1px solid var(--chat-line); }
.md :deep(.md-code__header button) { color: inherit; border: 0; background: transparent; cursor: pointer; padding: 3px 5px; border-radius: 5px; }
.md :deep(.md-code__header button:hover) { color: var(--chat-accent-ink); background: var(--chat-blue-soft); }
.md :deep(.md-pre) { margin: 0; padding: 12px; overflow-x: auto; font-size: .8125rem; }
.md :deep(.md-table-wrap) { overflow-x: auto; }
.md :deep(.md-table) { border-collapse: collapse; min-width: 100%; }
.md :deep(.md-table :is(td, th)) { padding: 5px 9px; border: 1px solid var(--chat-line); }
.md :deep(.md-table th) { background: var(--chat-soft); }
.md :deep(.hljs-keyword), .md :deep(.hljs-selector-tag), .md :deep(.hljs-tag) { color: var(--chat-code-keyword); }
.md :deep(.hljs-string), .md :deep(.hljs-regexp) { color: var(--chat-code-string); }
.md :deep(.hljs-comment) { color: var(--chat-muted); font-style: italic; }
.md :deep(.hljs-number), .md :deep(.hljs-literal), .md :deep(.hljs-attr), .md :deep(.hljs-title) { color: var(--chat-accent-ink); }
</style>
