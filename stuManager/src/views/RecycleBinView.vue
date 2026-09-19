<script setup lang="ts">
/** 管理员回收站：按业务切换软删除记录并执行恢复。 */
import { onMounted, ref, watch } from 'vue'
import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { fetchRecycle, RECYCLE_TABS, restoreRecycle, type RecycleRow, type RecycleTab } from '@/api/endpoints/recycle'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'

const confirm = useConfirm()
const toast = useToast()
const tab = ref<RecycleTab>(RECYCLE_TABS[0])
const rows = ref<RecycleRow[]>([])
const total = ref(0)
const loading = ref(false)
const error = ref<Error | null>(null)

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const result = await fetchRecycle(tab.value)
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

watch(tab, load)
onMounted(load)
</script>

<template>
  <div class="recycle-page">
    <AppPageHeader title="回收站" description="管理员可按业务切换查看软删除记录并恢复。" />
    <AppCard class="recycle-tabs" compact><div role="tablist" aria-label="回收站业务"><button v-for="item in RECYCLE_TABS" :key="item.key" type="button" :class="{ 'is-active': item.key === tab.key }" @click="tab = item">{{ item.label }}</button></div></AppCard>
    <AppCard divided><template #title>{{ tab.label }}</template><template #description>共 {{ total }} 条软删除记录</template><AppSkeleton v-if="loading" :lines="5" height="3rem" /><AppErrorState v-else-if="error" :error="error" title="回收站加载失败" @retry="load" /><AppEmptyState v-else-if="!rows.length" compact icon="inbox" title="暂无软删除记录" description="当前业务没有可恢复的数据。" /><div v-else class="recycle-list"><div v-for="row in rows" :key="row.id" class="recycle-row"><div><strong>{{ row.name || row.realName || row.title || row.unitName || row.username || `记录 #${row.id}` }}</strong><small>ID：{{ row.id }} · {{ row.createTime || '—' }}</small></div><AppButton size="s" variant="primary" @click="restore(row)">恢复</AppButton></div></div></AppCard>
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
.recycle-row strong, .recycle-row small { display: block; }
.recycle-row small { margin-top: 2px; color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
</style>
