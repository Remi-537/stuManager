<script setup lang="ts">
/**
 * 仪表盘。
 *
 * 数据源：`GET /dashboard/summary`（一次请求给齐统计卡 + 待办 + 未读 + 最新公告）。
 *
 * 【分区降级】summary 是**一个**接口，因此"每个卡片各自请求"在本项目里并不存在。
 * 这里做到的分区独立性是：
 *   1. 未读消息区独立走 `/system/message/unread-count`（与顶栏角标同源），
 *      summary 挂了它照样显示；
 *   2. 公告区在 summary 失败时独立降级为 `/notice/page`（需 notice:list）；
 *   3. 统计卡 / 待办区各自渲染骨架、错误态与重试，互不覆盖；
 *   4. 重试只重取失败的分区，不刷新整页。
 * 这个边界如实写在卡片与页面上，不假装"每张卡都独立"。
 */
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import LatestNotices from './dashboard/LatestNotices.vue'
import StatCards from './dashboard/StatCards.vue'
import TodoCards from './dashboard/TodoCards.vue'
import type { StatCardItem, TodoCardItem } from './dashboard/types'
import { fetchDashboardSummary } from '@/api/endpoints/dashboard'
import { fetchNotices } from '@/api/endpoints/notice'
import type { NoticeVO } from '@/api/types'
import { useAsync } from '@/composables/useAsync'
import { useUnread } from '@/composables/useUnread'
import { useUserStore } from '@/stores/user'
import { toCount } from '@/utils/format'

const userStore = useUserStore()
const unread = useUnread()

const summary = useAsync((signal) => fetchDashboardSummary({ signal }))

/** 公告区的独立降级取数（仅在 summary 失败且当前用户有 notice:list 时启用） */
const noticeFallback = useAsync((signal) =>
  fetchNotices({ pageNum: 1, pageSize: 5, status: 1 }, { signal }),
)

/** 错峰入场只在首次进入播放一次，路由返回/手动刷新不重播 */
const hasEntered = ref(false)

const summaryData = computed(() => summary.data.value)

// ---------------------------------------------------------------------------
// 统计卡：按角色决定**展示哪些卡**（数值本身是全校全局口径，不随角色变化）
// ---------------------------------------------------------------------------
const statCards = computed<StatCardItem[]>(() => {
  const data = summaryData.value
  if (!data) return []

  const orgCards: StatCardItem[] = [
    {
      key: 'club',
      label: '社团数',
      value: toCount(data.clubCount),
      hint: '口径：状态正常的社团（org_unit.unit_type = 2）',
    },
    {
      key: 'union',
      label: '学生会数',
      value: toCount(data.studentUnionCount),
      hint: '口径：顶层学生会（unit_type = 1，不含下属部门）',
    },
  ]

  const studentCard: StatCardItem = {
    key: 'student',
    label: '在读学生',
    value: toCount(data.studentCount),
    hint: '口径：未删除且在读的学生档案数',
  }

  if (userStore.isStudent) {
    // 学生视角：全校师生总数没有决策价值，只保留与其相关的组织类数据
    return [studentCard, ...orgCards]
  }

  return [
    {
      key: 'teacher',
      label: '在职教师',
      value: toCount(data.teacherCount),
      hint: '口径：持院长/书记/辅导员角色且未停用的去重账号数',
    },
    studentCard,
    ...orgCards,
  ]
})

// ---------------------------------------------------------------------------
// 待办卡：口径与列表接口逐条对齐，并对已知偏差显式提示
// ---------------------------------------------------------------------------
const todoCards = computed<TodoCardItem[]>(() => {
  const data = summaryData.value
  if (!data) return []

  const cards: TodoCardItem[] = []
  const canApprove = userStore.hasPerm('leave:approve')
  const canApply = userStore.hasPerm('leave:apply')

  if (canApprove || canApply) {
    const isAdmin = userStore.hasRole('admin')
    const isCollegeLevel = userStore.hasRole('dean') || userStore.hasRole('secretary')

    let to = '/leave'
    let matchNote = ''
    let limitNote: string | undefined

    if (isAdmin) {
      to = '/approve?todo=pending'
      matchNote = '口径：待辅导员审批 + 待书记审批（status 1 与 2）的合计。'
      limitNote =
        '列表接口一次只能按一个状态筛选，因此该卡片对应列表页的"待审批"合计视图，而不是某一条列表的全部记录。'
    } else if (isCollegeLevel) {
      to = '/approve?status=2'
      matchNote = '口径：本院待书记审批（status = 2），与「请假审批 → 待书记审批」列表条数一致。'
    } else if (canApprove) {
      to = '/approve?status=1'
      matchNote = '口径：本班待辅导员审批（status = 1），与「请假审批 → 待辅导员审批」列表条数一致。'
    } else {
      to = '/leave'
      matchNote = '口径：你本人处于审批中（待辅导员 / 待书记）的请假申请数。'
      limitNote =
        '「我的请假」列表没有状态筛选参数，会同时包含已通过、已驳回与已撤销，因此列表条数会多于这里的数字。'
    }

    cards.push({
      key: 'leave',
      label: '请假待办',
      value: toCount(data.leaveTodo),
      icon: 'leave',
      to,
      matchNote,
      limitNote,
    })
  }

  // 组织待办：无审批/成员管理职责的角色拿到的一律是 0，点进去也必 403，故不出卡
  const canOrgTodo = userStore.hasPerm('org:approve') || userStore.hasPerm('org:member:manage')
  if (canOrgTodo) {
    const collegeScoped = userStore.hasPerm('org:approve')
    cards.push({
      key: 'org',
      label: '组织待办',
      value: toCount(data.orgTodo),
      icon: 'org',
      to: '/org?status=0',
      matchNote: collegeScoped
        ? '口径：组织成立/解散申请 + 入社/任职申请中待审批的合计，与「社团学生会管理 → 待审」两个列表条数之和一致。'
        : '口径：仅统计组织成立/解散与成员申请中待审批的合计。',
      limitNote: collegeScoped
        ? undefined
        : '后端仅对院长/书记与管理员统计组织待办，其他管理身份（如社团负责人、学生管理员）恒为 0；0 不代表你所管组织没有待审申请，请到「社团学生会管理」查看。',
    })
  }

  return cards
})

// ---------------------------------------------------------------------------
// 公告区
// ---------------------------------------------------------------------------
const notices = computed<NoticeVO[]>(() => {
  if (summaryData.value) return summaryData.value.latestNotices ?? []
  return noticeFallback.data.value?.records ?? []
})

const noticesLoading = computed(() => {
  if (summary.loading.value && !summary.settled.value) return true
  if (summaryData.value) return false
  return noticeFallback.loading.value
})

const noticesError = computed<Error | null>(() => {
  if (summaryData.value) return null
  return noticeFallback.error.value
})

/** 是否处于"降级取数"状态（summary 挂了、公告单独取成功） */
const noticesDegraded = computed(
  () => !summaryData.value && !!summary.error.value && !!noticeFallback.settled.value,
)

// ---------------------------------------------------------------------------
// 取数
// ---------------------------------------------------------------------------
async function loadSummary(): Promise<void> {
  await summary.run()
  if (summary.error.value) await loadNoticeFallback()
}

async function loadNoticeFallback(): Promise<void> {
  // 无 notice:list 权限时宁可不显示，也不去撞 403
  if (!userStore.hasPerm('notice:list')) return
  await noticeFallback.run()
}

async function retryNotices(): Promise<void> {
  if (!summaryData.value && summary.error.value) {
    await loadNoticeFallback()
    return
  }
  await loadSummary()
}

onMounted(async () => {
  await loadSummary()
  // 未读消息以 summary 为准（两者同源，实测一致），保证卡片与顶栏角标不打架
  if (summaryData.value) unread.set(summaryData.value.unreadMessages)
  hasEntered.value = true
})
</script>

<template>
  <div class="dashboard">
    <AppPageHeader
      :title="`你好，${userStore.displayName}`"
      description="以下为你的工作台概览。统计数字为全校口径，不随登录角色变化；待办按你的角色与数据范围统计。"
    >
      <template #actions>
        <AppButton icon="refresh" :loading="summary.loading.value" @click="loadSummary">
          刷新
        </AppButton>
      </template>
    </AppPageHeader>

    <!-- 统计卡 -->
    <section class="dashboard__section" aria-labelledby="stats-heading">
      <h2 id="stats-heading" class="visually-hidden">统计概览</h2>

      <AppSkeleton v-if="summary.loading.value && !summary.settled.value" :lines="3" height="5.5rem" />

      <AppErrorState
        v-else-if="summary.error.value && !summaryData"
        :error="summary.error.value"
        title="统计概览加载失败"
        @retry="loadSummary"
      />

      <StatCards v-else :cards="statCards" :animate="hasEntered && !summary.loading.value" />
    </section>

    <!-- 待办 -->
    <section class="dashboard__section" aria-labelledby="todos-heading">
      <h2 id="todos-heading" class="dashboard__section-title">我的待办</h2>

      <AppSkeleton v-if="summary.loading.value && !summary.settled.value" :lines="2" height="6rem" />

      <AppErrorState
        v-else-if="summary.error.value && !summaryData"
        :error="summary.error.value"
        title="待办加载失败"
        @retry="loadSummary"
      />

      <AppEmptyState
        v-else-if="todoCards.length === 0"
        compact
        icon="check"
        title="当前没有待办"
        description="你的角色没有审批类待办，或暂时没有需要处理的事项。"
      />

      <TodoCards v-else :cards="todoCards" />
    </section>

    <!-- 公告 + 未读消息 -->
    <div class="dashboard__columns">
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

      <section class="dashboard__section dashboard__section--aside" aria-labelledby="unread-heading">
        <h2 id="unread-heading" class="dashboard__section-title">我的消息</h2>
        <AppCard compact>
          <RouterLink class="unread" to="/message">
            <span class="unread__icon" aria-hidden="true">
              <AppIcon name="message" :size="20" />
            </span>
            <span class="unread__texts">
              <span class="unread__value">{{ unread.count.value }}</span>
              <span class="unread__label">条未读消息</span>
            </span>
            <AppIcon name="chevronRight" :size="18" />
          </RouterLink>
          <p class="unread__hint">与顶栏铃铛角标使用同一数据源，点击进入消息中心。</p>
        </AppCard>
      </section>
    </div>
  </div>
</template>

<style scoped>
.dashboard {
  max-width: 1400px;
}

.dashboard__section + .dashboard__section,
.dashboard__columns {
  margin-top: var(--space-6);
}

.dashboard__section-title {
  margin: 0 0 var(--space-3);
  font-size: var(--font-size-l);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

.dashboard__columns {
  display: grid;
  /* 栅格下限用 rem：minmax 的下限随"默认字号"放大而变大，
     因此 200% 文本缩放下放不下两栏时会**自动堆叠成单列**，无需单独媒体查询。
     min(100%, 22rem) 保证下限永不超过容器宽度，杜绝横向溢出。 */
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 22rem), 1fr));
  gap: var(--space-5);
  align-items: start;
}

.dashboard__columns .dashboard__section {
  margin-top: 0;
  min-width: 0;
}

.unread {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  flex-wrap: wrap;
  padding: var(--space-3);
  color: var(--color-text-primary);
  border-radius: var(--radius-s);
  transition: background-color var(--duration-instant) var(--curve-standard);
}

@media (hover: hover) {
  .unread:hover {
    background: var(--color-bg-hover);
  }
}

.unread:active {
  background: var(--color-bg-pressed);
}

.unread__icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  flex: none;
  color: var(--color-brand);
  background: var(--color-brand-weak);
  border-radius: var(--radius-s);
}

.unread__texts {
  flex: 1 1 auto;
  display: flex;
  align-items: baseline;
  gap: var(--space-1);
  min-width: 0;
  /* 窄容器 / 大字号下数字与文案各自成行，避免被压成 0 宽度而消失 */
  flex-wrap: wrap;
}

.unread__value {
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-semibold);
  line-height: var(--line-height-tight);
  font-variant-numeric: tabular-nums;
}

.unread__label {
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
}

.unread__hint {
  margin: var(--space-3) 0 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
  line-height: var(--line-height-normal);
  /* 长串（编号、路径、后端文案）允许在任意位置断行，避免撑破容器 */
  overflow-wrap: anywhere;
}
</style>
