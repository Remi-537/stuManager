<script setup lang="ts">
/**
 * 征兵管理（教师端 /enlist-admin）。
 *
 * 花名册与学费资助汇总共用一批应征记录，两个页签只切换展示口径：
 *   · 花名册：学生基本信息、兵种、通知书编号、材料收缴；
 *   · 学费资助：学制、复学信息、应缴/资助金额、银行卡。
 * 支持 Excel 导入（按学号 / 身份证号匹配）、模板下载与按筛选导出。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'

import AppActionMenu from '@/components/AppActionMenu.vue'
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
  addEnlistAttachment,
  auditEnlist,
  completeEnlist,
  confirmEnlist,
  deleteEnlistAttachment,
  downloadEnlistRosterTemplate,
  downloadEnlistTuitionTemplate,
  exportEnlistRoster,
  exportEnlistTuition,
  exportEnlistFamily,
  fetchEnlistDetail,
  importEnlistRoster,
  importEnlistTuition,
  pageEnlistRecords,
  rejectEnlist,
  updateEnlistRecord,
  type EnlistAttachmentVO,
  type EnlistEditForm,
  type EnlistImportResult,
  type EnlistRecordVO,
} from '@/api/endpoints/enlist'
import { uploadFile } from '@/api/endpoints/file'
import {
  fetchClassOptions,
  fetchCollegeOptions,
  type ClassOption,
  type CollegeOption,
} from '@/api/endpoints/edu'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { formatDate, formatDateTime, toCount } from '@/utils/format'
import {
  downloadUrl,
  fileExt,
  formatFileSize,
  isImageFile,
  previewUrl,
} from '@/utils/noticeFile'

type TabKey = 'roster' | 'tuition'
type ActionKind = 'confirm' | 'audit' | 'reject' | 'complete'

const BRANCH_OPTIONS = [
  { value: 1, label: '陆军' },
  { value: 2, label: '海军' },
  { value: 3, label: '空军' },
  { value: 4, label: '火箭军' },
  { value: 5, label: '武警' },
  { value: 6, label: '其他' },
]
const SOURCE_OPTIONS = [
  { value: 1, label: '地方入伍' },
  { value: 2, label: '学校入伍' },
]
const STATUS_OPTIONS = [
  { value: 0, label: '已登记' },
  { value: 1, label: '初审通过' },
  { value: 2, label: '终审通过' },
  { value: 3, label: '已入伍' },
  { value: 9, label: '已驳回' },
]
const YES_NO_OPTIONS = [
  { value: 0, label: '否' },
  { value: 1, label: '是' },
]

const MAX_ATTACHMENTS = 10
const ATTACHMENT_ACCEPT = '.jpg,.jpeg,.png,.gif,.pdf,.doc,.docx,.xls,.xlsx,.zip'
const CURRENT_YEAR = String(new Date().getFullYear())

const toast = useToast()
const confirm = useConfirm()
const userStore = useUserStore()
const router = useRouter()

const canEdit = computed(() => userStore.hasPerm('enlist:record:edit'))
const canImport = computed(() => userStore.hasPerm('enlist:record:import'))
const canExport = computed(() => userStore.hasPerm('enlist:record:export'))
const canConfirm = computed(() => userStore.hasPerm('enlist:record:confirm'))
const canReject = computed(() => userStore.hasPerm('enlist:record:audit'))
const isSeniorRole = computed(
  () =>
    userStore.hasRole('secretary') ||
    userStore.hasRole('dean') ||
    userStore.hasRole('admin'),
)
const canAudit = computed(() => userStore.hasPerm('enlist:record:audit') && isSeniorRole.value)
const canComplete = computed(
  () => userStore.hasPerm('enlist:record:complete') && isSeniorRole.value,
)

// ---------------------------------------------------------------------------
// 筛选 + 列表
// ---------------------------------------------------------------------------
const tab = ref<TabKey>('roster')
const filters = reactive({
  applyYear: CURRENT_YEAR,
  source: null as number | null,
  batch: '',
  branch: null as number | null,
  status: null as number | null,
  keyword: '',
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

const rows = ref<EnlistRecordVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const error = ref<Error | null>(null)

function queryParams(includePage: boolean): Record<string, unknown> {
  const params: Record<string, unknown> = {
    applyYear: filters.applyYear.trim() || undefined,
    source: filters.source ?? undefined,
    batch: filters.batch.trim() || undefined,
    branch: filters.branch ?? undefined,
    status: filters.status ?? undefined,
    keyword: filters.keyword.trim() || undefined,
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
    const result = await pageEnlistRecords(queryParams(true))
    rows.value = result.records ?? []
    total.value = toCount(result.total)
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('征兵记录加载失败')
  } finally {
    loading.value = false
  }
}

function search(): void {
  pageNum.value = 1
  void loadList()
}

function resetFilters(): void {
  filters.applyYear = ''
  filters.source = null
  filters.batch = ''
  filters.branch = null
  filters.status = null
  filters.keyword = ''
  filterCollegeId.value = ''
  filterClassId.value = ''
  pageNum.value = 1
  void loadList()
}

function onCollegeChange(): void {
  filterClassId.value = ''
  search()
}

function changeTab(next: TabKey): void {
  tab.value = next
}

async function loadFilterOptions(): Promise<void> {
  const [collegeList, classList] = await Promise.allSettled([
    fetchCollegeOptions(),
    fetchClassOptions(),
  ])
  colleges.value = collegeList.status === 'fulfilled' ? collegeList.value : []
  classes.value = classList.status === 'fulfilled' ? classList.value : []
}

// ---------------------------------------------------------------------------
// 展示助手
// ---------------------------------------------------------------------------
function seq(index: number): number {
  return (pageNum.value - 1) * pageSize.value + index + 1
}

function pick(...values: Array<string | null | undefined>): string {
  return values.find((value) => value !== null && value !== undefined && value !== '') ?? '—'
}

function phoneOf(row: EnlistRecordVO): string {
  return pick(row.contactPhone, row.studentPhone)
}

function nativePlaceOf(row: EnlistRecordVO): string {
  return pick(row.nativePlace, row.studentNativePlace)
}

function homeAddressOf(row: EnlistRecordVO): string {
  return pick(row.homeAddress, row.studentHouseholdAddress)
}

function enrollDateOf(row: EnlistRecordVO): string {
  return formatDate(row.enrollDate ?? row.studentEnrollmentDate)
}

function educationLevelOf(row: EnlistRecordVO): string {
  return pick(row.educationLevel, row.studentEducationLevel)
}

function schoolingYearsOf(row: EnlistRecordVO): string {
  return pick(row.schoolingYears, row.studentStudyLength)
}

function amountText(value: number | null | undefined): string {
  if (value === null || value === undefined) return '—'
  return Number(value).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })
}

function statusTone(status: number): string {
  if (status === 9) return 'is-rejected'
  if (status === 3) return 'is-enlisted'
  if (status === 2) return 'is-audited'
  if (status === 1) return 'is-confirmed'
  return 'is-pending'
}

// ---------------------------------------------------------------------------
// 详情 + 附件
// ---------------------------------------------------------------------------
const detailDialog = ref<HTMLDialogElement | null>(null)
const previewDialog = ref<InstanceType<typeof FilePreviewDialog> | null>(null)
const detail = ref<EnlistRecordVO | null>(null)
const detailId = ref<number | null>(null)
const detailLoading = ref(false)
const detailError = ref<Error | null>(null)
const attachmentInput = ref<HTMLInputElement | null>(null)
const uploadingAttachments = ref(false)

function openDetail(row: { id: number }): void {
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
    detail.value = await fetchEnlistDetail(detailId.value)
  } catch (caught) {
    detailError.value = caught instanceof Error ? caught : new Error('应征详情加载失败')
  } finally {
    detailLoading.value = false
  }
}

function closeDetail(): void {
  detailDialog.value?.close()
  detailId.value = null
  detail.value = null
}

function openPreview(file: { name: string; url: string }): void {
  void previewDialog.value?.open(file)
}

function pickAttachments(): void {
  attachmentInput.value?.click()
}

async function onAttachmentsSelected(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const files = [...(input.files ?? [])]
  input.value = ''
  const record = detail.value
  if (!files.length || !record) return

  const remaining = MAX_ATTACHMENTS - (record.attachments?.length ?? 0)
  if (remaining <= 0) {
    toast.warning(`最多上传 ${MAX_ATTACHMENTS} 个附件`)
    return
  }
  if (files.length > remaining) {
    toast.warning(`最多上传 ${MAX_ATTACHMENTS} 个附件，已忽略多余文件`)
  }
  uploadingAttachments.value = true
  try {
    for (const file of files.slice(0, remaining)) {
      try {
        const uploaded = await uploadFile(file)
        const saved = await addEnlistAttachment(record.id, {
          name: uploaded.name,
          url: uploaded.url,
          size: uploaded.size,
        })
        record.attachments = [...(record.attachments ?? []), saved]
      } catch (caught) {
        if (caught instanceof Error) toast.error(`${file.name}：${caught.message}`)
      }
    }
  } finally {
    uploadingAttachments.value = false
  }
}

async function removeAttachment(file: EnlistAttachmentVO): Promise<void> {
  const record = detail.value
  if (!record) return
  const ok = await confirm.ask({
    title: '删除材料',
    message: `确定删除「${file.name}」吗？`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  await deleteEnlistAttachment(record.id, file.id)
  record.attachments = (record.attachments ?? []).filter((item) => item.id !== file.id)
  toast.success('材料已删除')
}

// ---------------------------------------------------------------------------
// 编辑
// ---------------------------------------------------------------------------
interface EditFormState {
  source: string
  branch: string
  batch: string
  nativePlace: string
  contactPhone: string
  motherPhone: string
  fatherPhone: string
  homeAddress: string
  enrollDate: string
  expectedGraduateDate: string
  educationLevel: string
  suspended: string
  enlistPlace: string
  noticeNo: string
  materialStatus: string
  schoolingYears: string
  enlistTime: string
  remark: string
  retireTime: string
  resumeTime: string
  graduateTime: string
  resumeYears: string
  resumeEducationLevel: string
  retireTuitionDue: string
  tuitionAidAmount: string
  tuitionReduceDetail: string
  tuitionReduceFormSent: string
  grantPaid: string
  grantAmount: string
  tuitionCompensated: string
  compensationAmount: string
  compensationDetail: string
  relationship: string
  cardHolderPhone: string
  contactPersonPhone: string
  studyDuration: string
  retireIdentity: string
  entranceExam: string
  retireCertNo: string
  grantLevel: string
  grantYear: string
  grantTerm: string
  fatherName: string
  fatherIdCard: string
  motherName: string
  motherIdCard: string
  preferentialTitle: string
  preferentialName: string
  cardHolder: string
  bankCardNo: string
  bankBranch: string
}

function emptyEditForm(): EditFormState {
  return {
    source: '1',
    branch: '',
    batch: '',
    nativePlace: '',
    contactPhone: '',
    motherPhone: '',
    fatherPhone: '',
    homeAddress: '',
    enrollDate: '',
    expectedGraduateDate: '',
    educationLevel: '',
    suspended: '',
    enlistPlace: '',
    noticeNo: '',
    materialStatus: '',
    schoolingYears: '',
    enlistTime: '',
    remark: '',
    retireTime: '',
    resumeTime: '',
    graduateTime: '',
    resumeYears: '',
    resumeEducationLevel: '',
    retireTuitionDue: '',
    tuitionAidAmount: '',
    tuitionReduceDetail: '',
    tuitionReduceFormSent: '',
    grantPaid: '',
    grantAmount: '',
    tuitionCompensated: '',
    compensationAmount: '',
    compensationDetail: '',
    relationship: '',
    cardHolderPhone: '',
    contactPersonPhone: '',
    studyDuration: '',
    retireIdentity: '',
    entranceExam: '',
    retireCertNo: '',
    grantLevel: '',
    grantYear: '',
    grantTerm: '',
    fatherName: '',
    fatherIdCard: '',
    motherName: '',
    motherIdCard: '',
    preferentialTitle: '',
    preferentialName: '',
    cardHolder: '',
    bankCardNo: '',
    bankBranch: '',
  }
}

const editDialog = ref<HTMLDialogElement | null>(null)
const editId = ref<number | null>(null)
const editSaving = ref(false)
const editError = ref('')
const editForm = reactive<EditFormState>(emptyEditForm())

function dateValue(value: string | null | undefined): string {
  return value ? value.slice(0, 10) : ''
}

function numberValue(value: number | null | undefined): string {
  return value === null || value === undefined ? '' : String(value)
}

function openEdit(row: EnlistRecordVO): void {
  editId.value = row.id
  Object.assign(editForm, {
    source: String(row.source ?? 1),
    branch: String(row.branch ?? ''),
    batch: row.batch ?? '',
    nativePlace: row.nativePlace ?? '',
    contactPhone: row.contactPhone ?? '',
    motherPhone: row.motherPhone ?? '',
    fatherPhone: row.fatherPhone ?? '',
    homeAddress: row.homeAddress ?? '',
    enrollDate: dateValue(row.enrollDate),
    expectedGraduateDate: dateValue(row.expectedGraduateDate),
    educationLevel: row.educationLevel ?? '',
    suspended: numberValue(row.suspended),
    enlistPlace: row.enlistPlace ?? '',
    noticeNo: row.noticeNo ?? '',
    materialStatus: row.materialStatus ?? '',
    schoolingYears: row.schoolingYears ?? '',
    enlistTime: dateValue(row.enlistTime),
    remark: row.remark ?? '',
    retireTime: dateValue(row.retireTime),
    resumeTime: dateValue(row.resumeTime),
    graduateTime: dateValue(row.graduateTime),
    resumeYears: row.resumeYears ?? '',
    resumeEducationLevel: row.resumeEducationLevel ?? '',
    retireTuitionDue: numberValue(row.retireTuitionDue),
    tuitionAidAmount: numberValue(row.tuitionAidAmount),
    tuitionReduceDetail: row.tuitionReduceDetail ?? '',
    tuitionReduceFormSent: numberValue(row.tuitionReduceFormSent),
    grantPaid: numberValue(row.grantPaid),
    grantAmount: numberValue(row.grantAmount),
    tuitionCompensated: numberValue(row.tuitionCompensated),
    compensationAmount: numberValue(row.compensationAmount),
    compensationDetail: row.compensationDetail ?? '',
    relationship: row.relationship ?? '',
    cardHolderPhone: row.cardHolderPhone ?? '',
    contactPersonPhone: row.contactPersonPhone ?? '',
    studyDuration: row.studyDuration ?? '',
    retireIdentity: row.retireIdentity ?? '',
    entranceExam: row.entranceExam ?? '',
    retireCertNo: row.retireCertNo ?? '',
    grantLevel: row.grantLevel ?? '',
    grantYear: row.grantYear ?? '',
    grantTerm: row.grantTerm ?? '',
    fatherName: row.fatherName ?? '',
    fatherIdCard: row.fatherIdCard ?? '',
    motherName: row.motherName ?? '',
    motherIdCard: row.motherIdCard ?? '',
    preferentialTitle: row.preferentialTitle ?? '',
    preferentialName: row.preferentialName ?? '',
    cardHolder: row.cardHolder ?? '',
    bankCardNo: row.bankCardNo ?? '',
    bankBranch: row.bankBranch ?? '',
  } satisfies EditFormState)
  editError.value = ''
  editDialog.value?.showModal()
}

function closeEdit(): void {
  editDialog.value?.close()
}

function blankToNull(value: string): string | null {
  const trimmed = value.trim()
  return trimmed ? trimmed : null
}

function yesNoToNumber(value: string): number | null {
  return value === '' ? null : Number(value)
}

function amountToNumber(value: string, label: string): number | null {
  const trimmed = value.trim()
  if (!trimmed) return null
  const amount = Number(trimmed)
  if (!Number.isFinite(amount) || amount < 0) {
    throw new Error(`${label}必须是非负数字`)
  }
  return amount
}

async function submitEdit(): Promise<void> {
  editError.value = ''
  if (!editForm.branch) {
    editError.value = '请选择军种'
    return
  }
  editSaving.value = true
  try {
    const payload: EnlistEditForm = {
      source: Number(editForm.source),
      branch: Number(editForm.branch),
      batch: blankToNull(editForm.batch),
      nativePlace: blankToNull(editForm.nativePlace),
      contactPhone: blankToNull(editForm.contactPhone),
      motherPhone: blankToNull(editForm.motherPhone),
      fatherPhone: blankToNull(editForm.fatherPhone),
      homeAddress: blankToNull(editForm.homeAddress),
      enrollDate: blankToNull(editForm.enrollDate),
      expectedGraduateDate: blankToNull(editForm.expectedGraduateDate),
      educationLevel: blankToNull(editForm.educationLevel),
      suspended: yesNoToNumber(editForm.suspended),
      enlistPlace: blankToNull(editForm.enlistPlace),
      noticeNo: blankToNull(editForm.noticeNo),
      materialStatus: blankToNull(editForm.materialStatus),
      schoolingYears: blankToNull(editForm.schoolingYears),
      enlistTime: blankToNull(editForm.enlistTime),
      remark: blankToNull(editForm.remark),
      retireTime: blankToNull(editForm.retireTime),
      resumeTime: blankToNull(editForm.resumeTime),
      graduateTime: blankToNull(editForm.graduateTime),
      resumeYears: blankToNull(editForm.resumeYears),
      resumeEducationLevel: blankToNull(editForm.resumeEducationLevel),
      retireTuitionDue: amountToNumber(editForm.retireTuitionDue, '退役复学应缴学费'),
      tuitionAidAmount: amountToNumber(editForm.tuitionAidAmount, '学费资助金额'),
      tuitionReduceDetail: blankToNull(editForm.tuitionReduceDetail),
      tuitionReduceFormSent: yesNoToNumber(editForm.tuitionReduceFormSent),
      grantPaid: yesNoToNumber(editForm.grantPaid),
      grantAmount: amountToNumber(editForm.grantAmount, '助学金金额'),
      tuitionCompensated: yesNoToNumber(editForm.tuitionCompensated),
      compensationAmount: amountToNumber(editForm.compensationAmount, '学费补偿金额'),
      compensationDetail: blankToNull(editForm.compensationDetail),
      relationship: blankToNull(editForm.relationship),
      cardHolderPhone: blankToNull(editForm.cardHolderPhone),
      contactPersonPhone: blankToNull(editForm.contactPersonPhone),
      studyDuration: blankToNull(editForm.studyDuration),
      retireIdentity: blankToNull(editForm.retireIdentity),
      entranceExam: blankToNull(editForm.entranceExam),
      retireCertNo: blankToNull(editForm.retireCertNo),
      grantLevel: blankToNull(editForm.grantLevel),
      grantYear: blankToNull(editForm.grantYear),
      grantTerm: blankToNull(editForm.grantTerm),
      fatherName: blankToNull(editForm.fatherName),
      fatherIdCard: blankToNull(editForm.fatherIdCard),
      motherName: blankToNull(editForm.motherName),
      motherIdCard: blankToNull(editForm.motherIdCard),
      preferentialTitle: blankToNull(editForm.preferentialTitle),
      preferentialName: blankToNull(editForm.preferentialName),
      cardHolder: blankToNull(editForm.cardHolder),
      bankCardNo: blankToNull(editForm.bankCardNo),
      bankBranch: blankToNull(editForm.bankBranch),
    }
    if (editId.value === null) return
    await updateEnlistRecord(editId.value, payload)
    toast.success('征兵信息已保存')
    closeEdit()
    await loadList()
    if (detailId.value === editId.value) await loadDetail()
  } catch (caught) {
    editError.value = caught instanceof Error ? caught.message : '保存失败'
  } finally {
    editSaving.value = false
  }
}

// ---------------------------------------------------------------------------
// 状态流转
// ---------------------------------------------------------------------------
const actionDialog = ref<HTMLDialogElement | null>(null)
const actionKind = ref<ActionKind>('confirm')
const actionTarget = ref<EnlistRecordVO | null>(null)
const actionOpinion = ref('')
const actionError = ref('')
const actionSaving = ref(false)

const actionMeta = computed(() => {
  if (actionKind.value === 'confirm') {
    return {
      title: '初审应征登记',
      desc: '初审通过后进入终审环节；可填写意见。',
      confirmText: '初审通过',
      tone: 'primary' as const,
      needsText: false,
    }
  }
  if (actionKind.value === 'audit') {
    return {
      title: '终审应征登记',
      desc: '终审通过后将通知学生；可填写意见。',
      confirmText: '终审通过',
      tone: 'primary' as const,
      needsText: false,
    }
  }
  if (actionKind.value === 'reject') {
    return {
      title: '驳回应征登记',
      desc: '驳回为终态，请写明原因并确认通知学生。',
      confirmText: '确认驳回',
      tone: 'danger' as const,
      needsText: true,
    }
  }
  return {
    title: '标记已入伍',
    desc: '标记后状态变为「已入伍」并通知学生。',
    confirmText: '标记入伍',
    tone: 'primary' as const,
    needsText: false,
  }
})

function openAction(kind: ActionKind, row: EnlistRecordVO): void {
  actionKind.value = kind
  actionTarget.value = row
  actionOpinion.value = ''
  actionError.value = ''
  actionDialog.value?.showModal()
}

function closeAction(): void {
  actionDialog.value?.close()
}

async function submitAction(): Promise<void> {
  const target = actionTarget.value
  if (!target) return
  actionError.value = ''
  if (actionKind.value === 'reject' && !actionOpinion.value.trim()) {
    actionError.value = '请填写驳回原因'
    return
  }
  actionSaving.value = true
  try {
    if (actionKind.value === 'confirm') {
      await confirmEnlist(target.id, actionOpinion.value)
      toast.success('初审已通过')
    } else if (actionKind.value === 'audit') {
      await auditEnlist(target.id, actionOpinion.value)
      toast.success('终审已通过')
    } else if (actionKind.value === 'reject') {
      await rejectEnlist(target.id, actionOpinion.value)
      toast.success('登记已驳回')
    } else {
      await completeEnlist(target.id)
      toast.success('已标记入伍')
    }
    closeAction()
    await loadList()
    if (detailId.value === target.id) await loadDetail()
  } catch (caught) {
    actionError.value = caught instanceof Error ? caught.message : '操作失败'
  } finally {
    actionSaving.value = false
  }
}

// ---------------------------------------------------------------------------
// 导入 / 导出
// ---------------------------------------------------------------------------
const importDialog = ref<HTMLDialogElement | null>(null)
const importInput = ref<HTMLInputElement | null>(null)
const importForm = reactive({
  kind: 'roster' as TabKey,
  source: 1,
  applyYear: CURRENT_YEAR,
  file: null as File | null,
  fileName: '',
})
const importing = ref(false)
const importError = ref('')
const importReport = ref<EnlistImportResult | null>(null)
const lastImport = ref<EnlistImportResult | null>(null)

function openImport(): void {
  importForm.kind = tab.value
  importForm.source = filters.source ?? 1
  importForm.applyYear = filters.applyYear.trim() || CURRENT_YEAR
  importForm.file = null
  importForm.fileName = ''
  importError.value = ''
  importReport.value = null
  importDialog.value?.showModal()
}

function closeImport(): void {
  importDialog.value?.close()
  if (importReport.value) lastImport.value = importReport.value
}

function pickImportFile(): void {
  importInput.value?.click()
}

function onImportFileSelected(event: Event): void {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0] ?? null
  input.value = ''
  if (!file) return
  if (!/\.xlsx?$/i.test(file.name)) {
    importError.value = '请选择 .xlsx 或 .xls 文件'
    return
  }
  importForm.file = file
  importForm.fileName = file.name
  importError.value = ''
}

function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  URL.revokeObjectURL(url)
}

async function downloadTemplate(kind: TabKey): Promise<void> {
  try {
    const blob =
      kind === 'roster'
        ? await downloadEnlistRosterTemplate()
        : await downloadEnlistTuitionTemplate()
    saveBlob(blob, kind === 'roster' ? '征兵花名册导入模板.xlsx' : '学费资助汇总导入模板.xlsx')
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '模板下载失败')
  }
}

async function submitImport(): Promise<void> {
  importError.value = ''
  if (!importForm.file) {
    importError.value = '请选择要导入的 Excel 文件'
    return
  }
  if (!/^\d{4}$/.test(importForm.applyYear.trim())) {
    importError.value = '请填写 4 位入伍年份，如 2026'
    return
  }
  importing.value = true
  try {
    const result =
      importForm.kind === 'roster'
        ? await importEnlistRoster(
            importForm.file,
            importForm.source,
            importForm.applyYear.trim(),
          )
        : await importEnlistTuition(
            importForm.file,
            importForm.source,
            importForm.applyYear.trim(),
          )
    importReport.value = result
    toast.success(`导入完成：成功 ${result.success} 条，失败 ${result.fail} 条`)
    tab.value = importForm.kind
    await loadList()
  } catch (caught) {
    importError.value = caught instanceof Error ? caught.message : '导入失败'
  } finally {
    importing.value = false
  }
}

async function downloadCurrentTemplate(): Promise<void> {
  await downloadTemplate(tab.value)
}

const exporting = ref(false)

async function exportCurrent(): Promise<void> {
  exporting.value = true
  try {
    const query = queryParams(false)
    const blob =
      tab.value === 'roster'
        ? await exportEnlistRoster(query)
        : await exportEnlistTuition(query)
    const year = filters.applyYear.trim() || '全部'
    const name = tab.value === 'roster'
      ? `征兵花名册_${year}.xlsx`
      : `退役复学汇总表_${year}.xlsx`
    saveBlob(blob, name)
    toast.success('导出完成')
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '导出失败')
  } finally {
    exporting.value = false
  }
}

const exportingFamily = ref(false)

async function exportFamily(): Promise<void> {
  exportingFamily.value = true
  try {
    const blob = await exportEnlistFamily(queryParams(false))
    const year = filters.applyYear.trim() || '全部'
    saveBlob(blob, `信息采集表_${year}.xlsx`)
    toast.success('导出完成')
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '导出失败')
  } finally {
    exportingFamily.value = false
  }
}

function dismissImport(): void {
  lastImport.value = null
}

function rowActions(row: EnlistRecordVO): Array<{ kind: ActionKind; label: string }> {
  const actions: Array<{ kind: ActionKind; label: string }> = []
  if (row.status === 0 && canConfirm.value) actions.push({ kind: 'confirm', label: '初审' })
  if (row.status === 1 && canAudit.value) actions.push({ kind: 'audit', label: '终审' })
  if ((row.status === 0 || row.status === 1) && canReject.value) {
    actions.push({ kind: 'reject', label: '驳回' })
  }
  if (row.status === 2 && canComplete.value) actions.push({ kind: 'complete', label: '标记入伍' })
  return actions
}

onMounted(() => {
  void loadFilterOptions()
  void loadList()
})
</script>

<template>
  <div class="crud-page enlist-page">
    <StudentAffairsHeader current="enlist"
      title="征兵管理"
      description="维护入伍花名册与学费资助汇总，支持 Excel 导入导出；学生仅能查看本人记录并上传材料。"
    >
      <template #actions>
        <AppButton v-if="canImport" variant="primary" icon="plus" @click="openImport">导入</AppButton>
        <AppActionMenu label="更多操作">
          <AppButton v-if="canImport" @click="downloadCurrentTemplate">下载模板</AppButton>
          <AppButton v-if="canExport" :loading="exportingFamily" @click="exportFamily">导出信息采集表</AppButton>
          <AppButton v-if="canExport" :loading="exporting" @click="exportCurrent">导出当前页签</AppButton>
          <AppButton @click="router.push('/enlist-admin/political')">政审统计</AppButton>
        </AppActionMenu>
      </template>
    </StudentAffairsHeader>

    <section v-if="lastImport" class="enlist-import-banner" aria-live="polite">
      <div>
        <strong>最近一次导入</strong>
        <span>
          共 {{ lastImport.total }} 条，成功 {{ lastImport.success }} 条，失败 {{ lastImport.fail }} 条
        </span>
      </div>
      <button type="button" aria-label="关闭导入结果" @click="dismissImport">×</button>
      <ul v-if="lastImport.errors.length">
        <li v-for="item in lastImport.errors.slice(0, 8)" :key="`${item.sheetName ?? ''}-${item.rowNum}-${item.studentNo}-${item.idCard}`">
          <template v-if="item.sheetName">{{ item.sheetName }} </template>第 {{ item.rowNum }} 行
          <template v-if="item.studentNo"> · 学号 {{ item.studentNo }}</template>
          <template v-else-if="item.idCard"> · 身份证 {{ item.idCard }}</template>
          ：{{ item.reason }}
        </li>
      </ul>
    </section>

    <nav class="enlist-tabs" aria-label="征兵视图">
      <button
        type="button"
        class="enlist-tabs__btn"
        :class="{ 'is-active': tab === 'roster' }"
        :aria-current="tab === 'roster' ? 'page' : undefined"
        @click="changeTab('roster')"
      >花名册</button>
      <button
        type="button"
        class="enlist-tabs__btn"
        :class="{ 'is-active': tab === 'tuition' }"
        :aria-current="tab === 'tuition' ? 'page' : undefined"
        @click="changeTab('tuition')"
      >学费资助汇总</button>
    </nav>

    <AppCard divided>
      <template #title>{{ tab === 'roster' ? '入伍花名册' : '学费资助汇总' }}</template>
      <template #description>{{ loading ? '正在加载…' : `共 ${total} 条记录` }}</template>

      <form class="crud-toolbar" role="search" @submit.prevent="search">
        <AppInput v-model="filters.applyYear" class="crud-toolbar__field" label="入伍年份" placeholder="如 2026" :maxlength="4" />
        <label class="crud-field crud-toolbar__field">
          <span>来源</span>
          <select v-model.number="filters.source" @change="search">
            <option :value="null">全部来源</option>
            <option v-for="item in SOURCE_OPTIONS" :key="item.value" :value="item.value">{{ item.label }}</option>
          </select>
        </label>
        <AppInput v-model="filters.batch" class="crud-toolbar__field" label="批次" placeholder="如 2026年秋季" />
        <label class="crud-field crud-toolbar__field">
          <span>军种</span>
          <select v-model.number="filters.branch" @change="search">
            <option :value="null">全部军种</option>
            <option v-for="item in BRANCH_OPTIONS" :key="item.value" :value="item.value">{{ item.label }}</option>
          </select>
        </label>
        <label class="crud-field crud-toolbar__field">
          <span>状态</span>
          <select v-model.number="filters.status" @change="search">
            <option :value="null">全部状态</option>
            <option v-for="item in STATUS_OPTIONS" :key="item.value" :value="item.value">{{ item.label }}</option>
          </select>
        </label>
        <AppInput v-model="filters.keyword" class="crud-toolbar__field" label="搜索" type="search" placeholder="姓名 / 学号" />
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
          <select v-model="filterClassId" @change="search">
            <option value="">全部班级</option>
            <option v-for="item in classOptions" :key="item.id" :value="String(item.id)">
              {{ item.className }}<template v-if="item.collegeName">（{{ item.collegeName }}）</template>
            </option>
          </select>
        </label>
        <div class="crud-toolbar__actions">
          <AppButton type="submit">查询</AppButton>
          <AppButton variant="ghost" @click="resetFilters">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="loading && !rows.length" :lines="6" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="征兵记录加载失败" @retry="loadList" />
      <AppEmptyState
        v-else-if="!rows.length"
        compact
        icon="enlist"
        title="暂无征兵记录"
        :description="canImport ? '可点击右上角「导入」上传花名册或学费资助汇总。' : '当前筛选下没有数据。'"
      />

      <div v-else-if="tab === 'roster'" class="crud-table-wrap">
        <table class="crud-table enlist-table">
          <thead>
            <tr>
              <th>序号</th>
              <th>批次</th>
              <th>所在学院</th>
              <th>班级（全称）</th>
              <th>学号</th>
              <th>姓名</th>
              <th>性别</th>
              <th>身份证号</th>
              <th>籍贯（县级市）</th>
              <th>本人电话</th>
              <th>母亲号码</th>
              <th>父亲电话</th>
              <th>家庭详细地址</th>
              <th>入学时间</th>
              <th>拟毕业时间</th>
              <th>学历层次</th>
              <th>是否休学</th>
              <th>应征地（县级市）</th>
              <th>兵种</th>
              <th>通知书编号</th>
              <th>材料收缴</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(row, index) in rows" :key="row.id">
              <td>{{ seq(index) }}</td>
              <td>{{ row.batch || '—' }}</td>
              <td>{{ row.collegeName || '—' }}</td>
              <td>{{ row.className || '—' }}</td>
              <td>{{ row.studentNo || '—' }}</td>
              <td><strong>{{ row.studentName || '—' }}</strong></td>
              <td>{{ row.genderText || '—' }}</td>
              <td>{{ row.idCard || '—' }}</td>
              <td>{{ nativePlaceOf(row) }}</td>
              <td>{{ phoneOf(row) }}</td>
              <td>{{ row.motherPhone || '—' }}</td>
              <td>{{ row.fatherPhone || '—' }}</td>
              <td class="enlist-cell-wide">{{ homeAddressOf(row) }}</td>
              <td>{{ enrollDateOf(row) }}</td>
              <td>{{ formatDate(row.expectedGraduateDate) }}</td>
              <td>{{ educationLevelOf(row) }}</td>
              <td>{{ row.suspendedText || '—' }}</td>
              <td>{{ row.enlistPlace || '—' }}</td>
              <td>{{ row.branchText || '—' }}</td>
              <td>{{ row.noticeNo || '—' }}</td>
              <td>{{ row.materialStatus || '—' }}</td>
              <td>
                <span class="enlist-status" :class="statusTone(row.status)">
                  {{ row.statusText || '未知' }}
                </span>
              </td>
              <td>
                <div class="crud-row-actions">
                  <AppButton size="s" @click="openDetail(row)">详情</AppButton>
                  <AppButton v-if="canEdit" size="s" @click="openEdit(row)">编辑</AppButton>
                  <AppButton
                    v-for="action in rowActions(row)"
                    :key="action.kind"
                    size="s"
                    :variant="action.kind === 'reject' ? 'ghost' : 'secondary'"
                    @click="openAction(action.kind, row)"
                  >{{ action.label }}</AppButton>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <div v-else class="crud-table-wrap">
        <table class="crud-table enlist-table">
          <thead>
            <tr>
              <th>序号</th>
              <th>姓名</th>
              <th>性别</th>
              <th>身份证号码</th>
              <th>学制</th>
              <th>学院</th>
              <th>专业（全称）</th>
              <th>班级（全称）</th>
              <th>入学时间</th>
              <th>入伍时间</th>
              <th>退役时间</th>
              <th>复学时间</th>
              <th>毕业时间</th>
              <th>复学就读年限</th>
              <th>复学就读学历层次</th>
              <th>退役复学应缴学费</th>
              <th>学费资助金额</th>
              <th>减免明细</th>
              <th>持卡人姓名</th>
              <th>银行卡号</th>
              <th>开户行</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(row, index) in rows" :key="row.id">
              <td>{{ seq(index) }}</td>
              <td><strong>{{ row.studentName || '—' }}</strong></td>
              <td>{{ row.genderText || '—' }}</td>
              <td>{{ row.idCard || '—' }}</td>
              <td>{{ schoolingYearsOf(row) }}</td>
              <td>{{ row.collegeName || '—' }}</td>
              <td>{{ row.majorName || '—' }}</td>
              <td>{{ row.className || '—' }}</td>
              <td>{{ enrollDateOf(row) }}</td>
              <td>{{ row.enlistTime ? formatDate(row.enlistTime) : '—' }}</td>
              <td>{{ formatDate(row.retireTime) }}</td>
              <td>{{ formatDate(row.resumeTime) }}</td>
              <td>{{ formatDate(row.graduateTime) }}</td>
              <td>{{ row.resumeYears || '—' }}</td>
              <td>{{ row.resumeEducationLevel || '—' }}</td>
              <td>{{ row.retireTuitionDue === null ? '—' : amountText(row.retireTuitionDue) }}</td>
              <td>{{ row.tuitionAidAmount === null ? '—' : amountText(row.tuitionAidAmount) }}</td>
              <td class="enlist-cell-wide">{{ row.tuitionReduceDetail || '—' }}</td>
              <td>{{ row.cardHolder || '—' }}</td>
              <td>{{ row.bankCardNo || '—' }}</td>
              <td class="enlist-cell-wide">{{ row.bankBranch || '—' }}</td>
              <td>
                <span class="enlist-status" :class="statusTone(row.status)">
                  {{ row.statusText || '未知' }}
                </span>
              </td>
              <td>
                <div class="crud-row-actions">
                  <AppButton size="s" @click="openDetail(row)">详情</AppButton>
                  <AppButton v-if="canEdit" size="s" @click="openEdit(row)">编辑</AppButton>
                  <AppButton
                    v-for="action in rowActions(row)"
                    :key="action.kind"
                    size="s"
                    :variant="action.kind === 'reject' ? 'ghost' : 'secondary'"
                    @click="openAction(action.kind, row)"
                  >{{ action.label }}</AppButton>
                </div>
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

    <!-- 详情 -->
    <dialog ref="detailDialog" class="crud-dialog enlist-detail" aria-labelledby="enlist-detail-title">
      <article class="crud-dialog__body">
        <header class="crud-dialog__header">
          <div>
            <h2 id="enlist-detail-title" class="crud-dialog__title">
              {{ detail ? `${detail.studentName || '学生'} · ${detail.applyYear} 年应征` : '应征详情' }}
            </h2>
            <p v-if="detail" class="crud-dialog__desc">
              {{ detail.sourceText || '—' }} · {{ detail.branchText || '—' }} · {{ detail.statusText || '—' }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeDetail">×</button>
        </header>

        <AppSkeleton v-if="detailLoading && !detail" :lines="6" height="2.5rem" />
        <AppErrorState v-else-if="detailError" :error="detailError" title="详情加载失败" @retry="loadDetail" />

        <template v-else-if="detail">
          <div class="enlist-summary">
            <p><span>学号</span><strong>{{ detail.studentNo || '—' }}</strong></p>
            <p><span>姓名</span><strong>{{ detail.studentName || '—' }}</strong></p>
            <p><span>学院</span><strong>{{ detail.collegeName || '—' }}</strong></p>
            <p><span>专业</span><strong>{{ detail.majorName || '—' }}</strong></p>
            <p><span>班级</span><strong>{{ detail.className || '—' }}</strong></p>
            <p>
              <span>状态</span>
              <strong class="enlist-status" :class="statusTone(detail.status)">{{ detail.statusText || '未知' }}</strong>
            </p>
          </div>

          <section class="enlist-section">
            <h3>应征信息</h3>
            <dl class="enlist-info">
              <div><dt>入伍来源</dt><dd>{{ detail.sourceText || '—' }}</dd></div>
              <div><dt>军种</dt><dd>{{ detail.branchText || '—' }}</dd></div>
              <div><dt>批次</dt><dd>{{ detail.batch || '—' }}</dd></div>
              <div><dt>入伍时间</dt><dd>{{ detail.enlistTime ? formatDate(detail.enlistTime) : '—' }}</dd></div>
              <div><dt>通知书编号</dt><dd>{{ detail.noticeNo || '—' }}</dd></div>
              <div><dt>材料收缴</dt><dd>{{ detail.materialStatus || '—' }}</dd></div>
              <div><dt>应征地</dt><dd>{{ detail.enlistPlace || '—' }}</dd></div>
              <div><dt>是否休学</dt><dd>{{ detail.suspendedText || '未登记' }}</dd></div>
              <div><dt>联系电话</dt><dd>{{ phoneOf(detail) }}</dd></div>
              <div class="enlist-info__wide"><dt>备注</dt><dd>{{ detail.remark || '—' }}</dd></div>
            </dl>
          </section>

          <section class="enlist-section">
            <h3>花名册信息</h3>
            <dl class="enlist-info">
              <div><dt>性别</dt><dd>{{ detail.genderText || '—' }}</dd></div>
              <div><dt>身份证号</dt><dd>{{ detail.idCard || '—' }}</dd></div>
              <div><dt>籍贯</dt><dd>{{ nativePlaceOf(detail) }}</dd></div>
              <div><dt>本人电话</dt><dd>{{ phoneOf(detail) }}</dd></div>
              <div><dt>母亲号码</dt><dd>{{ detail.motherPhone || '—' }}</dd></div>
              <div><dt>父亲电话</dt><dd>{{ detail.fatherPhone || '—' }}</dd></div>
              <div class="enlist-info__wide"><dt>家庭详细地址</dt><dd>{{ homeAddressOf(detail) }}</dd></div>
              <div><dt>入学时间</dt><dd>{{ enrollDateOf(detail) }}</dd></div>
              <div><dt>拟毕业时间</dt><dd>{{ formatDate(detail.expectedGraduateDate) }}</dd></div>
              <div><dt>学历层次</dt><dd>{{ educationLevelOf(detail) }}</dd></div>
              <div><dt>学制</dt><dd>{{ schoolingYearsOf(detail) }}</dd></div>
            </dl>
          </section>

          <section class="enlist-section">
            <h3>学费资助与发放</h3>
            <dl class="enlist-info">
              <div><dt>退役时间</dt><dd>{{ formatDate(detail.retireTime) }}</dd></div>
              <div><dt>复学时间</dt><dd>{{ formatDate(detail.resumeTime) }}</dd></div>
              <div><dt>毕业时间</dt><dd>{{ formatDate(detail.graduateTime) }}</dd></div>
              <div><dt>复学就读年限</dt><dd>{{ detail.resumeYears || '—' }}</dd></div>
              <div><dt>复学就读学历层次</dt><dd>{{ detail.resumeEducationLevel || '—' }}</dd></div>
              <div><dt>退役复学应缴学费</dt><dd>{{ detail.retireTuitionDue === null ? '—' : `¥ ${amountText(detail.retireTuitionDue)}` }}</dd></div>
              <div><dt>学费资助金额</dt><dd>{{ detail.tuitionAidAmount === null ? '—' : `¥ ${amountText(detail.tuitionAidAmount)}` }}</dd></div>
              <div><dt>学费减免表格</dt><dd>{{ detail.tuitionReduceFormSentText || '未登记' }}</dd></div>
              <div><dt>助学金是否发放</dt><dd>{{ detail.grantPaidText || '未登记' }}</dd></div>
              <div><dt>助学金金额</dt><dd>{{ detail.grantAmount === null ? '—' : `¥ ${amountText(detail.grantAmount)}` }}</dd></div>
              <div><dt>学费是否补偿</dt><dd>{{ detail.tuitionCompensatedText || '未登记' }}</dd></div>
              <div><dt>学费补偿金额</dt><dd>{{ detail.compensationAmount === null ? '—' : `¥ ${amountText(detail.compensationAmount)}` }}</dd></div>
              <div><dt>与学生关系</dt><dd>{{ detail.relationship || '—' }}</dd></div>
              <div><dt>持卡人手机号</dt><dd>{{ detail.cardHolderPhone || '—' }}</dd></div>
              <div><dt>联系人手机号</dt><dd>{{ detail.contactPersonPhone || '—' }}</dd></div>
              <div><dt>助学金档次</dt><dd>{{ detail.grantLevel || '—' }}</dd></div>
              <div><dt>助学金学年</dt><dd>{{ detail.grantYear || '—' }}</dd></div>
              <div><dt>助学金学期</dt><dd>{{ detail.grantTerm || '—' }}</dd></div>
              <div><dt>在校就读时间</dt><dd>{{ detail.studyDuration || '—' }}</dd></div>
              <div><dt>退役身份</dt><dd>{{ detail.retireIdentity || '—' }}</dd></div>
              <div><dt>参加何种考试考入本校</dt><dd>{{ detail.entranceExam || '—' }}</dd></div>
              <div><dt>退役证书编号</dt><dd>{{ detail.retireCertNo || '—' }}</dd></div>
              <div class="enlist-info__wide"><dt>减免明细</dt><dd>{{ detail.tuitionReduceDetail || '—' }}</dd></div>
              <div class="enlist-info__wide"><dt>补偿明细</dt><dd>{{ detail.compensationDetail || '—' }}</dd></div>
              <div><dt>持卡人</dt><dd>{{ detail.cardHolder || '—' }}</dd></div>
              <div><dt>银行卡号</dt><dd>{{ detail.bankCardNo || '—' }}</dd></div>
              <div class="enlist-info__wide"><dt>开户行</dt><dd>{{ detail.bankBranch || '—' }}</dd></div>
            </dl>
          </section>

          <section class="enlist-section">
            <h3>家庭信息与优待金</h3>
            <dl class="enlist-info">
              <div><dt>父亲姓名</dt><dd>{{ detail.fatherName || '—' }}</dd></div>
              <div><dt>父亲身份证号</dt><dd>{{ detail.fatherIdCard || '—' }}</dd></div>
              <div><dt>母亲姓名</dt><dd>{{ detail.motherName || '—' }}</dd></div>
              <div><dt>母亲身份证号</dt><dd>{{ detail.motherIdCard || '—' }}</dd></div>
              <div><dt>优待金称谓</dt><dd>{{ detail.preferentialTitle || '—' }}</dd></div>
              <div><dt>优待金姓名</dt><dd>{{ detail.preferentialName || '—' }}</dd></div>
            </dl>
          </section>

          <section class="enlist-section">
            <h3>审核记录</h3>
            <dl class="enlist-info">
              <div><dt>初审人</dt><dd>{{ detail.confirmByName || '—' }}</dd></div>
              <div><dt>初审时间</dt><dd>{{ formatDateTime(detail.confirmTime) }}</dd></div>
              <div class="enlist-info__wide"><dt>初审意见</dt><dd>{{ detail.confirmOpinion || '—' }}</dd></div>
              <div><dt>终审人</dt><dd>{{ detail.auditByName || '—' }}</dd></div>
              <div><dt>终审时间</dt><dd>{{ formatDateTime(detail.auditTime) }}</dd></div>
              <div class="enlist-info__wide"><dt>终审意见</dt><dd>{{ detail.auditOpinion || '—' }}</dd></div>
              <div class="enlist-info__wide"><dt>驳回原因</dt><dd>{{ detail.rejectReason || '—' }}</dd></div>
            </dl>
          </section>

          <section class="enlist-section">
            <div class="enlist-section__head">
              <h3>材料附件（{{ detail.attachments?.length ?? 0 }}）</h3>
              <AppButton
                v-if="canEdit"
                size="s"
                icon="plus"
                :loading="uploadingAttachments"
                :disabled="(detail.attachments?.length ?? 0) >= MAX_ATTACHMENTS"
                @click="pickAttachments"
              >上传材料</AppButton>
            </div>
            <ul v-if="detail.attachments?.length" class="enlist-attachments">
              <li v-for="file in detail.attachments" :key="file.id" class="enlist-attachment">
                <a
                  v-if="isImageFile(file)"
                  class="enlist-attachment__thumb"
                  :href="previewUrl(file)"
                  target="_blank"
                  rel="noopener"
                  :aria-label="`打开图片 ${file.name}`"
                >
                  <img :src="file.url" :alt="file.name" loading="lazy" />
                </a>
                <span v-else class="enlist-attachment__icon" aria-hidden="true">{{ fileExt(file.name) }}</span>
                <div class="enlist-attachment__info">
                  <strong :title="file.name">{{ file.name }}</strong>
                  <small>{{ formatFileSize(file.size) }}</small>
                </div>
                <div class="enlist-attachment__actions">
                  <button type="button" class="enlist-attachment__link" @click="openPreview(file)">预览</button>
                  <a class="enlist-attachment__link" :href="downloadUrl(file)" :download="file.name">下载</a>
                  <button v-if="canEdit" type="button" class="enlist-attachment__link is-danger"
                    @click="removeAttachment(file)">删除</button>
                </div>
              </li>
            </ul>
            <p v-else class="enlist-muted">暂无材料附件。</p>
            <input
              ref="attachmentInput"
              class="visually-hidden"
              type="file"
              :accept="ATTACHMENT_ACCEPT"
              multiple
              @change="onAttachmentsSelected"
            />
          </section>
        </template>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeDetail">关闭</AppButton>
          <template v-if="detail">
            <AppButton v-if="canEdit" @click="openEdit(detail)">编辑</AppButton>
            <AppButton
              v-for="action in rowActions(detail)"
              :key="action.kind"
              :variant="action.kind === 'reject' ? 'ghost' : 'primary'"
              @click="openAction(action.kind, detail)"
            >{{ action.label }}</AppButton>
          </template>
        </footer>
      </article>
    </dialog>

    <!-- 编辑 -->
    <dialog ref="editDialog" class="crud-dialog enlist-edit" aria-labelledby="enlist-edit-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitEdit">
        <header class="crud-dialog__header">
          <div>
            <h2 id="enlist-edit-title" class="crud-dialog__title">编辑征兵信息</h2>
            <p class="crud-dialog__desc">全量保存：清空字段会同时清空库中值，请谨慎操作。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeEdit">×</button>
        </header>

        <div class="crud-form enlist-form">
          <section class="enlist-form-section">
            <h3>应征信息</h3>
            <div class="enlist-form-grid">
              <label class="crud-field">
                <span>入伍来源 <b aria-hidden="true">*</b></span>
                <select v-model="editForm.source">
                  <option v-for="item in SOURCE_OPTIONS" :key="item.value" :value="String(item.value)">
                    {{ item.label }}
                  </option>
                </select>
              </label>
              <label class="crud-field">
                <span>军种 <b aria-hidden="true">*</b></span>
                <select v-model="editForm.branch">
                  <option value="">请选择</option>
                  <option v-for="item in BRANCH_OPTIONS" :key="item.value" :value="String(item.value)">
                    {{ item.label }}
                  </option>
                </select>
              </label>
              <label class="crud-field">
                <span>批次</span>
                <input v-model="editForm.batch" maxlength="50" placeholder="如 2026年秋季" />
              </label>
              <label class="crud-field">
                <span>入伍时间</span>
                <input v-model="editForm.enlistTime" type="date" />
              </label>
              <label class="crud-field">
                <span>通知书编号</span>
                <input v-model="editForm.noticeNo" maxlength="50" />
              </label>
              <label class="crud-field">
                <span>材料收缴</span>
                <input v-model="editForm.materialStatus" maxlength="200" placeholder="如 已收齐" />
              </label>
              <label class="crud-field enlist-form-wide">
                <span>备注</span>
                <textarea v-model="editForm.remark" rows="2" maxlength="500" />
              </label>
            </div>
          </section>

          <section class="enlist-form-section">
            <h3>花名册</h3>
            <div class="enlist-form-grid">
              <label class="crud-field">
                <span>籍贯（县级市）</span>
                <input v-model="editForm.nativePlace" maxlength="100" />
              </label>
              <label class="crud-field">
                <span>本人电话</span>
                <input v-model="editForm.contactPhone" maxlength="20" />
              </label>
              <label class="crud-field">
                <span>母亲号码</span>
                <input v-model="editForm.motherPhone" maxlength="20" />
              </label>
              <label class="crud-field">
                <span>父亲电话</span>
                <input v-model="editForm.fatherPhone" maxlength="20" />
              </label>
              <label class="crud-field enlist-form-wide">
                <span>家庭详细地址</span>
                <input v-model="editForm.homeAddress" maxlength="200" />
              </label>
              <label class="crud-field">
                <span>入学时间</span>
                <input v-model="editForm.enrollDate" type="date" />
              </label>
              <label class="crud-field">
                <span>拟毕业时间</span>
                <input v-model="editForm.expectedGraduateDate" type="date" />
              </label>
              <label class="crud-field">
                <span>学历层次</span>
                <input v-model="editForm.educationLevel" maxlength="30" placeholder="专科（高职）/专升本/本科" />
              </label>
              <label class="crud-field">
                <span>是否休学</span>
                <select v-model="editForm.suspended">
                  <option value="">未登记</option>
                  <option v-for="item in YES_NO_OPTIONS" :key="item.value" :value="String(item.value)">
                    {{ item.label }}
                  </option>
                </select>
              </label>
              <label class="crud-field">
                <span>应征地（县级市）</span>
                <input v-model="editForm.enlistPlace" maxlength="100" />
              </label>
              <label class="crud-field">
                <span>学制</span>
                <input v-model="editForm.schoolingYears" maxlength="10" placeholder="2 / 3 / 4" />
              </label>
            </div>
          </section>

          <section class="enlist-form-section">
            <h3>复学信息</h3>
            <div class="enlist-form-grid">
              <label class="crud-field">
                <span>退役时间</span>
                <input v-model="editForm.retireTime" type="date" />
              </label>
              <label class="crud-field">
                <span>复学时间</span>
                <input v-model="editForm.resumeTime" type="date" />
              </label>
              <label class="crud-field">
                <span>毕业时间</span>
                <input v-model="editForm.graduateTime" type="date" />
              </label>
              <label class="crud-field">
                <span>复学就读年限</span>
                <input v-model="editForm.resumeYears" maxlength="10" />
              </label>
              <label class="crud-field">
                <span>复学就读学历层次</span>
                <input v-model="editForm.resumeEducationLevel" maxlength="30" />
              </label>
            </div>
          </section>

          <section class="enlist-form-section">
            <h3>学费资助与发放</h3>
            <div class="enlist-form-grid">
              <label class="crud-field">
                <span>退役复学应缴学费</span>
                <input v-model="editForm.retireTuitionDue" type="number" min="0" step="0.01" />
              </label>
              <label class="crud-field">
                <span>学费资助金额</span>
                <input v-model="editForm.tuitionAidAmount" type="number" min="0" step="0.01" />
              </label>
              <label class="crud-field">
                <span>学费减免表格是否寄送</span>
                <select v-model="editForm.tuitionReduceFormSent">
                  <option value="">未登记</option>
                  <option v-for="item in YES_NO_OPTIONS" :key="item.value" :value="String(item.value)">
                    {{ item.label }}
                  </option>
                </select>
              </label>
              <label class="crud-field">
                <span>助学金是否发放</span>
                <select v-model="editForm.grantPaid">
                  <option value="">未登记</option>
                  <option v-for="item in YES_NO_OPTIONS" :key="item.value" :value="String(item.value)">
                    {{ item.label }}
                  </option>
                </select>
              </label>
              <label class="crud-field">
                <span>助学金金额</span>
                <input v-model="editForm.grantAmount" type="number" min="0" step="0.01" />
              </label>
              <label class="crud-field">
                <span>学费是否补偿</span>
                <select v-model="editForm.tuitionCompensated">
                  <option value="">未登记</option>
                  <option v-for="item in YES_NO_OPTIONS" :key="item.value" :value="String(item.value)">
                    {{ item.label }}
                  </option>
                </select>
              </label>
              <label class="crud-field">
                <span>学费补偿金额</span>
                <input v-model="editForm.compensationAmount" type="number" min="0" step="0.01" />
              </label>
              <label class="crud-field">
                <span>与学生关系</span>
                <input v-model="editForm.relationship" maxlength="20" placeholder="如 学生本人/父亲" />
              </label>
              <label class="crud-field">
                <span>助学金档次</span>
                <input v-model="editForm.grantLevel" maxlength="20" placeholder="如 一档" />
              </label>
              <label class="crud-field">
                <span>助学金学年</span>
                <input v-model="editForm.grantYear" maxlength="20" placeholder="如 2025-2026" />
              </label>
              <label class="crud-field">
                <span>助学金学期</span>
                <input v-model="editForm.grantTerm" maxlength="20" placeholder="如 秋季学期" />
              </label>
              <label class="crud-field">
                <span>在校就读时间</span>
                <input v-model="editForm.studyDuration" maxlength="20" placeholder="如 5个月" />
              </label>
              <label class="crud-field">
                <span>退役身份</span>
                <input v-model="editForm.retireIdentity" maxlength="20" placeholder="士兵/士官/军官" />
              </label>
              <label class="crud-field">
                <span>参加何种考试考入本校</span>
                <input v-model="editForm.entranceExam" maxlength="30" placeholder="高考/对口升学/单招" />
              </label>
              <label class="crud-field">
                <span>退役证书编号</span>
                <input v-model="editForm.retireCertNo" maxlength="50" />
              </label>
              <label class="crud-field enlist-form-wide">
                <span>补偿明细</span>
                <textarea v-model="editForm.compensationDetail" rows="2" maxlength="500" />
              </label>
              <label class="crud-field enlist-form-wide">
                <span>减免明细</span>
                <textarea v-model="editForm.tuitionReduceDetail" rows="2" maxlength="500" />
              </label>
            </div>
          </section>

          <section class="enlist-form-section">
            <h3>银行卡</h3>
            <div class="enlist-form-grid">
              <label class="crud-field">
                <span>持卡人姓名</span>
                <input v-model="editForm.cardHolder" maxlength="50" />
              </label>
              <label class="crud-field">
                <span>持卡人手机号</span>
                <input v-model="editForm.cardHolderPhone" maxlength="20" inputmode="tel" />
              </label>
              <label class="crud-field">
                <span>联系人手机号</span>
                <input v-model="editForm.contactPersonPhone" maxlength="20" inputmode="tel" />
              </label>
              <label class="crud-field">
                <span>银行卡号</span>
                <input v-model="editForm.bankCardNo" maxlength="50" inputmode="numeric" />
              </label>
              <label class="crud-field">
                <span>开户行（支行）</span>
                <input v-model="editForm.bankBranch" maxlength="200" />
              </label>
            </div>
            <p class="crud-hint">建议填写本人名下工商银行一类卡，开户行写到支行。</p>
          </section>

          <section class="enlist-form-section">
            <h3>家庭信息（信息采集表）</h3>
            <div class="enlist-form-grid">
              <label class="crud-field">
                <span>父亲姓名</span>
                <input v-model="editForm.fatherName" maxlength="30" />
              </label>
              <label class="crud-field">
                <span>父亲身份证号</span>
                <input v-model="editForm.fatherIdCard" maxlength="18" />
              </label>
              <label class="crud-field">
                <span>母亲姓名</span>
                <input v-model="editForm.motherName" maxlength="30" />
              </label>
              <label class="crud-field">
                <span>母亲身份证号</span>
                <input v-model="editForm.motherIdCard" maxlength="18" />
              </label>
              <label class="crud-field">
                <span>家庭优待金称谓</span>
                <input v-model="editForm.preferentialTitle" maxlength="20" placeholder="如 父亲/母亲" />
              </label>
              <label class="crud-field">
                <span>家庭优待金姓名</span>
                <input v-model="editForm.preferentialName" maxlength="30" />
              </label>
            </div>
            <p class="crud-hint">父母电话在上方「花名册」区维护；优待金发至父母时填称谓与姓名。</p>
          </section>

          <p v-if="editError" class="crud-form-error" role="alert">{{ editError }}</p>
        </div>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeEdit">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="editSaving">保存</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 状态流转 -->
    <dialog ref="actionDialog" class="crud-dialog" aria-labelledby="enlist-action-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitAction">
        <header class="crud-dialog__header">
          <div>
            <h2 id="enlist-action-title" class="crud-dialog__title">{{ actionMeta.title }}</h2>
            <p class="crud-dialog__desc">
              {{ actionTarget?.studentName || '该学生' }} · {{ actionTarget?.applyYear }} 年 · {{ actionMeta.desc }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeAction">×</button>
        </header>
        <div class="crud-form">
          <label v-if="actionKind !== 'complete'" class="crud-field">
            <span>{{ actionKind === 'reject' ? '驳回原因' : '审批意见' }} <b v-if="actionKind === 'reject'" aria-hidden="true">*</b></span>
            <textarea
              v-model="actionOpinion"
              rows="4"
              maxlength="500"
              :placeholder="actionKind === 'reject' ? '请写明驳回原因（将通知学生）' : '选填'"
            />
          </label>
          <p v-if="actionError" class="crud-form-error" role="alert">{{ actionError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeAction">取消</AppButton>
          <AppButton type="submit" :variant="actionMeta.tone === 'danger' ? 'danger' : 'primary'" :loading="actionSaving">
            {{ actionMeta.confirmText }}
          </AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 导入 -->
    <dialog ref="importDialog" class="crud-dialog enlist-import" aria-labelledby="enlist-import-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitImport">
        <header class="crud-dialog__header">
          <div>
            <h2 id="enlist-import-title" class="crud-dialog__title">导入征兵数据</h2>
            <p class="crud-dialog__desc">花名册按学号匹配学生，学费资助按身份证号匹配；导入记录状态为「已入伍」。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeImport">×</button>
        </header>

        <div class="crud-form">
          <div class="enlist-form-grid">
            <label class="crud-field">
              <span>导入类型</span>
              <select v-model="importForm.kind">
                <option value="roster">花名册</option>
                <option value="tuition">学费资助汇总</option>
              </select>
            </label>
            <label class="crud-field">
              <span>入伍来源</span>
              <select v-model.number="importForm.source">
                <option v-for="item in SOURCE_OPTIONS" :key="item.value" :value="item.value">{{ item.label }}</option>
              </select>
            </label>
            <label class="crud-field">
              <span>入伍年份 <b aria-hidden="true">*</b></span>
              <input v-model="importForm.applyYear" maxlength="4" placeholder="如 2026" />
            </label>
          </div>

          <div class="enlist-import-picker">
            <div>
              <strong>{{ importForm.fileName || '尚未选择文件' }}</strong>
              <p class="crud-hint">
                仅支持 .xlsx / .xls；表头须与模板一致，单行失败不会影响其他行。
              </p>
            </div>
            <div class="enlist-import-picker__actions">
              <AppButton size="s" @click="downloadTemplate(importForm.kind)">下载模板</AppButton>
              <AppButton size="s" :disabled="importing" @click="pickImportFile">选择文件</AppButton>
            </div>
            <input
              ref="importInput"
              class="visually-hidden"
              type="file"
              accept=".xlsx,.xls"
              @change="onImportFileSelected"
            />
          </div>

          <p v-if="importError" class="crud-form-error" role="alert">{{ importError }}</p>

          <section v-if="importReport" class="enlist-import-report" aria-live="polite">
            <strong>
              导入结果：共 {{ importReport.total }} 条，成功 {{ importReport.success }} 条，失败 {{ importReport.fail }} 条
            </strong>
            <ul v-if="importReport.errors.length">
              <li v-for="item in importReport.errors.slice(0, 20)" :key="`${item.rowNum}-${item.studentNo}-${item.idCard}`">
                第 {{ item.rowNum }} 行<template v-if="item.studentNo"> · 学号 {{ item.studentNo }}</template><template
                  v-else-if="item.idCard"> · 身份证 {{ item.idCard }}</template>：{{ item.reason }}
              </li>
            </ul>
          </section>
        </div>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeImport">关闭</AppButton>
          <AppButton type="submit" variant="primary" :loading="importing" :disabled="importReport !== null">
            开始导入
          </AppButton>
        </footer>
      </form>
    </dialog>

    <FilePreviewDialog ref="previewDialog" />
  </div>
</template>

<style scoped>
.enlist-page {
  max-width: 1500px;
}

.enlist-tabs {
  display: flex;
  gap: var(--space-1);
  margin-bottom: var(--space-3);
  padding: 4px;
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
  width: fit-content;
}

.enlist-tabs__btn {
  min-height: 2.25rem;
  padding: 0 var(--space-4);
  color: var(--color-text-secondary);
  font: inherit;
  font-size: var(--font-size-s);
  background: transparent;
  border: 0;
  border-radius: var(--radius-xs);
  cursor: pointer;
}

.enlist-tabs__btn.is-active {
  color: var(--color-text-primary);
  font-weight: var(--font-weight-medium);
  background: var(--color-bg-surface);
  box-shadow: var(--shadow-xs, 0 1px 2px rgb(0 0 0 / 8%));
}

.enlist-table {
  min-width: 1500px;
}

.enlist-cell-wide {
  max-width: 16rem;
  overflow-wrap: anywhere;
}

.enlist-status {
  display: inline-block;
  padding: 2px var(--space-2);
  border-radius: var(--radius-pill);
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-medium);
  white-space: nowrap;
}

.enlist-status.is-pending {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.enlist-status.is-confirmed,
.enlist-status.is-audited {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.enlist-status.is-enlisted {
  color: var(--color-success-text, var(--color-brand));
  background: var(--color-brand-weak);
}

.enlist-status.is-rejected {
  color: var(--color-danger-text);
  background: var(--color-danger-weak, var(--color-bg-sunken));
}

.enlist-detail {
  width: min(62rem, calc(100vw - 2rem));
}

.enlist-edit {
  width: min(60rem, calc(100vw - 2rem));
}

.enlist-import {
  width: min(42rem, calc(100vw - 2rem));
}

.enlist-summary {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(10rem, 1fr));
  gap: var(--space-3);
  padding: var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.enlist-summary p {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 0;
}

.enlist-summary span {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.enlist-summary strong {
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  overflow-wrap: anywhere;
}

.enlist-section {
  margin-top: var(--space-4);
}

.enlist-section h3 {
  margin: 0 0 var(--space-2);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-secondary);
}

.enlist-section__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  margin-bottom: var(--space-2);
}

.enlist-section__head h3 {
  margin: 0;
}

.enlist-info {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
  gap: var(--space-3);
  margin: 0;
  padding: var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.enlist-info div {
  min-width: 0;
}

.enlist-info__wide {
  grid-column: 1 / -1;
}

.enlist-info dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.enlist-info dd {
  margin: 2px 0 0;
  font-size: var(--font-size-s);
  overflow-wrap: anywhere;
}

.enlist-muted {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.enlist-attachments {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.enlist-attachment {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-2) var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.enlist-attachment__thumb {
  display: block;
  flex: 0 0 auto;
  width: 40px;
  height: 40px;
  overflow: hidden;
  border-radius: var(--radius-xs);
}

.enlist-attachment__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.enlist-attachment__icon {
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

.enlist-attachment__info {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.enlist-attachment__info strong {
  overflow: hidden;
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.enlist-attachment__info small {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.enlist-attachment__actions {
  display: flex;
  flex: 0 0 auto;
  gap: var(--space-2);
}

.enlist-attachment__link {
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

.enlist-attachment__link:hover {
  text-decoration: underline;
}

.enlist-attachment__link.is-danger {
  color: var(--color-danger-text);
}

.enlist-form-section {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-border-subtle);
}

.enlist-form-section:first-child {
  padding-top: 0;
  border-top: 0;
}

.enlist-form-section h3 {
  margin: 0;
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-secondary);
}

.enlist-form-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr));
  gap: var(--space-3);
}

.enlist-form-wide {
  grid-column: 1 / -1;
}

.enlist-form-grid input,
.enlist-form-grid textarea {
  min-height: 2.5rem;
  padding: var(--space-2) var(--space-3);
  color: inherit;
  font: inherit;
  font-size: var(--font-size-s);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

.enlist-form-grid textarea {
  min-height: 3.5rem;
  resize: vertical;
}

.enlist-import-banner {
  display: grid;
  grid-template-columns: 1fr auto;
  gap: var(--space-2) var(--space-3);
  margin-bottom: var(--space-3);
  padding: var(--space-3);
  background: var(--color-brand-weak);
  border-radius: var(--radius-s);
}

.enlist-import-banner div {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  align-items: baseline;
}

.enlist-import-banner button {
  align-self: start;
  min-width: 2rem;
  min-height: 2rem;
  color: var(--color-text-secondary);
  font-size: var(--font-size-l);
  background: transparent;
  border: 0;
  cursor: pointer;
}

.enlist-import-banner ul {
  grid-column: 1 / -1;
  margin: 0;
  padding-left: var(--space-4);
  color: var(--color-danger-text);
  font-size: var(--font-size-s);
}

.enlist-import-picker {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.enlist-import-picker__actions {
  display: flex;
  gap: var(--space-2);
}

.enlist-import-report {
  padding: var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.enlist-import-report ul {
  margin: var(--space-2) 0 0;
  padding-left: var(--space-4);
  color: var(--color-danger-text);
  font-size: var(--font-size-s);
}

textarea {
  min-height: 3.5rem;
  padding: var(--space-2) var(--space-3);
  color: inherit;
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
  resize: vertical;
}
</style>
