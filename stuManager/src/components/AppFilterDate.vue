<script setup lang="ts">
import { computed, nextTick, ref, useId, watch } from 'vue'

import AppIcon from './AppIcon.vue'

defineProps<{ label: string }>()
const value = defineModel<string>({ required: true })
const emit = defineEmits<{ change: [] }>()

const id = useId()
const pickerId = `filter-calendar-${id}`
const themed = typeof HTMLElement !== 'undefined' && 'showPopover' in HTMLElement.prototype
const trigger = ref<HTMLButtonElement | null>(null)
const panel = ref<HTMLElement | null>(null)
const open = ref(false)
const today = ref(new Date())
const cursor = ref(today.value)
const weekdays = ['一', '二', '三', '四', '五', '六', '日']
const dateLabel = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'full' })
const monthLabel = new Intl.DateTimeFormat('zh-CN', { year: 'numeric', month: 'long' })

// 参考 Vue Datepicker 与 Reka UI Calendar（MIT）的日期键盘规则。这里保留原生日期输入和顶层弹层，只实现筛选所需的单日选择。
function dateKey(date: Date): string {
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${month}-${day}`
}

const focusedKey = computed(() => dateKey(cursor.value))
const todayKey = computed(() => dateKey(today.value))
const weeks = computed(() => {
  const { value: date } = cursor
  const year = date.getFullYear()
  const month = date.getMonth()
  const leading = (new Date(year, month, 1).getDay() + 6) % 7
  return Array.from({ length: 6 }, (_, week) => Array.from({ length: 7 }, (_, column) => {
    const day = new Date(year, month, 1 + week * 7 + column - leading)
    return { key: dateKey(day), date: day, currentMonth: day.getMonth() === month }
  }))
})

function positionPanel(): void {
  if (!trigger.value || !panel.value) return
  const bounds = trigger.value.parentElement!.getBoundingClientRect()
  const { clientWidth, clientHeight } = document.documentElement
  const { offsetWidth, offsetHeight, style } = panel.value
  const bottom = bounds.bottom + 6
  const top = bounds.top - offsetHeight - 6
  style.left = Math.max(8, Math.min(bounds.left, clientWidth - offsetWidth - 8)) + 'px'
  style.top = (bottom + offsetHeight <= clientHeight - 8 ? bottom : Math.max(8, top)) + 'px'
}

function focusDay(): void {
  void nextTick(() => panel.value?.querySelector<HTMLElement>('.filter-date__day[tabindex="0"]')?.focus({ preventScroll: true }))
}

function prepare(event: ToggleEvent): void {
  if (event.newState !== 'open') return
  today.value = new Date()
  cursor.value = value.value ? new Date(`${value.value}T00:00:00`) : today.value
}

function onToggle(event: ToggleEvent): void {
  open.value = event.newState === 'open'
  if (!open.value) return
  positionPanel()
  focusDay()
}

watch(open, (shown, _previous, cleanup) => {
  if (!shown) return
  window.addEventListener('resize', positionPanel)
  window.addEventListener('scroll', positionPanel, true)
  cleanup(() => {
    window.removeEventListener('resize', positionPanel)
    window.removeEventListener('scroll', positionPanel, true)
  })
})

function update(next: string): void {
  if (value.value !== next) {
    value.value = next
    emit('change')
  }
  panel.value?.hidePopover()
  trigger.value?.focus()
}

function changeMonth(offset: number): void {
  const year = cursor.value.getFullYear()
  const month = cursor.value.getMonth() + offset
  const lastDay = new Date(year, month + 1, 0).getDate()
  cursor.value = new Date(year, month, Math.min(cursor.value.getDate(), lastDay))
}

function moveFocus(event: KeyboardEvent): void {
  const day = cursor.value
  const weekday = (day.getDay() + 6) % 7
  const offsets: Record<string, number> = {
    ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7, Home: -weekday, End: 6 - weekday,
  }
  if (event.key === 'PageUp' || event.key === 'PageDown') {
    changeMonth(event.key === 'PageUp' ? -1 : 1)
  } else if (Object.hasOwn(offsets, event.key)) {
    cursor.value = new Date(day.getFullYear(), day.getMonth(), day.getDate() + offsets[event.key])
  } else return
  event.preventDefault()
  focusDay()
}
</script>

<template>
  <div class="crud-field filter-date">
    <label :for="id">{{ label }}</label>
    <div class="filter-date__control">
      <input :id="id" v-model="value" type="date" :class="{ 'filter-date__input--themed': themed }" @change="emit('change')" />
      <button
        v-if="themed"
        ref="trigger"
        type="button"
        :popovertarget="pickerId"
        :aria-controls="pickerId"
        :aria-expanded="open"
        :aria-label="'选择' + label"
      >
        <AppIcon name="calendar" :size="17" />
      </button>
    </div>
    <section
      v-if="themed"
      :id="pickerId"
      ref="panel"
      popover="auto"
      class="filter-date__panel"
      :aria-label="label + '日历'"
      @beforetoggle="prepare"
      @toggle="onToggle"
    >
      <header class="filter-date__header">
        <button type="button" aria-label="上个月" @click="changeMonth(-1)"><AppIcon name="chevronLeft" :size="16" /></button>
        <strong aria-live="polite">{{ monthLabel.format(cursor) }}</strong>
        <button type="button" aria-label="下个月" @click="changeMonth(1)"><AppIcon name="chevronRight" :size="16" /></button>
      </header>
      <table role="grid" :aria-label="monthLabel.format(cursor)" class="filter-date__grid">
        <thead><tr><th v-for="weekday in weekdays" :key="weekday" scope="col">{{ weekday }}</th></tr></thead>
        <tbody>
          <tr v-for="(week, index) in weeks" :key="index">
            <td v-for="day in week" :key="day.key" :aria-selected="day.key === value">
              <button
                type="button"
                class="filter-date__day"
                :class="{ 'is-outside': !day.currentMonth, 'is-selected': day.key === value }"
                :tabindex="day.key === focusedKey ? 0 : -1"
                :aria-label="dateLabel.format(day.date)"
                :aria-current="day.key === todayKey ? 'date' : undefined"
                @keydown="moveFocus"
                @click="update(day.key)"
              >{{ day.date.getDate() }}</button>
            </td>
          </tr>
        </tbody>
      </table>
      <footer class="filter-date__footer">
        <button type="button" :disabled="!value" @click="update('')">清除</button>
        <button type="button" @click="update(dateKey(new Date()))">今天</button>
      </footer>
    </section>
  </div>
</template>

<style scoped>
.filter-date > label { color: var(--color-text-secondary); font-size: var(--font-size-s); }
.filter-date__control { position: relative; min-inline-size: 0; }
.filter-date__control input {
  inline-size: 100%;
  min-inline-size: 0;
  min-block-size: var(--filter-height);
  padding: 0 var(--space-2);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s);
  color: var(--color-text-primary);
  background: var(--surface-solid);
  font: inherit;
  font-variant-numeric: tabular-nums;
}
.filter-date__control input.filter-date__input--themed { padding-inline-end: 30px; }
.filter-date__input--themed::-webkit-calendar-picker-indicator { display: none; }
.filter-date__control button {
  position: absolute;
  inset: 50% 2px auto auto;
  inline-size: 28px;
  block-size: 30px;
  transform: translateY(-50%);
}
.filter-date__panel {
  position: fixed;
  inset: auto;
  margin: 0;
  box-sizing: border-box;
  inline-size: min(18rem, calc(100vw - 16px));
  max-block-size: calc(100dvh - 16px);
  overflow: auto;
  padding: 10px;
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
  color: var(--color-text-primary);
  background: var(--surface-solid);
  box-shadow: var(--e3);
  font-size: var(--font-size-s);
}
.filter-date :is(header, footer) { display: flex; justify-content: space-between; align-items: center; }
.filter-date button {
  display: grid;
  place-items: center;
  min-inline-size: 1.75rem;
  min-block-size: 1.75rem;
  border-radius: var(--radius-xs);
}
.filter-date button:not(:disabled):hover { background: var(--color-bg-hover); }
.filter-date__grid { width: 100%; table-layout: fixed; text-align: center; font-variant-numeric: tabular-nums; }
.filter-date__grid th { color: var(--color-text-secondary); font-weight: var(--font-weight-medium); padding-block: 5px; }
.filter-date__grid button { margin: auto; }
.filter-date__day.is-outside { color: var(--color-text-tertiary); }
.filter-date__day[aria-current='date'] { box-shadow: inset 0 0 0 1px var(--color-brand); }
.filter-date__day.is-selected,
.filter-date__day.is-selected:hover { color: var(--color-brand); background: var(--color-bg-selected); font-weight: var(--font-weight-semibold); }
.filter-date__footer { margin-block-start: 5px; padding-block-start: 5px; border-top: 1px solid var(--color-border-subtle); }
.filter-date__footer button { padding-inline: 8px; color: var(--color-brand); }
.filter-date__footer button:disabled { color: var(--color-text-disabled); }
</style>
