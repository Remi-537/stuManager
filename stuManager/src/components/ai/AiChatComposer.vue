<script setup lang="ts">
import { nextTick, ref } from 'vue'

import AiChatIcon from './AiChatIcon.vue'

const text = defineModel<string>({ required: true })
const thinking = defineModel<boolean>('thinking', { required: true })
const search = defineModel<boolean>('search', { required: true })
const props = defineProps<{
  canAttach: boolean
  canSend: boolean
  streaming: boolean
  microphone: 'idle' | 'starting' | 'recording' | 'transcribing'
}>()
const emit = defineEmits<{ attach: []; send: []; stop: []; voice: [] }>()
const input = ref<HTMLTextAreaElement | null>(null)

function onKeydown(event: KeyboardEvent): void {
  if (event.key !== 'Enter' || event.shiftKey || event.isComposing || event.keyCode === 229) return
  event.preventDefault()
  if (props.canSend && !props.streaming && props.microphone === 'idle') emit('send')
}

defineExpose({ focus: () => { void nextTick(() => input.value?.focus()) } })
</script>

<template>
  <form class="composer" @submit.prevent="canSend && !streaming && microphone === 'idle' && emit('send')">
    <slot />
    <div class="composer__textarea">
      <textarea
        ref="input" v-model="text" rows="2" aria-label="输入消息"
        placeholder="请输入消息" @keydown="onKeydown"
      ></textarea>
      <div class="composer__mirror" aria-hidden="true">{{ text + '\n' }}</div>
    </div>
    <div class="composer__toolbar">
      <div class="composer__toggles">
        <button type="button" :aria-pressed="thinking" aria-label="深度思考" @click="thinking = !thinking">
          <AiChatIcon name="think" /><span>深度思考</span>
        </button>
        <button type="button" :aria-pressed="search" aria-label="智能搜索" @click="search = !search">
          <AiChatIcon name="search" /><span>智能搜索</span>
        </button>
      </div>
      <div class="composer__right">
        <button
          type="button" class="reference-icon-button" :class="{ 'composer__recording': microphone !== 'idle' }"
          :aria-label="microphone === 'idle' ? '语音输入' : microphone === 'transcribing' ? '取消识别' : '停止录音'"
          :title="microphone === 'idle' ? '语音输入' : microphone === 'transcribing' ? '取消识别' : '停止录音'"
          :disabled="streaming" @click="emit('voice')"
        ><AiChatIcon :name="microphone === 'idle' ? 'mic' : 'record'" /></button>
        <button
          type="button" class="reference-icon-button" aria-label="上传附件" title="上传附件"
          :disabled="!canAttach" @click="emit('attach')"
        ><AiChatIcon name="attach" /></button>
        <button v-if="streaming" type="button" class="composer__send" aria-label="停止生成" title="停止生成" @click="emit('stop')">
          <AiChatIcon name="stop" />
        </button>
        <button v-else type="submit" class="composer__send" :disabled="!canSend || microphone !== 'idle'" aria-label="发送" title="发送">
          <AiChatIcon name="send" />
        </button>
      </div>
    </div>
  </form>
</template>

<style scoped>
.composer {
  display: flex;
  flex-direction: column;
  width: 100%;
  box-sizing: border-box;
  background: var(--dsw-specific-input-major);
  border: 1px solid var(--dsw-alias-border-l2-darkmode-thin);
  border-radius: 24px;
  box-shadow: 0 4px 10px #00000005, 0 2px 4px #0000000a;
  overflow: hidden;
  font-size: 16px;
  line-height: 24px;
}
.composer__textarea { position: relative; width: 100%; }
.composer__textarea textarea, .composer__mirror {
  display: block;
  width: 100%;
  min-height: 60px;
  margin: 0;
  padding: 12px 12px 0 16px;
  border: 0;
  border-radius: 0;
  font: inherit;
  line-height: inherit;
  font-variant-ligatures: no-contextual;
  white-space: pre-wrap;
  word-break: break-word;
  overflow: auto;
}
.composer__textarea textarea {
  position: absolute;
  height: 100%;
  outline: 0;
  box-shadow: none;
  resize: none;
  color: var(--dsw-alias-label-primary);
  caret-color: var(--dsw-alias-brand-text);
  background: transparent;
}
.composer__textarea textarea::placeholder { color: var(--dsw-alias-label-caption); }
.composer__mirror { visibility: hidden; pointer-events: none; max-height: min(336px, 42dvh); }
.composer__toolbar { display: flex; align-items: center; gap: 8px; margin-top: 4px; padding: 12px; }
.composer__toggles { display: flex; flex: 1; min-width: 0; gap: 10px; }
.composer__toggles button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  height: 34px;
  padding: 0 12px;
  border: 1px solid var(--dsw-alias-border-l2);
  border-radius: 18px;
  background: transparent;
  color: var(--dsw-alias-label-primary);
  font-size: 13px;
  line-height: 20px;
  font-weight: 500;
  white-space: nowrap;
}
.composer__toggles button:hover { background: var(--dsw-alias-interactive-bg-hover); }
.composer__toggles button[aria-pressed='true'] {
  color: var(--dsw-alias-brand-text);
  background: var(--dsw-alias-button-ghost-active-fill);
  border-color: var(--dsw-alias-button-ghost-active-border);
}
.composer__right { display: flex; align-items: center; flex-shrink: 0; gap: 4px; margin-left: auto; }
.composer__right .reference-icon-button { width: 34px; height: 34px; color: var(--dsw-alias-label-primary); }
.composer__right .composer__recording { color: var(--dsw-alias-brand-text); }
.composer__send {
  display: flex;
  justify-content: center;
  align-items: center;
  width: 34px;
  height: 34px;
  margin-left: 6px;
  padding: 0;
  border: 0;
  border-radius: 50%;
  background: var(--dsw-alias-button-primary-fill);
  color: var(--dsw-static-neutral-bluish-00);
}
.composer__send:hover:not(:disabled) { background: var(--dsw-alias-button-primary-hover); }
.composer__send:disabled { opacity: .4; }
@media (max-width: 439px) {
  .composer__textarea textarea, .composer__mirror { min-height: 42px; }
}
@media (max-width: 360px) {
  .composer__toggles button span:not(.reference-icon) { display: none; }
}
</style>
