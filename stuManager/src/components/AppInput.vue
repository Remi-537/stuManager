<script setup lang="ts">
/**
 * 文本输入。基于原生 `<input>`，保留浏览器默认的输入法、自动填充与拼写行为。
 *
 * 可访问性：
 *   - `<label for>` 真实关联（点击标签可聚焦）；
 *   - 错误用 `aria-invalid="true"` + `aria-describedby` 关联到错误文本，错误文本 `role="alert"`；
 *   - 提示文本同样进 `aria-describedby`，但不打断播报；
 *   - 密码可见性切换是 `<button type="button" aria-pressed>`，不会提交表单。
 *
 * 状态覆盖：正常 / hover（仅精确指针）/ focus-visible / disabled / 校验失败。
 */
import { computed, ref, useId } from 'vue'

import AppIcon from './AppIcon.vue'
import type { IconName } from './icons'

const props = withDefaults(
  defineProps<{
    label: string
    /** 视觉上隐藏 label（仍保留给读屏） */
    labelHidden?: boolean
    type?: 'text' | 'password' | 'search' | 'email' | 'tel'
    placeholder?: string
    autocomplete?: string
    inputmode?: 'text' | 'numeric' | 'decimal' | 'email' | 'tel' | 'search'
    required?: boolean
    disabled?: boolean
    /** 校验/服务端错误文案；有值时进入 aria-invalid */
    error?: string | null
    /** 辅助说明（如"用户名 / 学号 / 工号"） */
    hint?: string | null
    /** 密码框显示"显示/隐藏密码"切换按钮 */
    revealable?: boolean
    /** 最大长度（与后端约束对齐） */
    maxlength?: number
    /** 前缀图标（纯装饰） */
    icon?: IconName
    name?: string
  }>(),
  {
    labelHidden: false,
    type: 'text',
    placeholder: undefined,
    autocomplete: undefined,
    inputmode: undefined,
    required: false,
    disabled: false,
    error: null,
    hint: null,
    revealable: false,
    maxlength: undefined,
    icon: undefined,
    name: undefined,
  },
)

const model = defineModel<string>({ required: true })

const emit = defineEmits<{ enter: [event: KeyboardEvent] }>()

const uid = useId()
const inputId = `field-${uid}`
const errorId = `${inputId}-error`
const hintId = `${inputId}-hint`

/** 密码可见性：纯内部 UI 状态，无需上级参与 */
const revealed = ref(false)

const effectiveType = computed(() => {
  if (props.type === 'password' && props.revealable) {
    return revealed.value ? 'text' : 'password'
  }
  return props.type
})

/** 错误优先；其次是提示。二者都可能存在，但错误优先级更高。 */
const describedBy = computed(() => {
  const ids: string[] = []
  if (props.error) ids.push(errorId)
  else if (props.hint) ids.push(hintId)
  return ids.length ? ids.join(' ') : undefined
})

function onKeydown(event: KeyboardEvent): void {
  if (event.key === 'Enter') emit('enter', event)
}

const inputRef = ref<HTMLInputElement | null>(null)

/** 供外部在合适时机（如桌面端首屏）主动聚焦，避免用 autofocus 在移动端强拉键盘。 */
defineExpose({
  focus: () => inputRef.value?.focus(),
})
</script>

<template>
  <div class="field" :class="{ 'field--invalid': !!error, 'field--disabled': disabled }">
    <label class="field__label" :class="{ 'visually-hidden': labelHidden }" :for="inputId">
      {{ label }}
      <span v-if="required" class="field__required" aria-hidden="true">*</span>
      <span v-if="required" class="visually-hidden">（必填）</span>
    </label>

    <div class="field__control">
      <span v-if="icon" class="field__icon" aria-hidden="true">
        <AppIcon :name="icon" :size="18" />
      </span>

      <input
        :id="inputId"
        ref="inputRef"
        v-model="model"
        class="field__input"
        :class="{ 'field__input--with-icon': !!icon, 'field__input--with-action': revealable }"
        :type="effectiveType"
        :name="name"
        :placeholder="placeholder"
        :autocomplete="autocomplete"
        :inputmode="inputmode"
        :maxlength="maxlength"
        :required="required"
        :disabled="disabled"
        :aria-invalid="error ? 'true' : undefined"
        :aria-describedby="describedBy"
        @keydown="onKeydown"
      />

      <button
        v-if="revealable"
        class="field__action"
        type="button"
        :aria-pressed="revealed ? 'true' : 'false'"
        :aria-label="revealed ? '隐藏密码' : '显示密码'"
        :disabled="disabled"
        @click="revealed = !revealed"
      >
        <AppIcon :name="revealed ? 'eyeOff' : 'eye'" :size="18" />
      </button>
    </div>

    <!-- 错误优先展示；提示仅在无错误时展示，避免同一位置两条信息打架 -->
    <p v-if="error" :id="errorId" class="field__error" role="alert">
      <AppIcon name="warning" :size="16" />
      <span>{{ error }}</span>
    </p>
    <p v-else-if="hint" :id="hintId" class="field__hint">{{ hint }}</p>
  </div>
</template>

<style scoped>
.field {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  min-width: 0;
}

.field__label {
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  color: var(--color-text-secondary);
}

.field__required {
  color: var(--color-danger-text);
  margin-left: var(--space-1);
}

.field__control {
  position: relative;
  display: flex;
  align-items: center;
}

.field__icon {
  position: absolute;
  left: var(--space-3);
  display: flex;
  color: var(--color-text-tertiary);
  pointer-events: none;
}

.field__input {
  width: 100%;
  min-height: 40px;
  padding: var(--space-2) var(--space-3);
  font-size: var(--font-size-m);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
  transition:
    border-color var(--duration-instant) var(--curve-standard),
    background-color var(--duration-instant) var(--curve-standard);
}

.field__input--with-icon {
  padding-left: calc(var(--space-3) * 2 + 18px);
}

.field__input--with-action {
  padding-right: calc(var(--space-3) * 2 + 18px);
}

.field__input::placeholder {
  color: var(--color-text-tertiary);
}

@media (hover: hover) {
  .field__input:hover:not(:disabled) {
    border-color: var(--color-text-tertiary);
  }
}

.field__input:focus-visible {
  border-color: var(--color-border-focus);
}

.field__input:disabled {
  background: var(--color-bg-sunken);
  color: var(--color-text-disabled);
  border-color: var(--color-border-subtle);
  cursor: not-allowed;
}

.field--invalid .field__input {
  border-color: var(--color-danger);
}

.field__action {
  position: absolute;
  right: var(--space-2);
  display: flex;
  align-items: center;
  justify-content: center;
  /* 触摸目标 ≥32px，且保持在输入框内不挤压文本 */
  width: 32px;
  height: 32px;
  color: var(--color-text-secondary);
  border-radius: var(--radius-xs);
  transition: background-color var(--duration-instant) var(--curve-standard);
}

@media (hover: hover) {
  .field__action:hover:not(:disabled) {
    background: var(--color-bg-hover);
  }
}

.field__action:active:not(:disabled) {
  background: var(--color-bg-pressed);
}

.field__action:disabled {
  color: var(--color-text-disabled);
  cursor: not-allowed;
}

.field__error,
.field__hint {
  display: flex;
  align-items: flex-start;
  gap: var(--space-1);
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
  margin: 0;
}

.field__error {
  color: var(--color-danger-text);
}

.field__hint {
  color: var(--color-text-tertiary);
}
</style>
