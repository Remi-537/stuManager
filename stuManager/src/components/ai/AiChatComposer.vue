<script setup lang="ts">
import { nextTick, ref, watch } from 'vue'

import type { AiProviderOption, AiThinkingCode } from '@/api/endpoints/ai'

const text = defineModel<string>({ required: true })
const provider = defineModel<number | null>('provider', { required: true })
const thinking = defineModel<AiThinkingCode>('thinking', { required: true })
const props = defineProps<{
  options: AiProviderOption[]
  optionsLoading: boolean
  providerLocked: boolean
  canAttach: boolean
  canSend: boolean
  streaming: boolean
}>()
const emit = defineEmits<{ attach: []; send: []; stop: [] }>()
const input = ref<HTMLTextAreaElement | null>(null)

const levels: { code: AiThinkingCode; label: string }[] = [
  { code: 'none', label: '关' },
  { code: 'low', label: '低' },
  { code: 'high', label: '高' },
  { code: 'max', label: '极' },
]

function resize(): void {
  if (!input.value) return
  input.value.style.height = 'auto'
  input.value.style.height = `${Math.min(input.value.scrollHeight, 160)}px`
}

function onKeydown(event: KeyboardEvent): void {
  if (event.key !== 'Enter' || event.shiftKey || event.isComposing || event.keyCode === 229) return
  event.preventDefault()
  if (props.canSend && !props.streaming) emit('send')
}

watch(text, () => { void nextTick(resize) })
defineExpose({ focus: () => input.value?.focus() })
</script>

<template>
  <form class="composer" @submit.prevent="canSend && !streaming && emit('send')">
    <slot />
    <textarea
      ref="input" v-model="text" rows="1" class="composer__input"
      aria-label="输入问题" placeholder="输入问题，或拖入文件和图片…"
      @keydown="onKeydown"
    ></textarea>
    <div class="composer__toolbar">
      <button
        type="button" class="composer__attach" aria-label="上传附件" title="上传文件或图片"
        :disabled="!canAttach" @click="emit('attach')"
      >
        <svg viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path d="m8 12 7-7a4 4 0 0 1 5.7 5.7l-10 10a6 6 0 0 1-8.5-8.5l10-10m-7 13 10-10a2 2 0 0 1 2.8 2.8l-10 10" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" />
        </svg>
      </button>
      <label class="composer__select">
        <select v-model="provider" :disabled="optionsLoading || !options.length || providerLocked" aria-label="选择模型">
          <option v-if="!options.length" :value="null">{{ optionsLoading ? '加载模型' : '未配置模型' }}</option>
          <option v-for="option in options" :key="option.id" :value="option.id">{{ option.providerName || option.chatModel }}</option>
        </select>
        <span aria-hidden="true">⌄</span>
      </label>
      <label class="composer__select" :class="{ 'composer__select--active': thinking !== 'none' }">
        <svg viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path d="M9 18h6m-5 4h4M8.5 15.5l-1-1.5a6.5 6.5 0 1 1 9 0l-1 1.5" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" />
        </svg>
        <select v-model="thinking" aria-label="思考强度" :disabled="streaming">
          <option v-for="level in levels" :key="level.code" :value="level.code">思考 · {{ level.label }}</option>
        </select>
        <span aria-hidden="true">⌄</span>
      </label>
      <button v-if="streaming" type="button" class="composer__send" aria-label="停止生成" title="停止生成" @click="emit('stop')">
        <span class="composer__stop" aria-hidden="true"></span>
      </button>
      <button v-else type="submit" class="composer__send" :disabled="!canSend" aria-label="发送" title="发送">
        <svg viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path d="M21 3 10 14m11-11-6 18-5-7-7-5 18-6Z" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
      </button>
    </div>
  </form>
</template>

<style scoped>
.composer { padding: 12px 14px 10px; background: var(--chat-surface); border: 1px solid var(--chat-line); border-radius: 24px; box-shadow: 0 4px 18px #1823400b; }
.composer:focus-within { border-color: var(--chat-focus); }
.composer__input { display: block; width: 100%; min-height: 46px; max-height: 160px; padding: 6px 3px; resize: none; border: 0; outline: 0; color: inherit; background: transparent; font: inherit; line-height: 1.55; }
.composer__input::placeholder { color: var(--chat-muted); }
.composer__toolbar { display: flex; flex-wrap: wrap; align-items: center; gap: 7px; }
.composer__toolbar button, .composer__select { min-height: 34px; background: var(--chat-surface); color: var(--chat-muted); }
.composer__toolbar button { cursor: pointer; border: 0; display: grid; place-items: center; }
.composer__toolbar button:disabled { cursor: default; }
.composer__toolbar svg { width: 17px; height: 17px; flex: none; }
.composer__attach { width: 34px; border-radius: 50%; }
.composer__attach:hover:not(:disabled) { background: var(--chat-soft); color: var(--chat-ink); }
.composer__attach:disabled { opacity: .45; }
.composer__select { display: inline-flex; align-items: center; min-width: 0; gap: 5px; border: 1px solid var(--chat-line); border-radius: 999px; padding: 0 9px; position: relative; }
.composer__select span { pointer-events: none; margin-left: -14px; }
.composer__select select { appearance: none; position: relative; max-width: min(32vw, 190px); height: 32px; background: transparent; border: 0; padding-right: 16px; color: inherit; font: inherit; font-size: .8125rem; text-overflow: ellipsis; cursor: pointer; }
.composer__select option { background: var(--chat-surface); color: var(--chat-ink); }
.composer__select--active { background: var(--chat-blue-soft); color: var(--chat-accent-ink); border-color: var(--chat-focus); }
.composer__send { margin-left: auto; width: 36px; height: 36px; border-radius: 50%; background: var(--chat-accent) !important; color: #fff !important; }
.composer__send:disabled { background: var(--chat-soft) !important; color: var(--chat-muted) !important; opacity: .72; }
.composer__stop { width: 10px; height: 10px; background: currentColor; border-radius: 2px; }
@media (max-width: 480px) {
  .composer { border-radius: 19px; padding-inline: 9px; }
  .composer__toolbar { gap: 4px; }
  .composer__select { padding: 0 6px; }
  .composer__select select { max-width: 40vw; }
}
</style>
