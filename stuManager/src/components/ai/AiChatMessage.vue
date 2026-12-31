<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'

import AiChatIcon from './AiChatIcon.vue'
import { useToast } from '@/composables/useToast'
import { renderMarkdown } from '@/utils/markdown'

const props = defineProps<{
  role: 'user' | 'assistant'
  content: string
  citationCount: number
  streaming?: boolean
  retryAvailable?: boolean
  latest?: boolean
  reading?: boolean
  editable?: boolean
}>()
const emit = defineEmits<{ retry: []; read: []; edit: [text: string] }>()
const toast = useToast()
const html = computed(() => props.role === 'assistant' ? renderMarkdown(props.content, props.citationCount) : '')
const editing = ref(false)
const editor = ref<HTMLTextAreaElement | null>(null)
const draft = ref('')

async function openEditor(): Promise<void> {
  draft.value = props.content
  editing.value = true
  await nextTick()
  editor.value?.focus()
}

function submitEdit(): void {
  const text = draft.value.trim()
  if (!text || !props.editable) return
  editing.value = false
  if (text !== props.content) emit('edit', text)
}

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
    <form v-if="editing" class="reply__editor" @submit.prevent="submitEdit" @keydown.esc.stop="editing = false">
      <textarea ref="editor" v-model="draft" aria-label="编辑提问" maxlength="5000"></textarea>
      <div>
        <button type="button" @click="editing = false">取消</button>
        <button type="submit" :disabled="!draft.trim()">发送</button>
      </div>
    </form>
    <p v-else-if="content && role === 'user'" class="reply__user">{{ content }}</p>
    <div v-else-if="content" class="md" v-html="html" @click="copyCode"></div>
    <slot name="after" />
    <div
      v-if="!editing && !streaming && (content || retryAvailable)"
      class="reply__actions"
      :class="{ 'reply__actions--latest': latest }"
    >
      <button v-if="content" type="button" class="reference-icon-button" :aria-label="role === 'user' ? '复制消息' : '复制回答'" title="复制" @click="copy(content)">
        <AiChatIcon name="copy" />
      </button>
      <button v-if="editable" type="button" class="reference-icon-button" aria-label="编辑提问" title="编辑" @click="openEditor">
        <AiChatIcon name="edit" />
      </button>
      <button v-if="role === 'assistant' && content" type="button" class="reference-icon-button" :aria-label="reading ? '停止朗读' : '朗读'" :title="reading ? '停止朗读' : '朗读'" @click="emit('read')">
        <AiChatIcon v-if="reading" name="stop" />
        <svg v-else width="16" height="16" viewBox="0 0 16 16" fill="none" aria-hidden="true">
          <path d="M7 2 3.5 5H1v6h2.5L7 14V2Zm2.5 3a4 4 0 0 1 0 6m2-8a6.6 6.6 0 0 1 0 10" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
      </button>
      <button v-if="retryAvailable" type="button" class="reference-icon-button" aria-label="重新生成" title="重新生成" @click="emit('retry')">
        <AiChatIcon name="retry" />
      </button>
    </div>
  </div>
</template>

<style scoped>
.reply { min-width: 0; }
.reply__user { margin: 0; padding: 10px 16px; border-radius: 22px; white-space: pre-wrap; overflow-wrap: anywhere; background: var(--dsw-specific-bubble); }
.reply__editor { min-width: min(360px, 65vw); border: 1px solid var(--dsw-alias-brand-primary); border-radius: 22px; overflow: hidden; }
.reply__editor textarea { width: 100%; min-height: 64px; padding: 10px 16px; border: 0; background: transparent; color: inherit; font: inherit; }
.reply__editor div { display: flex; justify-content: flex-end; gap: 8px; margin: 6px 10px 10px; }
.reply__editor button { padding: 4px 12px; border: 1px solid var(--dsw-alias-border-l2); border-radius: 100px; background: var(--dsw-alias-bg-base); }
.reply__editor button[type='submit'] { background: var(--dsw-alias-brand-primary); color: #fff; }
.reply__actions { display: flex; align-items: center; gap: 10px; margin: 12px 0 0 -6px; opacity: 0; transition: opacity .2s ease; }
.message--user .reply__actions { justify-content: flex-end; margin: 6px 0 0; }
.reply:hover .reply__actions, .reply:focus-within .reply__actions, .reply__actions--latest { opacity: 1; }
.md { overflow-wrap: anywhere; font: var(--dsw-font-markdown-base); }
.md :deep(> :first-child) { margin-top: 0; }
.md :deep(> :last-child) { margin-bottom: 0; }
.md :deep(blockquote) { margin: 10px 0; border-left: 2px solid var(--chat-line); padding-left: 12px; color: var(--chat-muted); }
.md :deep(a) { color: var(--chat-accent-ink); }
.md :deep(.md-cite) { border: 0; cursor: pointer; background: var(--chat-blue-soft); color: var(--chat-accent-ink); border-radius: 999px; font-size: .75em; padding: 1px 5px; }
.md :deep(code) { font-family: var(--font-family-mono, monospace); }
.md :deep(:not(pre) > code) { background: var(--chat-soft); padding: 2px 4px; border-radius: 4px; font-size: .9em; }
.md :deep(.md-code) { overflow: hidden; background: var(--dsw-specific-sidebar-fill); border-radius: 12px; margin: 14px 0; }
.md :deep(.md-code__header) { display: flex; align-items: center; justify-content: space-between; padding: 6px 6px 6px 14px; color: var(--chat-ink); font: 12px/18px var(--ds-font-family-code); }
.md :deep(.md-code__header button) { display: inline-flex; align-items: center; gap: 3px; min-height: 28px; color: var(--chat-muted); border: 0; background: transparent; padding: 0 10px; border-radius: 8px; font: var(--dsw-font-xs-13); }
.md :deep(.md-code__header button:hover) { color: var(--chat-accent-ink); background: var(--chat-blue-soft); }
.md :deep(.md-pre) { margin: 0; padding: 16px 14px; overflow-x: auto; font: 12px/22px var(--ds-font-family-code); }
.md :deep(.md-table-wrap) { overflow-x: auto; }
.md :deep(.md-table) { border-collapse: collapse; min-width: 100%; }
.md :deep(.md-table :is(td, th)) { padding: 5px 9px; border: 1px solid var(--chat-line); }
.md :deep(.md-table th) { background: var(--chat-soft); }
.md :deep(.hljs-keyword), .md :deep(.hljs-selector-tag), .md :deep(.hljs-tag) { color: var(--chat-code-keyword); }
.md :deep(.hljs-string), .md :deep(.hljs-regexp) { color: var(--chat-code-string); }
.md :deep(.hljs-comment) { color: var(--chat-muted); font-style: italic; }
.md :deep(.hljs-attr) { color: var(--chat-code-keyword); }
.md :deep(.hljs-number), .md :deep(.hljs-literal), .md :deep(.hljs-title) { color: var(--chat-accent-ink); }
</style>
