<script setup lang="ts">
/**
 * 图表化仪表盘：使用 ECharts 呈现学生性别比例与党员支部分布。
 * 消息和待办统一放在顶栏，避免同一信息在页面内重复出现。
 */
import { computed, onMounted, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { fetchDashboardSummary } from '@/api/endpoints/dashboard'
import { fetchNotices } from '@/api/endpoints/notice'
import type { NoticeVO } from '@/api/types'
import { useAsync } from '@/composables/useAsync'
import { useUserStore } from '@/stores/user'
import DashboardCharts from './dashboard/DashboardCharts.vue'
import LatestNotices from './dashboard/LatestNotices.vue'
import NoticeDetailDialog from './dashboard/NoticeDetailDialog.vue'

const userStore = useUserStore()
const noticeDialog = ref<InstanceType<typeof NoticeDetailDialog> | null>(null)
const summary = useAsync((signal) => fetchDashboardSummary({ signal }))
const noticeFallback = useAsync((signal) =>
  fetchNotices({ pageNum: 1, pageSize: 5, status: 1 }, { signal }),
)
const summaryData = computed(() => summary.data.value)
const scopeDesc = computed(() =>
  userStore.hasRole('admin')
    ? '数据为全校口径'
    : '数据为所在学院口径，本院所有成员均可查看',
)

const notices = computed<NoticeVO[]>(() => {
  if (summaryData.value) return summaryData.value.latestNotices ?? []
  return noticeFallback.data.value?.records ?? []
})
const noticesLoading = computed(() => {
  if (summary.loading.value && !summary.settled.value) return true
  if (summaryData.value) return false
  return noticeFallback.loading.value
})
const noticesError = computed<Error | null>(() => summaryData.value ? null : noticeFallback.error.value)
const noticesDegraded = computed(
  () => !summaryData.value && !!summary.error.value && !!noticeFallback.settled.value,
)

async function loadSummary(): Promise<void> {
  await summary.run()
  if (summary.error.value) await loadNoticeFallback()
}

async function loadNoticeFallback(): Promise<void> {
  if (userStore.hasPerm('notice:list')) await noticeFallback.run()
}

async function retryNotices(): Promise<void> {
  if (!summaryData.value && summary.error.value) await loadNoticeFallback()
  else await loadSummary()
}

function openNotice(id: number): void {
  void noticeDialog.value?.open(id)
}

onMounted(async () => {
  await loadSummary()
})
</script>

<template>
  <div class="dashboard">
    <AppPageHeader
      :title="`你好，${userStore.displayName}`"
      description="通过图表查看学生结构与党员支部分布；消息与待办统一收纳在右上角。"
    >
      <template #actions>
        <AppButton icon="refresh" :loading="summary.loading.value" @click="loadSummary">刷新</AppButton>
      </template>
    </AppPageHeader>

    <section class="dashboard__section" aria-labelledby="stats-heading">
      <div class="dashboard__section-head">
        <div>
          <h2 id="stats-heading" class="dashboard__section-title">人员结构总览</h2>
          <p class="dashboard__section-desc">{{ scopeDesc }}</p>
        </div>
        <span class="dashboard__live">实时汇总</span>
      </div>
      <AppSkeleton v-if="summary.loading.value && !summary.settled.value" :lines="5" height="5rem" />
      <AppErrorState
        v-else-if="summary.error.value && !summaryData"
        :error="summary.error.value"
        title="统计概览加载失败"
        @retry="loadSummary"
      />
      <DashboardCharts
        v-else
        :student-gender="summaryData?.studentGenderStats ?? []"
        :party-branches="summaryData?.partyBranchStats ?? []"
      />
    </section>

    <section class="dashboard__section" aria-labelledby="notices-heading">
      <h2 id="notices-heading" class="dashboard__section-title">最新公告</h2>
      <AppCard>
        <LatestNotices
          :notices="notices"
          :loading="noticesLoading"
          :error="noticesError"
          :degraded="noticesDegraded"
          @retry="retryNotices"
          @open="openNotice"
        />
      </AppCard>
    </section>

    <NoticeDetailDialog ref="noticeDialog" />
  </div>
</template>

<style scoped>
.dashboard { max-width: 1400px; }
.dashboard__section + .dashboard__section { margin-top: var(--space-7); }
.dashboard__section-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-4);
  margin-bottom: var(--space-3);
}
.dashboard__section-title {
  margin: 0 0 var(--space-3);
  font-size: var(--font-size-l);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}
.dashboard__section-head .dashboard__section-title { margin-bottom: 0; }
.dashboard__section-desc {
  margin: var(--space-1) 0 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}
.dashboard__live {
  flex: none;
  padding: var(--space-1) var(--space-3);
  color: var(--color-success-text);
  font-size: var(--font-size-xs);
  background: var(--color-success-weak);
  border: 1px solid var(--color-success-border);
  border-radius: var(--radius-pill);
}
</style>
