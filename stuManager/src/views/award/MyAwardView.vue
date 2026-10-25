<script setup lang="ts">
/**
 * 我的评奖（学生端 /my-award）。
 *
 * 入口只在「我的综测」页头；本页提供可申报奖项（资格自检）、报名与我的申请进度。
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  applyAward,
  fetchEligibility,
  fetchEligibleItems,
  pageMyAwardApplications,
  type AwardApplicationVO,
  type AwardEligibility,
  type AwardItemVO,
} from '@/api/endpoints/award'
import { useToast } from '@/composables/useToast'
import { formatDateTime, toCount } from '@/utils/format'

type TabKey = 'eligible' | 'mine'

const router = useRouter()
const toast = useToast()

const tab = ref<TabKey>('eligible')
const items = ref<AwardItemVO[]>([])
const loading = ref(false)
const error = ref<Error | null>(null)

const applications = ref<AwardApplicationVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const appLoading = ref(false)
const appError = ref<Error | null>(null)

const eligibilityDialog = ref<HTMLDialogElement | null>(null)
const eligibility = ref<AwardEligibility | null>(null)
const eligibilityLoading = ref(false)

const applyDialog = ref<HTMLDialogElement | null>(null)
const applyTarget = ref<AwardItemVO | null>(null)
const applyReason = ref('')
const applyError = ref('')
const applying = ref(false)

async function loadEligible(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    items.value = await fetchEligibleItems()
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('可申报奖项加载失败')
  } finally {
    loading.value = false
  }
}

async function loadApplications(): Promise<void> {
  appLoading.value = true
  appError.value = null
  try {
    const result = await pageMyAwardApplications({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
    })
    applications.value = result.records ?? []
    total.value = toCount(result.total)
  } catch (caught) {
    appError.value = caught instanceof Error ? caught : new Error('我的申请加载失败')
  } finally {
    appLoading.value = false
  }
}

function changeTab(next: TabKey): void {
  if (tab.value === next) return
  tab.value = next
  if (next === 'mine') void loadApplications()
  else void loadEligible()
}

async function openEligibility(item: AwardItemVO): Promise<void> {
  eligibilityLoading.value = true
  eligibility.value = null
  eligibilityDialog.value?.showModal()
  try {
    eligibility.value = await fetchEligibility(item.id)
  } catch {
    eligibilityDialog.value?.close()
  } finally {
    eligibilityLoading.value = false
  }
}

function openApply(item: AwardItemVO): void {
  applyTarget.value = item
  applyReason.value = ''
  applyError.value = ''
  applyDialog.value?.showModal()
}

async function submitApply(): Promise<void> {
  if (!applyTarget.value) return
  applying.value = true
  applyError.value = ''
  try {
    await applyAward(applyTarget.value.id, applyReason.value.trim() || undefined)
    toast.success('报名已提交，等待辅导员审核')
    applyDialog.value?.close()
    void loadEligible()
  } catch (caught) {
    applyError.value = caught instanceof Error ? caught.message : '报名失败'
  } finally {
    applying.value = false
  }
}

function canApply(item: AwardItemVO): boolean {
  return item.eligible === true
    && (!item.applied || item.myApplicationStatus === 3 || item.myApplicationStatus === 4)
}

function applyLabel(item: AwardItemVO): string {
  return item.myApplicationStatus === 3 || item.myApplicationStatus === 4 ? '重新报名' : '报名'
}

function onPage(next: number): void {
  pageNum.value = next
  void loadApplications()
}

function onPageSize(next: number): void {
  pageSize.value = next
  pageNum.value = 1
  void loadApplications()
}

const backLabel = computed(() => '返回我的综测')

onMounted(loadEligible)
</script>

<template>
  <div class="crud-page">
    <AppPageHeader
      title="我的评奖"
      description="查看可申报奖项、资格自检与申请进度；入口在我的综测页头。"
    >
      <template #actions>
        <AppButton variant="ghost" @click="router.push('/my-assess')">{{ backLabel }}</AppButton>
      </template>
    </AppPageHeader>

    <nav class="award-tabs" aria-label="我的评奖视图">
      <button
        type="button"
        class="award-tabs__btn"
        :class="{ 'is-active': tab === 'eligible' }"
        :aria-current="tab === 'eligible' ? 'page' : undefined"
        @click="changeTab('eligible')"
      >
        可申报奖项
      </button>
      <button
        type="button"
        class="award-tabs__btn"
        :class="{ 'is-active': tab === 'mine' }"
        :aria-current="tab === 'mine' ? 'page' : undefined"
        @click="changeTab('mine')"
      >
        我的申请
      </button>
    </nav>

    <template v-if="tab === 'eligible'">
      <AppCard class="section" divided>
        <AppSkeleton v-if="loading && !items.length" :lines="6" height="6rem" />
        <AppErrorState v-else-if="error" :error="error" title="奖项加载失败" @retry="loadEligible" />
        <AppEmptyState
          v-else-if="!items.length"
          compact
          icon="assess"
          title="暂无可申报奖项"
          description="学院发布奖项后，可在这里查看资格并报名。"
        />
        <ul v-else class="award-cards">
          <li v-for="item in items" :key="item.id" class="award-card">
            <div class="award-card__head">
              <strong>{{ item.itemName }}</strong>
              <span class="award-card__year">{{ item.academicYear }}</span>
            </div>
            <p class="award-card__meta">
              {{ item.itemTypeText || '—' }} · 名额 {{ item.quota === 0 ? '不限' : item.quota }}
              <template v-if="item.amount"> · 金额 {{ item.amount }}</template>
            </p>
            <p class="award-card__meta">
              申报：{{ formatDateTime(item.applyStart) }} ~ {{ formatDateTime(item.applyEnd) }}
            </p>
            <p class="award-card__hint" :class="{ 'is-fail': item.eligible === false }">
              {{ item.applied ? `已报名（${item.myApplicationStatusText}）` : item.eligibilityHint || '资格待检查' }}
            </p>
            <div class="award-card__actions">
              <AppButton size="s" @click="openEligibility(item)">资格自检</AppButton>
              <AppButton v-if="canApply(item)" size="s" variant="primary" @click="openApply(item)">
                {{ applyLabel(item) }}
              </AppButton>
              <AppButton v-else-if="item.applied" size="s" variant="ghost"
                @click="changeTab('mine')">查看进度</AppButton>
            </div>
          </li>
        </ul>
      </AppCard>
    </template>

    <template v-else>
      <AppCard class="section" divided>
        <AppSkeleton v-if="appLoading && !applications.length" :lines="6" height="3rem" />
        <AppErrorState v-else-if="appError" :error="appError" title="我的申请加载失败" @retry="loadApplications" />
        <AppEmptyState
          v-else-if="!applications.length"
          compact
          icon="assess"
          title="还没有报名记录"
          description="去「可申报奖项」查看资格并报名。"
        />
        <div v-else class="crud-table-wrap">
          <table class="crud-table">
            <thead>
              <tr>
                <th>奖项</th>
                <th>学年</th>
                <th>报名时间</th>
                <th>快照（PU/活动/综测）</th>
                <th>状态</th>
                <th>审核意见</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in applications" :key="row.id">
                <td><strong>{{ row.itemName }}</strong></td>
                <td>{{ row.academicYear }}</td>
                <td>{{ formatDateTime(row.applyTime) }}</td>
                <td>
                  PU {{ Number(row.puSnapshot ?? 0).toFixed(1) }} · 活动 {{ row.activityCountSnapshot }} 次
                  · 班 {{ row.assessClassRankSnapshot ?? '—' }} / 院 {{ row.assessCollegeRankSnapshot ?? '—' }}
                </td>
                <td>
                  <span class="award-status" :class="`is-${row.status}`">{{ row.statusText }}</span>
                </td>
                <td>{{ row.reviewRemark || '—' }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <AppPagination
          v-if="total"
          :page-num="pageNum"
          :page-size="pageSize"
          :total="total"
          :disabled="appLoading"
          @update:page-num="onPage"
          @update:page-size="onPageSize"
        />
      </AppCard>
    </template>

    <!-- 资格自检 -->
    <dialog ref="eligibilityDialog" class="crud-dialog" aria-labelledby="award-eligibility-title">
      <div class="crud-dialog__body">
        <header class="crud-dialog__header">
          <div>
            <h2 id="award-eligibility-title" class="crud-dialog__title">资格自检</h2>
            <p class="crud-dialog__desc">
              {{ eligibility?.itemName || '正在加载…' }} · {{ eligibility?.academicYear || '' }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭"
            @click="eligibilityDialog?.close()">×</button>
        </header>

        <AppSkeleton v-if="eligibilityLoading" :lines="4" height="2rem" />
        <template v-else-if="eligibility">
          <p v-if="eligibility.disciplineWarning" class="award-alert" role="alert">
            ⚠ {{ eligibility.disciplineWarning }}
          </p>
          <ul class="eligibility-lines">
            <li v-for="line in eligibility.lines" :key="line.code" :class="{ 'is-fail': !line.pass }">
              <span class="eligibility-lines__mark">{{ line.pass ? '✔' : '✘' }}</span>
              <div>
                <strong>{{ line.name }}</strong>
                <p>{{ line.actual }}（要求 {{ line.required }}）</p>
              </div>
            </li>
          </ul>
          <p v-if="eligibility.pendingPuNote" class="award-note">{{ eligibility.pendingPuNote }}</p>
          <p class="award-note">
            处分提醒恒定显示，不替代人工判断；只有奖项勾选“无未解除处分”为硬门槛时才会阻断报名。
          </p>
        </template>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="eligibilityDialog?.close()">关闭</AppButton>
        </footer>
      </div>
    </dialog>

    <!-- 报名 -->
    <dialog ref="applyDialog" class="crud-dialog" aria-labelledby="award-apply-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitApply">
        <header class="crud-dialog__header">
          <div>
            <h2 id="award-apply-title" class="crud-dialog__title">报名「{{ applyTarget?.itemName }}」</h2>
            <p class="crud-dialog__desc">提交后进入辅导员一审；被驳回后可修改理由重新提交。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="applyDialog?.close()">×</button>
        </header>
        <div class="crud-form">
          <label class="crud-field">
            <span>申请理由（可空，≤1000 字）</span>
            <textarea v-model="applyReason" rows="4" maxlength="1000" />
          </label>
          <p v-if="applyError" class="crud-form-error" role="alert">{{ applyError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="applyDialog?.close()">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="applying">提交报名</AppButton>
        </footer>
      </form>
    </dialog>
  </div>
</template>

<style scoped>
.section {
  margin-top: var(--space-4);
}

.award-tabs {
  display: flex;
  gap: var(--space-2);
  flex-wrap: wrap;
  margin-bottom: var(--space-4);
}

.award-tabs__btn {
  min-height: 2.25rem;
  padding: 0 var(--space-4);
  color: var(--color-text-secondary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-pill);
}

.award-tabs__btn.is-active {
  color: var(--color-brand);
  background: var(--color-bg-selected);
  border-color: var(--color-brand);
}

.award-cards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(20rem, 1fr));
  gap: var(--space-3);
  margin: 0;
  padding: 0;
  list-style: none;
}

.award-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding: var(--space-4);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
}

.award-card__head {
  display: flex;
  justify-content: space-between;
  gap: var(--space-2);
}

.award-card__year {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.award-card__meta {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.award-card__hint {
  margin: 0;
  color: var(--color-brand);
  font-size: var(--font-size-s);
}

.award-card__hint.is-fail {
  color: var(--color-danger-text);
}

.award-card__actions {
  display: flex;
  gap: var(--space-2);
  margin-top: auto;
}

.award-status {
  display: inline-block;
  padding: 2px var(--space-2);
  border-radius: var(--radius-pill);
  font-size: var(--font-size-xs);
}

.award-status.is-0 {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.award-status.is-1,
.award-status.is-2 {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.award-status.is-3,
.award-status.is-4 {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.award-alert {
  margin: 0;
  padding: var(--space-3);
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
  border-radius: var(--radius-s);
  font-size: var(--font-size-s);
}

.award-note {
  margin: var(--space-2) 0 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.eligibility-lines {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.eligibility-lines li {
  display: flex;
  gap: var(--space-3);
  padding: var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.eligibility-lines li.is-fail {
  background: var(--color-danger-weak);
}

.eligibility-lines__mark {
  color: var(--color-brand);
  font-weight: var(--font-weight-semibold);
}

.eligibility-lines li.is-fail .eligibility-lines__mark {
  color: var(--color-danger-text);
}

.eligibility-lines p {
  margin: var(--space-1) 0 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

textarea {
  min-height: 6rem;
  padding: var(--space-2) var(--space-3);
  color: inherit;
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
  resize: vertical;
}
</style>
