<script setup lang="ts">
/**
 * 综合素质测评（成绩查询及授权人员最终 B 成绩录入）。
 *
 * 不依赖测评方案/结果快照：后端按所选学年审核通过的 PU 截图、人工 B 成绩与官方五维口径实时计算，
 * 支持按姓名/学号、学院、班级、学年（全部/单学年）筛选；点击“查看明细”可下钻五维与 PU 构成。
 */
import { computed, onMounted, reactive, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AiImageLightbox from '@/components/ai/AiImageLightbox.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import AchievementHeader from '@/components/achievement/AchievementHeader.vue'
import '@/styles/achievement.css'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { academicYearOptions, currentAcademicYear } from '@/utils/academicYear'
import { formatDateTime, truncate } from '@/utils/format'
import { formatFileSize } from '@/utils/noticeFile'
import {
  fetchScorePage,
  saveCultureScore,
  type AssessScore,
  type AssessScoreDimension,
  type AssessScorePage,
} from '@/api/endpoints/assess'
import {
  approvePuImport,
  fetchPuImportDetail,
  fetchPuImportPage,
  rejectPuImport,
  type PuImportVO,
} from '@/api/endpoints/pu'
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
  () => pageData.value?.cultureNote ?? '学业成绩由授权人员录入最终成绩，未录入暂按 0 分计入',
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
  if (dimension.dimensionCode === 'CULTURE') return dimension.pending ? '学业成绩未录入' : '人工录入学业成绩'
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

// ---------------------------------------------------------------------------
// B 维度按权限点编辑，不依赖角色名称。
const canEditCulture = computed(() => user.hasPerm('assess:culture:edit'))
const cultureDialog = ref<HTMLDialogElement | null>(null)
const cultureTarget = ref<AssessScore | null>(null)
const cultureValue = ref('')
const cultureError = ref('')
const cultureSaving = ref(false)

function cultureDimension(row: AssessScore): AssessScoreDimension | undefined {
  return row.dimensions.find(item => item.dimensionCode === 'CULTURE')
}
function openCultureEditor(row: AssessScore): void {
  if (!canEditCulture.value) return
  cultureTarget.value = row
  const dimension = cultureDimension(row)
  cultureValue.value = dimension && !dimension.pending ? String(dimension.score) : ''
  cultureError.value = ''
  cultureDialog.value?.showModal()
}
function closeCultureEditor(): void {
  if (cultureSaving.value) return
  cultureDialog.value?.close()
  cultureTarget.value = null
}
async function submitCulture(): Promise<void> {
  const target = cultureTarget.value
  if (!target || cultureSaving.value) return
  const value = cultureValue.value.trim()
  if (!/^\d{1,8}(?:\.\d{1,2})?$/.test(value)) {
    cultureError.value = '请填写非负成绩，最多八位整数、两位小数'
    return
  }
  cultureSaving.value = true
  cultureError.value = ''
  try {
    await saveCultureScore({ studentId: target.studentId, academicYear: target.academicYear, score: Number(value) })
    cultureDialog.value?.close()
    cultureTarget.value = null
    toast.success('学业成绩已保存，总分与排名已重新计算')
    await loadScores()
    if (detail.value?.studentId === target.studentId && detail.value.academicYear === target.academicYear) {
      const updated = !error.value && rows.value.find(row => row.studentId === target.studentId && row.academicYear === target.academicYear)
      if (updated) detail.value = updated
      else closeDetail()
    }
  } catch (caught) {
    cultureError.value = caught instanceof Error ? caught.message : '学业成绩保存失败'
  } finally {
    cultureSaving.value = false
  }
}

// PU 识别审核（学生上传截图 → AI 识别 → 教师通过后计入综测）
// ---------------------------------------------------------------------------
const user = useUserStore()
const toast = useToast()
const confirm = useConfirm()
const canReviewPu = computed(() => user.hasPerm('assess:pu:review'))

const PU_STATUS_OPTIONS: Array<{ value: number | ''; label: string }> = [
  { value: '', label: '全部状态' },
  { value: 2, label: '待审核' },
  { value: 1, label: '识别中' },
  { value: 0, label: '待识别' },
  { value: 4, label: '已驳回' },
  { value: 3, label: '已生效' },
  { value: 6, label: '已被替换' },
]

const puDialog = ref<HTMLDialogElement | null>(null)
const puKeyword = ref('')
const puYear = ref('')
const puStatus = ref<number | ''>('')
const puPage = reactive({ pageNum: 1, pageSize: 10 })
const puRows = ref<PuImportVO[]>([])
const puTotal = ref(0)
const puLoading = ref(false)
const puError = ref<Error | null>(null)

const puDetailDialog = ref<HTMLDialogElement | null>(null)
const puDetail = ref<PuImportVO | null>(null)
const puImageLightbox = ref<InstanceType<typeof AiImageLightbox> | null>(null)
const puDetailLoading = ref(false)
const puRemark = ref('')
const puReviewing = ref(false)
const puReviewError = ref('')

function puStatusTone(status: number): string {
  if (status === 3) return 'status-pill--ok'
  if (status === 2) return 'status-pill--warn'
  if (status === 4 || status === 5) return 'status-pill--error'
  if (status === 6) return 'status-pill--muted'
  return 'status-pill--running'
}

function openPuReview(): void {
  if (!canReviewPu.value) return
  puDialog.value?.showModal()
  if (!puRows.value.length) void loadPuPage()
}

function closePuReview(): void {
  puDialog.value?.close()
}

async function loadPuPage(): Promise<void> {
  puLoading.value = true
  puError.value = null
  try {
    const data = await fetchPuImportPage({
      keyword: puKeyword.value.trim() || undefined,
      academicYear: puYear.value || undefined,
      status: puStatus.value === '' ? undefined : puStatus.value,
      pageNum: puPage.pageNum,
      pageSize: puPage.pageSize,
    })
    puRows.value = data.records ?? []
    puTotal.value = data.total ?? 0
  } catch (caught) {
    puError.value = caught instanceof Error ? caught : new Error('PU 识别记录加载失败')
  } finally {
    puLoading.value = false
  }
}

function searchPu(): void {
  puPage.pageNum = 1
  void loadPuPage()
}

function resetPuFilters(): void {
  puKeyword.value = ''
  puYear.value = ''
  puStatus.value = ''
  puPage.pageNum = 1
  void loadPuPage()
}

function changePuPage(next: number): void {
  puPage.pageNum = next
  void loadPuPage()
}

function changePuPageSize(size: number): void {
  puPage.pageSize = size
  puPage.pageNum = 1
  void loadPuPage()
}

async function openPuDetail(row: PuImportVO): Promise<void> {
  puDetail.value = row
  puRemark.value = ''
  puReviewError.value = ''
  puDetailDialog.value?.showModal()
  puDetailLoading.value = true
  try {
    puDetail.value = await fetchPuImportDetail(row.id)
  } catch {
    // 全局 http 层已提示；保留列表行中的基础信息
  } finally {
    puDetailLoading.value = false
  }
}

function previewPuScreenshot(): void {
  if (!puDetail.value) return
  void puImageLightbox.value?.openUrl(puDetail.value.fileUrl, puDetail.value.fileName || 'PU 截图')
}

function closePuDetail(): void {
  puImageLightbox.value?.close()
  puDetailDialog.value?.close()
}

async function approveCurrentPu(): Promise<void> {
  const record = puDetail.value
  if (!record || puReviewing.value) return
  const confirmed = await confirm.ask({
    title: '通过 PU 截图',
    message: `确认通过「${record.studentName ?? record.studentNo ?? '该学生'}」${record.academicYear} 学年的 PU 截图？通过后该学年综测立即按此截图计算。`,
    confirmText: '通过',
  })
  if (!confirmed) return
  puReviewing.value = true
  puReviewError.value = ''
  try {
    await approvePuImport(record.id, puRemark.value)
    toast.success('已审核通过，该截图将计入综测')
    closePuDetail()
    void loadPuPage()
    void loadScores()
  } catch (caught) {
    puReviewError.value = caught instanceof Error ? caught.message : '审核失败，请稍后重试'
  } finally {
    puReviewing.value = false
  }
}

async function rejectCurrentPu(): Promise<void> {
  const record = puDetail.value
  if (!record || puReviewing.value) return
  if (!puRemark.value.trim()) {
    puReviewError.value = '请填写驳回原因'
    return
  }
  puReviewing.value = true
  puReviewError.value = ''
  try {
    await rejectPuImport(record.id, puRemark.value)
    toast.success('已驳回，学生可重新截图上传')
    closePuDetail()
    void loadPuPage()
  } catch (caught) {
    puReviewError.value = caught instanceof Error ? caught.message : '驳回失败，请稍后重试'
  } finally {
    puReviewing.value = false
  }
}

onMounted(() => {
  void loadFilters()
  void loadScores()
})
</script>

<template>
  <div class="assess-page achievement-page">
    <AchievementHeader current="assess" title="综合素质测评">
      <template #actions>
        <AppButton v-if="canReviewPu" variant="ghost" @click="openPuReview">PU 识别审核</AppButton>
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
        {{ cultureNote }}；A/C/D/E 只统计审核通过且已归类的 PU 截图，待识别、待审核与已驳回的截图不计入。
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
            : '本学年暂无在读学生或尚无审核通过的 PU 截图。'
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
                <th>学业成绩</th>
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
                <td>{{ cultureDimension(row)?.pending ? '未录入' : scoreText(cultureDimension(row)?.score) }}</td>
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

    <dialog ref="cultureDialog" class="assess-dialog culture-dialog" @cancel.prevent="closeCultureEditor">
      <form v-if="cultureTarget" class="dialog-shell" @submit.prevent="submitCulture">
        <header class="dialog-header">
          <div><h2>编辑学业成绩</h2><p class="dialog-meta">{{ cultureTarget.studentName }} · {{ cultureTarget.studentNo }} · {{ cultureTarget.academicYear }}</p></div>
          <AppButton variant="ghost" :disabled="cultureSaving" @click="closeCultureEditor">关闭</AppButton>
        </header>
        <div class="dialog-body">
          <AppInput v-model="cultureValue" label="学业成绩" inputmode="decimal" required
            :disabled="cultureSaving" :error="cultureError" hint="填写最终学业成绩，系统按 40% 计入总分；0 分是有效录入。" />
        </div>
        <footer class="dialog-footer"><AppButton :disabled="cultureSaving" variant="ghost" @click="closeCultureEditor">取消</AppButton><AppButton type="submit" :loading="cultureSaving">保存成绩</AppButton></footer>
      </form>
    </dialog>

    <dialog ref="yearSummaryDialog" class="assess-dialog" @cancel.prevent="closeYearSummary">
      <div class="dialog-shell">
        <header class="dialog-header">
          <h2>学年汇总</h2>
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
                  <th>原始分 / 学业成绩</th>
                  <th>维度得分</th>
                  <th>加权得分</th>
                  <th>成绩来源 / PU 构成</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="dimension in detailDimensions" :key="dimension.dimensionCode">
                  <td>
                    <span class="letter">{{ dimension.letter }}</span>
                    <strong>{{ dimension.dimensionCode === 'CULTURE' ? '学业成绩' : dimension.dimensionName }}</strong>
                    <small v-if="dimension.pending">学业成绩未录入，暂按 0 分计入</small>
                  </td>
                  <td>{{ dimension.weight }}%</td>
                  <td>{{ scoreText(dimension.baseScore) }}</td>
                  <td>{{ scoreText(dimension.rawValue) }}</td>
                  <td><strong>{{ scoreText(dimension.score) }}</strong></td>
                  <td>{{ scoreText(dimension.weightedScore) }}</td>
                  <td>
                    {{ dimensionPuText(dimension) }}
                    <AppButton v-if="dimension.dimensionCode === 'CULTURE' && canEditCulture" size="s" variant="ghost"
                      aria-label="编辑学业成绩" @click="openCultureEditor(detail)">编辑</AppButton>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>

        <footer class="dialog-footer">
          <AppButton @click="closeDetail">关闭</AppButton>
        </footer>
      </div>
    </dialog>

    <dialog ref="puDialog" class="assess-dialog pu-list-dialog" @cancel.prevent="closePuReview">
      <div class="dialog-shell">
        <header class="dialog-header">
          <h2>PU 识别审核</h2>
          <AppButton variant="ghost" size="s" @click="closePuReview">关闭</AppButton>
        </header>

        <div class="dialog-body">
          <div class="filters">
            <AppInput
              v-model="puKeyword"
              label="学生"
              type="search"
              placeholder="姓名 / 学号"
              @enter="searchPu"
            />
            <label class="select-field">
              <span>学年</span>
              <select v-model="puYear" @change="searchPu">
                <option value="">全部学年</option>
                <option v-for="year in yearOptions" :key="year" :value="year">{{ year }}</option>
              </select>
            </label>
            <label class="select-field">
              <span>状态</span>
              <select v-model="puStatus" @change="searchPu">
                <option v-for="item in PU_STATUS_OPTIONS" :key="String(item.value)" :value="item.value">
                  {{ item.label }}
                </option>
              </select>
            </label>
            <div class="filters__actions">
              <AppButton size="m" :loading="puLoading" @click="searchPu">查询</AppButton>
              <AppButton variant="ghost" @click="resetPuFilters">重置</AppButton>
            </div>
          </div>

          <div v-if="puLoading" class="skeleton-list">
            <AppSkeleton v-for="index in 5" :key="index" height="2.25rem" />
          </div>
          <AppErrorState
            v-else-if="puError"
            :error="puError"
            title="PU 识别记录加载失败"
            @retry="loadPuPage"
          />
          <AppEmptyState
            v-else-if="!puRows.length"
            icon="assess"
            title="暂无 PU 截图记录"
            description="学生上传截图并完成识别后会显示在这里。"
          />
          <template v-else>
            <div class="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>学生</th>
                    <th>学年</th>
                    <th>状态</th>
                    <th>识别核对</th>
                    <th>PU 总分</th>
                    <th>上传时间</th>
                    <th class="col-action">操作</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="row in puRows" :key="row.id">
                    <td>
                      <strong>{{ row.studentName ?? '—' }}</strong>
                      <small>{{ row.studentNo ?? '—' }}</small>
                    </td>
                    <td>{{ row.academicYear }}</td>
                    <td>
                      <span class="status-pill" :class="puStatusTone(row.status)">
                        {{ row.statusText ?? '—' }}
                      </span>
                    </td>
                    <td>
                      {{ row.detectedYear ?? '—' }} · {{ row.detectedName ?? '—' }}
                      <small v-if="row.identityMessage">{{ truncate(row.identityMessage, 48) }}</small>
                    </td>
                    <td><strong class="score">{{ scoreText(row.totalPu) }}</strong></td>
                    <td>{{ formatDateTime(row.createTime) }}</td>
                    <td class="col-action">
                      <AppButton size="s" variant="ghost" @click="openPuDetail(row)">查看</AppButton>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>

            <AppPagination
              :page-num="puPage.pageNum"
              :page-size="puPage.pageSize"
              :total="puTotal"
              :disabled="puLoading"
              @update:page-num="changePuPage"
              @update:page-size="changePuPageSize"
            />
          </template>
        </div>
      </div>
    </dialog>

    <dialog ref="puDetailDialog" class="assess-dialog pu-detail-dialog" @cancel.prevent="closePuDetail"
      @close="puDetail = null">
      <div v-if="puDetail" class="dialog-shell">
        <header class="dialog-header">
          <div>
            <h2>PU 截图详情</h2>
            <p class="dialog-meta">
              {{ puDetail.studentName ?? '—' }} · {{ puDetail.studentNo ?? '—' }} ·
              {{ puDetail.collegeName ?? '—' }} · {{ puDetail.className ?? '—' }} ·
              {{ puDetail.academicYear }}
            </p>
          </div>
          <span class="status-pill" :class="puStatusTone(puDetail.status)">
            {{ puDetail.statusText ?? '—' }}
          </span>
        </header>

        <div class="dialog-body">
          <div class="pu-detail-grid">
            <figure class="pu-preview">
              <button type="button" aria-label="放大查看 PU 截图" @click="previewPuScreenshot">
                <img
                  :src="puDetail.fileUrl"
                  :alt="`${puDetail.studentName ?? ''} 的 PU 截图`"
                  loading="lazy"
                />
              </button>
              <figcaption>
                {{ puDetail.fileName ?? 'PU 截图' }} · {{ formatFileSize(puDetail.fileSize) }}
              </figcaption>
            </figure>

            <div class="pu-detail-main">
              <dl class="pu-facts">
                <div><dt>识别学年</dt><dd>{{ puDetail.detectedYear ?? '—' }}</dd></div>
                <div><dt>识别姓名</dt><dd>{{ puDetail.detectedName ?? '—' }}</dd></div>
                <div><dt>识别学号</dt><dd>{{ puDetail.detectedNo ?? '—' }}</dd></div>
                <div><dt>PU 总分</dt><dd>{{ scoreText(puDetail.totalPu) }}</dd></div>
              </dl>

              <p v-if="puDetail.identityMessage" class="pu-alert">
                身份核对：{{ puDetail.identityMessage }}
              </p>
              <p v-if="puDetail.errorMessage" class="pu-alert pu-alert--error">
                {{ puDetail.errorMessage }}
              </p>
              <p v-if="puDetail.status === 4 && puDetail.reviewRemark" class="pu-alert pu-alert--error">
                驳回原因：{{ puDetail.reviewRemark }}
              </p>

              <div v-if="puDetail.categories?.length" class="pu-table-wrap">
                <table class="pu-category-table">
                  <thead>
                    <tr>
                      <th>类别</th>
                      <th>PU 分数</th>
                      <th>计入维度</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="item in puDetail.categories" :key="item.puCategory">
                      <td>{{ item.puCategory }}. {{ item.categoryName }}</td>
                      <td>{{ scoreText(item.puScore) }}</td>
                      <td>{{ item.dimensionName }}</td>
                    </tr>
                  </tbody>
                </table>
              </div>
              <p v-if="puDetailLoading" class="dialog-note">正在加载完整明细…</p>
            </div>
          </div>

          <section v-if="puDetail.status === 2" class="pu-review">
            <label class="pu-review__field">
              <span>审核意见</span>
              <textarea
                v-model="puRemark"
                rows="3"
                maxlength="500"
                placeholder="通过可不填；驳回必须填写原因，学生可据此重新截图"
              />
            </label>
            <p v-if="puReviewError" class="pu-alert pu-alert--error" role="alert">{{ puReviewError }}</p>
          </section>
          <p v-else-if="puDetail.reviewRemark" class="pu-alert">审核意见：{{ puDetail.reviewRemark }}</p>
        </div>

        <footer class="dialog-footer">
          <p class="dialog-note">通过后该学年综测立即按此截图 PU 计算；同一学年再次通过会替换旧记录。</p>
          <div class="dialog-actions">
            <AppButton @click="closePuDetail">关闭</AppButton>
            <template v-if="puDetail.status === 2">
              <AppButton variant="danger" :loading="puReviewing" @click="rejectCurrentPu">驳回</AppButton>
              <AppButton variant="primary" :loading="puReviewing" @click="approveCurrentPu">通过</AppButton>
            </template>
          </div>
        </footer>
      </div>
    </dialog>
    <AiImageLightbox ref="puImageLightbox" />
  </div>
</template>

<style scoped>
.assess-dialog.culture-dialog { width: min(32rem, calc(100vw - var(--space-6))); }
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

/* ---------------------------------------------------------------------------
 * PU 识别审核
 * ------------------------------------------------------------------------- */
.pu-list-dialog {
  width: min(78rem, calc(100vw - var(--space-6)));
}

.pu-detail-dialog {
  width: min(76rem, calc(100vw - var(--space-6)));
}

.status-pill {
  display: inline-flex;
  align-items: center;
  padding: 2px var(--space-2);
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-medium);
  white-space: nowrap;
  border-radius: var(--radius-pill);
}

.status-pill--ok {
  color: var(--color-success-text);
  background: var(--color-success-weak);
}

.status-pill--warn {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.status-pill--error {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.status-pill--muted {
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
}

.status-pill--running {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.pu-detail-grid {
  display: grid;
  grid-template-columns: minmax(16rem, 1fr) minmax(22rem, 1.15fr);
  gap: var(--space-4);
  align-items: start;
}

.pu-preview {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: 0;
}

.pu-preview button {
  width: 100%;
  padding: 0;
  cursor: zoom-in;
  display: block;
  overflow: hidden;
  background: var(--color-bg-sunken);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
}

.pu-preview img {
  display: block;
  width: 100%;
  max-height: 30rem;
  object-fit: contain;
}

.pu-preview figcaption {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.pu-detail-main {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  min-width: 0;
}

.pu-facts {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(7rem, 1fr));
  gap: var(--space-3);
  margin: 0;
}

.pu-facts dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.pu-facts dd {
  margin: var(--space-1) 0 0;
  color: var(--color-text-primary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
}

.pu-alert {
  margin: 0;
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.pu-alert--error {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.pu-table-wrap {
  overflow-x: auto;
}

.pu-category-table {
  min-width: 0;
}

.pu-category-table th,
.pu-category-table td {
  padding: var(--space-2) var(--space-3);
  font-size: var(--font-size-xs);
}

.pu-review {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin-top: var(--space-4);
}

.pu-review__field {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
}

.pu-review__field textarea {
  width: 100%;
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-primary);
  font: inherit;
  font-size: var(--font-size-s);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
  resize: vertical;
}

.dialog-actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

@media (max-width: 767px) {
  .filters :deep(.field),
  .select-field {
    flex: 1 1 100%;
  }

  .pu-detail-grid {
    grid-template-columns: 1fr;
  }

  .pu-preview img {
    max-height: 20rem;
  }

  .dialog-actions {
    width: 100%;
  }

  .dialog-actions :deep(.btn) {
    flex: 1;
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
