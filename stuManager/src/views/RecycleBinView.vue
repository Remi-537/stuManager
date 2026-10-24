<script setup lang="ts">
/** 管理员回收站：按业务切换软删除记录并执行恢复。 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import AppInput from '@/components/AppInput.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { fetchRecycle, hardDeleteRecycle, RECYCLE_TABS, restoreRecycle, type RecycleRow, type RecycleTab } from '@/api/endpoints/recycle'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'

const confirm = useConfirm()
const toast = useToast()
const route = useRoute()
const router = useRouter()
const tab = ref<RecycleTab>(RECYCLE_TABS.find((item) => item.key === route.query.tab) ?? RECYCLE_TABS[0])
const keyword = ref(typeof route.query.keyword === 'string' ? route.query.keyword : '')
const rows = ref<RecycleRow[]>([])
const total = ref(0)
const loading = ref(false)
const error = ref<Error | null>(null)
const selectedIds = ref<number[]>([])
const deleting = ref(false)
const allVisibleSelected = computed(() => rows.value.length > 0 && rows.value.every((row) => selectedIds.value.includes(row.id)))

const titleFields: Record<string, string[]> = {
  user: ['realName', 'username', 'userNo'], student: ['name', 'realName', 'userNo'],
  college: ['collegeName', 'collegeCode'], major: ['majorName', 'majorCode'],
  class: ['className', 'classCode'], building: ['buildingName', 'buildingCode'],
  room: ['roomNo'], activity: ['title'], assess: ['schemeName', 'name'], notice: ['title'],
  org: ['unitName', 'unitCode'], member: ['studentName', 'studentNo'],
  party: ['studentName', 'userName', 'branchName'], material: ['title', 'stepName'],
}
const fieldLabels: Record<string, string> = {
  realName: '姓名', username: '账号', userNo: '学号/工号', name: '姓名', studentNo: '学号',
  collegeName: '学院', collegeCode: '学院编码', majorName: '专业', majorCode: '专业编码',
  className: '班级', classCode: '班级编码', buildingName: '楼栋', buildingCode: '楼栋编号',
  roomNo: '房间号', unitName: '组织', unitCode: '组织编号', studentName: '学生',
  schemeName: '方案', title: '标题', activityName: '活动', statusText: '状态',
  roleName: '角色', dictName: '字典类型', dictLabel: '字典项', configKey: '参数键',
  createTime: '创建时间', deleteTime: '删除时间', remark: '备注',
}

function displayValue(row: RecycleRow, key: string): string {
  const value = row[key]
  if (value === null || value === undefined || value === '' || typeof value === 'object') return ''
  return String(value)
}

function recordTitle(row: RecycleRow): string {
  for (const field of titleFields[tab.value.key] ?? []) {
    const value = displayValue(row, field)
    if (value) return value
  }
  const known = Object.keys(fieldLabels).find((field) => displayValue(row, field))
  if (known) return `${fieldLabels[known]}：${displayValue(row, known)}`
  return '无可显示的业务名称'
}

function recordDetails(row: RecycleRow): string[] {
  const skipped = new Set(['id', 'password', 'avatarUrl', 'idCard', 'phone', 'emergencyPhone', 'deleted'])
  return Object.entries(row)
    .filter(([key, value]) => !skipped.has(key) && value !== null && value !== undefined && value !== '' && typeof value !== 'object')
    .filter(([key]) => fieldLabels[key] !== undefined)
    .slice(0, 5)
    .map(([key, value]) => `${fieldLabels[key]}：${String(value)}`)
}

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const result = await fetchRecycle(tab.value, 1, 100, keyword.value.trim() || undefined)
    rows.value = result.records ?? []
    total.value = result.total ?? 0
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('回收站加载失败')
  } finally {
    loading.value = false
  }
}

async function restore(row: RecycleRow): Promise<void> {
  if (!await confirm.ask({ title: '恢复记录', message: '确定恢复这条软删除记录吗？恢复后将重新出现在原业务列表。', confirmText: '恢复' })) return
  await restoreRecycle(tab.value, row.id)
  toast.success('记录已恢复')
  await load()
}

function toggleRow(id: number, checked: boolean): void {
  selectedIds.value = checked ? [...new Set([...selectedIds.value, id])] : selectedIds.value.filter((item) => item !== id)
}

function toggleVisible(checked: boolean): void {
  selectedIds.value = checked ? [...new Set([...selectedIds.value, ...rows.value.map((row) => row.id)])] : []
}

async function hardDelete(row: RecycleRow): Promise<void> {
  if (!await confirm.ask({ title: '彻底删除记录', message: `确定永久删除“${recordTitle(row)}”吗？此操作不可恢复。`, confirmText: '彻底删除', tone: 'danger' })) return
  deleting.value = true
  try {
    await hardDeleteRecycle(tab.value, row.id)
    selectedIds.value = selectedIds.value.filter((id) => id !== row.id)
    toast.success('记录已彻底删除')
    await load()
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '彻底删除失败')
  } finally {
    deleting.value = false
  }
}

async function hardDeleteSelected(): Promise<void> {
  const ids = [...selectedIds.value]
  if (!ids.length || !await confirm.ask({ title: '批量彻底删除', message: `确定永久删除选中的 ${ids.length} 条记录吗？无法删除的记录将保留。此操作不可恢复。`, confirmText: '彻底删除', tone: 'danger' })) return
  deleting.value = true
  let success = 0
  const failed: Array<{ id: number; reason: string }> = []
  try {
    for (const id of ids) {
      try {
        await hardDeleteRecycle(tab.value, id)
        success++
      } catch (caught) {
        failed.push({ id, reason: caught instanceof Error ? caught.message : '彻底删除失败' })
      }
    }
    selectedIds.value = failed.map((item) => item.id)
    if (failed.length) toast.warning(`已删除 ${success} 条，${failed.length} 条未删除：${failed[0].reason}`)
    else toast.success(`已彻底删除 ${success} 条记录`)
    await load()
  } finally {
    deleting.value = false
  }
}

watch(tab, load)
watch(tab, () => { selectedIds.value = [] })
watch(rows, (visible) => { selectedIds.value = selectedIds.value.filter((id) => visible.some((row) => row.id === id)) })
watch(() => route.query, (query) => {
  tab.value = RECYCLE_TABS.find((item) => item.key === query.tab) ?? RECYCLE_TABS[0]
  keyword.value = typeof query.keyword === 'string' ? query.keyword : ''
  void load()
}, { deep: true })
onMounted(load)
function searchAccounts() { void router.replace({ query: { ...route.query, tab: 'user', keyword: keyword.value.trim() || undefined } }) }
</script>

<template>
  <div class="recycle-page">
    <AppPageHeader title="回收站" description="管理员可按业务切换查看软删除记录并恢复。" />
    <AppCard class="recycle-tabs" compact><div role="tablist" aria-label="回收站业务"><button v-for="item in RECYCLE_TABS" :key="item.key" type="button" :class="{ 'is-active': item.key === tab.key }" @click="tab = item">{{ item.label }}</button></div></AppCard>
    <form v-if="tab.key === 'user'" class="recycle-search" @submit.prevent="searchAccounts"><AppInput v-model="keyword" label="搜索已删除账号" placeholder="账号、姓名或学号/工号" /><AppButton type="submit" variant="secondary">搜索</AppButton></form>
    <AppCard divided>
      <template #title>{{ tab.label }}</template>
      <template #description>共 {{ total }} 条软删除记录</template>
      <template #actions><AppButton v-if="selectedIds.length" size="s" variant="danger" :loading="deleting" @click="hardDeleteSelected">彻底删除所选（{{ selectedIds.length }}）</AppButton></template>
      <AppSkeleton v-if="loading" :lines="5" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="回收站加载失败" @retry="load" />
      <AppEmptyState v-else-if="!rows.length" compact icon="inbox" title="暂无软删除记录" description="当前业务没有可恢复的数据。" />
      <div v-else>
        <label class="recycle-select-all"><input type="checkbox" :checked="allVisibleSelected" :disabled="deleting" @change="toggleVisible(($event.target as HTMLInputElement).checked)">选择当前页</label>
        <div class="recycle-list"><div v-for="row in rows" :key="row.id" class="recycle-row">
          <input type="checkbox" :checked="selectedIds.includes(row.id)" :disabled="deleting" :aria-label="`选择${recordTitle(row)}`" @change="toggleRow(row.id, ($event.target as HTMLInputElement).checked)">
          <div class="recycle-content"><strong>{{ recordTitle(row) }}</strong><small v-if="recordDetails(row).length">{{ recordDetails(row).join(' · ') }}</small></div>
          <div class="recycle-actions"><AppButton size="s" variant="primary" :disabled="deleting" @click="restore(row)">恢复</AppButton><AppButton size="s" variant="danger" :disabled="deleting" @click="hardDelete(row)">彻底删除</AppButton></div>
        </div></div>
      </div>
    </AppCard>
  </div>
</template>

<style scoped>
.recycle-page { max-width: 1200px; }
.recycle-tabs { margin-bottom: var(--space-5); overflow-x: auto; }
.recycle-tabs > :deep(.card__body) { padding: var(--space-2); }
.recycle-tabs div { display: flex; gap: var(--space-1); min-width: max-content; }
.recycle-tabs button { min-height: 40px; padding: var(--space-2) var(--space-4); color: var(--color-text-secondary); border-radius: var(--radius-s); }
.recycle-tabs button.is-active { color: var(--color-brand); font-weight: var(--font-weight-semibold); background: var(--color-bg-selected); }
.recycle-list { display: flex; flex-direction: column; gap: var(--space-2); }
.recycle-row { display: flex; align-items: center; justify-content: space-between; gap: var(--space-4); padding: var(--space-3); background: var(--color-bg-canvas); border-radius: var(--radius-s); }
.recycle-select-all { display: flex; align-items: center; gap: var(--space-2); margin-bottom: var(--space-3); }
.recycle-content { min-width: 0; flex: 1; }
.recycle-actions { display: flex; gap: var(--space-2); }
.recycle-row strong, .recycle-row small { display: block; }
.recycle-row small { margin-top: 2px; color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.recycle-row strong { overflow-wrap: anywhere; }
</style>
