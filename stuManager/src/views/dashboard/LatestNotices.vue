<script setup lang="ts">
/**
 * 仪表盘"最新公告"列表（最多 5 条）。
 *
 * 数据来源优先级：
 *   1. `/dashboard/summary` 的 `latestNotices`（同一请求，最省）；
 *   2. 若 summary 整体失败 → 本区块**独立降级**为 `GET /notice/page?status=1&pageSize=5`
 *      （需要 `notice:list` 权限），从而做到"一个接口挂了不至于整页空白"。
 *
 * 点击条目在首页原地弹出公告详情，不跳转页面；弹窗内可再进入公告列表。
 */
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import type { NoticeVO } from '@/api/types'
import { formatDateTime, truncate } from '@/utils/format'

defineProps<{
  notices: NoticeVO[]
  loading: boolean
  error: Error | null
  /** 取数来源，用于向用户说明降级情况 */
  degraded: boolean
}>()

const emit = defineEmits<{ retry: []; open: [id: number] }>()
</script>

<template>
  <div class="notices" :aria-busy="loading">
    <p v-if="degraded && !error" class="notices__degraded">
      <AppIcon name="info" :size="16" />
      <span>首页汇总接口暂不可用，公告已改为单独读取（其余区块可能不完整）。</span>
    </p>

    <AppSkeleton v-if="loading && !notices.length" :lines="4" height="1.125rem" />

    <AppErrorState v-else-if="error" :error="error" compact @retry="emit('retry')" />

    <AppEmptyState
      v-else-if="notices.length === 0"
      compact
      title="暂无公告"
      description="学院或学校发布公告后会显示在这里。"
    />

    <ul v-else class="notices__list">
      <li v-for="notice in notices" :key="notice.id" class="notices__item">
        <button type="button" class="notices__link" @click="emit('open', notice.id)">
          <span class="notices__type" :class="`notices__type--${notice.noticeType}`">
            {{ notice.noticeTypeText }}
          </span>
          <span class="notices__title">{{ notice.title }}</span>
          <time class="notices__time" :datetime="notice.publishTime ?? undefined">
            {{ formatDateTime(notice.publishTime) }}
          </time>
        </button>
        <p class="notices__excerpt">{{ truncate(notice.content, 70) }}</p>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.notices {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.notices__degraded {
  display: flex;
  align-items: flex-start;
  gap: var(--space-2);
  margin: 0;
  padding: var(--space-2) var(--space-3);
  font-size: var(--font-size-xs);
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
  border-radius: var(--radius-xs);
  line-height: var(--line-height-normal);
}

.notices__list {
  display: flex;
  flex-direction: column;
  margin: 0;
  padding: 0;
  list-style: none;
}

.notices__item + .notices__item {
  border-top: 1px solid var(--color-border-subtle);
}

.notices__link {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  /* 允许折行：窄容器 / 大字号下时间落到第二行，标题不被压成 0 宽度 */
  flex-wrap: wrap;
  width: 100%;
  padding: var(--space-3) var(--space-2);
  font: inherit;
  color: inherit;
  text-align: left;
  background: transparent;
  border: 0;
  border-radius: var(--radius-xs);
  cursor: pointer;
  transition: background-color var(--duration-instant) var(--curve-standard);
}

@media (hover: hover) {
  .notices__link:hover {
    background: var(--color-bg-hover);
  }
}

.notices__link:active {
  background: var(--color-bg-pressed);
}

/* 类型标签：颜色 + 文案双信号（noticeTypeText 由后端翻译，前端不建映射） */
.notices__type {
  flex: none;
  padding: 1px var(--space-2);
  font-size: var(--font-size-xs);
  border-radius: var(--radius-pill);
  color: var(--color-info-text);
  background: var(--color-info-weak);
}

.notices__type--2 {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.notices__type--3 {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.notices__title {
  flex: 1 1 auto;
  /* 保留最小可读宽度；放不下时靠 flex-wrap 把时间挤到下一行 */
  min-width: 7em;
  font-size: var(--font-size-m);
  color: var(--color-text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.notices__time {
  flex: none;
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
}

.notices__excerpt {
  margin: 0 0 var(--space-3) var(--space-2);
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
  line-height: var(--line-height-normal);
}

@media (max-width: 767px) {
  .notices__time {
    display: none;
  }
}
</style>
