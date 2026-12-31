<script setup lang="ts">
/** 管理员回收站：按业务切换逻辑删除记录并执行恢复。 */
import { computed, ref, shallowRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppSegmented from '@/components/AppSegmented.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { fetchRecycle, hardDeleteRecycle, RECYCLE_TABS, restoreRecycle, type RecycleRow } from '@/api/endpoints/recycle'
import { floatBarEnter, floatBarLeave } from '@/composables/motion'
import { useConfirm } from '@/composables/useConfirm'
import { usePagedList } from '@/composables/usePagedList'
import { useToast } from '@/composables/useToast'

const confirm = useConfirm()
const toast = useToast()
const route = useRoute()
const router = useRouter()
const tab = computed(() => RECYCLE_TABS.find((item) => item.key === route.query.tab) ?? RECYCLE_TABS[0])
const tabs = RECYCLE_TABS.map(({ key, label }) => ({ value: key, label }))
const appliedKeyword = computed(() => tab.value.key === 'user' && typeof route.query.keyword === 'string'
  ? route.query.keyword : '')
const keyword = ref(appliedKeyword.value)
const displayedTab = shallowRef(tab.value)
const displayedKeyword = ref(appliedKeyword.value)
const { rows, total, loading, settled, error, load, search, pageNum, pageSize, go, resize } = usePagedList(
  (page, size) => fetchRecycle(tab.value, page, size, appliedKeyword.value || undefined),
)
const selectedIds = ref<number[]>([])
const busy = ref(false)
const recordsLocked = computed(() => busy.value || loading.value || Boolean(error.value) || displayedTab.value !== tab.value)
const allVisibleSelected = computed(() => rows.value.length > 0 && rows.value.every((row) => selectedIds.value.includes(row.id)))

const titleFields: Record<string, string[]> = {
  user: ['realName', 'username', 'userNo'], student: ['name', 'realName', 'userNo'],
  college: ['collegeName', 'collegeCode'], major: ['majorName', 'majorCode'],
  class: ['className', 'classCode'], building: ['buildingName', 'buildingCode'],
  room: ['roomNo'], notice: ['title'],
  org: ['unitName', 'unitCode'], member: ['studentName', 'studentNo'],
  party: ['studentName', 'userName', 'branchName'], material: ['title', 'stepName'],
}
const fieldLabels: Record<string, string> = {
  realName: '姓名', username: '账号', userNo: '学号/工号', name: '姓名', studentNo: '学号',
  collegeName: '学院', collegeCode: '学院编码', majorName: '专业', majorCode: '专业编码',
  className: '班级', classCode: '班级编码', buildingName: '楼栋', buildingCode: '楼栋编号',
  roomNo: '房间号', unitName: '组织', unitCode: '组织编号', studentName: '学生',
  title: '标题', statusText: '状态',
  roleName: '角色', dictName: '字典类型', dictLabel: '字典项', configKey: '参数键',
  createTime: '创建时间', deleteTime: '删除时间', remark: '备注',
}

function displayValue(row: RecycleRow, key: string): string {
  const value = row[key]
  if (value === null || value === undefined || value === '' || typeof value === 'object') return ''
  return String(value)
}

function recordTitle(row: RecycleRow): string {
  for (const field of titleFields[displayedTab.value.key] ?? []) {
    const value = displayValue(row, field)
    if (value) return value
  }
  const known = Object.keys(fieldLabels).find((field) => displayValue(row, field))
  if (known) return `${fieldLabels[known]}：${displayValue(row, known)}`
  return '无可显示的业务名称'
}

function recordDetails(row: RecycleRow): string[] {
  const title = recordTitle(row)
  return Object.entries(row)
    .filter(([key]) => fieldLabels[key] && displayValue(row, key) && displayValue(row, key) !== title)
    .slice(0, 5)
    .map(([key, value]) => `${fieldLabels[key]}：${String(value)}`)
}

async function restore(row: RecycleRow): Promise<void> {
  if (recordsLocked.value) return
  const category = tab.value
  const title = recordTitle(row)
  busy.value = true
  try {
    if (!await confirm.ask({ title: '恢复记录', message: `确定恢复「${title}」？`, confirmText: '恢复' })) return
    await restoreRecycle(category, row.id)
    toast.success('记录已恢复')
    if (tab.value === category) await load()
  } catch {
    // 接口错误由全局提示反馈。
  } finally {
    busy.value = false
  }
}

function toggleRow(id: number, checked: boolean): void {
  selectedIds.value = checked ? [...new Set([...selectedIds.value, id])] : selectedIds.value.filter((item) => item !== id)
}

function toggleVisible(checked: boolean): void {
  selectedIds.value = checked ? [...new Set([...selectedIds.value, ...rows.value.map((row) => row.id)])] : []
}

async function hardDelete(row?: RecycleRow): Promise<void> {
  const ids = row ? [row.id] : [...selectedIds.value]
  if (recordsLocked.value || !ids.length) return
  const category = tab.value
  const label = row ? `「${recordTitle(row)}」` : `选中的 ${ids.length} 条${category.label}记录`
  const failed: Array<{ id: number; reason: string }> = []
  busy.value = true
  try {
    if (!await confirm.ask({
      title: '彻底删除',
      message: `确定永久删除${label}？此操作不可恢复。`,
      confirmText: '彻底删除',
      tone: 'danger',
    })) return
    for (const id of ids) {
      try {
        await hardDeleteRecycle(category, id)
      } catch (caught) {
        failed.push({ id, reason: caught instanceof Error ? caught.message : '彻底删除失败' })
      }
    }
    const success = ids.length - failed.length
    if (failed.length) toast.warning(`已删除 ${success} 条，${failed.length} 条未删除：${failed[0].reason}`)
    else toast.success(`已彻底删除 ${success} 条记录`)
    if (tab.value === category) {
      const removed = new Set(ids.filter(id => !failed.some(item => item.id === id)))
      selectedIds.value = selectedIds.value.filter(id => !removed.has(id))
      await load()
    }
  } finally {
    busy.value = false
  }
}

watch([tab, appliedKeyword], () => {
  keyword.value = appliedKeyword.value
  selectedIds.value = []
  search()
}, { immediate: true })
watch([pageNum, pageSize], () => { selectedIds.value = [] })
watch(rows, visible => {
  displayedTab.value = tab.value
  displayedKeyword.value = appliedKeyword.value
  selectedIds.value = selectedIds.value.filter(id => visible.some(row => row.id === id))
})

function selectTab(key: string): void {
  if (busy.value || key === tab.value.key) return
  void router.replace({ query: { ...route.query, tab: key, keyword: undefined } })
}

function searchAccounts(value = keyword.value): void {
  if (busy.value) return
  const term = value.trim()
  keyword.value = term
  if (appliedKeyword.value === term) search()
  else void router.replace({ query: { ...route.query, tab: 'user', keyword: term || undefined } })
}
</script>

<template>
  <div class="advanced-page recycle-page">
    <header class="advanced-toolbar recycle-head reveal">
      <h1>回收站</h1>
      <AppRefreshButton label="刷新回收站" :loading="loading" :disabled="busy" @click="load" />
    </header>

    <AppCard divided :aria-busy="loading">
      <template #title>{{ settled ? displayedTab.label : tab.label }}</template>
      <template #description><span v-if="settled" aria-live="polite">{{ total }} 条记录</span></template>
      <div class="recycle-toolbar">
        <fieldset class="recycle-tabs" :disabled="busy" aria-label="业务分类">
          <AppSegmented :model-value="tab.key" :options="tabs" label="回收站业务" @update:model-value="selectTab" />
        </fieldset>
        <form v-if="tab.key === 'user'" class="advanced-toolbar recycle-search filter-bar filter-bar--wrap" role="search" @submit.prevent="searchAccounts()">
          <label class="advanced-filter">
            <span class="visually-hidden">搜索已删除账号</span>
            <input v-model="keyword" type="search" placeholder="账号、姓名或学号/工号" :disabled="busy" />
          </label>
          <AppButton type="submit" variant="primary" :disabled="busy">查询</AppButton>
          <AppButton v-if="keyword || appliedKeyword" variant="ghost" :disabled="busy" @click="searchAccounts('')">重置</AppButton>
        </form>
      </div>

      <AppErrorState v-if="error" :error="error" title="回收站加载失败" :compact="settled" @retry="load" />
      <AppSkeleton v-if="loading && !settled" :lines="5" height="2.5rem" />
      <AppEmptyState
        v-else-if="settled && !rows.length"
        compact
        icon="inbox"
        :title="displayedKeyword ? '没有匹配的记录' : '暂无可恢复记录'"
      />
      <template v-else-if="settled">
        <div class="recycle-list-head">
          <label class="recycle-select-all">
            <input
              type="checkbox"
              :checked="allVisibleSelected"
              :indeterminate="selectedIds.length > 0 && !allVisibleSelected"
              :disabled="recordsLocked"
              @change="toggleVisible(($event.target as HTMLInputElement).checked)"
            >
            选择当前页
          </label>
        </div>
        <ul class="recycle-list">
          <li v-for="row in rows" :key="row.id" class="recycle-row" :class="{ 'is-selected': selectedIds.includes(row.id) }">
            <input
              type="checkbox"
              :checked="selectedIds.includes(row.id)"
              :disabled="recordsLocked"
              :aria-label="'选择' + recordTitle(row)"
              @change="toggleRow(row.id, ($event.target as HTMLInputElement).checked)"
            >
            <div class="recycle-content">
              <strong>{{ recordTitle(row) }}</strong>
              <small v-if="recordDetails(row).length">{{ recordDetails(row).join(' · ') }}</small>
            </div>
            <div class="recycle-actions">
              <AppButton size="s" variant="secondary" :disabled="recordsLocked" @click="restore(row)">恢复</AppButton>
              <AppButton size="s" variant="ghost" :disabled="recordsLocked" @click="hardDelete(row)">彻底删除</AppButton>
            </div>
          </li>
        </ul>
        <AppPagination
          :page-num="pageNum"
          :page-size="pageSize"
          :total="total"
          :disabled="recordsLocked"
          @update:page-num="go"
          @update:page-size="resize"
        />
      </template>
    </AppCard>
    <Transition :css="false" @enter="floatBarEnter" @leave="floatBarLeave">
      <div v-if="selectedIds.length" class="advanced-commit recycle-selection">
        <strong aria-live="polite">已选 {{ selectedIds.length }} 项</strong>
        <AppButton size="s" :disabled="recordsLocked" @click="toggleVisible(false)">取消选择</AppButton>
        <AppButton size="s" variant="danger" :loading="busy" :disabled="recordsLocked" @click="hardDelete()">彻底删除所选</AppButton>
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.recycle-head { justify-content: space-between; }
.recycle-head h1 { margin: 0; font-size: 24px; }

.recycle-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  padding-bottom: 14px;
}

.recycle-tabs {
  min-width: 0;
  max-width: 100%;
  margin: 0;
  padding: 3px;
  overflow-x: auto;
  border: 0;
}
.recycle-tabs :deep(.segmented) { min-width: max-content; }
.recycle-search { flex: 0 1 auto; }
.recycle-search input { width: min(280px, 56vw); }
.recycle-list-head { padding: 10px 12px; background: var(--groove-bg); border-radius: var(--r-xs); }
.recycle-select-all { display: flex; align-items: center; gap: 10px; }
.recycle-list { margin: 0; padding: 0; list-style: none; }

.recycle-row {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 10px 14px;
  min-height: var(--row-h);
  padding: 8px 12px;
  border-bottom: 1px solid var(--line);
}
.recycle-row:is(:hover, :focus-within) { background: var(--hover-bg); }
.recycle-row.is-selected { background: var(--blue-soft); }
.recycle-content strong, .recycle-content small { display: block; overflow-wrap: anywhere; }
.recycle-content small { margin-top: 3px; color: var(--ink-muted); }
.recycle-actions { display: flex; flex-wrap: wrap; gap: 5px; justify-content: flex-end; }
.recycle-actions :deep(.btn--ghost:not(:disabled)) { color: var(--color-danger-text); }
.recycle-selection { margin-block-start: -6px; }

@media (max-width: 600px) {
  .recycle-row { grid-template-columns: auto minmax(0, 1fr); }
  .recycle-actions { grid-column: 2; justify-content: flex-start; }
}
</style>
