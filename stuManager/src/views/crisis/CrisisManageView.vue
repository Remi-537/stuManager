<script setup lang="ts">
/**
 * 危机处理（/crisis，M12）。
 *
 * 教师侧：突发事件上报 → 处置记录时间线 → 标记已处置 → 总结复盘 → 分类/等级/学院统计。
 * 学生不可见；数据范围由后端强制（院长/书记本院、辅导员本班）。
 */
import { computed, onMounted, reactive, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import StudentAffairsHeader from '@/components/affairs/StudentAffairsHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import FilePreviewDialog from '@/components/FilePreviewDialog.vue'
import {
  addCrisisAction,
  fetchCrisisDetail,
  fetchCrisisStats,
  finishCrisisIncident,
  pageCrisisIncidents,
  reportCrisisIncident,
  submitCrisisSummary,
  type CrisisIncidentDetailVO,
  type CrisisIncidentVO,
  type CrisisStatsVO,
} from '@/api/endpoints/crisis'
import {
  fetchClassOptions,
  fetchCollegeOptions,
  type ClassOption,
  type CollegeOption,
} from '@/api/endpoints/edu'
import { uploadFile } from '@/api/endpoints/file'
import { fetchStudents, type StudentVO } from '@/api/endpoints/student'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { formatDateTime, toCount } from '@/utils/format'
import {
  downloadUrl,
  fileExt,
  formatFileSize,
  isImageFile,
  previewUrl,
} from '@/utils/noticeFile'

type TabKey = 'list' | 'stats'

const toast = useToast()
const userStore = useUserStore()

const canAdd = computed(() => userStore.hasPerm('crisis:incident:add'))
const canAction = computed(() => userStore.hasPerm('crisis:action:add'))
const canHandle = computed(() => userStore.hasPerm('crisis:incident:handle'))
const canSummary = computed(() => userStore.hasPerm('crisis:summary:add'))
const canStats = computed(() => userStore.hasPerm('crisis:incident:stats'))

const tabs = computed<Array<{ key: TabKey; label: string }>>(() => {
  const list: Array<{ key: TabKey; label: string }> = [{ key: 'list', label: '事件列表' }]
  if (canStats.value) list.push({ key: 'stats', label: '统计分析' })
  return list
})
const tab = ref<TabKey>('list')

const TYPE_OPTIONS = [
  { value: 1, label: '人身安全' },
  { value: 2, label: '心理危机' },
  { value: 3, label: '舆情' },
  { value: 4, label: '公共卫生' },
  { value: 5, label: '其他' },
]
const LEVEL_OPTIONS = [
  { value: 1, label: '一般' },
  { value: 2, label: '较大' },
  { value: 3, label: '重大' },
  { value: 4, label: '特别重大' },
]
const STATUS_OPTIONS = [
  { value: 0, label: '待处置' },
  { value: 1, label: '处置中' },
  { value: 2, label: '已处置' },
  { value: 3, label: '已复盘' },
]

const typeMap = Object.fromEntries(TYPE_OPTIONS.map((item) => [item.value, item.label]))
const levelMap = Object.fromEntries(LEVEL_OPTIONS.map((item) => [item.value, item.label]))

// ---------------------------------------------------------------------------
// 筛选 + 列表
// ---------------------------------------------------------------------------
const filters = reactive({
  incidentType: null as number | null,
  incidentLevel: null as number | null,
  status: null as number | null,
  keyword: '',
  dateFrom: '',
  dateTo: '',
})
const filterCollegeId = ref('')
const filterClassId = ref('')
const colleges = ref<CollegeOption[]>([])
const classes = ref<ClassOption[]>([])

const selectedCollegeName = computed(
  () => colleges.value.find((item) => String(item.id) === filterCollegeId.value)?.collegeName ?? '',
)
const classOptions = computed(() =>
  selectedCollegeName.value
    ? classes.value.filter((item) => item.collegeName === selectedCollegeName.value)
    : classes.value,
)

const rows = ref<CrisisIncidentVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const error = ref<Error | null>(null)

function queryParams(includePage: boolean): Record<string, unknown> {
  const params: Record<string, unknown> = {
    incidentType: filters.incidentType ?? undefined,
    incidentLevel: filters.incidentLevel ?? undefined,
    status: filters.status ?? undefined,
    keyword: filters.keyword.trim() || undefined,
    dateFrom: filters.dateFrom || undefined,
    dateTo: filters.dateTo || undefined,
    filterCollegeId: filterCollegeId.value ? Number(filterCollegeId.value) : undefined,
    filterClassId: filterClassId.value ? Number(filterClassId.value) : undefined,
  }
  if (includePage) {
    params.pageNum = pageNum.value
    params.pageSize = pageSize.value
  }
  return params
}

async function loadList(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const result = await pageCrisisIncidents(queryParams(true))
    rows.value = result.records ?? []
    total.value = toCount(result.total)
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('危机事件加载失败')
  } finally {
    loading.value = false
  }
}

function search(): void {
  pageNum.value = 1
  void loadList()
}

function resetFilters(): void {
  filters.incidentType = null
  filters.incidentLevel = null
  filters.status = null
  filters.keyword = ''
  filters.dateFrom = ''
  filters.dateTo = ''
  filterCollegeId.value = ''
  filterClassId.value = ''
  pageNum.value = 1
  void loadList()
}

function onCollegeChange(): void {
  filterClassId.value = ''
  search()
}

function onClassChange(): void {
  search()
}

async function loadFilterOptions(): Promise<void> {
  const [collegeList, classList] = await Promise.allSettled([
    fetchCollegeOptions(),
    fetchClassOptions(),
  ])
  colleges.value = collegeList.status === 'fulfilled' ? collegeList.value : []
  classes.value = classList.status === 'fulfilled' ? classList.value : []
}

function changeTab(next: TabKey): void {
  if (!tabs.value.some((item) => item.key === next)) return
  tab.value = next
  if (next === 'list') void loadList()
  else void loadStats()
}

// ---------------------------------------------------------------------------
// 统计
// ---------------------------------------------------------------------------
const stats = ref<CrisisStatsVO | null>(null)
const statsLoading = ref(false)
const statsError = ref<Error | null>(null)

async function loadStats(): Promise<void> {
  if (!canStats.value) return
  statsLoading.value = true
  statsError.value = null
  try {
    stats.value = await fetchCrisisStats(queryParams(false))
  } catch (caught) {
    statsError.value = caught instanceof Error ? caught : new Error('统计加载失败')
  } finally {
    statsLoading.value = false
  }
}

function maxCount(list: Array<{ count: number }> | null | undefined): number {
  return Math.max(1, ...(list ?? []).map((item) => toCount(item.count)))
}

function barWidth(count: number, list: Array<{ count: number }> | null | undefined): string {
  return `${Math.round((toCount(count) / maxCount(list)) * 100)}%`
}

// ---------------------------------------------------------------------------
// 详情
// ---------------------------------------------------------------------------
const detailDialog = ref<HTMLDialogElement | null>(null)
const previewDialog = ref<InstanceType<typeof FilePreviewDialog> | null>(null)
const detail = ref<CrisisIncidentDetailVO | null>(null)
const detailLoading = ref(false)
const detailError = ref<Error | null>(null)
const detailId = ref<number | null>(null)

function openPreview(file: { name: string; url: string }): void {
  void previewDialog.value?.open(file)
}

function openDetail(row: CrisisIncidentVO): void {
  detailId.value = row.id
  detail.value = null
  detailError.value = null
  detailDialog.value?.showModal()
  void loadDetail()
}

async function loadDetail(): Promise<void> {
  if (detailId.value === null) return
  detailLoading.value = true
  detailError.value = null
  try {
    detail.value = await fetchCrisisDetail(detailId.value)
  } catch (caught) {
    detailError.value = caught instanceof Error ? caught : new Error('事件详情加载失败')
  } finally {
    detailLoading.value = false
  }
}

function closeDetail(): void {
  detailDialog.value?.close()
  detailId.value = null
  detail.value = null
}

// ---------------------------------------------------------------------------
// 上报事件
// ---------------------------------------------------------------------------
const reportDialog = ref<HTMLDialogElement | null>(null)
const reportError = ref('')
const reportSaving = ref(false)
const reportForm = reactive({
  incidentType: 1,
  incidentLevel: 1,
  title: '',
  occurTime: '',
  location: '',
  description: '',
  keyword: '',
})
const studentResults = ref<StudentVO[]>([])
const selectedStudents = ref<StudentVO[]>([])
const studentLoading = ref(false)

// --- 上报附件 ---------------------------------------------------------------
interface AttachmentDraft {
  name: string
  url: string
  size: number
}

const MAX_ATTACHMENTS = 10
/** 与后端 FileService 白名单保持一致；具体类型仍由服务端复核 */
const ATTACHMENT_ACCEPT = '.jpg,.jpeg,.png,.gif,.pdf,.doc,.docx,.xls,.xlsx,.zip'
const attachmentInput = ref<HTMLInputElement | null>(null)
const uploadingAttachments = ref(false)
const formAttachments = ref<AttachmentDraft[]>([])

function pickAttachments(): void {
  attachmentInput.value?.click()
}

async function onAttachmentsSelected(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const files = [...(input.files ?? [])]
  input.value = ''
  if (!files.length) return
  const remaining = MAX_ATTACHMENTS - formAttachments.value.length
  if (remaining <= 0) {
    toast.warning(`最多上传 ${MAX_ATTACHMENTS} 个附件`)
    return
  }
  const accepted = files.slice(0, remaining)
  if (files.length > remaining) {
    toast.warning(`最多上传 ${MAX_ATTACHMENTS} 个附件，已忽略多余文件`)
  }
  uploadingAttachments.value = true
  try {
    for (const file of accepted) {
      const uploaded = await uploadFile(file)
      formAttachments.value.push({ name: uploaded.name, url: uploaded.url, size: uploaded.size })
    }
  } catch (caught) {
    // 类型/大小/网络错误由后端或请求层给出中文文案
    if (caught instanceof Error) toast.error(caught.message)
  } finally {
    uploadingAttachments.value = false
  }
}

function removeAttachment(index: number): void {
  formAttachments.value.splice(index, 1)
}

function nowLocalInput(): string {
  const now = new Date()
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}T${pad(now.getHours())}:${pad(now.getMinutes())}`
}

/** datetime-local(YYYY-MM-DDTHH:mm) → 后端可解析的 ISO（补秒）。 */
function toIso(value: string): string {
  return value.length === 16 ? `${value}:00` : value
}

function openReport(): void {
  reportForm.incidentType = 1
  reportForm.incidentLevel = 1
  reportForm.title = ''
  reportForm.occurTime = nowLocalInput()
  reportForm.location = ''
  reportForm.description = ''
  reportForm.keyword = ''
  studentResults.value = []
  selectedStudents.value = []
  formAttachments.value = []
  uploadingAttachments.value = false
  reportError.value = ''
  reportDialog.value?.showModal()
}

function closeReport(): void {
  reportDialog.value?.close()
}

async function searchStudents(): Promise<void> {
  studentLoading.value = true
  try {
    const result = await fetchStudents({
      keyword: reportForm.keyword.trim() || undefined,
      pageNum: 1,
      pageSize: 20,
    })
    studentResults.value = result.records ?? []
  } catch {
    studentResults.value = []
  } finally {
    studentLoading.value = false
  }
}

function isStudentSelected(id: number): boolean {
  return selectedStudents.value.some((item) => item.id === id)
}

function addStudent(student: StudentVO): void {
  if (isStudentSelected(student.id)) return
  if (student.collegeId === null) {
    toast.warning('该学生未归属学院，无法选择')
    return
  }
  const firstCollegeId = selectedStudents.value[0]?.collegeId
  if (firstCollegeId != null && student.collegeId !== firstCollegeId) {
    toast.warning('涉及学生必须属于同一学院')
    return
  }
  selectedStudents.value = [...selectedStudents.value, student]
}

function removeStudent(id: number): void {
  selectedStudents.value = selectedStudents.value.filter((item) => item.id !== id)
}

const boundCollegeName = computed(() => selectedStudents.value[0]?.collegeName ?? '')

async function submitReport(): Promise<void> {
  reportError.value = ''
  if (!reportForm.title.trim()) {
    reportError.value = '请填写事件标题'
    return
  }
  if (!reportForm.occurTime) {
    reportError.value = '请选择发生时间'
    return
  }
  if (!reportForm.description.trim()) {
    reportError.value = '请填写事件描述'
    return
  }
  if (!selectedStudents.value.length) {
    reportError.value = '请至少选择一名涉及学生'
    return
  }
  if (uploadingAttachments.value) {
    reportError.value = '附件仍在上传，请稍候'
    return
  }
  reportSaving.value = true
  try {
    await reportCrisisIncident({
      incidentType: reportForm.incidentType,
      incidentLevel: reportForm.incidentLevel,
      title: reportForm.title.trim(),
      occurTime: toIso(reportForm.occurTime),
      location: reportForm.location.trim() || null,
      description: reportForm.description.trim(),
      involveStudentIds: selectedStudents.value.map((item) => item.id).join(','),
      attachments: formAttachments.value.map((item) => ({
        name: item.name,
        url: item.url,
        size: item.size,
      })),
    })
    toast.success('事件已上报，状态为待处置')
    closeReport()
    pageNum.value = 1
    void loadList()
    if (tab.value === 'stats') void loadStats()
  } catch (caught) {
    reportError.value = caught instanceof Error ? caught.message : '上报失败'
  } finally {
    reportSaving.value = false
  }
}

// ---------------------------------------------------------------------------
// 添加处置记录
// ---------------------------------------------------------------------------
const actionDialog = ref<HTMLDialogElement | null>(null)
const actionError = ref('')
const actionSaving = ref(false)
const actionForm = reactive({
  actionTime: '',
  measure: '',
  effect: '',
})

function openAction(): void {
  actionForm.actionTime = nowLocalInput()
  actionForm.measure = ''
  actionForm.effect = ''
  actionError.value = ''
  actionDialog.value?.showModal()
}

function closeAction(): void {
  actionDialog.value?.close()
}

async function submitAction(): Promise<void> {
  if (!detail.value) return
  actionError.value = ''
  if (!actionForm.actionTime) {
    actionError.value = '请选择处置时间'
    return
  }
  if (!actionForm.measure.trim()) {
    actionError.value = '请填写处置措施'
    return
  }
  actionSaving.value = true
  try {
    await addCrisisAction({
      incidentId: detail.value.id,
      actionTime: toIso(actionForm.actionTime),
      measure: actionForm.measure.trim(),
      effect: actionForm.effect.trim() || null,
    })
    toast.success('处置记录已添加')
    closeAction()
    await loadDetail()
    void loadList()
  } catch (caught) {
    actionError.value = caught instanceof Error ? caught.message : '保存失败'
  } finally {
    actionSaving.value = false
  }
}

// ---------------------------------------------------------------------------
// 标记已处置
// ---------------------------------------------------------------------------
const finishDialog = ref<HTMLDialogElement | null>(null)
const finishError = ref('')
const finishSaving = ref(false)
const finishConclusion = ref('')

function openFinish(): void {
  finishConclusion.value = ''
  finishError.value = ''
  finishDialog.value?.showModal()
}

function closeFinish(): void {
  finishDialog.value?.close()
}

async function submitFinish(): Promise<void> {
  if (!detail.value) return
  finishError.value = ''
  if (!finishConclusion.value.trim()) {
    finishError.value = '请填写处置结论'
    return
  }
  finishSaving.value = true
  try {
    await finishCrisisIncident(detail.value.id, { conclusion: finishConclusion.value.trim() })
    toast.success('事件已标记为已处置')
    closeFinish()
    await loadDetail()
    void loadList()
  } catch (caught) {
    finishError.value = caught instanceof Error ? caught.message : '操作失败'
  } finally {
    finishSaving.value = false
  }
}

// ---------------------------------------------------------------------------
// 总结复盘
// ---------------------------------------------------------------------------
const summaryDialog = ref<HTMLDialogElement | null>(null)
const summaryError = ref('')
const summarySaving = ref(false)
const summaryForm = reactive({
  causeAnalysis: '',
  handlingProcess: '',
  lesson: '',
  improvement: '',
})

function openSummary(): void {
  const summary = detail.value?.summary
  summaryForm.causeAnalysis = summary?.causeAnalysis ?? ''
  summaryForm.handlingProcess = summary?.handlingProcess ?? ''
  summaryForm.lesson = summary?.lesson ?? ''
  summaryForm.improvement = summary?.improvement ?? ''
  summaryError.value = ''
  summaryDialog.value?.showModal()
}

function closeSummary(): void {
  summaryDialog.value?.close()
}

async function submitSummary(): Promise<void> {
  if (!detail.value) return
  summaryError.value = ''
  if (
    !summaryForm.causeAnalysis.trim()
    && !summaryForm.handlingProcess.trim()
    && !summaryForm.lesson.trim()
    && !summaryForm.improvement.trim()
  ) {
    summaryError.value = '请至少填写一段复盘内容'
    return
  }
  summarySaving.value = true
  try {
    await submitCrisisSummary({
      incidentId: detail.value.id,
      causeAnalysis: summaryForm.causeAnalysis.trim() || null,
      handlingProcess: summaryForm.handlingProcess.trim() || null,
      lesson: summaryForm.lesson.trim() || null,
      improvement: summaryForm.improvement.trim() || null,
    })
    toast.success('总结复盘已保存，事件进入已复盘')
    closeSummary()
    await loadDetail()
    void loadList()
  } catch (caught) {
    summaryError.value = caught instanceof Error ? caught.message : '保存失败'
  } finally {
    summarySaving.value = false
  }
}

// ---------------------------------------------------------------------------
// 展示
// ---------------------------------------------------------------------------
function typeText(row: { incidentType: number; incidentTypeText: string | null }): string {
  return row.incidentTypeText || typeMap[row.incidentType] || '未知'
}

function levelText(row: { incidentLevel: number; incidentLevelText: string | null }): string {
  return row.incidentLevelText || levelMap[row.incidentLevel] || '未知'
}

function statusTone(status: number): string {
  if (status === 0) return 'is-pending'
  if (status === 1) return 'is-processing'
  if (status === 2) return 'is-done'
  return 'is-reviewed'
}

onMounted(() => {
  void loadFilterOptions()
  void loadList()
})
</script>

<template>
  <div class="crud-page">
    <StudentAffairsHeader current="crisis"
      title="危机处理"
      description="突发事件上报 → 处置时间线 → 标记已处置 → 总结复盘；学生不可见，数据范围按本院/本班自动收口。"
    >
      <template #actions>
        <AppButton v-if="canAdd" variant="primary" @click="openReport">上报事件</AppButton>
      </template>
    </StudentAffairsHeader>

    <nav v-if="tabs.length > 1" class="crisis-tabs" aria-label="危机处理视图">
      <button
        v-for="item in tabs"
        :key="item.key"
        type="button"
        class="crisis-tabs__btn"
        :class="{ 'is-active': tab === item.key }"
        :aria-current="tab === item.key ? 'page' : undefined"
        @click="changeTab(item.key)"
      >
        {{ item.label }}
      </button>
    </nav>

    <!-- 事件列表 -->
    <AppCard v-if="tab === 'list'" class="section" divided>
      <form class="crud-toolbar" role="search" @submit.prevent="search">
        <AppInput v-model="filters.keyword" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="标题 / 编号 / 学生姓名" />
        <label class="crud-field crud-toolbar__field">
          <span>学院</span>
          <select v-model="filterCollegeId" @change="onCollegeChange">
            <option value="">全部学院</option>
            <option v-for="item in colleges" :key="item.id" :value="String(item.id)">
              {{ item.collegeName }}
            </option>
          </select>
        </label>
        <label class="crud-field crud-toolbar__field">
          <span>班级</span>
          <select v-model="filterClassId" @change="onClassChange">
            <option value="">全部班级</option>
            <option v-for="item in classOptions" :key="item.id" :value="String(item.id)">
              {{ item.className }}<template v-if="item.collegeName">（{{ item.collegeName }}）</template>
            </option>
          </select>
        </label>
        <label class="crud-field crud-toolbar__field">
          <span>类型</span>
          <select v-model.number="filters.incidentType" @change="search">
            <option :value="null">全部类型</option>
            <option v-for="item in TYPE_OPTIONS" :key="item.value" :value="item.value">
              {{ item.label }}
            </option>
          </select>
        </label>
        <label class="crud-field crud-toolbar__field">
          <span>等级</span>
          <select v-model.number="filters.incidentLevel" @change="search">
            <option :value="null">全部等级</option>
            <option v-for="item in LEVEL_OPTIONS" :key="item.value" :value="item.value">
              {{ item.label }}
            </option>
          </select>
        </label>
        <label class="crud-field crud-toolbar__field">
          <span>状态</span>
          <select v-model.number="filters.status" @change="search">
            <option :value="null">全部状态</option>
            <option v-for="item in STATUS_OPTIONS" :key="item.value" :value="item.value">
              {{ item.label }}
            </option>
          </select>
        </label>
        <label class="crud-field crud-toolbar__field">
          <span>发生时间起</span>
          <input v-model="filters.dateFrom" type="date" @change="search">
        </label>
        <label class="crud-field crud-toolbar__field">
          <span>发生时间止</span>
          <input v-model="filters.dateTo" type="date" @change="search">
        </label>
        <div class="crud-toolbar__actions">
          <AppButton type="submit">查询</AppButton>
          <AppButton variant="ghost" @click="resetFilters">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="loading && !rows.length" :lines="6" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="危机事件加载失败" @retry="loadList" />
      <AppEmptyState
        v-else-if="!rows.length"
        compact
        icon="crisis"
        title="暂无危机事件"
        :description="canAdd ? '点击右上角「上报事件」登记突发事件。' : '当前筛选下没有数据。'"
      />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th>事件</th>
              <th>类型 / 等级</th>
              <th>涉及学生</th>
              <th>发生时间</th>
              <th>上报人</th>
              <th>处置</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>
                <strong>{{ row.title }}</strong>
                <small>{{ row.incidentNo }}</small>
              </td>
              <td>
                {{ typeText(row) }}
                <small>{{ levelText(row) }}</small>
              </td>
              <td>
                <strong>{{ row.involveStudentNames || '—' }}</strong>
                <small>{{ toCount(row.involveCount) }} 人 · {{ row.collegeName || '—' }}</small>
              </td>
              <td>{{ formatDateTime(row.occurTime) }}</td>
              <td>{{ row.reporterName || '—' }}</td>
              <td>{{ toCount(row.actionCount) }} 条</td>
              <td>
                <span class="crisis-status" :class="statusTone(row.status)">
                  {{ row.statusText || '未知' }}
                </span>
              </td>
              <td>
                <AppButton size="s" @click="openDetail(row)">详情</AppButton>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <AppPagination
        v-if="total"
        :page-num="pageNum"
        :page-size="pageSize"
        :total="total"
        :disabled="loading"
        @update:page-num="(next: number) => { pageNum = next; loadList() }"
        @update:page-size="(next: number) => { pageSize = next; pageNum = 1; loadList() }"
      />
    </AppCard>

    <!-- 统计 -->
    <template v-else>
      <AppSkeleton v-if="statsLoading && !stats" :lines="8" height="3rem" />
      <AppErrorState v-else-if="statsError" :error="statsError" title="统计加载失败" @retry="loadStats" />
      <template v-else-if="stats">
        <AppCard class="section crisis-total">
          <span>事件总数</span>
          <strong>{{ stats.total }}</strong>
          <small>当前筛选条件与数据范围</small>
        </AppCard>

        <div class="crisis-stats-grid">
          <AppCard class="section" divided>
            <h2 class="crisis-stats-title">按类型</h2>
            <ul v-if="stats.byType.length" class="crisis-bars">
              <li v-for="item in stats.byType" :key="item.code ?? item.name ?? ''">
                <span class="crisis-bars__name">{{ item.name || item.code || '未知' }}</span>
                <span class="crisis-bars__track">
                  <span class="crisis-bars__fill" :style="{ width: barWidth(item.count, stats.byType) }" />
                </span>
                <span class="crisis-bars__count">{{ item.count }}</span>
              </li>
            </ul>
            <p v-else class="crisis-muted">暂无数据</p>
          </AppCard>

          <AppCard class="section" divided>
            <h2 class="crisis-stats-title">按等级</h2>
            <ul v-if="stats.byLevel.length" class="crisis-bars">
              <li v-for="item in stats.byLevel" :key="item.code ?? item.name ?? ''">
                <span class="crisis-bars__name">{{ item.name || item.code || '未知' }}</span>
                <span class="crisis-bars__track">
                  <span class="crisis-bars__fill is-level" :style="{ width: barWidth(item.count, stats.byLevel) }" />
                </span>
                <span class="crisis-bars__count">{{ item.count }}</span>
              </li>
            </ul>
            <p v-else class="crisis-muted">暂无数据</p>
          </AppCard>

          <AppCard class="section" divided>
            <h2 class="crisis-stats-title">按学院</h2>
            <ul v-if="stats.byCollege.length" class="crisis-bars">
              <li v-for="item in stats.byCollege" :key="item.code ?? item.name ?? ''">
                <span class="crisis-bars__name">{{ item.name || '未知学院' }}</span>
                <span class="crisis-bars__track">
                  <span class="crisis-bars__fill is-college" :style="{ width: barWidth(item.count, stats.byCollege) }" />
                </span>
                <span class="crisis-bars__count">{{ item.count }}</span>
              </li>
            </ul>
            <p v-else class="crisis-muted">暂无数据</p>
          </AppCard>
        </div>
      </template>
    </template>

    <!-- 事件详情 -->
    <dialog ref="detailDialog" class="crud-dialog crisis-detail" aria-labelledby="crisis-detail-title">
      <article class="crud-dialog__body">
        <header class="crud-dialog__header">
          <div>
            <h2 id="crisis-detail-title" class="crud-dialog__title">
              {{ detail?.title || '危机事件详情' }}
            </h2>
            <p class="crud-dialog__desc">
              {{ detail?.incidentNo || '—' }} · {{ detail?.statusText || '加载中' }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeDetail">×</button>
        </header>

        <AppSkeleton v-if="detailLoading && !detail" :lines="6" height="2.5rem" />
        <AppErrorState v-else-if="detailError" :error="detailError" title="详情加载失败" @retry="loadDetail" />

        <template v-else-if="detail">
          <div class="crisis-detail__grid">
            <p><span>事件类型</span><strong>{{ typeText(detail) }}</strong></p>
            <p><span>事件等级</span><strong :class="detail.incidentLevel >= 3 ? 'is-urgent' : ''">
              {{ levelText(detail) }}
            </strong></p>
            <p><span>发生时间</span><strong>{{ formatDateTime(detail.occurTime) }}</strong></p>
            <p><span>发生地点</span><strong>{{ detail.location || '—' }}</strong></p>
            <p><span>所属学院</span><strong>{{ detail.collegeName || '—' }}</strong></p>
            <p><span>涉及学生</span><strong>{{ detail.involveStudents?.length ?? 0 }} 人</strong></p>
            <p><span>上报人</span><strong>{{ detail.reporterName || '—' }}</strong></p>
            <p><span>上报时间</span><strong>{{ formatDateTime(detail.reportTime) }}</strong></p>
          </div>

          <section class="crisis-section">
            <h3>事件描述</h3>
            <div class="crisis-text">{{ detail.description }}</div>
          </section>

          <section v-if="detail.attachments?.length" class="crisis-section" aria-label="事件附件">
            <h3>附件（{{ detail.attachments.length }}）</h3>
            <ul class="crisis-attachments">
              <li v-for="file in detail.attachments" :key="file.id" class="crisis-attachment">
                <a
                  v-if="isImageFile(file)"
                  class="crisis-attachment__thumb"
                  :href="previewUrl(file)"
                  target="_blank"
                  rel="noopener"
                  :aria-label="`打开图片 ${file.name}`"
                >
                  <img :src="file.url" :alt="file.name" loading="lazy" />
                </a>
                <span v-else class="crisis-attachment__icon" aria-hidden="true">{{ fileExt(file.name) }}</span>
                <div class="crisis-attachment__info">
                  <strong :title="file.name">{{ file.name }}</strong>
                  <small>{{ formatFileSize(file.size) }}</small>
                </div>
                <div class="crisis-attachment__actions">
                  <button type="button" class="crisis-attachment__link" @click="openPreview(file)">预览</button>
                  <a class="crisis-attachment__link" :href="downloadUrl(file)" :download="file.name">下载</a>
                </div>
              </li>
            </ul>
          </section>

          <section class="crisis-section">
            <h3>涉及学生（{{ detail.involveStudents?.length ?? 0 }}）</h3>
            <ul v-if="detail.involveStudents?.length" class="crisis-student-list">
              <li v-for="student in detail.involveStudents" :key="student.studentNo">
                <strong>{{ student.name }}</strong>
                <span>{{ student.className || '—' }}</span>
                <small>{{ student.studentNo }}</small>
              </li>
            </ul>
            <p v-else class="crisis-muted">未登记涉及学生</p>
          </section>

          <section class="crisis-section">
            <h3>处置时间线（{{ detail.actions?.length ?? 0 }}）</h3>
            <ol v-if="detail.actions?.length" class="crisis-timeline">
              <li v-for="action in detail.actions" :key="action.id">
                <span class="crisis-timeline__dot" aria-hidden="true" />
                <div class="crisis-timeline__body">
                  <p class="crisis-timeline__meta">
                    {{ formatDateTime(action.actionTime) }} · {{ action.executorName || '—' }}
                  </p>
                  <p class="crisis-timeline__measure">{{ action.measure }}</p>
                  <p v-if="action.effect" class="crisis-timeline__effect">效果：{{ action.effect }}</p>
                </div>
              </li>
            </ol>
            <p v-else class="crisis-muted">暂无处置记录</p>
          </section>

          <section v-if="detail.conclusion || detail.summary" class="crisis-section">
            <h3>处置结论与复盘</h3>
            <div v-if="detail.conclusion" class="crisis-text">{{ detail.conclusion }}</div>
            <div v-if="detail.summary" class="crisis-summary">
              <p v-if="detail.summary.causeAnalysis"><b>原因分析：</b>{{ detail.summary.causeAnalysis }}</p>
              <p v-if="detail.summary.handlingProcess"><b>处置经过：</b>{{ detail.summary.handlingProcess }}</p>
              <p v-if="detail.summary.lesson"><b>经验教训：</b>{{ detail.summary.lesson }}</p>
              <p v-if="detail.summary.improvement"><b>改进措施：</b>{{ detail.summary.improvement }}</p>
              <small>
                {{ detail.summary.summaryByName || '—' }} ·
                {{ formatDateTime(detail.summary.summaryTime) }}
              </small>
            </div>
          </section>
        </template>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeDetail">关闭</AppButton>
          <AppButton
            v-if="detail && canAction && (detail.status === 0 || detail.status === 1)"
            @click="openAction"
          >
            添加处置记录
          </AppButton>
          <AppButton
            v-if="detail && canHandle && detail.status === 1"
            variant="primary"
            @click="openFinish"
          >
            标记已处置
          </AppButton>
          <AppButton
            v-if="detail && canSummary && (detail.status === 2 || detail.status === 3)"
            variant="primary"
            @click="openSummary"
          >
            {{ detail.status === 3 ? '修改复盘' : '总结复盘' }}
          </AppButton>
        </footer>
      </article>
    </dialog>

    <!-- 上报事件 -->
    <dialog ref="reportDialog" class="crud-dialog crisis-dialog" aria-labelledby="crisis-report-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitReport">
        <header class="crud-dialog__header">
          <div>
            <h2 id="crisis-report-title" class="crud-dialog__title">上报危机事件</h2>
            <p class="crud-dialog__desc">上报即存，状态为待处置；重大及以上事件会即时通知书记/管理员。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeReport">×</button>
        </header>

        <div class="crud-form">
          <div class="crisis-form-grid">
            <label class="crud-field">
              <span>事件类型</span>
              <select v-model.number="reportForm.incidentType">
                <option v-for="item in TYPE_OPTIONS" :key="item.value" :value="item.value">
                  {{ item.label }}
                </option>
              </select>
            </label>
            <label class="crud-field">
              <span>事件等级</span>
              <select v-model.number="reportForm.incidentLevel">
                <option v-for="item in LEVEL_OPTIONS" :key="item.value" :value="item.value">
                  {{ item.label }}
                </option>
              </select>
            </label>
          </div>

          <AppInput v-model="reportForm.title" label="事件标题" required :maxlength="100" />

          <div class="crisis-form-grid">
            <label class="crud-field">
              <span>发生时间 <b aria-hidden="true">*</b></span>
              <input v-model="reportForm.occurTime" type="datetime-local" required>
            </label>
            <AppInput v-model="reportForm.location" label="发生地点" :maxlength="200" />
          </div>

          <div class="crisis-student-search">
            <AppInput v-model="reportForm.keyword" label="涉及学生" placeholder="输入姓名 / 学号后搜索"
              @enter="searchStudents" />
            <AppButton :loading="studentLoading" @click="searchStudents">搜索</AppButton>
          </div>

          <ul v-if="studentResults.length" class="crisis-student-picker">
            <li v-for="item in studentResults" :key="item.id">
              <span class="crisis-student-picker__name">{{ item.name }}</span>
              <span class="crisis-student-picker__meta">
                {{ item.className || '未分班' }} · {{ item.userNo || item.username || '—' }}
              </span>
              <AppButton
                size="s"
                :disabled="isStudentSelected(item.id)"
                @click="addStudent(item)"
              >
                {{ isStudentSelected(item.id) ? '已添加' : '添加' }}
              </AppButton>
            </li>
          </ul>

          <div class="crud-field">
            <span>已选涉及学生（{{ selectedStudents.length }}）<b aria-hidden="true">*</b></span>
            <ul v-if="selectedStudents.length" class="crisis-selected">
              <li v-for="item in selectedStudents" :key="item.id">
                <strong>{{ item.name }}</strong>
                <span>{{ item.className || '未分班' }} · {{ item.userNo || item.username || '—' }}</span>
                <button type="button" class="crisis-selected__remove" @click="removeStudent(item.id)">移除</button>
              </li>
            </ul>
            <p v-else class="crisis-muted">请先搜索并添加涉及学生</p>
            <p v-if="boundCollegeName" class="crisis-hint">事件所属学院：{{ boundCollegeName }}</p>
          </div>

          <label class="crud-field">
            <span>事件描述 <b aria-hidden="true">*</b></span>
            <textarea v-model="reportForm.description" rows="5" maxlength="2000"
              placeholder="请客观描述事件经过、涉及人员与当前情况" />
          </label>

          <div class="crisis-attachments-editor">
            <div class="crisis-attachments-editor__head">
              <span class="crisis-attachments-editor__label">附件</span>
              <AppButton
                size="s"
                icon="plus"
                :loading="uploadingAttachments"
                :disabled="reportSaving || formAttachments.length >= MAX_ATTACHMENTS"
                @click="pickAttachments"
              >添加附件</AppButton>
            </div>
            <p class="crud-hint">支持图片、PDF、Word、Excel、ZIP；单个不超过 10MB，最多 {{ MAX_ATTACHMENTS }} 个。</p>
            <ul v-if="formAttachments.length" class="crisis-attachments">
              <li v-for="(file, index) in formAttachments" :key="file.url" class="crisis-attachment">
                <img
                  v-if="isImageFile(file)"
                  class="crisis-attachment__thumb crisis-attachment__thumb--static"
                  :src="file.url"
                  :alt="file.name"
                  loading="lazy"
                >
                <span v-else class="crisis-attachment__icon" aria-hidden="true">{{ fileExt(file.name) }}</span>
                <div class="crisis-attachment__info">
                  <strong :title="file.name">{{ file.name }}</strong>
                  <small>{{ formatFileSize(file.size) }}</small>
                </div>
                <AppButton
                  size="s"
                  variant="ghost"
                  :disabled="reportSaving || uploadingAttachments"
                  @click="removeAttachment(index)"
                >移除</AppButton>
              </li>
            </ul>
            <input
              ref="attachmentInput"
              class="visually-hidden"
              type="file"
              :accept="ATTACHMENT_ACCEPT"
              multiple
              @change="onAttachmentsSelected"
            />
          </div>

          <p v-if="reportError" class="crud-form-error" role="alert">{{ reportError }}</p>
        </div>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeReport">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="reportSaving">上报</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 添加处置记录 -->
    <dialog ref="actionDialog" class="crud-dialog" aria-labelledby="crisis-action-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitAction">
        <header class="crud-dialog__header">
          <div>
            <h2 id="crisis-action-title" class="crud-dialog__title">添加处置记录</h2>
            <p class="crud-dialog__desc">首次添加记录会把事件推进为「处置中」。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeAction">×</button>
        </header>
        <div class="crud-form">
          <label class="crud-field">
            <span>处置时间 <b aria-hidden="true">*</b></span>
            <input v-model="actionForm.actionTime" type="datetime-local" required>
          </label>
          <label class="crud-field">
            <span>处置措施 <b aria-hidden="true">*</b></span>
            <textarea v-model="actionForm.measure" rows="5" maxlength="1000"
              placeholder="如：第一时间联系学生、通知家长、送医、心理疏导等" />
          </label>
          <AppInput v-model="actionForm.effect" label="处置效果" :maxlength="500" />
          <p v-if="actionError" class="crud-form-error" role="alert">{{ actionError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeAction">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="actionSaving">保存记录</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 标记已处置 -->
    <dialog ref="finishDialog" class="crud-dialog" aria-labelledby="crisis-finish-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitFinish">
        <header class="crud-dialog__header">
          <div>
            <h2 id="crisis-finish-title" class="crud-dialog__title">标记已处置</h2>
            <p class="crud-dialog__desc">写一句处置结论，事件将从「处置中」进入「已处置」。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeFinish">×</button>
        </header>
        <div class="crud-form">
          <label class="crud-field">
            <span>处置结论 <b aria-hidden="true">*</b></span>
            <textarea v-model="finishConclusion" rows="4" maxlength="500" />
          </label>
          <p v-if="finishError" class="crud-form-error" role="alert">{{ finishError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeFinish">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="finishSaving">确认已处置</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 总结复盘 -->
    <dialog ref="summaryDialog" class="crud-dialog crisis-dialog" aria-labelledby="crisis-summary-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitSummary">
        <header class="crud-dialog__header">
          <div>
            <h2 id="crisis-summary-title" class="crud-dialog__title">总结复盘</h2>
            <p class="crud-dialog__desc">四段式复盘；提交后事件进入「已复盘」，再次提交为覆盖修改。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeSummary">×</button>
        </header>
        <div class="crud-form">
          <label class="crud-field">
            <span>原因分析</span>
            <textarea v-model="summaryForm.causeAnalysis" rows="3" maxlength="2000" />
          </label>
          <label class="crud-field">
            <span>处置经过</span>
            <textarea v-model="summaryForm.handlingProcess" rows="3" maxlength="2000" />
          </label>
          <label class="crud-field">
            <span>经验教训</span>
            <textarea v-model="summaryForm.lesson" rows="3" maxlength="2000" />
          </label>
          <label class="crud-field">
            <span>改进措施</span>
            <textarea v-model="summaryForm.improvement" rows="3" maxlength="2000" />
          </label>
          <p v-if="summaryError" class="crud-form-error" role="alert">{{ summaryError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeSummary">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="summarySaving">提交复盘</AppButton>
        </footer>
      </form>
    </dialog>

    <FilePreviewDialog ref="previewDialog" />
  </div>
</template>

<style scoped>
.section {
  margin-top: var(--space-4);
}

.crisis-tabs {
  display: flex;
  gap: var(--space-2);
  flex-wrap: wrap;
  margin-bottom: var(--space-4);
}

.crisis-tabs__btn {
  min-height: 2.25rem;
  padding: 0 var(--space-4);
  color: var(--color-text-secondary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-pill);
}

.crisis-tabs__btn.is-active {
  color: var(--color-brand);
  background: var(--color-bg-selected);
  border-color: var(--color-brand);
}

.crisis-status {
  display: inline-block;
  padding: 2px var(--space-2);
  border-radius: var(--radius-pill);
  font-size: var(--font-size-xs);
}

.crisis-status.is-pending {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.crisis-status.is-processing {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.crisis-status.is-done,
.crisis-status.is-reviewed {
  color: var(--color-success-text, var(--color-brand));
  background: var(--color-brand-weak);
}

.crisis-muted {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.crisis-total {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.crisis-total span {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.crisis-total strong {
  font-size: var(--font-size-xxl, 2rem);
}

.crisis-total small {
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}

.crisis-stats-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(18rem, 1fr));
  gap: var(--space-4);
}

.crisis-stats-title {
  margin: 0 0 var(--space-3);
  font-size: var(--font-size-m);
}

.crisis-bars {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.crisis-bars li {
  display: grid;
  grid-template-columns: 6rem 1fr 2.5rem;
  align-items: center;
  gap: var(--space-2);
  font-size: var(--font-size-s);
}

.crisis-bars__name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--color-text-secondary);
}

.crisis-bars__track {
  height: 0.6rem;
  overflow: hidden;
  background: var(--color-bg-sunken);
  border-radius: var(--radius-pill);
}

.crisis-bars__fill {
  display: block;
  height: 100%;
  background: var(--color-brand);
  border-radius: var(--radius-pill);
}

.crisis-bars__fill.is-level {
  background: var(--color-warning-text);
}

.crisis-bars__fill.is-college {
  background: var(--color-text-tertiary);
}

.crisis-bars__count {
  text-align: right;
  color: var(--color-text-secondary);
}

.crisis-detail {
  width: min(52rem, calc(100vw - 2rem));
}

.crisis-dialog {
  width: min(42rem, calc(100vw - 2rem));
}

.crisis-detail__grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
  gap: var(--space-3);
  padding: var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.crisis-detail__grid p {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 0;
}

.crisis-detail__grid span {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.crisis-detail__grid strong {
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  overflow-wrap: anywhere;
}

.crisis-detail__grid strong.is-urgent {
  color: var(--color-danger-text);
}

.crisis-section {
  margin-top: var(--space-4);
}

.crisis-section h3 {
  margin: 0 0 var(--space-2);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-secondary);
}

.crisis-text {
  padding: var(--space-3);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  line-height: var(--line-height-relaxed);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.crisis-timeline {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin: 0;
  padding: 0 0 0 var(--space-2);
  list-style: none;
}

.crisis-timeline li {
  display: flex;
  gap: var(--space-3);
}

.crisis-timeline__dot {
  flex: 0 0 auto;
  width: 0.6rem;
  height: 0.6rem;
  margin-top: 0.4rem;
  background: var(--color-brand);
  border-radius: 50%;
}

.crisis-timeline__body {
  flex: 1;
  min-width: 0;
}

.crisis-timeline__meta {
  margin: 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.crisis-timeline__measure {
  margin: 2px 0 0;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.crisis-timeline__effect {
  margin: 2px 0 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.crisis-summary {
  padding: var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.crisis-summary p {
  margin: 0 0 var(--space-2);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.crisis-summary small {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.crisis-form-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
  gap: var(--space-3);
}

.crisis-student-search {
  display: flex;
  align-items: flex-end;
  gap: var(--space-2);
}

.crisis-student-search :deep(.app-input) {
  flex: 1;
}

/* 搜索结果候选列表 */
.crisis-student-picker,
.crisis-selected {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  max-height: 12rem;
  margin: 0;
  padding: var(--space-2);
  overflow-y: auto;
  list-style: none;
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.crisis-student-picker li,
.crisis-selected li {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  font-size: var(--font-size-s);
}

.crisis-student-picker__name,
.crisis-selected strong {
  flex: 0 0 auto;
  font-weight: var(--font-weight-medium);
}

.crisis-student-picker__meta,
.crisis-selected span {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.crisis-selected__remove {
  flex: 0 0 auto;
  padding: 0;
  font: inherit;
  font-size: var(--font-size-s);
  color: var(--color-danger-text);
  background: transparent;
  border: 0;
  cursor: pointer;
}

.crisis-hint {
  margin: var(--space-2) 0 0;
  color: var(--color-brand);
  font-size: var(--font-size-xs);
}

/* 详情中的涉及学生列表 */
.crisis-student-list {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.crisis-student-list li {
  display: flex;
  align-items: baseline;
  gap: var(--space-2);
  padding: var(--space-2) var(--space-3);
  font-size: var(--font-size-s);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.crisis-student-list small {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

/* --- 附件 ----------------------------------------------------------------- */
.crisis-attachments {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.crisis-attachment {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-2) var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.crisis-attachment__thumb {
  display: block;
  flex: 0 0 auto;
  width: 40px;
  height: 40px;
  overflow: hidden;
  border-radius: var(--radius-xs);
}

.crisis-attachment__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.crisis-attachment__thumb--static {
  cursor: default;
}

.crisis-attachment__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 40px;
  height: 40px;
  color: var(--color-text-tertiary);
  font-size: 0.6rem;
  font-weight: var(--font-weight-semibold);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-xs);
}

.crisis-attachment__info {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.crisis-attachment__info strong {
  overflow: hidden;
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.crisis-attachment__info small {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.crisis-attachment__actions {
  display: flex;
  flex: 0 0 auto;
  gap: var(--space-2);
}

.crisis-attachment__link {
  display: inline-flex;
  align-items: center;
  min-height: 32px;
  padding: 0;
  font: inherit;
  font-size: var(--font-size-s);
  color: var(--color-brand);
  background: transparent;
  border: 0;
  cursor: pointer;
}

.crisis-attachment__link:hover {
  text-decoration: underline;
}

.crisis-attachments-editor {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-border-subtle);
}

.crisis-attachments-editor__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
}

.crisis-attachments-editor__label {
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  color: var(--color-text-secondary);
}

textarea {
  min-height: 5rem;
  padding: var(--space-2) var(--space-3);
  color: inherit;
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
  resize: vertical;
}
</style>
