<script setup lang="ts">
/**
 * 分页。
 *
 * 与后端契约一致：入参 `pageNum`/`pageSize`，出参 `{ total, records }`，pageSize 上限 100。
 *
 * 可访问性：
 *   - 外层 `<nav aria-label="分页">`；
 *   - 当前页用 `aria-current="page"`（颜色不是唯一信号，同时有边框与字重）；
 *   - 上一页/下一页是有可读名称的原生按钮，到边界时 disabled；
 *   - 页码变化后由调用方负责把焦点与滚动交回列表，并播报"第 N 页"。
 *
 * 渲染策略：不做虚拟化，但页码按钮数量有上限（省略号折叠），
 * 避免"一次渲染上千个按钮"。
 */
import { computed, useId } from 'vue'

import AppButton from './AppButton.vue'
import { MAX_PAGE_SIZE } from '@/api/types'

const props = withDefaults(
  defineProps<{
    pageNum: number
    pageSize: number
    total: number
    /** 是否显示"每页 N 条"选择器 */
    pageSizeOptions?: number[]
    disabled?: boolean
  }>(),
  { pageSizeOptions: () => [10, 20, 50, 100], disabled: false },
)

const emit = defineEmits<{
  'update:pageNum': [value: number]
  'update:pageSize': [value: number]
}>()

/**
 * 唯一 id：同一页面可能同时存在多个分页器（如请假审批的"待办"双列表），
 * 固定 id 会造成 id 重复并使 label 指向错误控件，因此按实例生成。
 */
const uid = useId()
const sizeSelectId = `page-size-${uid}`

const totalPages = computed(() => {
  const size = Math.max(1, props.pageSize)
  return Math.max(1, Math.ceil(Math.max(0, props.total) / size))
})

const canPrev = computed(() => props.pageNum > 1 && !props.disabled)
const canNext = computed(() => props.pageNum < totalPages.value && !props.disabled)

/**
 * 生成页码序列：首页 … 当前±1 … 末页，中间用 'gap' 占位。
 * 最多 7 个节点，窄屏下由 CSS 隐藏中间页，避免横向溢出。
 */
const pageItems = computed<Array<number | 'gap'>>(() => {
  const last = totalPages.value
  const current = Math.min(Math.max(1, props.pageNum), last)
  if (last <= 7) return Array.from({ length: last }, (_, index) => index + 1)

  const items: Array<number | 'gap'> = [1]
  const start = Math.max(2, current - 1)
  const end = Math.min(last - 1, current + 1)
  if (start > 2) items.push('gap')
  for (let page = start; page <= end; page++) items.push(page)
  if (end < last - 1) items.push('gap')
  items.push(last)
  return items
})

const rangeText = computed(() => {
  const total = Math.max(0, props.total)
  if (total === 0) return '共 0 条'
  const start = (props.pageNum - 1) * props.pageSize + 1
  const end = Math.min(total, props.pageNum * props.pageSize)
  return `第 ${start}–${end} 条，共 ${total} 条`
})

function go(page: number): void {
  const next = Math.min(Math.max(1, page), totalPages.value)
  if (next === props.pageNum || props.disabled) return
  emit('update:pageNum', next)
}

function changePageSize(event: Event): void {
  const value = Number((event.target as HTMLSelectElement).value)
  if (!Number.isFinite(value) || value === props.pageSize) return
  emit('update:pageSize', Math.min(MAX_PAGE_SIZE, Math.max(1, value)))
  // 每页条数变化后回到第 1 页，避免落在不存在的页码上
  if (props.pageNum !== 1) emit('update:pageNum', 1)
}
</script>

<template>
  <nav class="pager" aria-label="分页">
    <p class="pager__range">{{ rangeText }}</p>

    <div class="pager__controls">
      <AppButton
        size="s"
        icon="chevronLeft"
        aria-label="上一页"
        :disabled="!canPrev"
        @click="go(pageNum - 1)"
      >
        上一页
      </AppButton>

      <ul class="pager__pages">
        <li v-for="(item, index) in pageItems" :key="`${item}-${index}`">
          <span v-if="item === 'gap'" class="pager__gap" aria-hidden="true">…</span>
          <button
            v-else
            class="pager__page"
            :class="{ 'is-current': item === pageNum }"
            type="button"
            :disabled="disabled"
            :aria-current="item === pageNum ? 'page' : undefined"
            :aria-label="`第 ${item} 页`"
            @click="go(item)"
          >
            {{ item }}
          </button>
        </li>
      </ul>

      <AppButton
        size="s"
        aria-label="下一页"
        :disabled="!canNext"
        @click="go(pageNum + 1)"
      >
        下一页
      </AppButton>
    </div>

    <label class="pager__size" :for="sizeSelectId">
      <span class="pager__size-label">每页</span>
      <select
        :id="sizeSelectId"
        class="pager__select"
        name="pageSize"
        :value="pageSize"
        :disabled="disabled"
        @change="changePageSize"
      >
        <option v-for="size in pageSizeOptions" :key="size" :value="size">{{ size }}</option>
      </select>
      <span class="pager__size-label">条</span>
    </label>
  </nav>
</template>

<style scoped>
.pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  flex-wrap: wrap;
  padding: var(--space-3) 0 0;
}

.pager__range {
  margin: 0;
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
}

.pager__controls {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.pager__pages {
  display: flex;
  align-items: center;
  gap: var(--space-1);
  list-style: none;
  margin: 0;
  padding: 0;
}

.pager__page {
  min-width: 32px;
  min-height: 32px;
  padding: 0 var(--space-2);
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-xs);
  transition:
    background-color var(--duration-instant) var(--curve-standard),
    color var(--duration-instant) var(--curve-standard);
}

@media (hover: hover) {
  .pager__page:hover:not(:disabled) {
    background: var(--color-bg-hover);
    color: var(--color-text-primary);
  }
}

.pager__page:active:not(:disabled) {
  background: var(--color-bg-pressed);
}

/* 当前页：颜色 + 边框 + 字重三重信号，不是只靠颜色 */
.pager__page.is-current {
  color: var(--color-brand);
  font-weight: var(--font-weight-semibold);
  background: var(--color-bg-selected);
  border-color: var(--color-brand);
}

.pager__page:disabled {
  color: var(--color-text-disabled);
  cursor: not-allowed;
}

.pager__gap {
  display: inline-block;
  min-width: 24px;
  text-align: center;
  color: var(--color-text-tertiary);
}

.pager__size {
  display: flex;
  align-items: center;
  gap: var(--space-1);
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
}

.pager__select {
  min-height: 32px;
  padding: var(--space-1) var(--space-2);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-xs);
}

/* 窄屏：隐藏中间页码，避免横向滚动；上一页/下一页与总数仍可用 */
@media (max-width: 767px) {
  .pager {
    justify-content: center;
  }

  .pager__pages {
    display: none;
  }
}
</style>
