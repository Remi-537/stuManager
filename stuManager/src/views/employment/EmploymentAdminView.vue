<script setup lang="ts">
/**
 * 就业升学管理（教师端 /employment-admin，）。
 *
 * 【三个页签】
 *   班级总览：班级人数 / 申请纸质协议数 / 网签完成数 / 个体工商户数量 / 网签完成百分比；
 *   协议明细：按学生最新记录维护，支持编辑、作废/恢复、确认/驳回；
 *   去向统计：每生取最新一条未作废且已确认记录，按 5 类去向汇总占比。
 * 【导入导出】导入真实工作簿（跳过总览/汇总 Sheet，按学号匹配档案，逐行容错）；
 *   导出与工作文件同结构（总览 + 每班一个明细 Sheet）。
 * 【数据范围】admin 全量、书记/院长本院、辅导员本班，全部由后端强制。
 */
import { computed, onMounted, reactive, ref } from 'vue'

import AppActionMenu from '@/components/AppActionMenu.vue'
import AppButton from '@/components/AppButton.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import StudentAffairsHeader from '@/components/affairs/StudentAffairsHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { fetchClassOptions, fetchCollegeOptions, type ClassOption, type CollegeOption } from '@/api/endpoints/edu'
import {
  AGREEMENT_STAGES,
  AGREEMENT_TYPES,
  EMPLOYER_NATURES,
  agreementTypeText,
  confirmEmployment,
  downloadEmploymentTemplate,
  exportEmployment,
  fetchEmploymentOverview,
  fetchEmploymentStats,
  importEmployment,
  pageEmployment,
  setEmploymentInvalid,
  updateEmployment,
  type EmploymentClassOverviewVO,
  type EmploymentImportResult,
  type EmploymentOverviewVO,
  type EmploymentRecordVO,
  type EmploymentStatsVO,
  type EmploymentUpdateForm,
} from '@/api/endpoints/employment'
import { useConfirm } from '@/composables/useConfirm'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { formatDate, toCount } from '@/utils/format'

const toast = useToast()
const confirm = useConfirm()
const userStore = useUserStore()

const canEdit = computed(() => userStore.hasPerm('employment:edit'))
const canImport = computed(() => userStore.hasPerm('employment:import'))
const canExport = computed(() => userStore.hasPerm('employment:export'))
const canConfirm = computed(() => userStore.hasPerm('employment:confirm'))

// ---------------------------------------------------------------------------
// 页签与筛选
// ---------------------------------------------------------------------------
type TabKey = 'overview' | 'record' | 'stats'
const TABS: { key: TabKey; label: string }[] = [
  { key: 'overview', label: '班级总览' },
  { key: 'record', label: '协议明细' },
  { key: 'stats', label: '去向统计' },
]
const tab = ref<TabKey>('overview')

interface Filters {
  graduateYear: string
  collegeId: number | null
  classId: number | null
  keyword: string
  agreementType: '' | number
  status: '' | number
  invalid: '' | number
}

const filter = reactive<Filters>({
  graduateYear: '',
  collegeId: null,
  classId: null,
  keyword: '',
  agreementType: '',
  status: '',
  invalid: '',
})
const applied = reactive<Filters>({
  graduateYear: '',
  collegeId: null,
  classId: null,
  keyword: '',
  agreementType: '',
  status: '',
  invalid: '',
})

const collegeOptions = ref<CollegeOption[]>([])
const classOptions = ref<ClassOption[]>([])

const filteredClassOptions = computed(() => {
  if (filter.collegeId === null) return classOptions.value
  const collegeName = collegeOptions.value.find((item) => item.id === filter.collegeId)?.collegeName
  if (!collegeName) return classOptions.value
  return classOptions.value.filter((item) => item.collegeName === collegeName)
})

async function loadOptions(): Promise<void> {
  try {
    collegeOptions.value = await fetchCollegeOptions()
  } catch {
    collegeOptions.value = []
  }
  try {
    classOptions.value = await fetchClassOptions()
  } catch {
    classOptions.value = []
  }
}

function onCollegeChange(): void {
  filter.classId = null
}

function copyFilters(): void {
  applied.graduateYear = filter.graduateYear.trim()
  applied.collegeId = filter.collegeId
  applied.classId = filter.classId
  applied.keyword = filter.keyword.trim()
  applied.agreementType = filter.agreementType
  applied.status = filter.status
  applied.invalid = filter.invalid
}

function yearAndScopeParams() {
  return {
    graduateYear: applied.graduateYear || undefined,
    filterCollegeId: applied.collegeId ?? undefined,
    filterClassId: applied.classId ?? undefined,
  }
}

function changeTab(next: TabKey): void {
  if (tab.value === next) return
  tab.value = next
  if (next === 'overview') void loadOverview()
  else if (next === 'record') void loadRecords()
  else void loadStats()
}

function search(): void {
  copyFilters()
  recordPageNum.value = 1
  statsLoaded.value = false
  if (tab.value === 'overview') void loadOverview()
  else if (tab.value === 'record') void loadRecords()
  else void loadStats()
}

function resetSearch(): void {
  filter.graduateYear = ''
  filter.collegeId = null
  filter.classId = null
  filter.keyword = ''
  filter.agreementType = ''
  filter.status = ''
  filter.invalid = ''
  search()
}

// ---------------------------------------------------------------------------
// 班级总览
// ---------------------------------------------------------------------------
const overview = ref<EmploymentOverviewVO | null>(null)
const overviewLoading = ref(false)
const overviewError = ref<Error | null>(null)

async function loadOverview(): Promise<void> {
  overviewLoading.value = true
  overviewError.value = null
  try {
    overview.value = await fetchEmploymentOverview(yearAndScopeParams())
  } catch (caught) {
    overviewError.value = caught instanceof Error ? caught : new Error('班级总览加载失败')
  } finally {
    overviewLoading.value = false
  }
}

const overviewRows = computed<EmploymentClassOverviewVO[]>(() => overview.value?.records ?? [])

function rateText(value: number): string {
  return `${(value * 100).toFixed(2)}%`
}

function rateWidth(value: number): string {
  return `${Math.min(100, Math.max(0, value * 100))}%`
}

// ---------------------------------------------------------------------------
// 协议明细
// ---------------------------------------------------------------------------
const records = ref<EmploymentRecordVO[]>([])
const recordTotal = ref(0)
const recordPageNum = ref(1)
const recordPageSize = ref(10)
const recordLoading = ref(false)
const recordError = ref<Error | null>(null)

async function loadRecords(): Promise<void> {
  recordLoading.value = true
  recordError.value = null
  try {
    const result = await pageEmployment({
      ...yearAndScopeParams(),
      keyword: applied.keyword || undefined,
      agreementType: applied.agreementType === '' ? undefined : applied.agreementType,
      status: applied.status === '' ? undefined : applied.status,
      invalid: applied.invalid === '' ? undefined : applied.invalid,
      pageNum: recordPageNum.value,
      pageSize: recordPageSize.value,
    })
    records.value = result.records ?? []
    recordTotal.value = toCount(result.total)
  } catch (caught) {
    recordError.value = caught instanceof Error ? caught : new Error('协议明细加载失败')
  } finally {
    recordLoading.value = false
  }
}

function onRecordPage(next: number): void {
  recordPageNum.value = next
  void loadRecords()
}

function onRecordPageSize(next: number): void {
  recordPageSize.value = next
  recordPageNum.value = 1
  void loadRecords()
}

// ---------------------------------------------------------------------------
// 去向统计
// ---------------------------------------------------------------------------
const statsRows = ref<EmploymentStatsVO[]>([])
const statsLoading = ref(false)
const statsError = ref<Error | null>(null)
const statsLoaded = ref(false)

const statsTotal = computed(() => statsRows.value.reduce((sum, row) => sum + toCount(row.count), 0))

async function loadStats(): Promise<void> {
  statsLoading.value = true
  statsError.value = null
  try {
    statsRows.value = await fetchEmploymentStats(applied.graduateYear || undefined)
    statsLoaded.value = true
  } catch (caught) {
    statsError.value = caught instanceof Error ? caught : new Error('去向统计加载失败')
  } finally {
    statsLoading.value = false
  }
}

// ---------------------------------------------------------------------------
// 导入 / 导出
// ---------------------------------------------------------------------------
const importDialog = ref<HTMLDialogElement | null>(null)
const importFileInput = ref<HTMLInputElement | null>(null)
const importError = ref('')
const importing = ref(false)
const importResult = ref<EmploymentImportResult | null>(null)
const importForm = reactive({
  graduateYear: String(new Date().getFullYear()),
  file: null as File | null,
})

function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  URL.revokeObjectURL(url)
}

/** 下载导入模板：表头与导入解析一致，示例行（学号=「例」）会被后端自动跳过。 */
async function downloadTemplate(): Promise<void> {
  try {
    saveBlob(await downloadEmploymentTemplate(), '就业升学导入模板.xlsx')
    toast.success('导入模板已下载')
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '模板下载失败')
  }
}

function openImport(): void {
  importForm.graduateYear = applied.graduateYear || String(new Date().getFullYear())
  importForm.file = null
  importError.value = ''
  if (importFileInput.value) importFileInput.value.value = ''
  importDialog.value?.showModal()
}

function closeImport(): void {
  importDialog.value?.close()
}

function onImportFileSelected(event: Event): void {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0] ?? null
  if (file && !/\.xlsx?$/i.test(file.name)) {
    importError.value = '请选择 .xlsx 或 .xls 文件'
    input.value = ''
    importForm.file = null
    return
  }
  importForm.file = file
  importError.value = ''
}

async function submitImport(): Promise<void> {
  const year = importForm.graduateYear.trim()
  if (!/^\d{4}$/.test(year)) {
    importError.value = '请填写 4 位毕业年份，如 2026'
    return
  }
  if (!importForm.file) {
    importError.value = '请选择要导入的 Excel 文件'
    return
  }
  importError.value = ''
  importing.value = true
  try {
    const result = await importEmployment(importForm.file, year)
    importResult.value = result
    closeImport()
    toast.success(`导入完成：新增 ${result.inserted} 条，更新 ${result.updated} 条，失败 ${result.fail} 条`)
    applied.graduateYear = year
    filter.graduateYear = year
    statsLoaded.value = false
    await refreshAll()
  } catch (caught) {
    importError.value = caught instanceof Error ? caught.message : '导入失败'
  } finally {
    importing.value = false
  }
}

async function exportList(): Promise<void> {
  try {
    saveBlob(await exportEmployment({
      graduateYear: applied.graduateYear || undefined,
      filterCollegeId: applied.collegeId ?? undefined,
      filterClassId: applied.classId ?? undefined,
      keyword: applied.keyword || undefined,
      agreementType: applied.agreementType === '' ? undefined : applied.agreementType,
      status: applied.status === '' ? undefined : applied.status,
      invalid: applied.invalid === '' ? undefined : applied.invalid,
    }), '就业情况汇总.xlsx')
    toast.success('就业情况已导出')
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '导出失败')
  }
}

async function refreshAll(): Promise<void> {
  await loadOverview()
  if (tab.value === 'record') await loadRecords()
  if (tab.value === 'stats' || statsLoaded.value) await loadStats()
}

// ---------------------------------------------------------------------------
// 编辑
// ---------------------------------------------------------------------------
const editDialog = ref<HTMLDialogElement | null>(null)
const editingId = ref<number | null>(null)
const editError = ref('')
const { pending: saving, guard: guardSave } = useSubmitGuard()

const editForm = reactive({
  graduateYear: '',
  agreementType: 3 as number,
  stage: '' as '' | number,
  companyName: '',
  position: '',
  schoolName: '',
  major: '',
  salary: '',
  employerNature: '' as '' | number,
  applyDate: '',
  stampDate: '',
  teacherName: '',
  remark: '',
})

const editIsEmployed = computed(() => editForm.agreementType === 3)

function openEdit(row: EmploymentRecordVO): void {
  editingId.value = row.id
  editForm.graduateYear = row.graduateYear
  editForm.agreementType = row.agreementType
  editForm.stage = row.stage ?? ''
  editForm.companyName = row.companyName ?? ''
  editForm.position = row.position ?? ''
  editForm.schoolName = row.schoolName ?? ''
  editForm.major = row.major ?? ''
  editForm.salary = row.salary === null ? '' : String(row.salary)
  editForm.employerNature = row.employerNature ?? ''
  editForm.applyDate = row.applyDate ?? ''
  editForm.stampDate = row.stampDate ?? ''
  editForm.teacherName = row.teacherName ?? ''
  editForm.remark = row.remark ?? ''
  editError.value = ''
  editDialog.value?.showModal()
}

function closeEdit(): void {
  editDialog.value?.close()
  editingId.value = null
}

async function saveEdit(): Promise<void> {
  await guardSave(async () => {
    if (editingId.value === null) return
    const year = editForm.graduateYear.trim()
    if (!/^\d{4}$/.test(year)) {
      editError.value = '请填写 4 位毕业年份'
      return
    }
    if (editIsEmployed.value) {
      if (editForm.applyDate && editForm.stampDate && editForm.stampDate < editForm.applyDate) {
        editError.value = '盖章上传日期不能早于申请日期'
        return
      }
      if (editForm.stage === 2 && !editForm.stampDate) {
        editError.value = '阶段为「网签完成」时必须填写盖章上传日期'
        return
      }
      if (editForm.stage === 1 && !editForm.applyDate) {
        editError.value = '阶段为「已申请纸质」时必须填写申请日期'
        return
      }
      if (editForm.stage === '' && !editForm.applyDate && !editForm.stampDate) {
        editError.value = '已就业需填写申请日期或盖章上传日期'
        return
      }
    }
    let salary: number | null = null
    if (editForm.salary.trim()) {
      salary = Number(editForm.salary)
      if (!Number.isFinite(salary) || salary < 0) {
        editError.value = '薪资格式不正确'
        return
      }
    }
    editError.value = ''

    const payload: EmploymentUpdateForm = {
      graduateYear: year,
      agreementType: editForm.agreementType,
      stage: editForm.stage === '' ? null : editForm.stage,
      companyName: editForm.companyName.trim() || null,
      position: editForm.position.trim() || null,
      schoolName: editForm.schoolName.trim() || null,
      major: editForm.major.trim() || null,
      salary,
      employerNature: editForm.employerNature === '' ? null : editForm.employerNature,
      applyDate: editForm.applyDate || null,
      stampDate: editForm.stampDate || null,
      teacherName: editForm.teacherName.trim() || null,
      remark: editForm.remark.trim() || null,
    }
    try {
      await updateEmployment(editingId.value, payload)
      closeEdit()
      toast.success('协议已保存')
      statsLoaded.value = false
      await refreshAll()
    } catch (caught) {
      editError.value = caught instanceof Error ? caught.message : '保存失败'
    }
  })
}

// ---------------------------------------------------------------------------
// 作废 / 恢复
// ---------------------------------------------------------------------------
async function toggleInvalid(row: EmploymentRecordVO): Promise<void> {
  const toInvalid = row.invalid === 0
  const ok = await confirm.ask({
    title: toInvalid ? '作废协议' : '恢复协议',
    message: toInvalid
      ? `确定作废 ${row.studentName ?? ''} 的这条协议吗？作废后统计将取该生最新有效协议。`
      : `确定恢复 ${row.studentName ?? ''} 的这条协议吗？`,
    confirmText: toInvalid ? '作废' : '恢复',
    tone: toInvalid ? 'danger' : 'default',
  })
  if (!ok) return
  await setEmploymentInvalid(row.id, toInvalid ? 1 : 0)
  toast.success(toInvalid ? '协议已作废' : '协议已恢复')
  statsLoaded.value = false
  await refreshAll()
}

// ---------------------------------------------------------------------------
// 确认 / 驳回
// ---------------------------------------------------------------------------
const confirmDialog = ref<HTMLDialogElement | null>(null)
const confirmTarget = ref<EmploymentRecordVO | null>(null)
const confirmError = ref('')
const { pending: confirming, guard: guardConfirm } = useSubmitGuard()
const confirmForm = reactive({ approved: true, rejectReason: '' })

function openConfirmDialog(row: EmploymentRecordVO): void {
  confirmTarget.value = row
  confirmForm.approved = true
  confirmForm.rejectReason = ''
  confirmError.value = ''
  confirmDialog.value?.showModal()
}

function closeConfirmDialog(): void {
  confirmDialog.value?.close()
  confirmTarget.value = null
}

async function submitConfirm(): Promise<void> {
  await guardConfirm(async () => {
    if (!confirmTarget.value) return
    if (!confirmForm.approved && !confirmForm.rejectReason.trim()) {
      confirmError.value = '驳回时请填写原因'
      return
    }
    confirmError.value = ''
    try {
      await confirmEmployment(confirmTarget.value.id, {
        approved: confirmForm.approved,
        rejectReason: confirmForm.approved ? null : confirmForm.rejectReason.trim(),
      })
      const name = confirmTarget.value.studentName ?? ''
      closeConfirmDialog()
      toast.success(confirmForm.approved ? `${name} 的协议已确认` : `${name} 的协议已驳回`)
      statsLoaded.value = false
      await refreshAll()
    } catch (caught) {
      confirmError.value = caught instanceof Error ? caught.message : '操作失败'
    }
  })
}

// ---------------------------------------------------------------------------
// 展示
// ---------------------------------------------------------------------------
function statusTone(row: EmploymentRecordVO): string {
  if (row.invalid === 1) return 'is-invalid'
  if (row.status === 1) return 'is-confirmed'
  if (row.status === 2) return 'is-rejected'
  return 'is-pending'
}

function statusLabel(row: EmploymentRecordVO): string {
  if (row.invalid === 1) return '已作废'
  return row.statusText ?? '待确认'
}

function targetText(row: EmploymentRecordVO): string {
  return row.companyName || row.schoolName || '—'
}

onMounted(async () => {
  await loadOptions()
  await loadOverview()
})
</script>

<template>
  <div class="crud-page employment-admin">
    <StudentAffairsHeader current="employment"
      title="就业升学管理"
      description="班级网签完成情况、协议明细维护与去向统计；导入真实工作簿即可生成台账，导出与工作文件同结构。"
    >
      <template #actions>
        <AppRefreshButton label="刷新就业升学数据" @click="refreshAll" />
        <AppButton v-if="canImport" variant="primary" @click="openImport">导入</AppButton>
        <AppActionMenu label="更多操作">
          <AppButton v-if="canImport" @click="downloadTemplate">下载模板</AppButton>
          <AppButton v-if="canExport" @click="exportList">导出</AppButton>
        </AppActionMenu>
      </template>
    </StudentAffairsHeader>

    <nav class="employment-tabs" aria-label="就业升学页签">
      <button v-for="item in TABS" :key="item.key" type="button" :class="{ 'is-active': tab === item.key }"
        :aria-current="tab === item.key ? 'true' : undefined" @click="changeTab(item.key)">
        {{ item.label }}
      </button>
    </nav>

    <form class="crud-toolbar employment-toolbar" role="search" @submit.prevent="search">
      <AppInput v-model="filter.graduateYear" class="crud-toolbar__field" label="毕业年份" inputmode="numeric"
        placeholder="如 2026" :maxlength="4" />
      <label class="crud-field crud-toolbar__field">
        <span>学院</span>
        <select v-model.number="filter.collegeId" @change="onCollegeChange">
          <option :value="null">全部学院</option>
          <option v-for="item in collegeOptions" :key="item.id" :value="item.id">
            {{ item.collegeName }}
          </option>
        </select>
      </label>
      <label class="crud-field crud-toolbar__field">
        <span>班级</span>
        <select v-model.number="filter.classId">
          <option :value="null">全部班级</option>
          <option v-for="item in filteredClassOptions" :key="item.id" :value="item.id">
            {{ item.className }}
          </option>
        </select>
      </label>
      <template v-if="tab === 'record'">
        <AppInput v-model="filter.keyword" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="学生姓名或学号" />
        <label class="crud-field crud-toolbar__field">
          <span>去向类型</span>
          <select v-model="filter.agreementType">
            <option value="">全部</option>
            <option v-for="item in AGREEMENT_TYPES" :key="item.value" :value="item.value">
              {{ item.label }}
            </option>
          </select>
        </label>
        <label class="crud-field crud-toolbar__field">
          <span>确认状态</span>
          <select v-model="filter.status">
            <option value="">全部</option>
            <option :value="0">待确认</option>
            <option :value="1">已确认</option>
            <option :value="2">已驳回</option>
          </select>
        </label>
        <label class="crud-field crud-toolbar__field">
          <span>作废</span>
          <select v-model="filter.invalid">
            <option value="">全部</option>
            <option :value="0">正常</option>
            <option :value="1">已作废</option>
          </select>
        </label>
      </template>
      <div class="crud-toolbar__actions">
        <AppButton type="submit">查询</AppButton>
        <AppButton variant="ghost" @click="resetSearch">重置</AppButton>
      </div>
    </form>

    <section v-if="importResult" class="import-report" aria-live="polite">
      <div>
        <strong>最近一次导入</strong>
        <span>共 {{ importResult.total }} 行，新增 {{ importResult.inserted }}，更新 {{ importResult.updated }}，跳过
          {{ importResult.skipped }}，失败 {{ importResult.fail }}</span>
      </div>
      <button type="button" aria-label="关闭导入结果" @click="importResult = null">×</button>
      <ul v-if="importResult.errors.length">
        <li v-for="item in importResult.errors.slice(0, 10)"
          :key="`${item.sheetName}-${item.rowNum}-${item.studentNo ?? ''}`">
          {{ item.sheetName || 'Sheet' }} 第 {{ item.rowNum }} 行 · {{ item.studentName || item.studentNo || '—' }}：{{
            item.reason }}
        </li>
        <li v-if="importResult.errors.length > 10">… 其余 {{ importResult.errors.length - 10 }} 条请修正后重导</li>
      </ul>
    </section>

    <!-- ================= 班级总览 ================= -->
    <AppCard v-show="tab === 'overview'" divided>
      <template #title>班级总览</template>
      <template #description>
        {{ overviewLoading ? '正在加载…' : `共 ${overviewRows.length} 个班级；网签完成百分比 = 网签完成数 ÷ 班级人数` }}
      </template>

      <AppSkeleton v-if="overviewLoading && !overviewRows.length" :lines="6" height="3rem" />
      <AppErrorState v-else-if="overviewError" :error="overviewError" title="班级总览加载失败" @retry="loadOverview" />
      <AppEmptyState v-else-if="!overviewRows.length" compact icon="employment" title="暂无可统计的班级"
        description="请先在系统管理中维护班级与学生，再导入或填报就业协议。" />
      <div v-else class="crud-table-wrap">
        <table class="crud-table employment-overview">
          <thead>
            <tr>
              <th scope="col">班级</th>
              <th scope="col">班主任</th>
              <th scope="col" class="num">班级人数</th>
              <th scope="col" class="num">申请纸质就业协议数</th>
              <th scope="col" class="num">网签完成数</th>
              <th scope="col" class="num">个体工商户数量</th>
              <th scope="col">网签完成百分比</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in overviewRows" :key="row.classId ?? 'unknown'">
              <td><strong>{{ row.className }}</strong></td>
              <td>{{ row.counselorName || '未绑定' }}</td>
              <td class="num">{{ row.studentCount }}</td>
              <td class="num">{{ row.appliedCount }}</td>
              <td class="num">{{ row.completedCount }}</td>
              <td class="num">{{ row.individualCount }}</td>
              <td>
                <div class="rate-cell">
                  <span>{{ rateText(row.completeRate) }}</span>
                  <i aria-hidden="true" :style="{ width: rateWidth(row.completeRate) }" />
                </div>
              </td>
            </tr>
          </tbody>
          <tfoot v-if="overview">
            <tr class="is-total">
              <td><strong>{{ overview.total.className }}</strong></td>
              <td>—</td>
              <td class="num">{{ overview.total.studentCount }}</td>
              <td class="num">{{ overview.total.appliedCount }}</td>
              <td class="num">{{ overview.total.completedCount }}</td>
              <td class="num">{{ overview.total.individualCount }}</td>
              <td>
                <div class="rate-cell">
                  <span>{{ rateText(overview.total.completeRate) }}</span>
                  <i aria-hidden="true" :style="{ width: rateWidth(overview.total.completeRate) }" />
                </div>
              </td>
            </tr>
          </tfoot>
        </table>
      </div>
    </AppCard>

    <!-- ================= 协议明细 ================= -->
    <AppCard v-show="tab === 'record'" divided>
      <template #title>协议明细</template>
      <template #description>{{ recordLoading ? '正在加载…' : `共 ${recordTotal} 条协议` }}</template>

      <AppSkeleton v-if="recordLoading && !records.length" :lines="6" height="3rem" />
      <AppErrorState v-else-if="recordError" :error="recordError" title="协议明细加载失败" @retry="loadRecords" />
      <AppEmptyState v-else-if="!records.length" compact icon="employment" title="暂无协议记录"
        :description="canImport ? '点击右上角「导入」读取班级明细工作簿。' : '暂无数据。'" />
      <div v-else class="crud-table-wrap">
        <table class="crud-table employment-records">
          <thead>
            <tr>
              <th scope="col">学生</th>
              <th scope="col">毕业年份</th>
              <th scope="col">去向 / 阶段</th>
              <th scope="col">单位 / 院校</th>
              <th scope="col">单位性质</th>
              <th scope="col">申请日期</th>
              <th scope="col">盖章上传</th>
              <th scope="col">状态</th>
              <th scope="col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in records" :key="row.id">
              <td>
                <strong>{{ row.studentName || '—' }}</strong>
                <small>{{ row.studentNo || '—' }} · {{ row.className || '未分班' }}</small>
              </td>
              <td>{{ row.graduateYear }}</td>
              <td>
                {{ row.agreementTypeText || agreementTypeText(row.agreementType) }}
                <small v-if="row.stage !== null">{{ row.stageText || '—' }}</small>
              </td>
              <td>
                {{ targetText(row) }}
                <small v-if="row.position">{{ row.position }}</small>
              </td>
              <td>{{ row.employerNatureText || '—' }}</td>
              <td>{{ row.applyDate ? formatDate(row.applyDate) : '—' }}</td>
              <td>{{ row.stampDate ? formatDate(row.stampDate) : '—' }}</td>
              <td>
                <span class="employment-status" :class="statusTone(row)">{{ statusLabel(row) }}</span>
                <small v-if="row.status === 2 && row.rejectReason">{{ row.rejectReason }}</small>
              </td>
              <td>
                <div class="crud-row-actions">
                  <AppButton v-if="canConfirm && row.status === 0 && row.invalid === 0" size="s" variant="primary"
                    @click="openConfirmDialog(row)">确认</AppButton>
                  <AppButton v-if="canEdit && row.invalid === 0" size="s" @click="openEdit(row)">编辑</AppButton>
                  <AppButton v-if="canEdit" size="s" :variant="row.invalid === 0 ? 'danger' : 'ghost'"
                    @click="toggleInvalid(row)">
                    {{ row.invalid === 0 ? '作废' : '恢复' }}
                  </AppButton>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <AppPagination v-if="recordTotal" :page-num="recordPageNum" :page-size="recordPageSize" :total="recordTotal"
        :disabled="recordLoading" @update:page-num="onRecordPage" @update:page-size="onRecordPageSize" />
    </AppCard>

    <!-- ================= 去向统计 ================= -->
    <AppCard v-show="tab === 'stats'" divided>
      <template #title>去向统计</template>
      <template #description>每生取最新一条未作废且已确认协议，按 5 类去向汇总占比。</template>

      <AppSkeleton v-if="statsLoading && !statsRows.length" :lines="5" height="3rem" />
      <AppErrorState v-else-if="statsError" :error="statsError" title="去向统计加载失败" @retry="loadStats" />
      <AppEmptyState v-else-if="!statsLoaded" compact icon="employment" title="正在准备统计…" />
      <div v-else class="crud-table-wrap">
        <table class="crud-table employment-stats">
          <thead>
            <tr>
              <th scope="col">去向类型</th>
              <th scope="col" class="num">人数</th>
              <th scope="col">占比</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in statsRows" :key="row.agreementType">
              <td>{{ row.agreementTypeText || agreementTypeText(row.agreementType) }}</td>
              <td class="num">{{ row.count }}</td>
              <td>
                <div class="rate-cell">
                  <span>{{ rateText(row.ratio) }}</span>
                  <i aria-hidden="true" :style="{ width: rateWidth(row.ratio) }" />
                </div>
              </td>
            </tr>
          </tbody>
          <tfoot>
            <tr class="is-total">
              <td><strong>合计</strong></td>
              <td class="num">{{ statsTotal }}</td>
              <td>100.00%</td>
            </tr>
          </tfoot>
        </table>
      </div>
    </AppCard>

    <!-- 导入 -->
    <dialog ref="importDialog" class="crud-dialog" aria-labelledby="employment-import-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitImport">
        <header class="crud-dialog__header">
          <div>
            <h2 id="employment-import-title" class="crud-dialog__title">导入就业协议</h2>
            <p class="crud-dialog__desc">
              读取除「总览/汇总」外的班级明细 Sheet，按学号匹配学生档案；同学生+年度+去向+单位+申请日期视为同一份协议（更新）。
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeImport">×</button>
        </header>

        <div class="crud-form">
          <AppInput v-model="importForm.graduateYear" label="毕业年份" required inputmode="numeric"
            placeholder="如 2026" :maxlength="4" />
          <label class="crud-field">
            <span>Excel 文件 <b aria-hidden="true">*</b></span>
            <input ref="importFileInput" type="file" accept=".xlsx,.xls" @change="onImportFileSelected">
            <small>{{ importForm.file ? importForm.file.name : '选择与工作文件同结构的 .xlsx 文件' }}</small>
          </label>
          <p class="crud-hint">
            没有现成文件？可先
            <AppButton type="button" size="s" variant="ghost" @click="downloadTemplate">下载模板</AppButton>
            ，按表头填写后再导入。
          </p>
          <p v-if="importError" class="crud-form-error" role="alert">{{ importError }}</p>
        </div>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeImport">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="importing">开始导入</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 编辑 -->
    <dialog ref="editDialog" class="crud-dialog" aria-labelledby="employment-edit-title">
      <form v-if="editingId !== null" class="crud-dialog__body" novalidate @submit.prevent="saveEdit">
        <header class="crud-dialog__header">
          <div>
            <h2 id="employment-edit-title" class="crud-dialog__title">编辑就业协议</h2>
            <p class="crud-dialog__desc">导入后的单位性质、申请/盖章日期等可在此修正；阶段留空时按日期自动推导。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeEdit">×</button>
        </header>

        <div class="crud-form">
          <AppInput v-model="editForm.graduateYear" label="毕业年份" required inputmode="numeric" :maxlength="4" />
          <label class="crud-field">
            <span>去向类型 <b aria-hidden="true">*</b></span>
            <select v-model.number="editForm.agreementType">
              <option v-for="item in AGREEMENT_TYPES" :key="item.value" :value="item.value">
                {{ item.label }}
              </option>
            </select>
          </label>
          <template v-if="editIsEmployed">
            <label class="crud-field">
              <span>协议阶段</span>
              <select v-model="editForm.stage">
                <option value="">按日期自动推导</option>
                <option v-for="item in AGREEMENT_STAGES" :key="item.value" :value="item.value">
                  {{ item.label }}
                </option>
              </select>
            </label>
            <AppInput v-model="editForm.companyName" label="单位名称" :maxlength="200" />
            <AppInput v-model="editForm.position" label="职位" :maxlength="100" />
            <label class="crud-field">
              <span>单位性质</span>
              <select v-model="editForm.employerNature">
                <option value="">未填写</option>
                <option v-for="item in EMPLOYER_NATURES" :key="item.value" :value="item.value">
                  {{ item.label }}
                </option>
              </select>
            </label>
            <AppInput v-model="editForm.salary" label="薪资（元/月）" inputmode="decimal" placeholder="选填" />
            <label class="crud-field">
              <span>纸质协议申请日期</span>
              <input v-model="editForm.applyDate" type="date">
            </label>
            <label class="crud-field">
              <span>盖章上传日期</span>
              <input v-model="editForm.stampDate" type="date">
            </label>
            <AppInput v-model="editForm.teacherName" label="校内指导老师" :maxlength="50" />
          </template>
          <template v-else>
            <AppInput v-model="editForm.companyName" label="单位 / 院校" :maxlength="200" placeholder="选填" />
            <AppInput v-model="editForm.schoolName" label="录取院校" :maxlength="200" placeholder="选填" />
            <AppInput v-model="editForm.major" label="录取专业" :maxlength="100" placeholder="选填" />
          </template>
          <label class="crud-field">
            <span>备注</span>
            <textarea v-model="editForm.remark" rows="3" maxlength="500" />
          </label>
          <p v-if="editError" class="crud-form-error" role="alert">{{ editError }}</p>
        </div>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeEdit">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="saving">保存</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 确认 / 驳回 -->
    <dialog ref="confirmDialog" class="crud-dialog" aria-labelledby="employment-confirm-title">
      <form v-if="confirmTarget" class="crud-dialog__body" novalidate @submit.prevent="submitConfirm">
        <header class="crud-dialog__header">
          <div>
            <h2 id="employment-confirm-title" class="crud-dialog__title">确认就业协议</h2>
            <p class="crud-dialog__desc">
              {{ confirmTarget.studentName || '—' }} · {{ confirmTarget.className || '未分班' }} ·
              {{ confirmTarget.agreementTypeText || agreementTypeText(confirmTarget.agreementType) }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeConfirmDialog">×</button>
        </header>

        <div class="crud-form">
          <label class="crud-field">
            <span>处理结果</span>
            <select v-model="confirmForm.approved">
              <option :value="true">确认通过</option>
              <option :value="false">驳回</option>
            </select>
          </label>
          <label v-if="!confirmForm.approved" class="crud-field">
            <span>驳回原因 <b aria-hidden="true">*</b></span>
            <textarea v-model="confirmForm.rejectReason" rows="3" maxlength="500" placeholder="请说明需要学生修正的问题" />
          </label>
          <p v-if="confirmError" class="crud-form-error" role="alert">{{ confirmError }}</p>
        </div>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeConfirmDialog">取消</AppButton>
          <AppButton type="submit" :variant="confirmForm.approved ? 'primary' : 'danger'" :loading="confirming">
            {{ confirmForm.approved ? '确认通过' : '驳回' }}
          </AppButton>
        </footer>
      </form>
    </dialog>
  </div>
</template>

<style scoped>
.employment-tabs {
  display: flex;
  gap: var(--space-1);
  margin-bottom: var(--space-3);
  overflow-x: auto;
}

.employment-tabs button {
  min-height: 2.5rem;
  padding: var(--space-1) var(--space-3);
  color: var(--color-text-secondary);
  white-space: nowrap;
  border-radius: var(--radius-s);
}

.employment-tabs button.is-active {
  color: var(--color-brand);
  font-weight: var(--font-weight-semibold);
  background: var(--color-bg-selected);
}

.employment-toolbar {
  margin-bottom: var(--space-4);
}

.crud-table .num {
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.rate-cell {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  min-width: 8rem;
}

.rate-cell span {
  min-width: 3.5rem;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.rate-cell i {
  display: block;
  height: 0.35rem;
  max-width: 100%;
  background: var(--color-brand);
  border-radius: 999px;
  flex: 0 0 auto;
}

.employment-overview tfoot .is-total td {
  font-weight: var(--font-weight-semibold);
  background: var(--color-bg-muted, rgba(127, 127, 127, 0.08));
}

.employment-status {
  display: inline-block;
  padding: 0 var(--space-2);
  border-radius: var(--radius-s);
  font-size: var(--font-size-s);
  white-space: nowrap;
}

.employment-status.is-pending {
  color: var(--color-warning-text, #9a6700);
  background: var(--color-warning-weak, rgba(154, 103, 0, 0.12));
}

.employment-status.is-confirmed {
  color: var(--color-success-text, #1a7f37);
  background: var(--color-success-weak, rgba(26, 127, 55, 0.12));
}

.employment-status.is-rejected {
  color: var(--color-danger-text, #cf222e);
  background: var(--color-danger-weak, rgba(207, 34, 46, 0.12));
}

.employment-status.is-invalid {
  color: var(--color-text-secondary);
  background: var(--color-bg-muted, rgba(127, 127, 127, 0.12));
}

.import-report {
  margin-bottom: var(--space-4);
  padding: var(--space-3) var(--space-4);
  color: var(--color-success-text);
  background: var(--color-success-weak);
  border: 1px solid var(--color-success-border);
  border-radius: var(--radius-m);
}

.import-report > div {
  display: flex;
  gap: var(--space-3);
  flex-wrap: wrap;
}

.import-report > button {
  float: right;
  margin-top: -1.5rem;
  color: inherit;
  background: transparent;
  border: 0;
  font-size: var(--font-size-xl);
}

.import-report ul {
  margin: var(--space-2) 0 0;
  padding-left: var(--space-5);
  color: var(--color-danger-text);
  font-size: var(--font-size-s);
}
</style>
