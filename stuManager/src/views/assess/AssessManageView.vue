<script setup lang="ts">
/**
 * 综合素质测评（教师端）。
 *
 * 四个工作区：
 *  1. 测评方案：建方案/配权重/启用/计算/锁定
 *  2. 指标库：一级维度 + 二级叶子
 *  3. 打分录入：选方案 + 选学生，逐指标提交自评/班评/辅导员评，支持 Excel 导入
 *  4. 结果查询：总分/班排/院排，发布与公示
 */
import { computed, onMounted, reactive, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  calculateScheme,
  createScheme,
  downloadAssessTemplate,
  enableScheme,
  fetchIndicatorTree,
  fetchRecordPanel,
  fetchResultPage,
  fetchSchemeIndicators,
  fetchSchemePage,
  importAssessRecords,
  lockScheme,
  publicizeResult,
  publishResult,
  removeIndicator,
  saveIndicator,
  submitRecord,
  updateScheme,
  type AssessImportResult,
  type AssessIndicator,
  type AssessIndicatorWeight,
  type AssessRecord,
  type AssessResult,
  type AssessScheme,
  type AssessSchemeForm,
} from '@/api/endpoints/assess'
import { fetchCollegeOptions, type CollegeOption } from '@/api/endpoints/edu'
import { fetchStudents, type StudentVO } from '@/api/endpoints/student'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
const toast = useToast()
const confirm = useConfirm()

const canListScheme = computed(() => userStore.hasPerm('assess:scheme:list'))
const canManageScheme = computed(() => userStore.hasPerm('assess:scheme:manage'))
const canManageIndicator = computed(() => userStore.hasPerm('assess:indicator:manage'))
const canScore = computed(() => userStore.hasPerm('assess:record:add'))
const canResult = computed(() => userStore.hasPerm('assess:result:list'))
const canPublish = computed(() => userStore.hasPerm('assess:result:publish'))
const isAdmin = computed(() => userStore.hasRole('admin'))

type TabKey = 'scheme' | 'indicator' | 'score' | 'result'
const tabs = computed(() => [
  { key: 'scheme' as const, label: '测评方案', show: canListScheme.value },
  { key: 'indicator' as const, label: '指标库', show: canListScheme.value },
  { key: 'score' as const, label: '打分录入', show: canScore.value },
  { key: 'result' as const, label: '结果查询', show: canResult.value },
].filter((tab) => tab.show))
const tab = ref<TabKey>('scheme')

function switchTab(next: TabKey): void {
  tab.value = next
  if (next === 'indicator' && !indicatorTree.value.length) void loadIndicators()
  if (next === 'score') {
    if (!scoreStudents.value.length) void loadScoreStudents()
    void loadScoreSchemes()
  }
  if (next === 'result') {
    void loadResultSchemes().then(() => loadResults())
  }
}

function messageOf(error: unknown, fallback: string): string {
  return error instanceof Error ? error.message : fallback
}

function termText(term: number): string {
  return term === 2 ? '下学期' : '上学期'
}

function schemeStatusText(scheme: AssessScheme): string {
  return scheme.statusText ?? (scheme.status === 0 ? '草稿' : scheme.status === 1 ? '启用' : '锁定')
}

function schemeStatusTone(status: number): string {
  return status === 1 ? 'tag--ok' : status === 2 ? 'tag--off' : 'tag--brand'
}

// ---------------------------------------------------------------------------
// 方案列表
// ---------------------------------------------------------------------------
const schemes = ref<AssessScheme[]>([])
const schemeTotal = ref(0)
const schemeLoading = ref(false)
const schemeError = ref<Error | null>(null)
const schemePage = reactive({ pageNum: 1, pageSize: 10 })
const schemeFilter = reactive({ name: '', status: '' })

async function loadSchemes(): Promise<void> {
  schemeLoading.value = true
  schemeError.value = null
  try {
    const data = await fetchSchemePage({
      name: schemeFilter.name.trim() || undefined,
      status: schemeFilter.status === '' ? undefined : Number(schemeFilter.status),
      pageNum: schemePage.pageNum,
      pageSize: schemePage.pageSize,
    })
    schemes.value = data.records
    schemeTotal.value = data.total
  } catch (caught) {
    schemeError.value = caught instanceof Error ? caught : new Error('测评方案加载失败')
  } finally {
    schemeLoading.value = false
  }
}

function searchSchemes(): void {
  schemePage.pageNum = 1
  void loadSchemes()
}

function resetSchemeFilter(): void {
  schemeFilter.name = ''
  schemeFilter.status = ''
  searchSchemes()
}

// ---------------------------------------------------------------------------
// 指标库
// ---------------------------------------------------------------------------
const indicatorTree = ref<AssessIndicator[]>([])
const indicatorLoading = ref(false)
const indicatorError = ref<Error | null>(null)

interface IndicatorRow extends AssessIndicator {
  dimensionName: string
  isDimension: boolean
}

const indicatorRows = computed<IndicatorRow[]>(() => {
  const rows: IndicatorRow[] = []
  for (const dimension of indicatorTree.value) {
    rows.push({ ...dimension, dimensionName: dimension.name, isDimension: true })
    for (const child of dimension.children ?? []) {
      rows.push({ ...child, dimensionName: dimension.name, isDimension: false })
    }
  }
  return rows
})

const leafIndicators = computed<IndicatorRow[]>(() =>
  indicatorRows.value.filter((row) => !row.isDimension),
)

async function loadIndicators(): Promise<void> {
  indicatorLoading.value = true
  indicatorError.value = null
  try {
    indicatorTree.value = await fetchIndicatorTree()
  } catch (caught) {
    indicatorError.value = caught instanceof Error ? caught : new Error('指标库加载失败')
  } finally {
    indicatorLoading.value = false
  }
}

// ---------------------------------------------------------------------------
// 方案弹窗
// ---------------------------------------------------------------------------
const schemeDialog = ref<HTMLDialogElement | null>(null)
const schemeSaving = ref(false)
const schemeFormError = ref('')
const schemeEditingId = ref<number | null>(null)
const schemeForm = reactive({
  name: '',
  academicYear: '',
  term: '1',
  startDate: '',
  endDate: '',
  collegeId: '',
})

interface WeightRow {
  indicatorId: number
  indicatorName: string
  indicatorCode: string
  dimensionName: string
  maxScore: number
  checked: boolean
  weight: string
}

const weightRows = ref<WeightRow[]>([])
const colleges = ref<CollegeOption[]>([])

const weightSum = computed(() =>
  weightRows.value
    .filter((row) => row.checked)
    .reduce((sum, row) => sum + (Number(row.weight) || 0), 0),
)

function defaultAcademicYear(): string {
  const now = new Date()
  const year = now.getFullYear()
  return now.getMonth() + 1 >= 9 ? `${year}-${year + 1}` : `${year - 1}-${year}`
}

function toDateInput(date: Date): string {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

function buildWeightRows(weights: AssessIndicatorWeight[] = []): void {
  const byId = new Map(weights.map((item) => [item.indicatorId, item]))
  weightRows.value = leafIndicators.value.map((leaf) => {
    const hit = byId.get(leaf.id)
    return {
      indicatorId: leaf.id,
      indicatorName: leaf.name,
      indicatorCode: leaf.code,
      dimensionName: leaf.dimensionName,
      maxScore: Number(leaf.maxScore ?? 100),
      checked: !!hit,
      weight: hit ? String(hit.weight) : '',
    }
  })
}

async function openCreateScheme(): Promise<void> {
  schemeEditingId.value = null
  schemeFormError.value = ''
  Object.assign(schemeForm, {
    name: '',
    academicYear: defaultAcademicYear(),
    term: '1',
    startDate: toDateInput(new Date()),
    endDate: toDateInput(new Date(Date.now() + 30 * 24 * 3600 * 1000)),
    collegeId: '',
  })
  if (!indicatorTree.value.length) await loadIndicators()
  buildWeightRows()
  schemeDialog.value?.showModal()
}

async function openEditScheme(scheme: AssessScheme): Promise<void> {
  schemeEditingId.value = scheme.id
  schemeFormError.value = ''
  Object.assign(schemeForm, {
    name: scheme.name,
    academicYear: scheme.academicYear,
    term: String(scheme.term),
    startDate: scheme.startDate,
    endDate: scheme.endDate,
    collegeId: scheme.collegeId ? String(scheme.collegeId) : '',
  })
  if (!indicatorTree.value.length) await loadIndicators()
  try {
    buildWeightRows(await fetchSchemeIndicators(scheme.id))
  } catch (caught) {
    schemeFormError.value = messageOf(caught, '方案权重加载失败')
    buildWeightRows()
  }
  schemeDialog.value?.showModal()
}

function closeSchemeDialog(): void {
  schemeDialog.value?.close()
}

async function saveScheme(): Promise<void> {
  if (schemeSaving.value) return
  schemeFormError.value = ''
  if (!schemeForm.name.trim()) {
    schemeFormError.value = '请填写方案名称'
    return
  }
  if (!schemeForm.academicYear.trim()) {
    schemeFormError.value = '请填写学年'
    return
  }
  if (!schemeForm.startDate || !schemeForm.endDate) {
    schemeFormError.value = '请选择打分起止日期'
    return
  }
  if (isAdmin.value && !schemeForm.collegeId) {
    schemeFormError.value = '请选择归属学院'
    return
  }
  const selected = weightRows.value.filter((row) => row.checked)
  if (!selected.length) {
    schemeFormError.value = '请至少选择一个指标'
    return
  }
  const invalid = selected.find((row) => !(Number(row.weight) > 0))
  if (invalid) {
    schemeFormError.value = `「${invalid.indicatorName}」的权重必须大于 0`
    return
  }
  const payload: AssessSchemeForm = {
    name: schemeForm.name.trim(),
    academicYear: schemeForm.academicYear.trim(),
    term: Number(schemeForm.term),
    startDate: schemeForm.startDate,
    endDate: schemeForm.endDate,
    collegeId: schemeForm.collegeId ? Number(schemeForm.collegeId) : undefined,
    indicators: selected.map((row) => ({
      indicatorId: row.indicatorId,
      weight: Number(row.weight),
    })),
  }
  schemeSaving.value = true
  try {
    if (schemeEditingId.value) {
      await updateScheme(schemeEditingId.value, payload)
      toast.success('测评方案已更新')
    } else {
      await createScheme(payload)
      toast.success('测评方案已创建')
    }
    closeSchemeDialog()
    await Promise.all([loadSchemes(), loadScoreSchemes(), loadResultSchemes()])
  } catch (caught) {
    schemeFormError.value = messageOf(caught, '保存失败，请稍后重试')
  } finally {
    schemeSaving.value = false
  }
}

// ---------------------------------------------------------------------------
// 方案状态操作
// ---------------------------------------------------------------------------
const actionPending = ref<number | null>(null)

async function runSchemeAction(scheme: AssessScheme, action: 'enable' | 'calculate' | 'lock'): Promise<void> {
  const labels = { enable: '启用', calculate: '计算', lock: '锁定' }
  const messages = {
    enable: `启用后开放打分，确定启用「${scheme.name}」吗？`,
    calculate: `将按已提交打分重算总分与排名，确定计算「${scheme.name}」吗？`,
    lock: `锁定后禁止打分和重算，确定锁定「${scheme.name}」吗？`,
  }
  const accepted = await confirm.ask({ title: `${labels[action]}方案`, message: messages[action], confirmText: labels[action], tone: action === 'lock' ? 'danger' : 'default' })
  if (!accepted) return
  actionPending.value = scheme.id
  try {
    if (action === 'enable') await enableScheme(scheme.id)
    else if (action === 'calculate') await calculateScheme(scheme.id)
    else await lockScheme(scheme.id)
    toast.success(`方案已${labels[action]}`)
    await Promise.all([loadSchemes(), loadScoreSchemes(), loadResultSchemes()])
  } catch {
    // 后端文案（权重和/截止日期/状态不符）由请求层透出
  } finally {
    actionPending.value = null
  }
}

// ---------------------------------------------------------------------------
// 指标弹窗
// ---------------------------------------------------------------------------
const indicatorDialog = ref<HTMLDialogElement | null>(null)
const indicatorSaving = ref(false)
const indicatorFormError = ref('')
const indicatorForm = reactive({
  id: null as number | null,
  parentId: '0',
  name: '',
  code: '',
  maxScore: '100',
  sort: '0',
})
const indicatorParentOptions = computed(() => indicatorTree.value)

function openIndicator(row?: IndicatorRow, parentId?: number): void {
  indicatorFormError.value = ''
  indicatorForm.id = row?.id ?? null
  indicatorForm.parentId = String(row?.parentId ?? parentId ?? 0)
  indicatorForm.name = row?.name ?? ''
  indicatorForm.code = row?.code ?? ''
  indicatorForm.maxScore = String(row?.maxScore ?? 100)
  indicatorForm.sort = String(row?.sort ?? 0)
  indicatorDialog.value?.showModal()
}

async function saveIndicatorForm(): Promise<void> {
  if (indicatorSaving.value) return
  indicatorFormError.value = ''
  if (!indicatorForm.name.trim() || !indicatorForm.code.trim()) {
    indicatorFormError.value = '名称和编码不能为空'
    return
  }
  indicatorSaving.value = true
  try {
    await saveIndicator({
      id: indicatorForm.id ?? undefined,
      parentId: Number(indicatorForm.parentId),
      name: indicatorForm.name.trim(),
      code: indicatorForm.code.trim(),
      maxScore: Number(indicatorForm.maxScore),
      sort: Number(indicatorForm.sort) || 0,
    })
    toast.success('指标已保存')
    indicatorDialog.value?.close()
    await loadIndicators()
  } catch (caught) {
    indicatorFormError.value = messageOf(caught, '保存失败，请稍后重试')
  } finally {
    indicatorSaving.value = false
  }
}

async function deleteIndicator(row: IndicatorRow): Promise<void> {
  const accepted = await confirm.ask({
    title: '删除指标',
    message: `确定删除「${row.name}」吗？被方案引用或仍有子指标时不能删除。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!accepted) return
  try {
    await removeIndicator(row.id)
    toast.success('指标已删除')
    await loadIndicators()
  } catch {
    // 请求层展示后端文案
  }
}

// ---------------------------------------------------------------------------
// 打分录入
// ---------------------------------------------------------------------------
const scoreSchemeId = ref('')
const scoreStudentId = ref('')
const scoreStudents = ref<StudentVO[]>([])
const scoreWeights = ref<AssessIndicatorWeight[]>([])
const scoreRecords = ref<AssessRecord[]>([])
const scoreValues = reactive<Record<string, string>>({})
const scoreLoading = ref(false)
const scoreSaving = ref(false)
const scorePanelError = ref('')
const scoreSchemeOptions = ref<AssessScheme[]>([])
const scoreImportInput = ref<HTMLInputElement | null>(null)
const scoreImporting = ref(false)
const scoreImportResult = ref<AssessImportResult | null>(null)

const leafById = computed(() => {
  const map = new Map<number, IndicatorRow>()
  for (const leaf of leafIndicators.value) map.set(leaf.id, leaf)
  return map
})

function maxScoreOf(indicatorId: number): number {
  return Number(leafById.value.get(indicatorId)?.maxScore ?? 100)
}

function scoreKey(indicatorId: number, scorerType: number): string {
  return `${indicatorId}-${scorerType}`
}

async function loadScoreStudents(): Promise<void> {
  try {
    const data = await fetchStudents({ pageNum: 1, pageSize: 100 })
    scoreStudents.value = data.records
  } catch {
    scoreStudents.value = []
  }
}

async function loadScoreSchemes(): Promise<void> {
  try {
    const data = await fetchSchemePage({ pageNum: 1, pageSize: 100 })
    scoreSchemeOptions.value = data.records.filter((item) => item.status === 1)
  } catch {
    scoreSchemeOptions.value = []
  }
}

async function loadScoreWeights(): Promise<void> {
  scoreWeights.value = []
  if (!scoreSchemeId.value) return
  try {
    scoreWeights.value = await fetchSchemeIndicators(Number(scoreSchemeId.value))
  } catch {
    scoreWeights.value = []
  }
}

async function loadScorePanel(): Promise<void> {
  scorePanelError.value = ''
  scoreRecords.value = []
  Object.keys(scoreValues).forEach((key) => delete scoreValues[key])
  if (!scoreSchemeId.value || !scoreStudentId.value) return
  scoreLoading.value = true
  try {
    const records = await fetchRecordPanel(Number(scoreSchemeId.value), Number(scoreStudentId.value))
    scoreRecords.value = records
    for (const record of records) {
      scoreValues[scoreKey(record.indicatorId, record.scorerType)] = String(record.score)
    }
  } catch (caught) {
    scorePanelError.value = messageOf(caught, '打分面板加载失败')
  } finally {
    scoreLoading.value = false
  }
}

async function onScoreSchemeChange(): Promise<void> {
  await loadScoreWeights()
  await loadScorePanel()
}

async function onScoreStudentChange(): Promise<void> {
  await loadScorePanel()
}

async function saveScores(): Promise<void> {
  if (scoreSaving.value || !scoreSchemeId.value || !scoreStudentId.value) return
  const payloads: Array<{ indicatorId: number; scorerType: 1 | 2 | 3; score: number }> = []
  for (const weight of scoreWeights.value) {
    const max = maxScoreOf(weight.indicatorId)
    for (const scorerType of [1, 2, 3] as const) {
      const raw = scoreValues[scoreKey(weight.indicatorId, scorerType)]
      if (raw === undefined || raw === '') continue
      const score = Number(raw)
      if (!Number.isFinite(score) || score < 0 || score > max) {
        scorePanelError.value = `「${weight.indicatorName}」的分数须在 0~${max} 之间`
        return
      }
      payloads.push({ indicatorId: weight.indicatorId, scorerType, score })
    }
  }
  if (!payloads.length) {
    scorePanelError.value = '没有可保存的分数'
    return
  }
  scoreSaving.value = true
  scorePanelError.value = ''
  try {
    for (const payload of payloads) {
      await submitRecord({
        schemeId: Number(scoreSchemeId.value),
        studentId: Number(scoreStudentId.value),
        indicatorId: payload.indicatorId,
        scorerType: payload.scorerType,
        score: payload.score,
      })
    }
    toast.success(`已保存 ${payloads.length} 条打分`)
    await loadScorePanel()
  } catch (caught) {
    scorePanelError.value = messageOf(caught, '保存失败，请稍后重试')
  } finally {
    scoreSaving.value = false
  }
}

async function downloadTemplate(): Promise<void> {
  try {
    const blob = await downloadAssessTemplate()
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = '综测打分导入模板.xlsx'
    a.click()
    URL.revokeObjectURL(url)
  } catch (caught) {
    toast.error(messageOf(caught, '模板下载失败'))
  }
}

async function onImportFile(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file || !scoreSchemeId.value || scoreImporting.value) return
  scoreImporting.value = true
  scoreImportResult.value = null
  try {
    scoreImportResult.value = await importAssessRecords(Number(scoreSchemeId.value), file)
    toast.success(`导入完成：成功 ${scoreImportResult.value.success} 行，失败 ${scoreImportResult.value.fail} 行`)
    await loadScorePanel()
  } catch (caught) {
    scorePanelError.value = messageOf(caught, '导入失败，请检查文件')
  } finally {
    scoreImporting.value = false
  }
}

// ---------------------------------------------------------------------------
// 结果查询
// ---------------------------------------------------------------------------
const resultSchemeId = ref('')
const resultKeyword = ref('')
const resultRows = ref<AssessResult[]>([])
const resultTotal = ref(0)
const resultLoading = ref(false)
const resultError = ref<Error | null>(null)
const resultPage = reactive({ pageNum: 1, pageSize: 10 })
const resultSchemeOptions = ref<AssessScheme[]>([])
const resultActionPending = ref<number | null>(null)

async function loadResultSchemes(): Promise<void> {
  try {
    const data = await fetchSchemePage({ pageNum: 1, pageSize: 100 })
    resultSchemeOptions.value = data.records
    if (!resultSchemeId.value && data.records.length) {
      resultSchemeId.value = String(data.records[0].id)
    }
  } catch {
    resultSchemeOptions.value = []
  }
}

async function loadResults(): Promise<void> {
  if (!resultSchemeId.value) return
  resultLoading.value = true
  resultError.value = null
  try {
    const data = await fetchResultPage({
      schemeId: Number(resultSchemeId.value),
      keyword: resultKeyword.value.trim() || undefined,
      pageNum: resultPage.pageNum,
      pageSize: resultPage.pageSize,
    })
    resultRows.value = data.records
    resultTotal.value = data.total
  } catch (caught) {
    resultError.value = caught instanceof Error ? caught : new Error('测评结果加载失败')
  } finally {
    resultLoading.value = false
  }
}

async function onResultSchemeChange(): Promise<void> {
  resultPage.pageNum = 1
  await loadResults()
}

function searchResults(): void {
  resultPage.pageNum = 1
  void loadResults()
}

async function publishOrPublicize(action: 'publish' | 'publicize'): Promise<void> {
  if (!resultSchemeId.value) return
  const id = Number(resultSchemeId.value)
  const scheme = resultSchemeOptions.value.find((item) => item.id === id)
  const label = action === 'publish' ? '发布' : '公示'
  const accepted = await confirm.ask({
    title: `${label}测评结果`,
    message: `确定${label}「${scheme?.name ?? '当前方案'}」的测评结果吗？`,
    confirmText: label,
  })
  if (!accepted) return
  resultActionPending.value = id
  try {
    if (action === 'publish') await publishResult(id)
    else await publicizeResult(id)
    toast.success(`测评结果已${label}`)
    await loadResults()
  } catch {
    // 后端状态/权限文案由请求层展示
  } finally {
    resultActionPending.value = null
  }
}

// ---------------------------------------------------------------------------
// 初始化
// ---------------------------------------------------------------------------
onMounted(async () => {
  await Promise.all([loadSchemes(), loadIndicators(), loadScoreStudents(), loadScoreSchemes(), loadResultSchemes()])
  if (isAdmin.value) {
    try {
      colleges.value = await fetchCollegeOptions()
    } catch {
      colleges.value = []
    }
  }
})
</script>

<template>
  <div class="assess-page">
    <AppPageHeader
      title="综合素质测评"
      description="维护指标与方案，组织自评/班评/辅导员评，计算并发布测评结果。"
    >
      <template #actions>
        <AppButton icon="refresh" :loading="schemeLoading" @click="loadSchemes">刷新</AppButton>
        <AppButton v-if="canManageScheme" variant="primary" icon="plus" @click="openCreateScheme">新建方案</AppButton>
      </template>
    </AppPageHeader>

    <nav class="assess-tabs" aria-label="综合素质测评页签">
      <button
        v-for="item in tabs"
        :key="item.key"
        type="button"
        :class="{ 'is-active': tab === item.key }"
        @click="switchTab(item.key)"
      >
        {{ item.label }}
      </button>
    </nav>

    <!-- ================= 方案 ================= -->
    <template v-if="tab === 'scheme'">
      <AppCard class="filters" compact>
        <form class="filters__grid" @submit.prevent="searchSchemes">
          <AppInput v-model="schemeFilter.name" label="方案名称" label-hidden name="name" type="search"
            icon="search" placeholder="按方案名称搜索" />
          <div class="select-field">
            <label for="scheme-status">状态</label>
            <select id="scheme-status" v-model="schemeFilter.status" name="status">
              <option value="">全部状态</option>
              <option value="0">草稿</option>
              <option value="1">启用</option>
              <option value="2">锁定</option>
            </select>
          </div>
          <div class="filters__actions">
            <AppButton type="submit" variant="primary">查询</AppButton>
            <AppButton variant="ghost" @click="resetSchemeFilter">重置</AppButton>
          </div>
        </form>
      </AppCard>

      <AppCard divided>
        <template #title>测评方案</template>
        <template #description>{{ schemeLoading ? '正在加载…' : `共 ${schemeTotal} 个方案` }}</template>

        <AppSkeleton v-if="schemeLoading && !schemes.length" :lines="5" height="3rem" />
        <AppErrorState v-else-if="schemeError" :error="schemeError" title="测评方案加载失败" @retry="loadSchemes" />
        <AppEmptyState v-else-if="!schemes.length" compact icon="assess" title="暂无测评方案"
          description="点右上角「新建方案」，选择指标并配置权重。" />
        <div v-else class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>方案</th>
                <th>学年/学期</th>
                <th>学院</th>
                <th>打分时间</th>
                <th>指标</th>
                <th>状态</th>
                <th class="table__col-actions">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in schemes" :key="row.id">
                <td>
                  <strong>{{ row.name }}</strong>
                  <small>{{ row.indicatorCount }} 个指标</small>
                </td>
                <td>{{ row.academicYear }} · {{ termText(row.term) }}</td>
                <td>{{ row.collegeName ?? '—' }}</td>
                <td>{{ row.startDate }} ~ {{ row.endDate }}</td>
                <td>{{ row.indicatorCount }}</td>
                <td><span class="tag" :class="schemeStatusTone(row.status)">{{ schemeStatusText(row) }}</span></td>
                <td>
                  <div class="row-actions">
                    <AppButton v-if="canManageScheme && row.status === 0" size="s" @click="openEditScheme(row)">编辑</AppButton>
                    <AppButton v-if="canManageScheme && row.status === 0" size="s" variant="primary"
                      :loading="actionPending === row.id" @click="runSchemeAction(row, 'enable')">启用</AppButton>
                    <AppButton v-if="canManageScheme && row.status === 1" size="s" variant="primary"
                      :loading="actionPending === row.id" @click="runSchemeAction(row, 'calculate')">计算</AppButton>
                    <AppButton v-if="canManageScheme && row.status === 1" size="s"
                      :loading="actionPending === row.id" @click="runSchemeAction(row, 'lock')">锁定</AppButton>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <AppPagination v-if="schemeTotal > 0" :page-num="schemePage.pageNum" :page-size="schemePage.pageSize"
          :total="schemeTotal" :disabled="schemeLoading"
          @update:page-num="(n: number) => { schemePage.pageNum = n; loadSchemes() }"
          @update:page-size="(n: number) => { schemePage.pageSize = n; schemePage.pageNum = 1; loadSchemes() }" />
      </AppCard>
    </template>

    <!-- ================= 指标 ================= -->
    <template v-else-if="tab === 'indicator'">
      <AppCard divided>
        <template #title>指标库</template>
        <template #description>一级维度只用于分组，二级叶子才是实际打分项。</template>
        <template #actions>
          <AppButton v-if="canManageIndicator" size="s" icon="plus" @click="openIndicator(undefined, 0)">新增维度</AppButton>
        </template>

        <AppSkeleton v-if="indicatorLoading && !indicatorRows.length" :lines="6" height="3rem" />
        <AppErrorState v-else-if="indicatorError" :error="indicatorError" title="指标库加载失败" @retry="loadIndicators" />
        <AppEmptyState v-else-if="!indicatorRows.length" compact icon="assess" title="暂无指标"
          description="先新增一级维度，再在维度下新增二级叶子指标。" />
        <div v-else class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>指标名称</th>
                <th>编码</th>
                <th>层级</th>
                <th>所属维度</th>
                <th>满分</th>
                <th class="table__col-actions">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in indicatorRows" :key="row.id" :class="{ 'is-dimension': row.isDimension }">
                <td>
                  <strong>{{ row.isDimension ? row.name : `　${row.name}` }}</strong>
                </td>
                <td>{{ row.code }}</td>
                <td>{{ row.isDimension ? '一级维度' : '二级叶子' }}</td>
                <td>{{ row.isDimension ? '—' : row.dimensionName }}</td>
                <td>{{ row.isDimension ? '—' : row.maxScore }}</td>
                <td>
                  <div class="row-actions">
                    <AppButton v-if="canManageIndicator && row.isDimension" size="s" @click="openIndicator(undefined, row.id)">添加叶子</AppButton>
                    <AppButton v-if="canManageIndicator" size="s" variant="ghost" @click="openIndicator(row)">编辑</AppButton>
                    <AppButton v-if="canManageIndicator" size="s" variant="danger" @click="deleteIndicator(row)">删除</AppButton>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </AppCard>
    </template>

    <!-- ================= 打分 ================= -->
    <template v-else-if="tab === 'score'">
      <AppCard class="score-toolbar" compact>
        <div class="score-toolbar__grid">
          <label class="select-field">
            <span>测评方案</span>
            <select v-model="scoreSchemeId" @change="onScoreSchemeChange">
              <option value="">请选择启用中的方案</option>
              <option v-for="item in scoreSchemeOptions" :key="item.id" :value="String(item.id)">
                {{ item.name }}（{{ item.academicYear }} · {{ termText(item.term) }}）
              </option>
            </select>
          </label>
          <label class="select-field">
            <span>学生</span>
            <select v-model="scoreStudentId" @change="onScoreStudentChange">
              <option value="">请选择学生</option>
              <option v-for="item in scoreStudents" :key="item.id" :value="String(item.id)">
                {{ item.userNo ?? '—' }} {{ item.name }}（{{ item.className ?? '未分班' }}）
              </option>
            </select>
          </label>
          <div class="score-toolbar__actions">
            <AppButton size="s" @click="downloadTemplate">下载模板</AppButton>
            <AppButton size="s" :loading="scoreImporting" @click="scoreImportInput?.click()">导入打分</AppButton>
            <input ref="scoreImportInput" class="visually-hidden" type="file" accept=".xlsx,.xls" @change="onImportFile">
            <AppButton size="s" variant="primary" :loading="scoreSaving" :disabled="!scoreWeights.length"
              @click="saveScores">保存打分</AppButton>
          </div>
        </div>
        <p v-if="scorePanelError" class="form-error" role="alert">{{ scorePanelError }}</p>
        <div v-if="scoreImportResult" class="import-result">
          <strong>最近一次导入：</strong>
          <span>共 {{ scoreImportResult.total }} 行，成功 {{ scoreImportResult.success }} 行，失败 {{ scoreImportResult.fail }} 行</span>
          <ul v-if="scoreImportResult.errors.length">
            <li v-for="(item, index) in scoreImportResult.errors.slice(0, 8)" :key="index">{{ item }}</li>
          </ul>
        </div>
      </AppCard>

      <AppCard divided>
        <template #title>打分面板</template>
        <template #description>同一学生 × 指标 × 评分人类型重复保存会覆盖原分；分值不能超过指标满分。</template>
        <AppSkeleton v-if="scoreLoading" :lines="6" height="3rem" />
        <AppEmptyState v-else-if="!scoreSchemeId || !scoreStudentId" compact icon="assess"
          title="请选择方案和学生" description="选择后按指标填写自评、班评、辅导员评分。" />
        <AppEmptyState v-else-if="!scoreWeights.length" compact icon="assess" title="该方案暂无指标权重" />
        <div v-else class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>指标</th>
                <th>权重</th>
                <th>自评</th>
                <th>班评</th>
                <th>辅导员评</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in scoreWeights" :key="item.indicatorId">
                <td>
                  <strong>{{ item.indicatorName ?? '未知指标' }}</strong>
                  <small>{{ item.indicatorCode ?? '—' }}</small>
                </td>
                <td>{{ item.weight }}%</td>
                <td v-for="type in [1, 2, 3]" :key="type">
                  <input
                    v-model="scoreValues[scoreKey(item.indicatorId, type)]"
                    class="score-input"
                    type="number"
                    min="0"
                    :max="maxScoreOf(item.indicatorId)"
                    step="0.01"
                    :aria-label="`${item.indicatorName} ${type === 1 ? '自评' : type === 2 ? '班评' : '辅导员评'}`"
                  >
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </AppCard>
    </template>

    <!-- ================= 结果 ================= -->
    <template v-else-if="tab === 'result'">
      <AppCard class="filters" compact>
        <div class="filters__grid">
          <label class="select-field">
            <span>测评方案</span>
            <select v-model="resultSchemeId" @change="onResultSchemeChange">
              <option value="">请选择方案</option>
              <option v-for="item in resultSchemeOptions" :key="item.id" :value="String(item.id)">
                {{ item.name }}（{{ item.academicYear }} · {{ termText(item.term) }}）
              </option>
            </select>
          </label>
          <AppInput v-model="resultKeyword" label="学生姓名" label-hidden name="keyword" type="search"
            icon="search" placeholder="按学生姓名搜索" />
          <div class="filters__actions">
            <AppButton variant="primary" @click="searchResults">查询</AppButton>
            <AppButton v-if="canPublish" :loading="resultActionPending === Number(resultSchemeId)"
              @click="publishOrPublicize('publish')">发布结果</AppButton>
            <AppButton v-if="canPublish" :loading="resultActionPending === Number(resultSchemeId)"
              @click="publishOrPublicize('publicize')">公示结果</AppButton>
          </div>
        </div>
      </AppCard>

      <AppCard divided>
        <template #title>测评结果</template>
        <template #description>{{ resultLoading ? '正在加载…' : `共 ${resultTotal} 条` }}</template>
        <AppSkeleton v-if="resultLoading && !resultRows.length" :lines="5" height="3rem" />
        <AppErrorState v-else-if="resultError" :error="resultError" title="测评结果加载失败" @retry="loadResults" />
        <AppEmptyState v-else-if="!resultSchemeId" compact icon="assess" title="请选择测评方案" />
        <AppEmptyState v-else-if="!resultRows.length" compact icon="assess" title="暂无测评结果"
          description="确认打分已截止并点过「计算」后再查看。" />
        <div v-else class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>学生</th>
                <th>班级</th>
                <th>总分</th>
                <th>班级排名</th>
                <th>学院排名</th>
                <th>状态</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in resultRows" :key="row.id">
                <td><strong>{{ row.studentName ?? '—' }}</strong></td>
                <td>{{ row.className ?? '—' }}</td>
                <td class="score-total">{{ row.totalScore }}</td>
                <td>{{ row.classRank ?? '—' }}</td>
                <td>{{ row.collegeRank ?? '—' }}</td>
                <td><span class="tag" :class="row.status >= 1 ? 'tag--ok' : 'tag--off'">{{ row.statusText ?? '—' }}</span></td>
              </tr>
            </tbody>
          </table>
        </div>
        <AppPagination v-if="resultTotal > 0" :page-num="resultPage.pageNum" :page-size="resultPage.pageSize"
          :total="resultTotal" :disabled="resultLoading"
          @update:page-num="(n: number) => { resultPage.pageNum = n; loadResults() }"
          @update:page-size="(n: number) => { resultPage.pageSize = n; resultPage.pageNum = 1; loadResults() }" />
      </AppCard>
    </template>

    <!-- 方案弹窗 -->
    <dialog ref="schemeDialog" class="assess-dialog" @close="schemeFormError = ''">
      <form class="assess-dialog__shell" method="dialog" @submit.prevent="saveScheme">
        <header>
          <div>
            <h2>{{ schemeEditingId ? '编辑测评方案' : '新建测评方案' }}</h2>
            <p>权重合计需为 100 才能启用；启用后才开放打分。</p>
          </div>
          <button type="button" aria-label="关闭" @click="closeSchemeDialog">×</button>
        </header>
        <div class="assess-dialog__body">
          <p v-if="schemeFormError" class="form-error" role="alert">{{ schemeFormError }}</p>
          <div class="form-grid">
            <AppInput v-model="schemeForm.name" label="方案名称" name="name" :maxlength="100" required />
            <AppInput v-model="schemeForm.academicYear" label="学年" name="academicYear" placeholder="2025-2026" required />
            <label class="select-field">
              <span>学期</span>
              <select v-model="schemeForm.term" name="term">
                <option value="1">上学期</option>
                <option value="2">下学期</option>
              </select>
            </label>
            <label v-if="isAdmin" class="select-field">
              <span>归属学院</span>
              <select v-model="schemeForm.collegeId" name="collegeId">
                <option value="">请选择学院</option>
                <option v-for="item in colleges" :key="item.id" :value="String(item.id)">{{ item.collegeName }}</option>
              </select>
            </label>
            <label class="select-field">
              <span>打分开始日期</span>
              <input v-model="schemeForm.startDate" name="startDate" type="date" required>
            </label>
            <label class="select-field">
              <span>打分截止日期</span>
              <input v-model="schemeForm.endDate" name="endDate" type="date" required>
            </label>
          </div>

          <section v-if="weightRows.length" class="weight-editor">
            <header>
              <h3>指标与权重</h3>
              <span :class="{ 'is-error': weightSum !== 100 }">合计 {{ weightSum.toFixed(2) }}%（启用时须为 100%）</span>
            </header>
            <div v-for="dimension in indicatorTree" :key="dimension.id" class="weight-group">
              <h4>{{ dimension.name }}</h4>
              <label v-for="leaf in dimension.children ?? []" :key="leaf.id" class="weight-row">
                <input v-model="weightRows.find((row) => row.indicatorId === leaf.id)!.checked" type="checkbox">
                <span>{{ leaf.name }} <small>{{ leaf.code }}</small></span>
                <input
                  v-model="weightRows.find((row) => row.indicatorId === leaf.id)!.weight"
                  type="number"
                  min="0.01"
                  max="100"
                  step="0.01"
                  placeholder="权重"
                  :disabled="!weightRows.find((row) => row.indicatorId === leaf.id)!.checked"
                >
                <em>%</em>
              </label>
            </div>
          </section>
        </div>
        <footer>
          <AppButton @click="closeSchemeDialog">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="schemeSaving">{{ schemeEditingId ? '保存修改' : '创建方案' }}</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 指标弹窗 -->
    <dialog ref="indicatorDialog" class="assess-dialog" @close="indicatorFormError = ''">
      <form class="assess-dialog__shell" method="dialog" @submit.prevent="saveIndicatorForm">
        <header>
          <div>
            <h2>{{ indicatorForm.id ? '编辑指标' : '新增指标' }}</h2>
            <p>一级维度只分组；二级叶子才有满分，并参与方案权重。</p>
          </div>
          <button type="button" aria-label="关闭" @click="indicatorDialog?.close()">×</button>
        </header>
        <div class="assess-dialog__body">
          <p v-if="indicatorFormError" class="form-error" role="alert">{{ indicatorFormError }}</p>
          <div class="form-grid">
            <label class="select-field">
              <span>所属维度</span>
              <select v-model="indicatorForm.parentId" name="parentId" :disabled="!!indicatorForm.id">
                <option value="0">— 一级维度 —</option>
                <option v-for="item in indicatorParentOptions" :key="item.id" :value="String(item.id)">{{ item.name }}</option>
              </select>
            </label>
            <AppInput v-model="indicatorForm.name" label="指标名称" name="name" :maxlength="100" required />
            <AppInput v-model="indicatorForm.code" label="指标编码" name="code" :maxlength="50" required />
            <label class="select-field">
              <span>满分</span>
              <input v-model="indicatorForm.maxScore" name="maxScore" type="number" min="1" step="0.01" required>
            </label>
            <label class="select-field">
              <span>排序</span>
              <input v-model="indicatorForm.sort" name="sort" type="number" min="0" step="1">
            </label>
          </div>
        </div>
        <footer>
          <AppButton @click="indicatorDialog?.close()">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="indicatorSaving">保存</AppButton>
        </footer>
      </form>
    </dialog>
  </div>
</template>

<style scoped>
.assess-page {
  max-width: 1600px;
}

.assess-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-1);
  margin-bottom: var(--space-4);
  padding: var(--space-1);
  background: var(--color-bg-canvas);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
}

.assess-tabs button {
  padding: var(--space-2) var(--space-4);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-s);
  cursor: pointer;
}

.assess-tabs button:hover {
  color: var(--color-text-primary);
  background: var(--color-bg-hover);
}

.assess-tabs button.is-active {
  color: var(--color-brand);
  font-weight: var(--font-weight-medium);
  background: var(--color-bg-selected);
  border-color: var(--color-brand);
}

.filters {
  margin-bottom: var(--space-4);
}

.filters__grid {
  display: grid;
  grid-template-columns: minmax(12rem, 1.5fr) repeat(2, minmax(10rem, 1fr)) auto;
  gap: var(--space-3);
  align-items: end;
}

.filters__actions,
.row-actions,
.score-toolbar__actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  align-items: center;
}

.table-wrap {
  overflow-x: auto;
}

table {
  width: 100%;
  min-width: 48rem;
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
}

td {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

td strong {
  display: block;
  color: var(--color-text-primary);
}

td small {
  display: block;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

tr.is-dimension td {
  background: var(--color-bg-canvas);
}

.table__col-actions {
  width: 18rem;
}

.tag {
  display: inline-block;
  padding: 2px var(--space-2);
  font-size: var(--font-size-xs);
  border-radius: var(--radius-pill);
}

.tag--brand {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.tag--ok {
  color: var(--color-success-text);
  background: var(--color-success-weak);
}

.tag--off {
  color: var(--color-text-tertiary);
  background: var(--color-bg-canvas);
}

.select-field {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  min-width: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
}

.select-field select,
.select-field input,
.score-input {
  min-height: 40px;
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

.score-input {
  width: 8rem;
}

.score-toolbar {
  margin-bottom: var(--space-4);
}

.score-toolbar__grid {
  display: grid;
  grid-template-columns: minmax(16rem, 1.4fr) minmax(16rem, 1.4fr) auto;
  gap: var(--space-3);
  align-items: end;
}

.import-result {
  margin-top: var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.import-result ul {
  margin: var(--space-2) 0 0;
  padding-left: var(--space-4);
  color: var(--color-danger-text);
}

.score-total {
  color: var(--color-brand);
  font-weight: var(--font-weight-semibold);
}

.form-error {
  margin: 0 0 var(--space-3);
  color: var(--color-danger-text);
  font-size: var(--font-size-s);
}

.assess-dialog {
  width: min(60rem, calc(100vw - 2rem));
  padding: 0;
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
  box-shadow: var(--shadow-overlay);
}

.assess-dialog::backdrop {
  background: rgb(0 0 0 / 40%);
}

.assess-dialog__shell {
  display: flex;
  flex-direction: column;
  max-height: 88vh;
  background: var(--color-bg-surface);
}

.assess-dialog__shell > header,
.assess-dialog__shell > footer {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-4);
  border-bottom: 1px solid var(--color-border-subtle);
}

.assess-dialog__shell > footer {
  justify-content: flex-end;
  border-top: 1px solid var(--color-border-subtle);
  border-bottom: 0;
}

.assess-dialog__shell h2 {
  margin: 0;
  font-size: var(--font-size-l);
}

.assess-dialog__shell header p {
  margin: var(--space-1) 0 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.assess-dialog__shell header > button {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xl);
  line-height: 1;
  background: transparent;
  border: 0;
  cursor: pointer;
}

.assess-dialog__body {
  overflow: auto;
  padding: var(--space-5);
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 14rem), 1fr));
  gap: var(--space-4);
}

.weight-editor {
  margin-top: var(--space-5);
  padding-top: var(--space-4);
  border-top: 1px solid var(--color-border-subtle);
}

.weight-editor > header {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--space-2);
}

.weight-editor h3 {
  margin: 0;
  font-size: var(--font-size-m);
}

.weight-editor > header span {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.weight-editor > header span.is-error {
  color: var(--color-danger-text);
}

.weight-group {
  margin-top: var(--space-4);
}

.weight-group h4 {
  margin: 0 0 var(--space-2);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.weight-row {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) 7rem auto;
  gap: var(--space-2);
  align-items: center;
  padding: var(--space-2) 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.weight-row span small {
  margin-left: var(--space-2);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.weight-row input[type='number'] {
  min-height: 34px;
  padding: var(--space-1) var(--space-2);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

@media (max-width: 1024px) {
  .filters__grid,
  .score-toolbar__grid {
    grid-template-columns: 1fr;
  }
}
</style>
