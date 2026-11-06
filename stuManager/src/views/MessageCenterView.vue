<script setup lang="ts">
/**
 * 消息中心（M2）：本人站内信。
 *
 * 【数据口径】`/system/message/my/page` 恒返回本人数据（Service 从登录态推导），
 *   前端不传 userId，也不做越权过滤 —— 安全边界在后端。
 * 【已读联动】标记已读后调用 `useUnread().refresh()`，
 *   保证顶栏铃铛角标与列表数字同源、不会出现"列表已读但角标还在"。
 */
import { computed, onMounted, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import InformationHeader from '@/components/information/InformationHeader.vue'
import '@/styles/information.css'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { fetchMyMessages, markAllMessagesRead, markMessageRead } from '@/api/endpoints/message'
import type { SysMessage } from '@/api/types'
import { useToast } from '@/composables/useToast'
import { useUnread } from '@/composables/useUnread'

const toast = useToast()
const unread = useUnread()

/** 已读筛选：不传 = 全部，0 = 未读，1 = 已读 */
type ReadFilter = 'all' | 'unread' | 'read'
const TABS: { key: ReadFilter; label: string }[] = [
  { key: 'all', label: '全部' },
  { key: 'unread', label: '未读' },
  { key: 'read', label: '已读' },
]
const tab = ref<ReadFilter>('all')

const rows = ref<SysMessage[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const error = ref<Error | null>(null)
const markingAll = ref(false)
/** 正在标记已读的单条 ID（同一条连点时不重复请求） */
const markingId = ref<number | null>(null)

const unreadCount = computed(() => unread.count.value)

function readParam(): 0 | 1 | undefined {
  if (tab.value === 'unread') return 0
  if (tab.value === 'read') return 1
  return undefined
}

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const result = await fetchMyMessages({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      read: readParam(),
    })
    rows.value = result.records ?? []
    total.value = result.total ?? 0
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('消息加载失败')
  } finally {
    loading.value = false
  }
}

function changeTab(next: ReadFilter): void {
  if (tab.value === next) return
  tab.value = next
  pageNum.value = 1
  void load()
}

function onPage(next: number): void {
  pageNum.value = next
  void load()
}

function onPageSize(next: number): void {
  pageSize.value = next
  pageNum.value = 1
  void load()
}

/** 单条标记已读：服务端确认后才改本地状态（不做先改后撤回的乐观更新）。 */
async function markRead(row: SysMessage): Promise<void> {
  if (row.isRead === 1 || markingId.value === row.id) return
  markingId.value = row.id
  try {
    await markMessageRead(row.id)
    row.isRead = 1
    await unread.refresh()
    // 在"未读"页签下，标完就已不属于本列表，需重新取数以保持列表与计数一致
    if (tab.value === 'unread') await load()
  } finally {
    markingId.value = null
  }
}

/** 全部标记已读：无未读时后端也返回成功，按钮保持可用不会报错。 */
async function markAll(): Promise<void> {
  if (markingAll.value) return
  markingAll.value = true
  try {
    await markAllMessagesRead()
    toast.success('已全部标记为已读')
    await unread.refresh()
    await load()
  } finally {
    markingAll.value = false
  }
}

/** 时间显示：后端为 ISO-8601，这里只做本地化展示，不做业务计算。 */
function formatTime(value: string | null): string {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return date.toLocaleString('zh-CN', { hour12: false })
}

onMounted(load)
</script>

<template>
  <div class="crud-page information-page">
    <InformationHeader current="message" title="我的消息" description="请假审批、党团推进等业务通知都会进入这里；未读数与顶栏铃铛同源。" :count="total" count-label="条当前消息" :unread="unreadCount" :loading="loading">
      <template #actions>
        <AppButton :loading="markingAll" :disabled="unreadCount === 0" @click="markAll">全部已读</AppButton>
      </template>
    </InformationHeader>
    <aside class="information-note"><strong>站内消息</strong><span>审批结果与业务提醒只对本人可见；标记已读后，列表和顶栏未读角标同步刷新。</span></aside>

    <AppCard divided>
      <template #title>
        <nav class="msg-tabs" aria-label="消息筛选">
          <button v-for="item in TABS" :key="item.key" type="button"
            :class="{ 'is-active': tab === item.key }"
            :aria-current="tab === item.key ? 'true' : undefined"
            @click="changeTab(item.key)">
            {{ item.label }}
          </button>
        </nav>
      </template>
      <template #description>
        {{ loading ? '正在加载…' : `共 ${total} 条` }}
        <span v-if="unreadCount > 0"> · 未读 {{ unreadCount }} 条</span>
      </template>

      <AppSkeleton v-if="loading && !rows.length" :lines="5" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="消息加载失败" @retry="load" />
      <AppEmptyState v-else-if="!rows.length" compact icon="message" title="暂无消息"
        :description="tab === 'unread' ? '没有未读消息，去「全部」看看历史通知。' : '当前筛选下没有消息。'" />
      <ul v-else class="msg-list">
        <li v-for="row in rows" :key="row.id" class="msg-item" :class="{ 'is-unread': row.isRead === 0 }">
          <div class="msg-item__main">
            <p class="msg-item__title">
              <span v-if="row.isRead === 0" class="msg-item__dot" aria-hidden="true"></span>
              <span class="visually-hidden" v-if="row.isRead === 0">未读：</span>
              {{ row.title }}
            </p>
            <p class="msg-item__content">{{ row.content }}</p>
            <p class="msg-item__meta">{{ formatTime(row.createTime) }}</p>
          </div>
          <div class="msg-item__actions">
            <AppButton v-if="row.isRead === 0" size="s" :loading="markingId === row.id"
              @click="markRead(row)">
              标记已读
            </AppButton>
            <span v-else class="msg-item__read">已读</span>
          </div>
        </li>
      </ul>

      <AppPagination v-if="total" :page-num="pageNum" :page-size="pageSize" :total="total"
        :disabled="loading" @update:page-num="onPage" @update:page-size="onPageSize" />
    </AppCard>
  </div>
</template>

<style scoped>
.msg-tabs {
  display: flex;
  gap: var(--space-1);
  overflow-x: auto;
}

.msg-tabs button {
  min-height: 2.5rem;
  padding: var(--space-1) var(--space-3);
  color: var(--color-text-secondary);
  white-space: nowrap;
  border-radius: var(--radius-s);
}

.msg-tabs button.is-active {
  color: var(--color-brand);
  font-weight: var(--font-weight-semibold);
  background: var(--color-bg-selected);
}

.msg-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding: 0;
  margin: 0;
  list-style: none;
}

.msg-item {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.msg-item.is-unread {
  background: var(--color-brand-weak);
}

.msg-item__main {
  min-width: 0;
}

.msg-item__title {
  display: flex;
  gap: var(--space-2);
  align-items: center;
  margin: 0;
  font-weight: var(--font-weight-semibold);
}

.msg-item__dot {
  flex: none;
  width: 0.5rem;
  height: 0.5rem;
  background: var(--color-brand);
  border-radius: var(--radius-pill);
}

.msg-item__content {
  margin: var(--space-1) 0 0;
  color: var(--color-text-secondary);
  word-break: break-word;
}

.msg-item__meta {
  margin: var(--space-1) 0 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.msg-item__actions {
  flex: none;
}

.msg-item__read {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}
</style>
