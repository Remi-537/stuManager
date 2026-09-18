<script setup lang="ts">
/**
 * 数字化仪表盘：只呈现党团与师生四项核心人员数据。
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
import { toCount } from '@/utils/format'
import LatestNotices from './dashboard/LatestNotices.vue'
import StatCards from './dashboard/StatCards.vue'
import type { StatCardItem } from './dashboard/types'

const userStore = useUserStore()
const summary = useAsync((signal) => fetchDashboardSummary({ signal }))
const noticeFallback = useAsync((signal) =>
  fetchNotices({ pageNum: 1, pageSize: 5, status: 1 }, { signal }),
)
const hasEntered = ref(false)
const summaryData = computed(() => summary.data.value)

const statCards = computed<StatCardItem[]>(() => {
  const data = summaryData.value
  if (!data) return []
  return [
    { key: 'party', label: '党员数量', value: toCount(data.partyMemberCount), icon: 'party', hint: '含预备党员与正式党员' },
    { key: 'league', label: '团员数量', value: toCount(data.leagueMemberCount), icon: 'league', hint: '当前有效团员档案数量' },
    { key: 'student', label: '学生数量', value: toCount(data.studentCount), icon: 'student', hint: '当前未删除且在读的学生' },
    { key: 'teacher', label: '教师数量', value: toCount(data.teacherCount), icon: 'teacher', hint: '当前正常状态的在职教师' },
  ]
})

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

onMounted(async () => {
  await loadSummary()
  hasEntered.value = true
})
</script>

<template>
  <div class="dashboard">
    <AppPageHeader
      :title="`你好，${userStore.displayName}`"
      description="核心人员数据一屏掌握；消息与待办统一收纳在右上角。"
    >
      <template #actions>
        <AppButton icon="refresh" :loading="summary.loading.value" @click="loadSummary">刷新</AppButton>
      </template>
    </AppPageHeader>

    <section class="dashboard__section" aria-labelledby="stats-heading">
      <div class="dashboard__section-head">
        <div>
          <h2 id="stats-heading" class="dashboard__section-title">人员数据总览</h2>
          <p class="dashboard__section-desc">数据为全校口径，不随当前登录角色变化</p>
        </div>
        <span class="dashboard__live">实时汇总</span>
      </div>
      <AppSkeleton v-if="summary.loading.value && !summary.settled.value" :lines="3" height="7rem" />
      <AppErrorState
        v-else-if="summary.error.value && !summaryData"
        :error="summary.error.value"
        title="统计概览加载失败"
        @retry="loadSummary"
      />
      <StatCards v-else :cards="statCards" :animate="hasEntered && !summary.loading.value" />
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
        />
      </AppCard>
    </section>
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
