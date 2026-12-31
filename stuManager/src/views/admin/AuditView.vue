<script setup lang="ts">
import { computed, nextTick, onMounted, ref, shallowRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSegmented from '@/components/AppSegmented.vue'
import AppSheet from '@/components/AppSheet.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import HeatGrid from '@/components/charts/HeatGrid.vue'
import Swimlane, { type SwimlaneLane } from '@/components/charts/Swimlane.vue'
import TickRing from '@/components/charts/TickRing.vue'
import TrendChart from '@/components/charts/TrendChart.vue'
import { fetchAuditPage, fetchAuditStats, type AuditRange, type AuditRecord } from '@/api/endpoints/audit'
import { revealRows } from '@/composables/motion'
import { usePagedList } from '@/composables/usePagedList'

const route = useRoute()
const router = useRouter()
const keyword = ref('')
const resultFilter = ref('')
const category = computed(() => route.query.category === 'login' ? 'login' : 'operation')
const loginOnly = computed(() => category.value === 'login')
const categories = [
  { label: '操作日志', value: 'operation' as const },
  { label: '登录日志', value: 'login' as const },
]
const range = ref<AuditRange>('24h')
const view = ref<'trend' | 'detail'>('trend')
const ranges: { label: string; value: AuditRange }[] = [
  { label: '24 小时', value: '24h' },
  { label: '7 天', value: '7d' },
  { label: '30 天', value: '30d' },
]
const viewOptions = computed<{ label: string; value: 'trend' | 'detail' }[]>(() => [
  { label: '趋势', value: 'trend' },
  { label: loginOnly.value ? '热力图' : '泳道', value: 'detail' },
])
const statsSnapshot = shallowRef<{
  data: Awaited<ReturnType<typeof fetchAuditStats>>
  range: AuditRange
  loginOnly: boolean
} | null>(null)
const stats = computed(() => statsSnapshot.value?.data)
const statsLoading = ref(false)
const statsError = shallowRef<unknown>(null)
const detail = shallowRef<AuditRecord | null>(null)
const detailOpen = ref(false)
const table = ref<HTMLTableSectionElement | null>(null)
const listAnchor = ref<HTMLElement | null>(null)
let statsRequest = 0

const { rows, total, pageNum, pageSize, loading, settled, error, load, search, go, resize } = usePagedList(
  (pageNum, pageSize) => fetchAuditPage({
    keyword: keyword.value.trim(),
    result: resultFilter.value === '' ? undefined : Number(resultFilter.value),
    loginOnly: loginOnly.value,
    operationOnly: !loginOnly.value,
    pageNum,
    pageSize,
  }),
)

const trend = computed(() => stats.value?.trend ?? [])
const summary = computed(() => trend.value.reduce((acc, row) => ({
  total: acc.total + row.total,
  failed: acc.failed + row.failed,
}), { total: 0, failed: 0 }))
const lanes = computed(() => {
  const grouped = new Map<string, SwimlaneLane>()
  for (const row of stats.value?.timeline ?? []) {
    const { module, ...block } = row
    const lane = grouped.get(module) ?? { module, count: 0, blocks: [] }
    lane.blocks.push({ ...block, endSec: block.startSec + 300 })
    lane.count += block.count
    grouped.set(module, lane)
  }
  return [...grouped.values()].sort((a, b) => b.count - a.count)
})

async function loadStats(): Promise<void> {
  const request = ++statsRequest
  const requestedRange = range.value
  const requestedLoginOnly = loginOnly.value
  statsError.value = null
  statsLoading.value = true
  try {
    const data = await fetchAuditStats(requestedRange, requestedLoginOnly)
    if (request === statsRequest) statsSnapshot.value = { data, range: requestedRange, loginOnly: requestedLoginOnly }
  } catch (cause) {
    if (request === statsRequest) statsError.value = cause
  } finally {
    if (request === statsRequest) statsLoading.value = false
  }
}

function syncRoute(): void {
  keyword.value = typeof route.query.keyword === 'string' ? route.query.keyword : ''
  resultFilter.value = ''
  view.value = 'trend'
  detailOpen.value = false
  search()
  void loadStats()
}

function selectCategory(value: 'operation' | 'login'): void {
  if (value === category.value) return
  void router.replace({ query: { ...route.query, category: value === 'login' ? value : undefined, keyword: undefined } })
}

function focusModule(module: string): void {
  if (statsLoading.value || statsSnapshot.value?.loginOnly !== loginOnly.value) return
  keyword.value = module
  search()
  listAnchor.value?.scrollIntoView({ block: 'start' })
}

function showDetail(row: AuditRecord): void {
  detail.value = row
  detailOpen.value = true
}

const prettyParams = computed(() => {
  const params = detail.value?.params
  if (!params) return '—'
  try { return JSON.stringify(JSON.parse(params), null, 2) } catch { return params }
})

onMounted(syncRoute)
watch([category, () => route.query.keyword], syncRoute)
watch(range, loadStats)
watch(rows, () => nextTick(() => revealRows(table.value?.rows ?? [])))
</script>

<template>
  <div class="advanced-page">
    <header class="advanced-toolbar audit-heading reveal">
      <h1>日志中心</h1>
      <AppSegmented :model-value="category" label="日志分类" :options="categories" @update:model-value="selectCategory" />
    </header>
    <section class="advanced-panel m-surface reveal" aria-label="日志概览" :aria-busy="statsLoading">
      <div class="advanced-toolbar audit-controls">
        <h2>概览</h2>
        <div class="advanced-toolbar__spacer" />
        <AppSegmented v-model="range" label="时间范围" :options="ranges" />
      </div>
      <AppErrorState v-if="statsError" compact :error="statsError" @retry="loadStats" />
      <AppSkeleton v-if="statsLoading && !stats" />
      <template v-else-if="stats">
        <dl class="audit-metrics">
          <div><dt>总次数</dt><dd>{{ summary.total.toLocaleString('zh-CN') }}</dd></div>
          <div><dt>成功</dt><dd>{{ (summary.total - summary.failed).toLocaleString('zh-CN') }}</dd></div>
          <div><dt>失败</dt><dd>{{ summary.failed.toLocaleString('zh-CN') }}</dd></div>
          <div class="audit-rate">
            <dt class="visually-hidden">成功率</dt>
            <dd><TickRing :size="88" :value="summary.total ? (summary.total - summary.failed) / summary.total * 100 : null" label="成功率" /></dd>
          </div>
        </dl>
        <div class="advanced-toolbar audit-controls">
          <h2>{{ viewOptions.find(option => option.value === view)?.label }}</h2>
          <div class="advanced-toolbar__spacer" />
          <AppSegmented v-model="view" label="日志视图" :options="viewOptions" />
        </div>
        <TrendChart
          v-if="view === 'trend'"
          :values="trend.map(item => item.total)"
          :secondary="trend.map(item => item.failed)"
          :labels="trend.map(item => statsSnapshot?.range === '24h' ? item.bucket.slice(11) : item.bucket.slice(5))"
          :primary-label="statsSnapshot?.loginOnly ? '登录' : '操作'"
          unit=" 次"
          :dots="false"
        />
        <div v-else-if="statsSnapshot?.loginOnly" class="advanced-scroll">
          <HeatGrid :cells="stats.heat" />
        </div>
        <Swimlane
          v-else-if="lanes.length"
          :lanes="lanes"
          :now-sec="stats.nowSec"
          @select="focusModule($event.lane.module)"
        />
        <AppEmptyState v-else compact title="今天暂无操作记录" />
      </template>
    </section>

    <section ref="listAnchor" class="advanced-panel m-surface reveal" aria-label="日志明细" :aria-busy="loading">
      <h2 class="audit-record-title">日志明细</h2>
      <form class="advanced-toolbar audit-controls filter-bar filter-bar--wrap filter-bar--surface" role="search" @submit.prevent="search">
        <label class="advanced-filter filter-bar__search"><span class="visually-hidden">关键词</span><input v-model="keyword" type="search" placeholder="模块、操作或账号" /></label>
        <label class="advanced-filter"><span class="visually-hidden">结果</span><select v-model="resultFilter"><option value="">全部结果</option><option value="1">成功</option><option value="0">失败</option></select></label>
        <AppButton type="submit" variant="primary">查询</AppButton>
      </form>
      <AppErrorState v-if="error" compact :error="error" @retry="load" />
      <AppSkeleton v-else-if="loading && !settled" />
      <AppEmptyState v-else-if="!rows.length" compact title="暂无记录" />
      <div v-else class="advanced-scroll">
        <table class="advanced-table">
          <thead><tr><th scope="col">操作</th><th scope="col">账号</th><th scope="col">来源</th><th scope="col">结果</th><th scope="col">耗时</th><th scope="col">时间</th><th scope="col">明细</th></tr></thead>
          <tbody ref="table">
            <tr v-for="row in rows" :key="row.id">
              <td><strong>{{ row.action }}</strong><small class="audit-module">{{ row.module }}</small></td>
              <td>{{ row.username || '—' }}</td>
              <td>{{ row.ip || '—' }}</td>
              <td :class="row.result === 1 ? 'audit-ok' : 'audit-failed'">{{ row.result === 1 ? '成功' : '失败' }}</td>
              <td>{{ row.costTime == null ? '—' : row.costTime + ' ms' }}</td>
              <td>{{ row.createTime.replace('T', ' ') }}</td>
              <td><AppButton size="s" variant="ghost" :disabled="loading" @click="showDetail(row)">查看</AppButton></td>
            </tr>
          </tbody>
        </table>
      </div>
      <AppPagination v-if="total" :page-num="pageNum" :page-size="pageSize" :total="total" :disabled="loading" @update:page-num="go" @update:page-size="resize" />
    </section>

    <AppSheet :open="detailOpen" :title="detail?.action ?? '日志详情'" drawer @close="detailOpen = false">
      <template v-if="detail">
        <dl class="audit-detail">
          <div><dt>账号</dt><dd>{{ detail.username || '—' }}</dd></div>
          <div><dt>来源</dt><dd>{{ detail.ip || '—' }}</dd></div>
          <div><dt>时间</dt><dd>{{ detail.createTime.replace('T', ' ') }}</dd></div>
          <div><dt>耗时</dt><dd>{{ detail.costTime ?? '—' }} ms</dd></div>
        </dl>
        <h3 v-if="detail.errorMsg">失败原因</h3>
        <p v-if="detail.errorMsg">{{ detail.errorMsg }}</p>
        <template v-if="!loginOnly">
          <h3>请求参数</h3>
          <pre>{{ prettyParams }}</pre>
        </template>
      </template>
    </AppSheet>
  </div>
</template>

<style scoped>
.audit-heading { justify-content: space-between; }
.audit-heading h1 { margin: 0; font-size: 24px; }
.audit-controls { margin-bottom: 14px; }
.audit-controls h2 { margin: 0; font-size: 16px; }
.audit-record-title { margin: 0 0 12px; font-size: 16px; }
.audit-metrics,
.audit-detail {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(110px, 1fr));
  gap: 10px;
  margin: 0 0 20px;
}
.audit-metrics > div,
.audit-detail > div { padding: 12px; border-radius: var(--r-sm); background: var(--groove-bg); }
.audit-metrics dt,
.audit-detail dt,
.audit-module { color: var(--ink-muted); font-size: 12px; }
.audit-module { display: block; }
.audit-metrics dd { font: 600 24px var(--font-mono); }
.audit-metrics dd,
.audit-detail dd { margin: 4px 0 0; }
.audit-metrics .audit-rate { display: grid; place-items: center; padding: 0; }
.audit-rate dd { margin: 0; }
.audit-rate :deep(.tick-ring-value) { font-size: 17px; }
.audit-rate :deep(.tick-ring-value sup) { font-size: 9px; }
.audit-rate :deep(.tick-ring-label) { font-size: 9px; letter-spacing: 0; }
.audit-ok { color: var(--color-success-text); }
.audit-failed { color: var(--color-danger-text); }
pre { padding: 12px; border-radius: var(--r-xs); white-space: pre-wrap; overflow-wrap: anywhere; background: var(--groove-bg); }
</style>
