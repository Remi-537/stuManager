<script setup lang="ts">
/**
 * 奖助学金管理（/aid，第 68 课由「资助管理」改名）。
 *
 * 教师侧：发布奖助学金项目 → 学生报名 → 有审核权限的老师单级审核；
 *         困难认定仍按班级评议 → 学院审核两级推进。
 * 学生侧：「可申请项目」报名 / 「我的申请」查看进度 / 「困难认定」提交与查看结果。
 *
 * 数据范围由后端强制（本院 / 本班 / 本人）；按钮显隐只按权限点，越权仍由 Service 兜底。
 */
import { computed, onMounted, reactive, ref, type Ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import FilePreviewDialog from '@/components/FilePreviewDialog.vue'
import {
  applyAid,
  applyAidDifficulty,
  createAidFund,
  deleteAidFund,
  finishAidFund,
  pageAidApplications,
  pageAidDifficulties,
  pageAidFunds,
  publishAidFund,
  reviewAid,
  startAidFundReview,
  updateAidFund,
  type AidApplicationVO,
  type AidAttachmentVO,
  type AidDifficultyApplyVO,
  type AidFundItemForm,
  type AidFundItemVO,
  type AidReviewForm,
} from '@/api/endpoints/aid'
import { uploadFile } from '@/api/endpoints/file'
import { fetchCollegeOptions, type CollegeOption } from '@/api/endpoints/edu'
import { fetchDictOptions } from '@/api/endpoints/dict'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { academicYearOptions, currentAcademicYear } from '@/utils/academicYear'
import { formatDate, formatDateTime, toCount } from '@/utils/format'
import {
  downloadUrl,
  fileExt,
  formatFileSize,
  isImageFile,
} from '@/utils/noticeFile'

type TabKey = 'funds' | 'applications' | 'difficulties'

/** 单条申请最多上传的附件数（与后端 MAX_ATTACHMENTS 保持一致） */
const MAX_ATTACHMENTS = 10

const toast = useToast()
const confirm = useConfirm()
const userStore = useUserStore()

const isStudent = computed(() => userStore.isStudent)
const canCreateFund = computed(() => userStore.hasPerm('aid:fund:add'))
const canUpdateFund = computed(() => userStore.hasPerm('aid:fund:update'))
const canDeleteFund = computed(() => userStore.hasPerm('aid:fund:delete'))
const canOperateFund = computed(() => userStore.hasPerm('aid:fund:operate'))
const canApplyAid = computed(() => userStore.hasPerm('aid:apply:apply'))
const canApplyDifficulty = computed(() => userStore.hasPerm('aid:difficulty:apply'))
const canReviewAid = computed(() => userStore.hasPerm('aid:review:add'))
const isDean = computed(() => userStore.hasRole('dean'))
const isCounselor = computed(() => userStore.hasRole('counselor'))
const isSecretary = computed(() => userStore.hasRole('secretary'))

const pageTitle = computed(() => (isStudent.value ? '我的奖助学金' : '奖助学金管理'))
const pageDesc = computed(() =>
  isStudent.value
    ? '在报名窗口内申请奖助学金；可提交困难认定并查看审核进度与结果。'
    : '有权限的老师发布奖助学金项目，学生在报名窗口内申请，再由有审核权限的老师单级审核；困难认定沿用班级评议与学院审核。',
)

const tabs = computed<Array<{ key: TabKey; label: string }>>(() => {
  const list: Array<{ key: TabKey; label: string }> = []
  if (userStore.hasPerm('aid:fund:list')) {
    list.push({ key: 'funds', label: isStudent.value ? '可申请项目' : '奖助学金项目' })
  }
  if (userStore.hasPerm('aid:apply:list')) {
    list.push({ key: 'applications', label: isStudent.value ? '我的申请' : '申请审核' })
  }
  if (userStore.hasPerm('aid:difficulty:list')) {
    list.push({ key: 'difficulties', label: isStudent.value ? '困难认定' : '困难认定审核' })
  }
  return list
})
const tab = ref<TabKey>('funds')

const yearOptions = academicYearOptions()
const colleges = ref<CollegeOption[]>([])
const fundTypeLabels = ref<Record<string, string>>({})
const difficultyLabels = ref<Record<string, string>>({})

function labelOf(map: Record<string, string>, code: string | null | undefined): string {
  if (!code) return '不限'
  return map[code] ?? code
}

function moneyOf(value: number | string | null | undefined): string {
  return value === null || value === undefined ? '—' : Number(value).toFixed(2)
}

function changeTab(next: TabKey): void {
  if (!tabs.value.some((item) => item.key === next)) return
  tab.value = next
  if (next === 'funds') void loadFunds()
  if (next === 'applications') void loadApplications()
  if (next === 'difficulties') void loadDifficulties()
}

// ---------------------------------------------------------------------------
// 奖助学金项目
// ---------------------------------------------------------------------------
const funds = ref<AidFundItemVO[]>([])
const fundTotal = ref(0)
const fundPage = ref(1)
const fundPageSize = ref(10)
const fundLoading = ref(false)
const fundError = ref<Error | null>(null)
const fundKeyword = ref('')
const fundStatus = ref<number | null>(null)

async function loadFunds(): Promise<void> {
  if (!userStore.hasPerm('aid:fund:list')) return
  fundLoading.value = true
  fundError.value = null
  try {
    const result = await pageAidFunds({
      keyword: fundKeyword.value.trim() || undefined,
      // 学生端只看报名中项目（后端同样强制收敛，双保险）
      status: isStudent.value ? 1 : (fundStatus.value ?? undefined),
      pageNum: fundPage.value,
      pageSize: fundPageSize.value,
    })
    funds.value = result.records ?? []
    fundTotal.value = toCount(result.total)
  } catch (caught) {
    fundError.value = caught instanceof Error ? caught : new Error('奖助学金项目加载失败')
  } finally {
    fundLoading.value = false
  }
}

function searchFunds(): void {
  fundPage.value = 1
  void loadFunds()
}

function resetFunds(): void {
  fundKeyword.value = ''
  fundStatus.value = null
  fundPage.value = 1
  void loadFunds()
}

// ---------------------------------------------------------------------------
// 奖助学金项目表单
// ---------------------------------------------------------------------------
const fundDialog = ref<HTMLDialogElement | null>(null)
const editingFund = ref<AidFundItemVO | null>(null)
const fundFormError = ref('')
const fundSaving = ref(false)
const fundForm = reactive({
  itemName: '',
  fundType: '',
  academicYear: currentAcademicYear(),
  collegeId: null as number | null,
  quota: '0',
  amount: '',
  difficultyLevel: '',
  startDate: '',
  endDate: '',
  remark: '',
})

function todayText(): string {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
}

function afterDaysText(days: number): string {
  const date = new Date(Date.now() + days * 24 * 3600 * 1000)
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

function openFundCreate(): void {
  editingFund.value = null
  fundForm.itemName = ''
  fundForm.fundType = Object.keys(fundTypeLabels.value)[0] ?? 'grant_first'
  fundForm.academicYear = currentAcademicYear()
  fundForm.collegeId = null
  fundForm.quota = '0'
  fundForm.amount = ''
  fundForm.difficultyLevel = ''
  fundForm.startDate = todayText()
  fundForm.endDate = afterDaysText(7)
  fundForm.remark = ''
  fundFormError.value = ''
  fundDialog.value?.showModal()
}

function openFundEdit(item: AidFundItemVO): void {
  editingFund.value = item
  fundForm.itemName = item.itemName
  fundForm.fundType = item.fundType
  fundForm.academicYear = item.academicYear
  fundForm.collegeId = item.collegeId
  fundForm.quota = String(item.quota ?? 0)
  fundForm.amount = item.amount === null || item.amount === undefined ? '' : String(item.amount)
  fundForm.difficultyLevel = item.difficultyLevel ?? ''
  fundForm.startDate = formatDate(item.startDate, '')
  fundForm.endDate = formatDate(item.endDate, '')
  fundForm.remark = item.remark ?? ''
  fundFormError.value = ''
  fundDialog.value?.showModal()
}

function closeFundDialog(): void {
  fundDialog.value?.close()
}

function toNumberOrNull(value: string): number | null {
  if (!value.trim()) return null
  const number = Number(value)
  return Number.isFinite(number) ? number : null
}

async function submitFund(): Promise<void> {
  fundFormError.value = ''
  if (!fundForm.itemName.trim()) {
    fundFormError.value = '请填写项目名称'
    return
  }
  if (!fundForm.fundType) {
    fundFormError.value = '请选择奖助学金类型'
    return
  }
  if (!fundForm.startDate || !fundForm.endDate || fundForm.endDate < fundForm.startDate) {
    fundFormError.value = '申请截止日期不能早于开始日期'
    return
  }
  const amount = toNumberOrNull(fundForm.amount)
  if (amount === null || amount <= 0) {
    fundFormError.value = '请填写人均金额（必须大于 0）'
    return
  }
  const quota = toNumberOrNull(fundForm.quota)
  if (quota === null || quota < 0) {
    fundFormError.value = '名额不能为负数（0 = 不限）'
    return
  }
  if (isAdmin() && !editingFund.value && fundForm.collegeId === null) {
    fundFormError.value = '管理员创建项目必须选择主办学院'
    return
  }
  const payload: AidFundItemForm = {
    itemName: fundForm.itemName.trim(),
    fundType: fundForm.fundType,
    academicYear: fundForm.academicYear,
    quota,
    amount,
    difficultyLevel: fundForm.difficultyLevel || null,
    startDate: fundForm.startDate,
    endDate: fundForm.endDate,
    remark: fundForm.remark.trim() || null,
  }
  if (isAdmin() && !editingFund.value) {
    payload.collegeId = fundForm.collegeId
  }
  fundSaving.value = true
  try {
    if (editingFund.value) {
      await updateAidFund(editingFund.value.id, payload)
      toast.success('奖助学金项目已保存')
    } else {
      await createAidFund(payload)
      toast.success('奖助学金项目已创建（草稿）')
    }
    closeFundDialog()
    void loadFunds()
  } catch (caught) {
    fundFormError.value = caught instanceof Error ? caught.message : '保存失败'
  } finally {
    fundSaving.value = false
  }
}

function isAdmin(): boolean {
  return userStore.hasRole('admin')
}

async function fundAction(
  item: AidFundItemVO,
  action: 'publish' | 'start' | 'finish' | 'delete',
): Promise<void> {
  const labels: Record<string, string> = {
    publish: '发布项目',
    start: '开始审核',
    finish: '结束项目',
    delete: '删除项目',
  }
  const ok = await confirm.ask({
    title: labels[action],
    message: `确定对「${item.itemName}」执行${labels[action]}吗？`,
    confirmText: labels[action],
    tone: action === 'delete' ? 'danger' : 'default',
  })
  if (!ok) return
  try {
    if (action === 'publish') await publishAidFund(item.id)
    if (action === 'start') await startAidFundReview(item.id)
    if (action === 'finish') await finishAidFund(item.id)
    if (action === 'delete') await deleteAidFund(item.id)
    toast.success(`${labels[action]}成功`)
    void loadFunds()
  } catch {
    // 全局拦截器已提示
  }
}

// ---------------------------------------------------------------------------
// 学生：申请奖助学金
// ---------------------------------------------------------------------------
const applyDialog = ref<HTMLDialogElement | null>(null)
const applyTarget = ref<AidFundItemVO | null>(null)
const applyReason = ref('')
const applyError = ref('')
const applying = ref(false)
const applyFiles = ref<AidAttachmentVO[]>([])
const applyUploading = ref(false)
const applyFileInput = ref<HTMLInputElement | null>(null)
const myAppliedFundIds = ref<Set<number>>(new Set())

async function loadMyAppliedFunds(): Promise<void> {
  try {
    const result = await pageAidApplications({ pageNum: 1, pageSize: 100 })
    myAppliedFundIds.value = new Set((result.records ?? []).map((row) => row.fundItemId))
  } catch {
    myAppliedFundIds.value = new Set()
  }
}

function openApply(item: AidFundItemVO): void {
  applyTarget.value = item
  applyReason.value = ''
  applyFiles.value = []
  applyError.value = ''
  applyDialog.value?.showModal()
}

function closeApplyDialog(): void {
  applyFiles.value = []
  applyDialog.value?.close()
}

async function onApplyFilesSelected(event: Event): Promise<void> {
  await handleFilesSelected(event, applyFiles, applyUploading)
}

function removeApplyFile(url: string): void {
  applyFiles.value = applyFiles.value.filter((file) => file.url !== url)
}

async function submitApply(): Promise<void> {
  if (!applyTarget.value) return
  if (!applyReason.value.trim()) {
    applyError.value = '请填写申请理由'
    return
  }
  applying.value = true
  try {
    await applyAid({
      fundItemId: applyTarget.value.id,
      reason: applyReason.value.trim(),
      attachments: applyFiles.value.length ? applyFiles.value : null,
    })
    toast.success('申请已提交，等待老师审核')
    myAppliedFundIds.value = new Set([...myAppliedFundIds.value, applyTarget.value.id])
    applyFiles.value = []
    closeApplyDialog()
    void loadFunds()
    if (tab.value === 'applications') void loadApplications()
  } catch (caught) {
    applyError.value = caught instanceof Error ? caught.message : '申请失败'
  } finally {
    applying.value = false
  }
}

// ---------------------------------------------------------------------------
// 奖助学金申请列表
// ---------------------------------------------------------------------------
const applications = ref<AidApplicationVO[]>([])
const appTotal = ref(0)
const appPage = ref(1)
const appPageSize = ref(10)
const appLoading = ref(false)
const appError = ref<Error | null>(null)
const appKeyword = ref('')
const appStatus = ref<number | null>(null)

async function loadApplications(): Promise<void> {
  if (!userStore.hasPerm('aid:apply:list')) return
  appLoading.value = true
  appError.value = null
  try {
    const result = await pageAidApplications({
      keyword: appKeyword.value.trim() || undefined,
      status: appStatus.value ?? undefined,
      pageNum: appPage.value,
      pageSize: appPageSize.value,
    })
    applications.value = result.records ?? []
    appTotal.value = toCount(result.total)
  } catch (caught) {
    appError.value = caught instanceof Error ? caught : new Error('申请列表加载失败')
  } finally {
    appLoading.value = false
  }
}

function searchApplications(): void {
  appPage.value = 1
  void loadApplications()
}

function resetApplications(): void {
  appKeyword.value = ''
  appStatus.value = null
  appPage.value = 1
  void loadApplications()
}

// ---------------------------------------------------------------------------
// 困难认定
// ---------------------------------------------------------------------------
const difficulties = ref<AidDifficultyApplyVO[]>([])
const diffTotal = ref(0)
const diffPage = ref(1)
const diffPageSize = ref(10)
const diffLoading = ref(false)
const diffError = ref<Error | null>(null)
const diffKeyword = ref('')
const diffStatus = ref<number | null>(null)

async function loadDifficulties(): Promise<void> {
  if (!userStore.hasPerm('aid:difficulty:list')) return
  diffLoading.value = true
  diffError.value = null
  try {
    const result = await pageAidDifficulties({
      keyword: diffKeyword.value.trim() || undefined,
      status: diffStatus.value ?? undefined,
      pageNum: diffPage.value,
      pageSize: diffPageSize.value,
    })
    difficulties.value = result.records ?? []
    diffTotal.value = toCount(result.total)
  } catch (caught) {
    diffError.value = caught instanceof Error ? caught : new Error('困难认定加载失败')
  } finally {
    diffLoading.value = false
  }
}

function searchDifficulties(): void {
  diffPage.value = 1
  void loadDifficulties()
}

function resetDifficulties(): void {
  diffKeyword.value = ''
  diffStatus.value = null
  diffPage.value = 1
  void loadDifficulties()
}

const difficultyDialog = ref<HTMLDialogElement | null>(null)
const difficultyReason = ref('')
const difficultyError = ref('')
const difficultySaving = ref(false)
const difficultyFiles = ref<AidAttachmentVO[]>([])
const difficultyUploading = ref(false)
const difficultyFileInput = ref<HTMLInputElement | null>(null)

function openDifficultyApply(): void {
  difficultyReason.value = ''
  difficultyFiles.value = []
  difficultyError.value = ''
  difficultyDialog.value?.showModal()
}

function closeDifficultyDialog(): void {
  difficultyFiles.value = []
  difficultyDialog.value?.close()
}

async function onDifficultyFilesSelected(event: Event): Promise<void> {
  await handleFilesSelected(event, difficultyFiles, difficultyUploading)
}

function removeDifficultyFile(url: string): void {
  difficultyFiles.value = difficultyFiles.value.filter((file) => file.url !== url)
}

async function submitDifficulty(): Promise<void> {
  if (!difficultyReason.value.trim()) {
    difficultyError.value = '请填写家庭情况说明'
    return
  }
  difficultySaving.value = true
  try {
    await applyAidDifficulty({
      reason: difficultyReason.value.trim(),
      attachments: difficultyFiles.value.length ? difficultyFiles.value : null,
    })
    toast.success('困难认定申请已提交')
    difficultyFiles.value = []
    closeDifficultyDialog()
    void loadDifficulties()
  } catch (caught) {
    difficultyError.value = caught instanceof Error ? caught.message : '申请失败'
  } finally {
    difficultySaving.value = false
  }
}

// ---------------------------------------------------------------------------
// 附件上传（奖助学金申请 / 困难认定共用）
// ---------------------------------------------------------------------------
async function handleFilesSelected(
  event: Event,
  target: Ref<AidAttachmentVO[]>,
  uploading: Ref<boolean>,
): Promise<void> {
  const input = event.target as HTMLInputElement
  const files = Array.from(input.files ?? [])
  input.value = ''
  if (!files.length) return
  if (target.value.length + files.length > MAX_ATTACHMENTS) {
    toast.warning(`附件最多 ${MAX_ATTACHMENTS} 个`)
    return
  }
  uploading.value = true
  try {
    for (const file of files) {
      const uploaded = await uploadFile(file)
      target.value = [...target.value, { name: uploaded.name, url: uploaded.url, size: uploaded.size }]
    }
    toast.success(`已上传 ${files.length} 个附件`)
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '附件上传失败')
  } finally {
    uploading.value = false
  }
}

// ---------------------------------------------------------------------------
// 申请详情（学生填写内容 + 证明材料预览/下载）
// ---------------------------------------------------------------------------
const detailDialog = ref<HTMLDialogElement | null>(null)
const detailKind = ref<'aid' | 'difficulty'>('aid')
const detailRow = ref<AidApplicationVO | AidDifficultyApplyVO | null>(null)
const previewDialog = ref<InstanceType<typeof FilePreviewDialog> | null>(null)

const detailAid = computed(() =>
  detailKind.value === 'aid' ? (detailRow.value as AidApplicationVO | null) : null,
)
const detailDifficulty = computed(() =>
  detailKind.value === 'difficulty' ? (detailRow.value as AidDifficultyApplyVO | null) : null,
)
const detailAttachments = computed(() => detailRow.value?.attachments ?? [])

function openDetail(row: AidApplicationVO | AidDifficultyApplyVO, kind: 'aid' | 'difficulty'): void {
  detailRow.value = row
  detailKind.value = kind
  detailDialog.value?.showModal()
}

function closeDetailDialog(): void {
  detailDialog.value?.close()
  detailRow.value = null
}

function openFilePreview(file: AidAttachmentVO): void {
  void previewDialog.value?.open(file)
}

// ---------------------------------------------------------------------------
// 审核（奖助学金单级；困难认定两级）
// ---------------------------------------------------------------------------
const reviewDialog = ref<HTMLDialogElement | null>(null)
const reviewTarget = ref<{ bizType: 'aid' | 'difficulty'; row: AidApplicationVO | AidDifficultyApplyVO } | null>(null)
const reviewTargetName = computed(() => {
  const target = reviewTarget.value
  if (!target) return ''
  return target.bizType === 'aid'
    ? (target.row as AidApplicationVO).studentName ?? '—'
    : (target.row as AidDifficultyApplyVO).studentName ?? '—'
})
const reviewResult = ref(1)
const reviewLevel = ref(1)
const reviewOpinion = ref('')
const reviewLevelCode = ref('')
const reviewError = ref('')
const reviewSaving = ref(false)

function canReviewAidRow(row: AidApplicationVO): boolean {
  return canReviewAid.value && (row.status === 0 || row.status === 1 || row.status === 2)
}

function canReviewDifficultyRow(row: AidDifficultyApplyVO): boolean {
  if (!canReviewAid.value) return false
  if (row.status === 0) return isCounselor.value || isDean.value
  if (row.status === 1) return isSecretary.value || isDean.value
  return false
}

function openAidReview(row: AidApplicationVO, result: number): void {
  reviewTarget.value = { bizType: 'aid', row }
  reviewResult.value = result
  reviewLevel.value = 1
  reviewOpinion.value = ''
  reviewLevelCode.value = ''
  reviewError.value = ''
  reviewDialog.value?.showModal()
}

function openDifficultyReview(row: AidDifficultyApplyVO, result: number): void {
  reviewTarget.value = { bizType: 'difficulty', row }
  reviewResult.value = result
  reviewLevel.value = row.status === 0 ? 1 : 2
  reviewOpinion.value = ''
  reviewLevelCode.value = ''
  reviewError.value = ''
  reviewDialog.value?.showModal()
}

function closeReviewDialog(): void {
  reviewDialog.value?.close()
}

async function submitReview(): Promise<void> {
  const target = reviewTarget.value
  if (!target) return
  reviewError.value = ''
  if (reviewResult.value === 0 && !reviewOpinion.value.trim()) {
    reviewError.value = '驳回时必须填写审核意见'
    return
  }
  if (
    target.bizType === 'difficulty'
    && reviewResult.value === 1
    && reviewLevel.value === 2
    && !reviewLevelCode.value
  ) {
    reviewError.value = '认定通过时必须选择困难等级'
    return
  }
  const payload: AidReviewForm = {
    bizType: target.bizType,
    bizId: target.row.id,
    reviewLevel: reviewLevel.value,
    result: reviewResult.value,
    opinion: reviewOpinion.value.trim() || null,
  }
  if (target.bizType === 'difficulty' && reviewResult.value === 1 && reviewLevel.value === 2) {
    payload.level = reviewLevelCode.value
  }
  reviewSaving.value = true
  try {
    await reviewAid(payload)
    toast.success('审核已提交')
    closeReviewDialog()
    if (target.bizType === 'aid') void loadApplications()
    else void loadDifficulties()
  } catch (caught) {
    reviewError.value = caught instanceof Error ? caught.message : '审核失败'
  } finally {
    reviewSaving.value = false
  }
}

// ---------------------------------------------------------------------------
// 文案 / 色调
// ---------------------------------------------------------------------------
function fundTone(status: number): string {
  if (status === 3) return 'is-done'
  if (status === 0) return 'is-draft'
  if (status === 1) return 'is-open'
  return 'is-processing'
}

function appTone(status: number): string {
  if (status === 3) return 'is-done'
  if (status === 4) return 'is-reject'
  return 'is-pending'
}

function diffTone(status: number): string {
  if (status === 2) return 'is-done'
  if (status === 3) return 'is-reject'
  return 'is-pending'
}

onMounted(() => {
  const initial = tabs.value[0]?.key
  if (initial) tab.value = initial

  void fetchDictOptions('fund_type')
    .then((list) => {
      fundTypeLabels.value = Object.fromEntries(list.map((item) => [item.dictValue, item.dictLabel]))
    })
    .catch(() => {})
  void fetchDictOptions('difficulty_level')
    .then((list) => {
      difficultyLabels.value = Object.fromEntries(list.map((item) => [item.dictValue, item.dictLabel]))
    })
    .catch(() => {})
  if (isAdmin()) {
    void fetchCollegeOptions().then((list) => {
      colleges.value = list
    }).catch(() => {})
  }

  if (isStudent.value) void loadMyAppliedFunds()
  if (tab.value === 'funds') void loadFunds()
  if (tab.value === 'applications') void loadApplications()
  if (tab.value === 'difficulties') void loadDifficulties()
})
</script>

<template>
  <div class="crud-page">
    <AppPageHeader
      :title="pageTitle"
      :description="pageDesc"
    >
      <template #actions>
        <AppButton
          v-if="tab === 'funds' && !isStudent && canCreateFund"
          variant="primary"
          @click="openFundCreate"
        >
          新建奖助学金
        </AppButton>
        <AppButton
          v-if="tab === 'difficulties' && isStudent && canApplyDifficulty"
          variant="primary"
          @click="openDifficultyApply"
        >
          申请困难认定
        </AppButton>
      </template>
    </AppPageHeader>

    <nav v-if="tabs.length > 1" class="aid-tabs" aria-label="奖助学金视图">
      <button
        v-for="item in tabs"
        :key="item.key"
        type="button"
        class="aid-tabs__btn"
        :class="{ 'is-active': tab === item.key }"
        :aria-current="tab === item.key ? 'page' : undefined"
        @click="changeTab(item.key)"
      >
        {{ item.label }}
      </button>
    </nav>

    <!-- 奖助学金项目 -->
    <AppCard v-if="tab === 'funds'" class="section" divided>
      <form class="crud-toolbar" role="search" @submit.prevent="searchFunds">
        <AppInput v-model="fundKeyword" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="项目名称" />
        <label v-if="!isStudent" class="crud-field crud-toolbar__field">
          <span>状态</span>
          <select v-model.number="fundStatus" @change="searchFunds">
            <option :value="null">全部状态</option>
            <option :value="0">草稿</option>
            <option :value="1">报名中</option>
            <option :value="2">评审中</option>
            <option :value="3">已结束</option>
          </select>
        </label>
        <div class="crud-toolbar__actions">
          <AppButton type="submit">查询</AppButton>
          <AppButton variant="ghost" @click="resetFunds">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="fundLoading && !funds.length" :lines="6" height="3rem" />
      <AppErrorState v-else-if="fundError" :error="fundError" title="奖助学金项目加载失败"
        @retry="loadFunds" />
      <AppEmptyState
        v-else-if="!funds.length"
        compact
        icon="aid"
        title="暂无奖助学金项目"
        :description="isStudent ? '老师发布项目后，且处于报名窗口内即可申请。' : '点击右上角「新建奖助学金」创建草稿，配置后发布。'"
      />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th>项目</th>
              <th>类型</th>
              <th>学年</th>
              <th>名额</th>
              <th>金额（元）</th>
              <th>申请窗口</th>
              <th>困难要求</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in funds" :key="item.id">
              <td>
                <strong>{{ item.itemName }}</strong>
                <small v-if="item.collegeName">{{ item.collegeName }}</small>
              </td>
              <td>{{ labelOf(fundTypeLabels, item.fundType) }}</td>
              <td>{{ item.academicYear }}</td>
              <td>{{ item.quota === 0 ? '不限' : item.quota }}</td>
              <td>{{ moneyOf(item.amount) }}</td>
              <td>
                {{ formatDate(item.startDate) }}
                <small>截止 {{ formatDate(item.endDate) }}</small>
              </td>
              <td>{{ labelOf(difficultyLabels, item.difficultyLevel) }}</td>
              <td>
                <span class="aid-status" :class="fundTone(item.status)">{{ item.statusText || '未知' }}</span>
              </td>
              <td>
                <div class="crud-row-actions">
                  <template v-if="isStudent">
                    <AppButton
                      v-if="item.status === 1 && canApplyAid && !myAppliedFundIds.has(item.id)"
                      size="s"
                      variant="primary"
                      @click="openApply(item)"
                    >
                      申请
                    </AppButton>
                    <span v-else-if="item.status === 1 && myAppliedFundIds.has(item.id)" class="aid-muted">
                      已申请
                    </span>
                    <span v-else class="aid-muted">—</span>
                  </template>
                  <template v-else>
                    <AppButton v-if="canUpdateFund && item.status === 0" size="s"
                      @click="openFundEdit(item)">编辑</AppButton>
                    <AppButton v-if="canOperateFund && item.status === 0" size="s" variant="primary"
                      @click="fundAction(item, 'publish')">发布</AppButton>
                    <AppButton v-if="canOperateFund && item.status === 1" size="s" variant="primary"
                      @click="fundAction(item, 'start')">开始审核</AppButton>
                    <AppButton v-if="canOperateFund && item.status === 2" size="s" variant="primary"
                      @click="fundAction(item, 'finish')">结束</AppButton>
                    <AppButton v-if="canDeleteFund && item.status === 0" size="s" variant="danger"
                      @click="fundAction(item, 'delete')">删除</AppButton>
                  </template>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <AppPagination
        v-if="fundTotal"
        :page-num="fundPage"
        :page-size="fundPageSize"
        :total="fundTotal"
        :disabled="fundLoading"
        @update:page-num="(next: number) => { fundPage = next; loadFunds() }"
        @update:page-size="(next: number) => { fundPageSize = next; fundPage = 1; loadFunds() }"
      />
    </AppCard>

    <!-- 奖助学金申请 / 审核 -->
    <AppCard v-else-if="tab === 'applications'" class="section" divided>
      <form class="crud-toolbar" role="search" @submit.prevent="searchApplications">
        <AppInput v-model="appKeyword" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="学生姓名" />
        <label class="crud-field crud-toolbar__field">
          <span>状态</span>
          <select v-model.number="appStatus" @change="searchApplications">
            <option :value="null">全部状态</option>
            <option :value="0">待评议</option>
            <option :value="1">待学院审核</option>
            <option :value="2">待学院复审</option>
            <option :value="3">已通过</option>
            <option :value="4">未通过</option>
          </select>
        </label>
        <div class="crud-toolbar__actions">
          <AppButton type="submit">查询</AppButton>
          <AppButton variant="ghost" @click="resetApplications">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="appLoading && !applications.length" :lines="6" height="3rem" />
      <AppErrorState v-else-if="appError" :error="appError" title="申请列表加载失败"
        @retry="loadApplications" />
      <AppEmptyState
        v-else-if="!applications.length"
        compact
        icon="aid"
        title="暂无申请"
        :description="isStudent ? '在「可申请项目」中选择报名中的项目提交申请。' : '学生提交申请后出现在这里，拥有审核权限即可通过或驳回。'"
      />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th v-if="!isStudent">学生</th>
              <th>项目</th>
              <th>困难等级</th>
              <th>金额（元）</th>
              <th>申请理由</th>
              <th>申请时间</th>
              <th>状态</th>
              <th>审核意见</th>
              <th>详情</th>
              <th v-if="!isStudent">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in applications" :key="row.id">
              <td v-if="!isStudent">
                <strong>{{ row.studentName || '—' }}</strong>
                <small>{{ row.className || '—' }}</small>
              </td>
              <td>{{ row.itemName || '—' }}</td>
              <td>{{ labelOf(difficultyLabels, row.difficultyLevel) }}</td>
              <td>{{ moneyOf(row.amount) }}</td>
              <td class="aid-reason" :title="row.reason">{{ row.reason }}</td>
              <td>{{ formatDateTime(row.createTime) }}</td>
              <td>
                <span class="aid-status" :class="appTone(row.status)">{{ row.statusText || '未知' }}</span>
              </td>
              <td class="aid-reason" :title="row.remark || ''">{{ row.remark || '—' }}</td>
              <td>
                <AppButton size="s" @click="openDetail(row, 'aid')">查看</AppButton>
              </td>
              <td v-if="!isStudent">
                <div class="crud-row-actions">
                  <AppButton v-if="canReviewAidRow(row)" size="s" variant="primary"
                    @click="openAidReview(row, 1)">通过</AppButton>
                  <AppButton v-if="canReviewAidRow(row)" size="s" variant="danger"
                    @click="openAidReview(row, 0)">驳回</AppButton>
                  <span v-if="!canReviewAidRow(row)" class="aid-muted">—</span>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <AppPagination
        v-if="appTotal"
        :page-num="appPage"
        :page-size="appPageSize"
        :total="appTotal"
        :disabled="appLoading"
        @update:page-num="(next: number) => { appPage = next; loadApplications() }"
        @update:page-size="(next: number) => { appPageSize = next; appPage = 1; loadApplications() }"
      />
    </AppCard>

    <!-- 困难认定 -->
    <AppCard v-else class="section" divided>
      <form class="crud-toolbar" role="search" @submit.prevent="searchDifficulties">
        <AppInput v-model="diffKeyword" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="学生姓名" />
        <label class="crud-field crud-toolbar__field">
          <span>状态</span>
          <select v-model.number="diffStatus" @change="searchDifficulties">
            <option :value="null">全部状态</option>
            <option :value="0">待评议</option>
            <option :value="1">待学院审核</option>
            <option :value="2">已认定</option>
            <option :value="3">未通过</option>
          </select>
        </label>
        <div class="crud-toolbar__actions">
          <AppButton type="submit">查询</AppButton>
          <AppButton variant="ghost" @click="resetDifficulties">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="diffLoading && !difficulties.length" :lines="6" height="3rem" />
      <AppErrorState v-else-if="diffError" :error="diffError" title="困难认定加载失败"
        @retry="loadDifficulties" />
      <AppEmptyState
        v-else-if="!difficulties.length"
        compact
        icon="aid"
        title="暂无困难认定记录"
        :description="isStudent ? '点击右上角「申请困难认定」提交家庭情况说明。' : '学生提交后由辅导员评议、学院审核认定等级。'"
      />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th v-if="!isStudent">学生</th>
              <th>申请理由</th>
              <th>认定等级</th>
              <th>状态</th>
              <th>申请时间</th>
              <th>审核意见</th>
              <th>详情</th>
              <th v-if="!isStudent">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in difficulties" :key="row.id">
              <td v-if="!isStudent">
                <strong>{{ row.studentName || '—' }}</strong>
                <small>{{ row.className || '—' }}</small>
              </td>
              <td class="aid-reason" :title="row.reason">{{ row.reason }}</td>
              <td>{{ labelOf(difficultyLabels, row.level) }}</td>
              <td>
                <span class="aid-status" :class="diffTone(row.status)">{{ row.statusText || '未知' }}</span>
              </td>
              <td>{{ formatDateTime(row.createTime) }}</td>
              <td class="aid-reason" :title="row.remark || ''">{{ row.remark || '—' }}</td>
              <td>
                <AppButton size="s" @click="openDetail(row, 'difficulty')">查看</AppButton>
              </td>
              <td v-if="!isStudent">
                <div class="crud-row-actions">
                  <AppButton v-if="canReviewDifficultyRow(row)" size="s" variant="primary"
                    @click="openDifficultyReview(row, 1)">通过</AppButton>
                  <AppButton v-if="canReviewDifficultyRow(row)" size="s" variant="danger"
                    @click="openDifficultyReview(row, 0)">驳回</AppButton>
                  <span v-if="!canReviewDifficultyRow(row)" class="aid-muted">—</span>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <AppPagination
        v-if="diffTotal"
        :page-num="diffPage"
        :page-size="diffPageSize"
        :total="diffTotal"
        :disabled="diffLoading"
        @update:page-num="(next: number) => { diffPage = next; loadDifficulties() }"
        @update:page-size="(next: number) => { diffPageSize = next; diffPage = 1; loadDifficulties() }"
      />
    </AppCard>

    <!-- 项目表单 -->
    <dialog ref="fundDialog" class="crud-dialog" aria-labelledby="aid-fund-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitFund">
        <header class="crud-dialog__header">
          <div>
            <h2 id="aid-fund-title" class="crud-dialog__title">
              {{ editingFund ? '编辑奖助学金' : '新建奖助学金' }}
            </h2>
            <p class="crud-dialog__desc">保存后为草稿；发布后学生在报名窗口内可申请。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeFundDialog">×</button>
        </header>

        <div class="crud-form">
          <AppInput v-model="fundForm.itemName" label="项目名称" required :maxlength="100" />
          <div class="aid-form-grid">
            <label v-if="isAdmin() && !editingFund" class="crud-field">
              <span>主办学院 <b aria-hidden="true">*</b></span>
              <select v-model.number="fundForm.collegeId">
                <option :value="null">请选择学院</option>
                <option v-for="item in colleges" :key="item.id" :value="item.id">
                  {{ item.collegeName }}
                </option>
              </select>
            </label>
            <label class="crud-field">
              <span>奖助学金类型</span>
              <select v-model="fundForm.fundType">
                <option value="" disabled>请选择类型</option>
                <option
                  v-for="(label, code) in fundTypeLabels"
                  :key="code"
                  :value="code"
                >
                  {{ label }}
                </option>
              </select>
            </label>
            <label class="crud-field">
              <span>所属学年</span>
              <select v-model="fundForm.academicYear">
                <option v-for="item in yearOptions" :key="item" :value="item">{{ item }}</option>
              </select>
            </label>
            <AppInput v-model="fundForm.quota" label="名额" inputmode="numeric" hint="0 = 不限" />
            <AppInput v-model="fundForm.amount" label="人均金额（元）" inputmode="decimal" required />
            <label class="crud-field">
              <span>所需困难等级</span>
              <select v-model="fundForm.difficultyLevel">
                <option value="">不限</option>
                <option
                  v-for="(label, code) in difficultyLabels"
                  :key="code"
                  :value="code"
                >
                  {{ label }}
                </option>
              </select>
            </label>
          </div>
          <div class="aid-form-grid">
            <label class="crud-field">
              <span>申请开始日期</span>
              <input v-model="fundForm.startDate" type="date" required>
            </label>
            <label class="crud-field">
              <span>申请截止日期</span>
              <input v-model="fundForm.endDate" type="date" required>
            </label>
          </div>
          <AppInput v-model="fundForm.remark" label="备注" :maxlength="500" />
          <p v-if="fundFormError" class="crud-form-error" role="alert">{{ fundFormError }}</p>
        </div>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeFundDialog">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="fundSaving">保存草稿</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 学生申请奖助学金 -->
    <dialog ref="applyDialog" class="crud-dialog" aria-labelledby="aid-apply-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitApply">
        <header class="crud-dialog__header">
          <div>
            <h2 id="aid-apply-title" class="crud-dialog__title">申请奖助学金</h2>
            <p class="crud-dialog__desc">
              {{ applyTarget?.itemName }} · {{ applyTarget ? moneyOf(applyTarget.amount) : '—' }} 元
              · 困难要求：{{ labelOf(difficultyLabels, applyTarget?.difficultyLevel) }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeApplyDialog">×</button>
        </header>
        <div class="crud-form">
          <label class="crud-field">
            <span>申请理由 <b aria-hidden="true">*</b></span>
            <textarea v-model="applyReason" rows="5" maxlength="1000"
              placeholder="请说明家庭经济情况与申请理由" />
          </label>
          <div class="crud-field">
            <span>证明材料（最多 {{ MAX_ATTACHMENTS }} 个）</span>
            <div class="aid-upload">
              <input ref="applyFileInput" type="file" multiple class="aid-upload__input"
                @change="onApplyFilesSelected">
              <AppButton size="s" :loading="applyUploading" @click="applyFileInput?.click()">
                添加附件
              </AppButton>
              <span class="aid-muted">支持图片 / PDF / Word / Excel / 压缩包</span>
            </div>
          </div>
          <ul v-if="applyFiles.length" class="aid-file-list">
            <li v-for="file in applyFiles" :key="file.url" class="aid-file">
              <span v-if="isImageFile(file)" class="aid-file__thumb">
                <img :src="file.url" :alt="file.name">
              </span>
              <span v-else class="aid-file__icon">{{ fileExt(file.name) }}</span>
              <div class="aid-file__info">
                <strong>{{ file.name }}</strong>
                <small>{{ formatFileSize(file.size) }}</small>
              </div>
              <button type="button" class="aid-file__link" @click="removeApplyFile(file.url)">移除</button>
            </li>
          </ul>
          <p v-if="applyError" class="crud-form-error" role="alert">{{ applyError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeApplyDialog">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="applying">提交申请</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 学生申请困难认定 -->
    <dialog ref="difficultyDialog" class="crud-dialog" aria-labelledby="aid-difficulty-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitDifficulty">
        <header class="crud-dialog__header">
          <div>
            <h2 id="aid-difficulty-title" class="crud-dialog__title">申请困难认定</h2>
            <p class="crud-dialog__desc">提交后由辅导员评议、学院审核认定等级；已有进行中的申请时不可重复提交。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeDifficultyDialog">×</button>
        </header>
        <div class="crud-form">
          <label class="crud-field">
            <span>家庭情况说明 <b aria-hidden="true">*</b></span>
            <textarea v-model="difficultyReason" rows="5" maxlength="1000"
              placeholder="请说明家庭经济状况、困难原因等" />
          </label>
          <div class="crud-field">
            <span>证明材料（最多 {{ MAX_ATTACHMENTS }} 个）</span>
            <div class="aid-upload">
              <input ref="difficultyFileInput" type="file" multiple class="aid-upload__input"
                @change="onDifficultyFilesSelected">
              <AppButton size="s" :loading="difficultyUploading" @click="difficultyFileInput?.click()">
                添加附件
              </AppButton>
              <span class="aid-muted">支持图片 / PDF / Word / Excel / 压缩包</span>
            </div>
          </div>
          <ul v-if="difficultyFiles.length" class="aid-file-list">
            <li v-for="file in difficultyFiles" :key="file.url" class="aid-file">
              <span v-if="isImageFile(file)" class="aid-file__thumb">
                <img :src="file.url" :alt="file.name">
              </span>
              <span v-else class="aid-file__icon">{{ fileExt(file.name) }}</span>
              <div class="aid-file__info">
                <strong>{{ file.name }}</strong>
                <small>{{ formatFileSize(file.size) }}</small>
              </div>
              <button type="button" class="aid-file__link" @click="removeDifficultyFile(file.url)">移除</button>
            </li>
          </ul>
          <p v-if="difficultyError" class="crud-form-error" role="alert">{{ difficultyError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeDifficultyDialog">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="difficultySaving">提交申请</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 审核 -->
    <dialog ref="reviewDialog" class="crud-dialog" aria-labelledby="aid-review-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitReview">
        <header class="crud-dialog__header">
          <div>
            <h2 id="aid-review-title" class="crud-dialog__title">
              {{ reviewResult === 1 ? '通过' : '驳回' }}{{ reviewTarget?.bizType === 'aid' ? '奖助学金申请' : '困难认定' }}
            </h2>
            <p class="crud-dialog__desc">
              {{ reviewTargetName }} · 当前状态 {{ reviewTarget?.row.statusText || '—' }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeReviewDialog">×</button>
        </header>
        <div class="crud-form">
          <label
            v-if="reviewTarget?.bizType === 'difficulty' && reviewResult === 1 && reviewLevel === 2"
            class="crud-field"
          >
            <span>认定困难等级 <b aria-hidden="true">*</b></span>
            <select v-model="reviewLevelCode">
              <option value="">请选择等级</option>
              <option v-for="(label, code) in difficultyLabels" :key="code" :value="code">
                {{ label }}
              </option>
            </select>
          </label>
          <label class="crud-field">
            <span>审核意见{{ reviewResult === 0 ? '（驳回必填）' : '' }}</span>
            <textarea v-model="reviewOpinion" rows="4" maxlength="500" />
          </label>
          <p v-if="reviewError" class="crud-form-error" role="alert">{{ reviewError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeReviewDialog">取消</AppButton>
          <AppButton
            type="submit"
            :variant="reviewResult === 1 ? 'primary' : 'danger'"
            :loading="reviewSaving"
          >
            确认{{ reviewResult === 1 ? '通过' : '驳回' }}
          </AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 申请详情：学生填写内容 + 证明材料预览/下载 -->
    <dialog ref="detailDialog" class="crud-dialog aid-detail" aria-labelledby="aid-detail-title">
      <article class="crud-dialog__body">
        <header class="crud-dialog__header">
          <div>
            <h2 id="aid-detail-title" class="crud-dialog__title">
              {{ detailKind === 'aid' ? '奖助学金申请详情' : '困难认定详情' }}
            </h2>
            <p class="crud-dialog__desc">
              {{ detailRow?.studentName || '—' }} · {{ detailRow?.className || '—' }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeDetailDialog">×</button>
        </header>

        <div class="aid-detail__grid">
          <p><span>学生</span><strong>{{ detailRow?.studentName || '—' }}</strong></p>
          <p><span>班级</span><strong>{{ detailRow?.className || '—' }}</strong></p>
          <template v-if="detailAid">
            <p><span>项目</span><strong>{{ detailAid.itemName || '—' }}</strong></p>
            <p><span>困难等级</span><strong>{{ labelOf(difficultyLabels, detailAid.difficultyLevel) }}</strong></p>
            <p><span>金额（元）</span><strong>{{ moneyOf(detailAid.amount) }}</strong></p>
          </template>
          <template v-else>
            <p><span>认定等级</span><strong>{{ labelOf(difficultyLabels, detailDifficulty?.level) }}</strong></p>
          </template>
          <p><span>状态</span><strong>{{ detailRow?.statusText || '未知' }}</strong></p>
          <p><span>申请时间</span><strong>{{ formatDateTime(detailRow?.createTime) }}</strong></p>
          <p><span>审核意见</span><strong>{{ detailRow?.remark || '—' }}</strong></p>
        </div>

        <section class="aid-detail__section">
          <h3>申请内容</h3>
          <div class="aid-detail__reason">{{ detailRow?.reason || '—' }}</div>
        </section>

        <section class="aid-detail__section">
          <h3>证明材料（{{ detailAttachments.length }}）</h3>
          <ul v-if="detailAttachments.length" class="aid-file-list">
            <li v-for="file in detailAttachments" :key="file.url" class="aid-file">
              <span v-if="isImageFile(file)" class="aid-file__thumb">
                <img :src="file.url" :alt="file.name">
              </span>
              <span v-else class="aid-file__icon">{{ fileExt(file.name) }}</span>
              <div class="aid-file__info">
                <strong>{{ file.name }}</strong>
                <small>{{ formatFileSize(file.size) }}</small>
              </div>
              <div class="aid-file__actions">
                <button type="button" class="aid-file__link" @click="openFilePreview(file)">预览</button>
                <a class="aid-file__link" :href="downloadUrl(file)" :download="file.name">下载</a>
              </div>
            </li>
          </ul>
          <p v-else class="aid-muted">未上传证明材料</p>
        </section>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeDetailDialog">关闭</AppButton>
        </footer>
      </article>
    </dialog>

    <FilePreviewDialog ref="previewDialog" />
  </div>
</template>

<style scoped>
.section {
  margin-top: var(--space-4);
}

.aid-tabs {
  display: flex;
  gap: var(--space-2);
  flex-wrap: wrap;
  margin-bottom: var(--space-4);
}

.aid-tabs__btn {
  min-height: 2.25rem;
  padding: 0 var(--space-4);
  color: var(--color-text-secondary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-pill);
}

.aid-tabs__btn.is-active {
  color: var(--color-brand);
  background: var(--color-bg-selected);
  border-color: var(--color-brand);
}

.aid-status {
  display: inline-block;
  padding: 2px var(--space-2);
  border-radius: var(--radius-pill);
  font-size: var(--font-size-xs);
}

.aid-status.is-draft {
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
}

.aid-status.is-open,
.aid-status.is-done {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.aid-status.is-pending,
.aid-status.is-processing {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.aid-status.is-reject {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.aid-muted {
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}

.aid-reason {
  max-width: 18rem;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.aid-form-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
  gap: var(--space-3);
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

/* --- 附件上传 / 详情 ------------------------------------------------------ */
.aid-upload {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
}

.aid-upload__input {
  display: none;
}

.aid-file-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: var(--space-2) 0 0;
  padding: 0;
  list-style: none;
}

.aid-file {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-2) var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.aid-file__thumb {
  display: block;
  flex: 0 0 auto;
  width: 40px;
  height: 40px;
  overflow: hidden;
  border-radius: var(--radius-xs);
}

.aid-file__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.aid-file__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 40px;
  height: 40px;
  font-size: 10px;
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-secondary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-xs);
}

.aid-file__info {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.aid-file__info strong {
  overflow: hidden;
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.aid-file__info small {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.aid-file__actions {
  display: flex;
  flex: 0 0 auto;
  gap: var(--space-2);
}

.aid-file__link {
  display: inline-flex;
  align-items: center;
  min-height: 32px;
  padding: 0;
  font: inherit;
  font-size: var(--font-size-s);
  color: var(--color-brand);
  text-decoration: none;
  background: transparent;
  border: 0;
  cursor: pointer;
}

.aid-file__link:hover {
  text-decoration: underline;
}

.aid-detail {
  width: min(46rem, calc(100vw - 2rem));
}

.aid-detail__grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
  gap: var(--space-3);
  padding: var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.aid-detail__grid p {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 0;
}

.aid-detail__grid span {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.aid-detail__grid strong {
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  overflow-wrap: anywhere;
}

.aid-detail__section {
  margin-top: var(--space-4);
}

.aid-detail__section h3 {
  margin: 0 0 var(--space-2);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-secondary);
}

.aid-detail__reason {
  max-height: 14rem;
  padding: var(--space-3);
  overflow-y: auto;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
  line-height: var(--line-height-relaxed);
}
</style>
