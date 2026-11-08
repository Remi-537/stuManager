<script setup lang="ts">
/**
 * 综合素质测评（教师端成绩查询）。
 *
 * 不依赖测评方案/结果快照：后端按所选学年已到账 PU 与官方五维口径实时计算，
 * 支持按姓名/学号、学院、班级、学年（全部/单学年）筛选；点击“查看明细”可下钻五维与 PU 构成。
 */
import { computed, onMounted, reactive, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import AchievementHeader from '@/components/achievement/AchievementHeader.vue'
import '@/styles/achievement.css'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { academicYearOptions, currentAcademicYear } from '@/utils/academicYear'
import {
  fetchScorePage,
  type AssessScore,
  type AssessScoreDimension,
  type AssessScorePage,
} from '@/api/endpoints/assess'
import {
  fetchClassOptions,
  fetchCollegeOptions,
  type ClassOption,
  type CollegeOption,
} from '@/api/endpoints/edu'

const keyword = ref('')
const collegeId = ref('')
const classId = ref('')
const academicYearFilter = ref(currentAcademicYear())
const colleges = ref<CollegeOption[]>([])
const classes = ref<ClassOption[]>([])
const page = reactive({ pageNum: 1, pageSize: 10 })
const pageData = ref<AssessScorePage | null>(null)
const total = ref(0)
const loading = ref(false)
const error = ref<Error | null>(null)

const rows = computed(() => pageData.value?.records ?? [])
const formulaText = computed(
  () => pageData.value?.formulaText ?? '总分 = A×20% + B×40% + C×10% + D×10% + E×20%',
)
const cultureNote = computed(
  () => pageData.value?.cultureNote ?? '学业成绩（B，40%）待接入，本期暂按 0 分计入',
)
const academicYear = computed(() => pageData.value?.academicYear ?? '—')
const yearOptions = computed(() => pageData.value?.availableYears ?? academicYearOptions())

const selectedCollege = computed(
  () => colleges.value.find((item) => String(item.id) === collegeId.value) ?? null,
)
const classOptions = computed(() =>
  selectedCollege.value
    ? classes.value.filter((item) => item.collegeName === selectedCollege.value?.collegeName)
    : classes.value,
)

function scoreText(value: number | null | undefined): string {
  return value === null || value === undefined ? '—' : Number(value).toFixed(2)
}

function rankText(value: number | null | undefined): string {
  return value === null || value === undefined ? '—' : String(value)
}

function dimensionPuText(dimension: AssessScoreDimension): string {
  if (dimension.pending) return '学业成绩待接入'
  if (!dimension.puDetails?.length) return '—'
  return dimension.puDetails
    .map((item) => `${item.categoryName} ${scoreText(item.puScore)}`)
    .join('、')
}

async function loadFilters(): Promise<void> {
  const [collegeList, classList] = await Promise.allSettled([
    fetchCollegeOptions(),
    fetchClassOptions(),
  ])
  colleges.value = collegeList.status === 'fulfilled' ? collegeList.value : []
  classes.value = classList.status === 'fulfilled' ? classList.value : []
}

async function loadScores(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const data = await fetchScorePage({
      keyword: keyword.value.trim() || undefined,
      academicYear: academicYearFilter.value === 'all' ? 'all' : academicYearFilter.value || undefined,
      filterCollegeId: collegeId.value ? Number(collegeId.value) : undefined,
      filterClassId: classId.value ? Number(classId.value) : undefined,
      pageNum: page.pageNum,
      pageSize: page.pageSize,
    })
    pageData.value = data
    total.value = data.total
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('综测成绩加载失败')
  } finally {
    loading.value = false
  }
}

function searchScores(): void {
  page.pageNum = 1
  void loadScores()
}

function resetFilters(): void {
  keyword.value = ''
  collegeId.value = ''
  classId.value = ''
  academicYearFilter.value = currentAcademicYear()
  page.pageNum = 1
  void loadScores()
}

function onCollegeChange(): void {
  classId.value = ''
  searchScores()
}

function onClassChange(): void {
  searchScores()
}

function onYearChange(): void {
  searchScores()
}

function changePage(next: number): void {
  page.pageNum = next
  void loadScores()
}

function changePageSize(size: number): void {
  page.pageSize = size
  page.pageNum = 1
  void loadScores()
}

function refresh(): void {
  void loadFilters()
  void loadScores()
}

// ---------------------------------------------------------------------------
// 学年汇总 / 综测明细
// ---------------------------------------------------------------------------
const yearSummaryDialog = ref<HTMLDialogElement | null>(null)
const yearSummaries = computed(() => pageData.value?.yearSummaries ?? [])

function openYearSummary(): void {
  yearSummaryDialog.value?.showModal()
}

function closeYearSummary(): void {
  yearSummaryDialog.value?.close()
}

const detailDialog = ref<HTMLDialogElement | null>(null)
const detail = ref<AssessScore | null>(null)
const detailDimensions = computed(() => detail.value?.dimensions ?? [])

function openDetail(row: AssessScore): void {
  detail.value = row
  detailDialog.value?.showModal()
}

function closeDetail(): void {
  detailDialog.value?.close()
}

onMounted(() => {
  void loadFilters()
  void loadScores()
})
</script>

<template>
  <div class="assess-page achievement-page">
    <AchievementHeader current="assess"
      title="综合素质测评"
      description="按所选学年已到账 PU 与官方五维口径实时计算成绩；支持按学院、班级、学年与姓名/学号查询。"
    >
      <template #actions>
        <AppRefreshButton label="刷新综测成绩" :loading="loading" @click="refresh" />
      </template>
    </AchievementHeader>

    <AppCard class="section" compact>
      <div class="filters">
        <AppInput
          v-model="keyword"
          label="学生"
          type="search"
          placeholder="姓名 / 学号"
          @enter="searchScores"
        />
        <label class="select-field">
          <span>学年</span>
          <select v-model="academicYearFilter" @change="onYearChange">
            <option value="all">全部学年</option>
            <option v-for="year in yearOptions" :key="year" :value="year">{{ year }}</option>
          </select>
        </label>
        <label class="select-field">
          <span>学院</span>
          <select v-model="collegeId" @change="onCollegeChange">
            <option value="">全部学院</option>
            <option v-for="item in colleges" :key="item.id" :value="String(item.id)">
              {{ item.collegeName }}
            </option>
          </select>
        </label>
        <label class="select-field">
          <span>班级</span>
          <select v-model="classId" @change="onClassChange">
            <option value="">全部班级</option>
            <option v-for="item in classOptions" :key="item.id" :value="String(item.id)">
              {{ item.className }}
            </option>
          </select>
        </label>
        <div class="filters__actions">
          <AppButton icon="search" :loading="loading" @click="searchScores">查询</AppButton>
          <AppButton variant="ghost" @click="resetFilters">重置</AppButton>
        </div>
      </div>
    </AppCard>

    <div class="formula-bar">
      <p class="formula">{{ formulaText }}</p>
      <p class="formula__note">
        {{ cultureNote }}；只统计已到账且已归类的活动 PU，待发放、已撤销与未归类流水不计入。
      </p>
    </div>

    <AppCard class="section" divided>
      <template #title>学生成绩</template>
      <template #description>排名按班级与学院全量参评学生计算，不受当前筛选影响。</template>
      <template #actions>
        <AppButton size="s" variant="ghost" @click="openYearSummary">学年汇总</AppButton>
      </template>

      <div v-if="loading" class="skeleton-list" aria-busy="true" aria-label="正在加载成绩">
        <AppSkeleton v-for="index in 6" :key="index" height="2.25rem" />
      </div>
      <AppErrorState
        v-else-if="error"
        :error="error"
        title="综测成绩加载失败"
        @retry="loadScores"
      />
      <AppEmptyState
        v-else-if="!rows.length"
        icon="assess"
        title="暂无成绩数据"
        :description="
          keyword || collegeId || classId
            ? '当前筛选条件下没有学生，试试调整学院或班级。'
            : '本学年暂无在读学生或尚无已到账 PU。'
        "
      />
      <template v-else>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>学年</th>
                <th>学生</th>
                <th>学院</th>
                <th>班级</th>
                <th>综测总分</th>
                <th>班级排名</th>
                <th class="col-action">详细</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in rows" :key="`${row.studentId}-${row.academicYear}`">
                <td>{{ row.academicYear }}</td>
                <td>
                  <strong>{{ row.studentName ?? '—' }}</strong>
                  <small>{{ row.studentNo ?? '—' }}</small>
                </td>
                <td>{{ row.collegeName ?? '—' }}</td>
                <td>{{ row.className ?? '—' }}</td>
                <td><strong class="score">{{ scoreText(row.totalScore) }}</strong></td>
                <td>{{ rankText(row.classRank) }}</td>
                <td class="col-action">
                  <AppButton size="s" variant="ghost" @click="openDetail(row)">
                    查看明细
                  </AppButton>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <AppPagination
          :page-num="page.pageNum"
          :page-size="page.pageSize"
          :total="total"
          :disabled="loading"
          @update:page-num="changePage"
          @update:page-size="changePageSize"
        />
      </template>
    </AppCard>

    <dialog ref="yearSummaryDialog" class="assess-dialog" @cancel.prevent="closeYearSummary">
      <div class="dialog-shell">
        <header class="dialog-header">
          <div>
            <h2>学年汇总</h2>
            <p class="dialog-meta">{{ academicYear }} · 按当前筛选范围统计</p>
          </div>
          <AppButton variant="ghost" size="s" @click="closeYearSummary">关闭</AppButton>
        </header>

        <div class="dialog-body">
          <div class="stat-grid">
            <div class="stat-card">
              <span>参评人数</span>
              <strong>{{ total }}</strong>
            </div>
            <div class="stat-card">
              <span>平均分</span>
              <strong>{{ scoreText(pageData?.averageScore) }}</strong>
            </div>
            <div class="stat-card">
              <span>最高分</span>
              <strong>{{ scoreText(pageData?.maxScore) }}</strong>
            </div>
            <div class="stat-card">
              <span>最低分</span>
              <strong>{{ scoreText(pageData?.minScore) }}</strong>
            </div>
            <div class="stat-card">
              <span>统计学年</span>
              <strong>{{ academicYear }}</strong>
            </div>
          </div>

          <div v-if="yearSummaries.length" class="year-summary-grid section">
            <div v-for="item in yearSummaries" :key="item.academicYear" class="year-summary">
              <strong>{{ item.academicYear }}</strong>
              <dl>
                <div><dt>参评</dt><dd>{{ item.studentCount }} 人</dd></div>
                <div><dt>平均</dt><dd>{{ scoreText(item.averageScore) }}</dd></div>
                <div><dt>最高</dt><dd>{{ scoreText(item.maxScore) }}</dd></div>
                <div><dt>最低</dt><dd>{{ scoreText(item.minScore) }}</dd></div>
              </dl>
            </div>
          </div>
          <p v-else class="year-summary-empty">所选学年暂无汇总数据。</p>
        </div>

        <footer class="dialog-footer">
          <p class="dialog-note">“全部学年”按学年分列统计，不跨年求和；切换学年可查看该年明细。</p>
          <AppButton @click="closeYearSummary">关闭</AppButton>
        </footer>
      </div>
    </dialog>

    <dialog ref="detailDialog" class="assess-dialog" @cancel.prevent="closeDetail">
      <div v-if="detail" class="dialog-shell">
        <header class="dialog-header">
          <div>
            <h2>{{ detail.studentName ?? '—' }} 的综测明细</h2>
            <p class="dialog-meta">
              {{ detail.studentNo ?? '—' }} · {{ detail.collegeName ?? '—' }} ·
              {{ detail.className ?? '—' }} · {{ detail.academicYear }}
            </p>
          </div>
          <AppButton variant="ghost" size="s" @click="closeDetail">关闭</AppButton>
        </header>

        <div class="dialog-body">
          <div class="detail-summary">
            <div>
              <span>总分</span>
              <strong>{{ scoreText(detail.totalScore) }}</strong>
            </div>
            <div>
              <span>班级排名</span>
              <strong>{{ rankText(detail.classRank) }}</strong>
            </div>
            <div>
              <span>学院排名</span>
              <strong>{{ rankText(detail.collegeRank) }}</strong>
            </div>
            <div>
              <span>计入 PU</span>
              <strong>{{ scoreText(detail.puTotal) }}</strong>
            </div>
          </div>

          <div class="table-wrap">
            <table class="detail-table">
              <thead>
                <tr>
                  <th>维度</th>
                  <th>权重</th>
                  <th>基础分</th>
                  <th>PU 原始分</th>
                  <th>维度得分</th>
                  <th>加权得分</th>
                  <th>PU 构成</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="dimension in detailDimensions" :key="dimension.dimensionCode">
                  <td>
                    <span class="letter">{{ dimension.letter }}</span>
                    <strong>{{ dimension.dimensionName }}</strong>
                    <small>{{ dimension.pending ? '学业成绩待接入' : 'PU 自动计分' }}</small>
                  </td>
                  <td>{{ dimension.weight }}%</td>
                  <td>{{ scoreText(dimension.baseScore) }}</td>
                  <td>{{ scoreText(dimension.rawValue) }}</td>
                  <td><strong>{{ scoreText(dimension.score) }}</strong></td>
                  <td>{{ scoreText(dimension.weightedScore) }}</td>
                  <td>{{ dimensionPuText(dimension) }}</td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>

        <footer class="dialog-footer">
          <p class="dialog-note">{{ formulaText }}；{{ cultureNote }}。</p>
          <AppButton @click="closeDetail">关闭</AppButton>
        </footer>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.assess-page {
  width: 100%;
  min-width: 0;
}

.section {
  margin-bottom: var(--space-4);
}

.filters {
  display: flex;
  flex-wrap: wrap;
  align-items: end;
  gap: var(--space-3);
}

.filters :deep(.field) {
  min-width: min(15rem, 100%);
  flex: 2 1 24rem;
}

.filters__actions {
  display: flex;
  gap: var(--space-2);
  padding-bottom: 1px;
}

.select-field {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  min-width: min(10rem, 100%);
  flex: 1 1 12rem;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
}

.select-field select {
  min-height: 40px;
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

.formula-bar {
  margin-bottom: var(--space-4);
}

.formula {
  margin: 0 0 var(--space-2);
  padding: var(--space-3) var(--space-4);
  color: var(--color-brand);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-semibold);
  background: var(--color-brand-weak);
  border-radius: var(--radius-s);
}

.formula__note {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(10rem, 1fr));
  gap: var(--space-3);
  margin-bottom: var(--space-4);
}

.stat-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
  padding: var(--space-4);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
}

.stat-card span {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.stat-card strong {
  color: var(--color-text-primary);
  font-size: var(--font-size-xl);
}

.year-summary-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(13rem, 1fr));
  gap: var(--space-3);
}

.year-summary-empty {
  margin: 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.year-summary {
  padding: var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-m);
}

.year-summary > strong {
  display: block;
  margin-bottom: var(--space-2);
  color: var(--color-text-primary);
}

.year-summary dl {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-1) var(--space-3);
  margin: 0;
}

.year-summary dl div {
  display: flex;
  justify-content: space-between;
  gap: var(--space-2);
}

.year-summary dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.year-summary dd {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.skeleton-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  padding: var(--space-2) 0;
}

.table-wrap {
  overflow-x: auto;
}

table {
  width: 100%;
  min-width: 52rem;
  border-collapse: collapse;
}

th,
td {
  padding: var(--space-3);
  text-align: left;
  vertical-align: middle;
  border-bottom: 1px solid var(--color-border-subtle);
}

th {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  white-space: nowrap;
}

td {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

td strong {
  color: var(--color-text-primary);
}

td small {
  display: block;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.score {
  font-size: var(--font-size-m);
}

.col-action {
  text-align: right;
  white-space: nowrap;
}

.assess-dialog {
  width: min(72rem, calc(100vw - var(--space-6)));
  max-height: calc(100dvh - var(--space-6));
  padding: 0;
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-3);
}

.assess-dialog::backdrop {
  background: var(--color-bg-overlay);
}

.dialog-shell {
  display: flex;
  flex-direction: column;
  max-height: inherit;
}

.dialog-header,
.dialog-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-4) var(--space-5);
}

.dialog-header {
  border-bottom: 1px solid var(--color-border-subtle);
}

.dialog-header h2 {
  margin: 0;
  font-size: var(--font-size-l);
  font-weight: var(--font-weight-semibold);
}

.dialog-meta {
  margin: var(--space-1) 0 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.dialog-body {
  padding: var(--space-4) var(--space-5);
  overflow-y: auto;
}

.dialog-footer {
  border-top: 1px solid var(--color-border-subtle);
}

.dialog-note {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}

.detail-summary {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(8rem, 1fr));
  gap: var(--space-3);
  margin-bottom: var(--space-4);
}

.detail-summary > div {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
  padding: var(--space-3) var(--space-4);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.detail-summary span {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.detail-summary strong {
  color: var(--color-brand);
  font-size: var(--font-size-xl);
}

.detail-table {
  min-width: 58rem;
}

.letter {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 1.5rem;
  height: 1.5rem;
  margin-right: var(--space-2);
  color: var(--color-brand);
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-semibold);
  background: var(--color-brand-weak);
  border-radius: var(--radius-s);
}

@media (max-width: 767px) {
  .filters :deep(.field),
  .select-field {
    flex: 1 1 100%;
  }

  .filters__actions {
    width: 100%;
  }

  .dialog-header,
  .dialog-footer {
    flex-direction: column;
    align-items: flex-start;
  }

  .dialog-footer :deep(.btn) {
    width: 100%;
  }
}
</style>
