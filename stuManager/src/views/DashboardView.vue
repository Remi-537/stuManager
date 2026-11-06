<script setup lang="ts">
/**
 * 图表化仪表盘：使用 ECharts 呈现学生性别比例与党员支部分布。
 * 消息和待办统一放在顶栏，避免同一信息在页面内重复出现。
 */
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppErrorState from '@/components/AppErrorState.vue'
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

/** 首页仅展示接口真实返回的数据，不推算未提供的环比、登录次数或成功率。 */
const currentDate = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'full' }).format(new Date())
const greeting = computed(() => {
  const hour = new Date().getHours()
  return hour < 6 ? '夜深了' : hour < 12 ? '上午好' : hour < 14 ? '中午好' : hour < 18 ? '下午好' : '晚上好'
})
const genderTotal = computed(() =>
  (summaryData.value?.studentGenderStats ?? []).reduce((sum, item) => sum + (item.value || 0), 0),
)
const femaleCount = computed(() =>
  (summaryData.value?.studentGenderStats ?? []).filter((item) => item.name.includes('女'))
    .reduce((sum, item) => sum + (item.value || 0), 0),
)
const femalePercent = computed(() => genderTotal.value > 0
  ? Math.round((femaleCount.value / genderTotal.value) * 100)
  : 0,
)
const shortcuts = computed(() => [
  { to: '/student', label: '学生档案', note: '查看学生资料与学籍信息', perm: 'system:student:list', icon: 'student' as const },
  { to: '/apartment', label: '公寓管理', note: '查看楼栋与床位入住情况', perm: 'apartment:list', icon: 'apartment' as const },
  { to: '/activity', label: '活动管理', note: '管理活动与参与记录', perm: 'activity:list', icon: 'activity' as const },
  { to: '/notice', label: '公告通知', note: '查看学校及学院最新公告', perm: 'notice:list', icon: 'bell' as const },
].filter((item) => userStore.hasPerm(item.perm)))

onMounted(async () => {
  await loadSummary()
})
</script>

<template>
  <div class="dashboard">
    <header class="dashboard__welcome">
      <div>
        <p class="dashboard__eyebrow"><span class="dashboard__signal" aria-hidden="true" /> 学工数据 · 当前概览</p>
        <p class="dashboard__date">{{ currentDate }}</p>
        <h1>{{ greeting }}，{{ userStore.displayName }}</h1>
        <p class="dashboard__intro">把学生发展与日常工作放在同一个视野中。{{ scopeDesc }}。</p>
      </div>
      <AppButton icon="refresh" :loading="summary.loading.value" @click="loadSummary">刷新数据</AppButton>
    </header>

    <section class="dashboard__section" aria-labelledby="overview-heading">
      <div class="dashboard__section-head">
        <div><p class="dashboard__section-no">01 / STUDENT AFFAIRS</p><h2 id="overview-heading">人员结构总览</h2></div>
        <span class="dashboard__scope">{{ scopeDesc }}</span>
      </div>
      <AppSkeleton v-if="summary.loading.value && !summary.settled.value" :lines="5" height="5rem" />
      <AppErrorState v-else-if="summary.error.value && !summaryData" :error="summary.error.value" title="统计概览加载失败" @retry="loadSummary" />
      <template v-else>
        <div class="dashboard__grid">
          <article class="dashboard__hero">
            <div class="dashboard__hero-copy">
              <p class="dashboard__metric-label">在读学生 · STUDENTS</p>
              <p class="dashboard__hero-value"><strong>{{ (summaryData?.studentCount ?? 0).toLocaleString('zh-CN') }}</strong><span>人</span></p>
              <p class="dashboard__hero-detail">当前统计范围内，学籍状态为在读的学生人数。</p>
              <RouterLink v-if="userStore.hasPerm('system:student:list')" class="dashboard__hero-link" to="/student">查看学生档案 <span aria-hidden="true">↗</span></RouterLink>
            </div>
            <div class="dashboard__dial" :style="{ '--dial-progress': femalePercent + '%' }" :aria-label="genderTotal ? '在读学生中女生占比 ' + femalePercent + '%' : '暂无学生性别分布数据'" role="img">
              <div class="dashboard__dial-inner"><span>女生占比</span><strong>{{ genderTotal ? femalePercent + '%' : '—' }}</strong><small>基于 {{ genderTotal }} 名有性别统计的在读学生</small></div>
            </div>
          </article>
          <div class="dashboard__side">
            <article class="dashboard__metric"><span class="dashboard__metric-symbol" aria-hidden="true">↗</span><p>在职教师</p><strong>{{ (summaryData?.teacherCount ?? 0).toLocaleString('zh-CN') }}<small>人</small></strong><span>当前范围内在职教职人员</span></article>
            <article class="dashboard__metric"><span class="dashboard__metric-symbol" aria-hidden="true">✦</span><p>党员人数</p><strong>{{ (summaryData?.partyMemberCount ?? 0).toLocaleString('zh-CN') }}<small>人</small></strong><span>含预备党员与正式党员</span></article>
          </div>
        </div>
        <DashboardCharts :student-gender="summaryData?.studentGenderStats ?? []" :party-branches="summaryData?.partyBranchStats ?? []" />
      </template>
    </section>

    <section v-if="shortcuts.length" class="dashboard__section" aria-labelledby="quick-heading">
      <div class="dashboard__section-head"><div><p class="dashboard__section-no">02 / SHORTCUTS</p><h2 id="quick-heading">常用工作入口</h2></div></div>
      <nav class="dashboard__shortcuts" aria-label="常用工作入口">
        <RouterLink v-for="item in shortcuts" :key="item.to" :to="item.to" class="dashboard__shortcut">
          <span class="dashboard__shortcut-icon"><AppIcon :name="item.icon" :size="22" /></span><strong>{{ item.label }}</strong><small>{{ item.note }}</small><span class="dashboard__shortcut-arrow" aria-hidden="true">↗</span>
        </RouterLink>
      </nav>
    </section>

    <section class="dashboard__section" aria-labelledby="notices-heading">
      <div class="dashboard__section-head"><div><p class="dashboard__section-no">03 / INFORMATION</p><h2 id="notices-heading">最新公告</h2></div><RouterLink v-if="userStore.hasPerm('notice:list')" to="/notice" class="dashboard__more">全部公告 ↗</RouterLink></div>
      <AppCard><LatestNotices :notices="notices" :loading="noticesLoading" :error="noticesError" :degraded="noticesDegraded" @retry="retryNotices" @open="openNotice" /></AppCard>
    </section>
    <NoticeDetailDialog ref="noticeDialog" />
  </div>
</template>

<style scoped>
.dashboard { max-width: 94rem; padding-bottom: var(--space-7); }
.dashboard__welcome { display: flex; align-items: flex-end; justify-content: space-between; gap: var(--space-5); flex-wrap: wrap; margin-bottom: var(--space-7); }
.dashboard__eyebrow, .dashboard__section-no { margin: 0 0 var(--space-2); font-size: var(--font-size-xs); font-family: var(--font-family-mono); font-weight: var(--font-weight-semibold); letter-spacing: .15em; color: var(--color-brand); }
.dashboard__signal { display: inline-block; width: .5rem; height: .5rem; margin-right: var(--space-2); background: var(--color-brand); border-radius: var(--radius-pill); box-shadow: 0 0 1rem var(--color-brand); }
.dashboard__date { margin: 0 0 var(--space-2); font-size: var(--font-size-s); color: var(--color-text-tertiary); }
.dashboard__welcome h1 { margin: 0; font-size: var(--font-size-display); letter-spacing: -.035em; line-height: 1.18; }
.dashboard__intro { margin: var(--space-3) 0 0; color: var(--color-text-secondary); }
.dashboard__section { margin-top: var(--space-7); }
.dashboard__section-head { display: flex; justify-content: space-between; align-items: end; flex-wrap: wrap; gap: var(--space-3); margin-bottom: var(--space-4); }
.dashboard__section-head h2 { margin: 0; font-size: var(--font-size-xl); }
.dashboard__scope { color: var(--color-text-secondary); font-size: var(--font-size-s); }
.dashboard__grid { display: grid; grid-template-columns: minmax(0, 1.8fr) minmax(16rem, .8fr); gap: var(--space-4); margin-bottom: var(--space-4); }
.dashboard__hero { position: relative; display: flex; align-items: center; justify-content: space-between; overflow: hidden; min-height: 17rem; gap: var(--space-5); padding: clamp(1.25rem, 3vw, 2.25rem); border: 1px solid var(--color-accent-border); border-radius: var(--radius-xl); background: radial-gradient(circle at 75% 35%, var(--color-accent-weak), transparent 57%), linear-gradient(135deg, var(--color-hero-start), var(--color-hero-end)); color: var(--color-hero-ink); box-shadow: var(--elevation-2); }
.dashboard__hero::before { content: ''; position: absolute; inset: 0; pointer-events: none; opacity: .55; background-image: radial-gradient(var(--color-grid-dot) 1px, transparent 1px); background-size: 1.25rem 1.25rem; }
.dashboard__hero-copy, .dashboard__dial { position: relative; z-index: 1; }
.dashboard__metric-label { margin: 0; color: var(--color-hero-muted); font-size: var(--font-size-s); letter-spacing: .09em; }
.dashboard__hero-value { display: flex; align-items: baseline; gap: var(--space-2); margin: var(--space-3) 0; font-variant-numeric: tabular-nums; }
.dashboard__hero-value strong { font-size: var(--font-size-stat); line-height: 1; letter-spacing: -.04em; }
.dashboard__hero-value span { color: var(--color-hero-muted); }
.dashboard__hero-detail { max-width: 24rem; color: var(--color-hero-muted); font-size: var(--font-size-s); }
.dashboard__hero-link { display: inline-flex; gap: var(--space-2); align-items: center; margin-top: var(--space-4); padding: var(--space-2) var(--space-4); border-radius: var(--radius-pill); background: var(--color-brand); color: var(--color-text-inverse); text-decoration: none; font-weight: var(--font-weight-semibold); }
.dashboard__hero-link:hover { background: var(--color-brand-hover); }
.dashboard__dial { width: clamp(10rem, 15vw, 14rem); aspect-ratio: 1; flex: none; display: grid; place-items: center; border-radius: 50%; background: conic-gradient(var(--color-brand) 0 var(--dial-progress), var(--color-accent-border) var(--dial-progress) 100%); box-shadow: var(--elevation-2); }
.dashboard__dial::before { content: ''; position: absolute; inset: .6rem; border-radius: inherit; background: repeating-conic-gradient(var(--color-hero-ink) 0deg 1.3deg, transparent 1.3deg 6deg); opacity: .28; -webkit-mask: radial-gradient(transparent 63%, var(--color-hero-ink) 64%); mask: radial-gradient(transparent 63%, var(--color-hero-ink) 64%); }
.dashboard__dial-inner { width: 77%; height: 77%; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: var(--space-1); border-radius: 50%; background: var(--color-hero-end); text-align: center; }
.dashboard__dial-inner span, .dashboard__dial-inner small { color: var(--color-hero-muted); font-size: var(--font-size-xs); }
.dashboard__dial-inner strong { font-size: var(--font-size-3xl); font-variant-numeric: tabular-nums; }
.dashboard__dial-inner small { max-width: 8rem; }
.dashboard__side { display: grid; gap: var(--space-4); }
.dashboard__metric { position: relative; display: flex; flex-direction: column; justify-content: center; padding: var(--space-5); background: var(--color-bg-surface); border: 1px solid var(--color-border-subtle); border-radius: var(--radius-xl); box-shadow: var(--elevation-1); }
.dashboard__metric-symbol { position: absolute; top: var(--space-4); right: var(--space-5); color: var(--color-brand); font-size: var(--font-size-2xl); }
.dashboard__metric p { margin: 0 0 var(--space-1); color: var(--color-text-secondary); font-size: var(--font-size-s); }
.dashboard__metric strong { font-size: var(--font-size-3xl); font-variant-numeric: tabular-nums; }
.dashboard__metric strong small { margin-left: var(--space-2); font-size: var(--font-size-m); color: var(--color-text-tertiary); }
.dashboard__metric > span:last-child { color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.dashboard__shortcuts { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: var(--space-3); }
.dashboard__shortcut { position: relative; display: flex; flex-direction: column; gap: var(--space-2); min-width: 0; padding: var(--space-4); background: var(--color-bg-surface); border: 1px solid var(--color-border-subtle); border-radius: var(--radius-l); color: var(--color-text-primary); text-decoration: none; transition: transform var(--duration-short) var(--curve-standard), border-color var(--duration-short) var(--curve-standard); }
.dashboard__shortcut-icon { display: grid; place-items: center; width: 2.5rem; height: 2.5rem; border-radius: var(--radius-m); background: var(--color-brand-weak); color: var(--color-brand); }
.dashboard__shortcut small { color: var(--color-text-tertiary); }
.dashboard__shortcut-arrow { position: absolute; top: var(--space-4); right: var(--space-4); color: var(--color-brand); }
.dashboard__shortcut:hover { border-color: var(--color-accent-border); transform: translateY(calc(-1 * var(--distance-s))); }
.dashboard__more { color: var(--color-brand); font-size: var(--font-size-s); }
@media (prefers-reduced-motion: no-preference) { .dashboard__welcome, .dashboard__hero, .dashboard__metric, .dashboard__shortcut, .dashboard__section > .card { animation: dashboard-arrive var(--duration-spring) var(--curve-spring) both; } .dashboard__metric:nth-child(2) { animation-delay: var(--stagger-step); } .dashboard__shortcuts .dashboard__shortcut:nth-child(2n) { animation-delay: var(--stagger-step); } }
@keyframes dashboard-arrive { from { opacity: 0; transform: translateY(var(--distance-l)) scale(.97); } to { opacity: 1; transform: translateY(0) scale(1); } }
@media (max-width: 1100px) { .dashboard__grid { grid-template-columns: 1fr; } .dashboard__side { grid-template-columns: repeat(2, minmax(0,1fr)); } }
@media (max-width: 760px) { .dashboard__hero { flex-wrap: wrap; } .dashboard__dial { margin-inline: auto; } .dashboard__shortcuts { grid-template-columns: repeat(2, minmax(0,1fr)); } }
@media (max-width: 480px) { .dashboard__side, .dashboard__shortcuts { grid-template-columns: 1fr; } .dashboard__hero { padding: var(--space-4); } }
</style>
