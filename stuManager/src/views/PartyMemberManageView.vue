<script setup lang="ts">
/**
 * 组织管理（/party）—— 按支部查看入党流程档案的教师端工作台。
 *
 * 【后的业务形状】五阶段三十九步、材料图片审核制：
 *   学生上传材料 → 辅导员/书记逐张审核（通过/打回）→ 学生提交阶段 →
 *   书记/院长推进阶段（推进闸：必答步骤的每张已传材料全部过审）。
 * 因此本页三件事：**看流程走到哪、审材料、推进阶段**（外加建档/编辑/删除）。
 *
 * 【口径与权限（均来自后端，前端只做显隐）】
 *   - 列表固定 profileType=1（入党流程档案；已下线团员档案）；
 *   - 「身份」列用 derivedIdentityText（由流程阶段推导），与「当前阶段」永不矛盾；
 *   - 审核材料要 party:material:audit；推进要 party:process:advance（书记/院长）；
 *   - 推进只在"阶段已提交待审"时可点；材料没全过审时后端会返回
 *     「以下材料未审核通过：×、×」，原文透出，不在前端猜。
 *
 * 【写后回读】审核/推进/建档/编辑/删除成功后都重新拉取列表与详情，状态以服务端为准。
 */
import { computed, onMounted, reactive, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppInput from '@/components/AppInput.vue'
import StudentAffairsHeader from '@/components/affairs/StudentAffairsHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { fetchClassOptions, fetchCollegeOptions, type ClassOption, type CollegeOption } from '@/api/endpoints/edu'
import {
  addPartyMaterial,
  advancePartyProcess,
  auditMaterial,
  branchOptions,
  commitPartyImport,
  createPartyProfile,
  deletePartyProfile,
  downloadPartyImportTemplate,
  fetchPartyStages,
  getDevelopDetail,
  pagePartyProfiles,
  previewPartyImport,
  updatePartyProfile,
  type PartyDevelopDetailVO,
  type PartyDevelopStageVO,
  type PartyDevelopStepVO,
  type PartyImportMode,
  type PartyImportPreview,
  type PartyImportResult,
  type PartyMaterialVO,
  type PartyProfileForm,
  type PartyProfileVO,
  type PartyStageVO,
} from '@/api/endpoints/party'
import { uploadFile } from '@/api/endpoints/file'
import { fetchStudents, type StudentVO } from '@/api/endpoints/student'
import { fetchUserOptions, type UserOption } from '@/api/endpoints/user'
import { useAsync } from '@/composables/useAsync'
import { useConfirm } from '@/composables/useConfirm'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { formatDateTime } from '@/utils/format'

const userStore = useUserStore()
const toast = useToast()
const confirm = useConfirm()

const canCreate = computed(() => userStore.hasPerm('party:profile:add'))
const canUpdate = computed(() => userStore.hasPerm('party:profile:update'))
const canDelete = computed(() => userStore.hasPerm('party:profile:delete'))
const canAudit = computed(() => userStore.hasPerm('party:material:audit'))
const canAdvance = computed(() => userStore.hasPerm('party:process:advance'))

// ---------------------------------------------------------------------------
// 列表
// ---------------------------------------------------------------------------
const keyword = ref('')
const stage = ref('')
const stageStatus = ref('')
const collegeId = ref('')
const classId = ref('')
const branch = ref('')
const pageNum = ref(1)
const pageSize = ref(10)

const stages = ref<PartyStageVO[]>([])
const colleges = ref<CollegeOption[]>([])
const classes = ref<ClassOption[]>([])
const branches = ref<string[]>([])
const branchesLoading = ref(true)

function queryParams(): Record<string, unknown> {
  return {
    profileType: 1, // 本页只看入党流程档案
    keyword: keyword.value.trim() || undefined,
    currentStage: stage.value ? Number(stage.value) : undefined,
    currentStageStatus: stageStatus.value === '' ? undefined : Number(stageStatus.value),
    filterCollegeId: collegeId.value ? Number(collegeId.value) : undefined,
    filterClassId: classId.value ? Number(classId.value) : undefined,
    branchName: branch.value || undefined,
    pageNum: pageNum.value,
    pageSize: pageSize.value,
  }
}

const list = useAsync((signal) => pagePartyProfiles(queryParams() as never, { signal }))

const rows = computed<PartyProfileVO[]>(() => list.data.value?.records ?? [])
const total = computed(() => list.data.value?.total ?? 0)
const refreshing = computed(() => list.loading.value && list.settled.value)

const reload = (): Promise<void> => list.run()

function search(): void {
  pageNum.value = 1
  void reload()
}

/** 点击支部卡片：切换当前支部并回到第一页。 */
function selectBranch(name: string): void {
  branch.value = name
  pageNum.value = 1
  void reload()
}

function resetFilters(): void {
  keyword.value = ''
  stage.value = ''
  stageStatus.value = ''
  collegeId.value = ''
  classId.value = ''
  branch.value = ''
  search()
}

function changePageNum(next: number): void {
  pageNum.value = next
  void reload()
}

function changePageSize(next: number): void {
  pageSize.value = next
  pageNum.value = 1
  void reload()
}

/** 阶段状态色调（0进行中 1待审 2已完成；null=未到） */
function stageTone(status: number | null | undefined): string {
  if (status === 2) return 'tag--ok'
  if (status === 1) return 'tag--pending'
  if (status === 0) return 'tag--running'
  return 'tag--off'
}

function stageStatusText(status: number | null | undefined): string {
  if (status === 2) return '已通过'
  if (status === 1) return '待审核'
  if (status === 0) return '进行中'
  return '未到'
}

/** 材料审核状态色调（0待审 1通过 2打回） */
function auditTone(status: number | null | undefined): string {
  if (status === 1) return 'tag--ok'
  if (status === 2) return 'tag--danger'
  return 'tag--pending'
}

// ---------------------------------------------------------------------------
// 建档 / 编辑
// ---------------------------------------------------------------------------
const formDialog = ref<HTMLDialogElement | null>(null)
const editingId = ref<number | null>(null)
const formError = ref('')
const studentKeyword = ref('')
const studentOptions = ref<StudentVO[]>([])
const loadingStudents = ref(false)
const teacherOptions = ref<UserOption[]>([])
const form = reactive({
  personType: 2,
  studentId: '',
  userId: '',
  profileType: 1,
  currentStage: '1',
  branchName: '',
  joinDate: '',
  remark: '',
})
const { pending: saving, guard: guardSave } = useSubmitGuard()

async function loadStudents(): Promise<void> {
  loadingStudents.value = true
  try {
    const page = await fetchStudents({
      keyword: studentKeyword.value.trim() || undefined,
      pageNum: 1,
      pageSize: 50,
      status: 0,
    })
    studentOptions.value = page.records ?? []
  } catch {
    studentOptions.value = []
  } finally {
    loadingStudents.value = false
  }
}

async function openCreate(): Promise<void> {
  editingId.value = null
  Object.assign(form, {
    personType: 2,
    studentId: '',
    userId: '',
    profileType: 1,
    currentStage: '1',
    // 从某个支部进入时，新建档案默认落到这个支部；避免保存后被当前支部筛选"藏"起来。
    branchName: branch.value,
    joinDate: '',
    remark: '',
  })
  formError.value = ''
  studentKeyword.value = ''
  formDialog.value?.showModal()
  await Promise.all([loadStudents(), loadTeacherOptions()])
}

async function loadTeacherOptions(): Promise<void> {
  try {
    teacherOptions.value = await fetchUserOptions(1)
  } catch {
    teacherOptions.value = []
  }
}

function openEdit(row: PartyProfileVO): void {
  editingId.value = row.id
  Object.assign(form, {
    personType: row.personType ?? 2,
    studentId: row.studentId ? String(row.studentId) : '',
    userId: '',
    profileType: row.profileType,
    currentStage: row.currentStage ? String(row.currentStage) : '1',
    branchName: row.branchName ?? '',
    joinDate: row.joinDate ?? '',
    remark: row.remark ?? '',
  })
  formError.value = ''
  formDialog.value?.showModal()
}

function closeForm(): void {
  formDialog.value?.close()
}

async function submitForm(): Promise<void> {
  const payload: PartyProfileForm = {
    profileType: form.profileType,
    branchName: form.branchName.trim() || undefined,
    joinDate: form.joinDate || undefined,
    remark: form.remark.trim() || undefined,
  }
  if (!editingId.value) {
    payload.personType = form.personType
    // 学生、教师都支持起始阶段；学生写 party_process，教师写 party_profile.current_stage
    payload.currentStage = Number(form.currentStage)
    if (form.personType === 2) {
      if (!form.studentId) {
        formError.value = '请选择学生'
        return
      }
      payload.studentId = Number(form.studentId)
    } else {
      if (!form.userId) {
        formError.value = '请选择教师账号'
        return
      }
      payload.userId = Number(form.userId)
    }
  }
  await guardSave(async () => {
    formError.value = ''
    try {
      if (editingId.value) {
        await updatePartyProfile(editingId.value, payload)
        toast.success('档案已更新')
      } else {
        await createPartyProfile(payload)
        toast.success('档案已建立')
      }
      closeForm()
      // 保存后的档案必须可见：如果当前正筛着某个支部，而新档案落到别的支部（或没填支部），
      // 自动把筛选切到新档案所属支部；没填支部时退回"全部支部"。
      const savedBranch = payload.branchName ?? ''
      if (branch.value && savedBranch !== branch.value) {
        branch.value = savedBranch
      }
      await Promise.all([reload(), loadBranches()])
    } catch (caught) {
      formError.value = caught instanceof Error ? caught.message : '保存失败，请稍后重试'
    }
  })
}

async function loadBranches(): Promise<void> {
  branchesLoading.value = true
  try {
    branches.value = await branchOptions()
  } catch {
    branches.value = []
  } finally {
    branchesLoading.value = false
  }
}

// ---------------------------------------------------------------------------
// 批量导入党员档案（下载模板 → 预览校验 → 整批写入）
// ---------------------------------------------------------------------------
const importDialog = ref<HTMLDialogElement | null>(null)
const importFileInput = ref<HTMLInputElement | null>(null)
const importStep = ref<1 | 2 | 3>(1)
const importMode = ref<PartyImportMode>('SKIP_EXISTING')
const importFile = ref<File | null>(null)
const importPreview = ref<PartyImportPreview | null>(null)
const importResult = ref<PartyImportResult | null>(null)
const importError = ref('')
const importPreviewing = ref(false)
const importDownloading = ref(false)
const { pending: importCommitting, guard: guardImportCommit } = useSubmitGuard()

const importFileSizeText = computed(() => {
  if (!importFile.value) return ''
  const size = importFile.value.size
  return size >= 1024 * 1024 ? `${(size / 1024 / 1024).toFixed(1)} MB` : `${Math.ceil(size / 1024)} KB`
})

const importIssues = computed(() => importResult.value?.issues ?? importPreview.value?.issues ?? [])

function openImport(): void {
  importStep.value = 1
  importMode.value = 'SKIP_EXISTING'
  importFile.value = null
  importPreview.value = null
  importResult.value = null
  importError.value = ''
  if (importFileInput.value) importFileInput.value.value = ''
  importDialog.value?.showModal()
}

function closeImport(): void {
  importDialog.value?.close()
}

function pickImportFile(): void {
  if (importPreviewing.value || importCommitting.value) return
  importFileInput.value?.click()
}

async function onImportFileSelected(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const selected = input.files?.[0]
  input.value = ''
  if (!selected || importPreviewing.value || importCommitting.value) return
  if (!/\.(xlsx|xls)$/i.test(selected.name)) {
    importError.value = '请选择 .xlsx 或 .xls 文件'
    return
  }
  if (selected.size > 10 * 1024 * 1024) {
    importError.value = '文件不能超过 10MB'
    return
  }
  importFile.value = selected
  importPreview.value = null
  importResult.value = null
  importError.value = ''
  await runImportPreview()
}

async function runImportPreview(): Promise<void> {
  const file = importFile.value
  if (!file || importPreviewing.value) return
  importPreviewing.value = true
  importError.value = ''
  importResult.value = null
  try {
    importPreview.value = await previewPartyImport(file, importMode.value)
    importStep.value = 2
  } catch (caught) {
    importError.value = caught instanceof Error ? caught.message : '预览失败，请稍后重试'
  } finally {
    importPreviewing.value = false
  }
}

function changeImportMode(mode: PartyImportMode): void {
  if (importMode.value === mode) return
  importMode.value = mode
  if (importFile.value) void runImportPreview()
}

async function downloadImportTemplate(): Promise<void> {
  importDownloading.value = true
  try {
    const blob = await downloadPartyImportTemplate()
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = '党员档案导入模板.xlsx'
    link.click()
    URL.revokeObjectURL(url)
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '模板下载失败')
  } finally {
    importDownloading.value = false
  }
}

async function commitImport(): Promise<void> {
  const file = importFile.value
  if (!file || !importPreview.value?.canCommit) return
  await guardImportCommit(async () => {
    importError.value = ''
    try {
      const result = await commitPartyImport(file, importMode.value)
      importResult.value = result
      importStep.value = 3
      if (result.committed) {
        toast.success(`已导入 ${result.created} 人${result.skipped ? `，跳过 ${result.skipped} 人` : ''}`)
      } else {
        toast.warning('本次未写入任何数据，请查看问题明细')
      }
      await Promise.all([reload(), loadBranches()])
    } catch (caught) {
      importError.value = caught instanceof Error ? caught.message : '导入失败，请稍后重试'
    }
  })
}

// ---------------------------------------------------------------------------
// 删除 / 推进
// ---------------------------------------------------------------------------
async function remove(row: PartyProfileVO): Promise<void> {
  const name = row.personName ?? row.studentName ?? '该档案'
  const accepted = await confirm.ask({
    title: '删除党团档案',
    message: `确定删除「${name}」的入党流程档案吗？删除后进入回收站，可由管理员恢复。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!accepted) return
  try {
    await deletePartyProfile(row.id)
    toast.success('档案已删除')
    await loadBranches()
    if (branch.value && !branches.value.includes(branch.value)) branch.value = ''
    await reload()
  } catch {
    // 统一请求层已展示后端文案
  }
}

async function advance(row: PartyProfileVO): Promise<void> {
  const name = row.personName ?? row.studentName ?? '该学生'
  const accepted = await confirm.ask({
    title: '推进阶段',
    message: `确定把「${name}」从「${row.currentStageText ?? '当前阶段'}」推进到下一阶段吗？推进后本阶段材料锁定为历史。`,
    confirmText: '推进',
  })
  if (!accepted) return
  try {
    await advancePartyProcess(row.id)
    toast.success('已推进到下一阶段')
    await Promise.all([reload(), detailProfile.value?.id === row.id ? loadDetail(row.id) : Promise.resolve()])
  } catch {
    // 未过审/未提交时后端返回明确文案（如「以下材料未审核通过：×」），直接透出
  }
}

// ---------------------------------------------------------------------------
// 详情（五阶段 × 步骤 × 材料审查）
// ---------------------------------------------------------------------------
const detailDialog = ref<HTMLDialogElement | null>(null)
const detailProfile = ref<PartyProfileVO | null>(null)
const detail = ref<PartyDevelopDetailVO | null>(null)
const detailLoading = ref(false)
const detailError = ref<Error | null>(null)
const rejectingId = ref<number | null>(null)
const rejectOpinion = ref('')
const auditPendingId = ref<number | null>(null)

// 详情弹窗两个页签：默认个人信息，党员材料在第二个
const detailTab = ref<'profile' | 'materials'>('profile')

// 材料上传（教师/书记代传，或学生补传历史阶段）
const MAX_MATERIALS_PER_STEP = 9
const canUpload = computed(() => userStore.hasPerm('party:material:add'))
const uploadInput = ref<HTMLInputElement | null>(null)
const uploadStepId = ref<number | null>(null)
const uploadingStepId = ref<number | null>(null)

const uploadStep = computed<PartyDevelopStepVO | null>(() => {
  if (uploadStepId.value === null) return null
  for (const stage of detail.value?.stages ?? []) {
    const hit = stage.steps.find((step) => step.stepId === uploadStepId.value)
    if (hit) return hit
  }
  return null
})

/** 材料可补传的最高阶段：终态=6；否则取详情当前阶段 */
const detailMaxStage = computed<number>(() => {
  if (!detail.value) return 0
  if (detail.value.finished) return 6
  return detail.value.currentStage ?? 6
})

function canUploadStep(stage: number): boolean {
  return canUpload.value && stage <= detailMaxStage.value
}

function pickUpload(step: PartyDevelopStepVO): void {
  uploadStepId.value = step.stepId
  uploadInput.value?.click()
}

async function onUploadSelected(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const files = [...(input.files ?? [])]
  input.value = ''
  const step = uploadStep.value
  const profileId = detail.value?.profileId
  if (!files.length || !step || !profileId || uploadingStepId.value !== null) return
  if (step.materials.length + files.length > MAX_MATERIALS_PER_STEP) {
    toast.warning(`「${step.stepName}」最多上传 ${MAX_MATERIALS_PER_STEP} 张，当前已有 ${step.materials.length} 张`)
    return
  }
  uploadingStepId.value = step.stepId
  try {
    for (const file of files) {
      const uploaded = await uploadFile(file)
      await addPartyMaterial({
        profileId,
        stepId: step.stepId,
        imageUrl: uploaded.url,
        title: step.stepName,
      })
    }
    toast.success(`「${step.stepName}」已上传 ${files.length} 张材料`)
    await Promise.all([loadDetail(profileId), reload()])
  } catch {
    // 统一请求层已展示后端文案
  } finally {
    uploadingStepId.value = null
  }
}

// ---------------------------------------------------------------------------
// 两级浏览（按需求）：大阶段是一级，点开才出现小步骤；步骤行**不直接显示图片**，
// 点该行右侧「查看材料（N）」弹出该步骤的材料窗口（图片 + 审核按钮）。
// 39 步一次铺开图片会淹没重点，弹窗也保证审核时视线集中。
// ---------------------------------------------------------------------------
const openedStages = ref<Record<number, boolean>>({})

/** 大阶段是否展开（默认只展开当前停留阶段，其余折叠） */
function isStageOpen(stage: number, status: number | null | undefined): boolean {
  if (stage in openedStages.value) return openedStages.value[stage]
  return status === 0 || status === 1
}

function toggleStageOpen(stage: number, status: number | null | undefined): void {
  openedStages.value = { ...openedStages.value, [stage]: !isStageOpen(stage, status) }
}

/** 材料弹窗：存 stepId 而不是对象引用 —— 审核后 reload，弹窗内容自动跟着刷新 */
const materialsStepId = ref<number | null>(null)
const materialsDialog = ref<HTMLDialogElement | null>(null)

const materialsStep = computed<PartyDevelopStepVO | null>(() => {
  if (materialsStepId.value === null) return null
  for (const stage of detail.value?.stages ?? []) {
    const hit = stage.steps.find((step) => step.stepId === materialsStepId.value)
    if (hit) return hit
  }
  return null
})

const materialsStageText = computed<string>(() => {
  if (materialsStepId.value === null) return ''
  for (const stage of detail.value?.stages ?? []) {
    if (stage.steps.some((step) => step.stepId === materialsStepId.value)) return stage.stageText
  }
  return ''
})

function openMaterials(stepId: number): void {
  materialsStepId.value = stepId
  rejectingId.value = null
  rejectOpinion.value = ''
  materialsDialog.value?.showModal()
}

function closeMaterials(): void {
  materialsDialog.value?.close()
}

/** 步骤行的审核概览（不展开图片也能看出有没有待审/被打回） */
function stepAuditSummary(materials: PartyMaterialVO[]): string {
  if (!materials.length) return '无材料'
  const pending = materials.filter((m) => m.auditStatus === 0).length
  const rejected = materials.filter((m) => m.auditStatus === 2).length
  const passed = materials.filter((m) => m.auditStatus === 1).length
  const parts: string[] = []
  if (pending) parts.push(`待审 ${pending}`)
  if (rejected) parts.push(`打回 ${rejected}`)
  if (passed) parts.push(`已过 ${passed}`)
  return parts.join(' · ')
}

/** 大阶段行摘要：几步有材料 / 共几张 / 待审几张 */
function stageSummary(stage: PartyDevelopStageVO): string {
  const steps = stage.steps
  const withMaterial = steps.filter((s) => s.materials.length > 0).length
  const materialCount = steps.reduce((sum, s) => sum + s.materials.length, 0)
  const pending = steps.reduce((sum, s) => sum + s.materials.filter((m) => m.auditStatus === 0).length, 0)
  return `${withMaterial}/${steps.length} 步有材料 · 共 ${materialCount} 张${pending ? ` · 待审 ${pending} 张` : ''}`
}

async function loadDetail(profileId: number): Promise<void> {
  detailLoading.value = true
  detailError.value = null
  try {
    detail.value = await getDevelopDetail(profileId)
  } catch (caught) {
    detail.value = null
    detailError.value = caught instanceof Error ? caught : new Error('流程详情加载失败')
  } finally {
    detailLoading.value = false
  }
}

async function openDetail(row: PartyProfileVO): Promise<void> {
  detailTab.value = 'profile'
  detailProfile.value = row
  detail.value = null
  rejectingId.value = null
  rejectOpinion.value = ''
  detailDialog.value?.showModal()
  await loadDetail(row.id)
}

function closeDetail(): void {
  detailDialog.value?.close()
}

async function audit(material: PartyMaterialVO, pass: boolean): Promise<void> {
  if (!pass && rejectingId.value !== material.id) {
    // 打回先展开意见输入（后端要求打回必须给原因）
    rejectingId.value = material.id
    rejectOpinion.value = ''
    return
  }
  const opinion = pass ? undefined : rejectOpinion.value.trim()
  if (!pass && !opinion) return
  auditPendingId.value = material.id
  try {
    await auditMaterial(material.id, { pass, opinion })
    toast.success(pass ? '材料已通过' : '材料已打回')
    rejectingId.value = null
    rejectOpinion.value = ''
    if (detailProfile.value) await loadDetail(detailProfile.value.id)
    await reload()
  } catch {
    // 后端文案已透出
  } finally {
    auditPendingId.value = null
  }
}

// ---------------------------------------------------------------------------
// 材料图片预览（原生 dialog：焦点陷阱 / Esc 关闭由浏览器提供）
// ---------------------------------------------------------------------------
const previewDialog = ref<HTMLDialogElement | null>(null)
const previewUrl = ref('')
const previewTitle = ref('')

function openPreview(material: PartyMaterialVO): void {
  previewUrl.value = material.imageUrl
  previewTitle.value = `${material.stepName ?? '材料'}${material.title ? ' · ' + material.title : ''}`
  previewDialog.value?.showModal()
}

function closePreview(): void {
  previewDialog.value?.close()
}

onMounted(async () => {
  const [, stageList, collegeList, classList] = await Promise.allSettled([
    reload(),
    fetchPartyStages(),
    fetchCollegeOptions(),
    fetchClassOptions(),
  ])
  if (stageList.status === 'fulfilled') stages.value = stageList.value
  if (collegeList.status === 'fulfilled') colleges.value = collegeList.value
  if (classList.status === 'fulfilled') classes.value = classList.value
  await loadBranches()
})
</script>

<template>
  <div class="party-page">
    <StudentAffairsHeader current="party"
      title="支部管理"
      description="先选择党支部，再查看该支部人员档案、审核材料、推进阶段。"
    >
      <template #actions>
        <AppRefreshButton label="刷新组织档案" :loading="refreshing" @click="reload" />
        <AppButton v-if="canCreate" @click="openImport">批量导入</AppButton>
        <AppButton v-if="canCreate" variant="primary" icon="plus" @click="openCreate">建档案</AppButton>
      </template>
    </StudentAffairsHeader>

    <AppCard class="branches" compact>
      <template #title>选择党支部</template>
      <div class="branch-grid" role="group" aria-label="党支部选择">
        <button
          type="button"
          class="branch-card"
          :class="{ 'is-active': branch === '' }"
          :aria-pressed="branch === ''"
          @click="selectBranch('')"
        >
          <strong>全部支部</strong>
          <small>查看所有支部人员</small>
        </button>
        <button
          v-for="item in branches"
          :key="item"
          type="button"
          class="branch-card"
          :class="{ 'is-active': branch === item }"
          :aria-pressed="branch === item"
          @click="selectBranch(item)"
        >
          <strong>{{ item }}</strong>
          <small>进入支部人员管理</small>
        </button>
      </div>
      <p v-if="branchesLoading" class="branch-empty">正在加载支部…</p>
      <p v-else-if="!branches.length" class="branch-empty">
        暂无支部。先点右上角「建档案」，在表单中填写支部名称；保存后这里会出现支部入口。
      </p>
    </AppCard>

    <AppCard class="filters" compact>
      <form class="filters__grid filter-bar" role="search" @submit.prevent="search">
        <AppInput
          v-model="keyword"
          label="姓名/学号"
          label-hidden
          name="keyword"
          type="search"
          icon="search"
          placeholder="按姓名或学号模糊查询"
        />
        <div class="select-field">
          <label for="filter-stage">阶段</label>
          <select id="filter-stage" v-model="stage" name="currentStage">
            <option value="">全部阶段</option>
            <option v-for="item in stages" :key="item.code" :value="String(item.code)">
              {{ item.text }}
            </option>
          </select>
        </div>
        <div class="select-field">
          <label for="filter-stage-status">状态</label>
          <select id="filter-stage-status" v-model="stageStatus" name="currentStageStatus">
            <option value="">全部状态</option>
            <option value="0">进行中</option>
            <option value="1">待审核</option>
          </select>
        </div>
        <div class="select-field">
          <label for="filter-college">学院</label>
          <select id="filter-college" v-model="collegeId" name="filterCollegeId">
            <option value="">全部学院</option>
            <option v-for="item in colleges" :key="item.id" :value="String(item.id)">
              {{ item.collegeName }}
            </option>
          </select>
        </div>
        <div class="select-field">
          <label for="filter-class">班级</label>
          <select id="filter-class" v-model="classId" name="filterClassId">
            <option value="">全部班级</option>
            <option v-for="item in classes" :key="item.id" :value="String(item.id)">
              {{ item.className }}
            </option>
          </select>
        </div>
        <div class="filters__actions">
          <AppButton type="submit" variant="primary">查询</AppButton>
          <AppButton @click="resetFilters">重置</AppButton>
        </div>
      </form>

    </AppCard>

    <AppCard class="party-list" divided>
      <template #title>支部人员</template>
      <template #description>
        <span v-if="list.loading.value && !list.settled.value">正在加载…</span>
        <span v-else-if="refreshing">正在更新数据…</span>
        <span v-else>{{ branch || '全部支部' }} · 共 {{ total }} 人</span>
      </template>

      <AppSkeleton v-if="list.loading.value && !list.settled.value" :lines="5" height="3rem" />
      <AppErrorState
        v-else-if="list.error.value"
        :error="list.error.value"
        title="党员档案加载失败"
        @retry="reload"
      />
      <AppEmptyState
        v-else-if="!rows.length"
        compact
        icon="party"
        title="暂无入党流程档案"
        description="可调整筛选条件，或点右上角「建档案」为学生/教师补录历史档案。"
      />
      <div v-else class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>姓名</th>
              <th>班级</th>
              <th>身份</th>
              <th>当前阶段</th>
              <th>材料进度</th>
              <th>支部</th>
              <th>登记时间</th>
              <th class="table__col-actions">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>
                <strong>{{ row.personName ?? row.studentName ?? '—' }}</strong>
                <small>{{ row.studentNo ?? row.personTypeText ?? '—' }}</small>
              </td>
              <td>{{ row.className ?? '—' }}</td>
              <td>
                <span class="tag tag--brand">{{ row.derivedIdentityText ?? '—' }}</span>
              </td>
              <td>
                <template v-if="row.finished">
                  <span class="tag tag--ok">流程已完成（正式党员）</span>
                </template>
                <template v-else-if="row.currentStage">
                  <span>{{ row.currentStageText }}</span>
                  <small>{{ stageStatusText(row.currentStageStatus) }}</small>
                </template>
                <span v-else>—</span>
              </td>
              <td>{{ row.stageProgressText ?? '—' }}</td>
              <td>{{ row.branchName ?? '—' }}</td>
              <td>{{ formatDateTime(row.createTime) }}</td>
              <td>
                <div class="row-actions">
                  <AppButton size="s" @click="openDetail(row)">查看材料</AppButton>
                  <AppButton
                    v-if="canAdvance && !row.finished && row.currentStageStatus === 1"
                    size="s"
                    variant="primary"
                    @click="advance(row)"
                  >
                    推进
                  </AppButton>
                  <AppButton v-if="canUpdate" size="s" variant="ghost" @click="openEdit(row)">编辑</AppButton>
                  <AppButton v-if="canDelete" size="s" variant="danger" @click="remove(row)">删除</AppButton>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <AppPagination
        v-if="total > 0"
        :page-num="pageNum"
        :page-size="pageSize"
        :total="total"
        :disabled="list.loading.value"
        @update:page-num="changePageNum"
        @update:page-size="changePageSize"
      />
    </AppCard>

    <!-- 建档 / 编辑 -->
    <dialog ref="formDialog" class="party-dialog" @close="formError = ''">
      <form class="party-dialog__shell" method="dialog" @submit.prevent="submitForm">
        <header>
          <div>
            <h2>{{ editingId ? '编辑党团档案' : '建档案' }}</h2>
          </div>
          <button type="button" aria-label="关闭" @click="closeForm">×</button>
        </header>

        <div class="party-dialog__body">
          <p v-if="formError" class="form-error" role="alert">{{ formError }}</p>

          <div class="form-grid">
            <fieldset class="form-field form-field--full" :disabled="!!editingId || saving">
              <legend>人员类型 <span class="form-required" aria-hidden="true">*</span></legend>
              <div class="radio-row">
                <label class="radio-option">
                  <input v-model="form.personType" type="radio" name="personType" :value="2">
                  <span>学生</span>
                </label>
                <label class="radio-option">
                  <input v-model="form.personType" type="radio" name="personType" :value="1">
                  <span>教师</span>
                </label>
              </div>
            </fieldset>

            <template v-if="!editingId">
              <div v-if="form.personType === 2" class="form-field form-field--full">
                <AppInput
                  v-model="studentKeyword"
                  label="查找学生"
                  name="studentKeyword"
                  type="search"
                  icon="search"
                  placeholder="姓名或学号，回车检索"
                  @enter="loadStudents"
                />
                <label class="select-field select-field--plain" for="form-student">
                  <span>选择学生 <span class="form-required" aria-hidden="true">*</span></span>
                  <select id="form-student" v-model="form.studentId" name="studentId" size="5">
                    <option value="">—</option>
                    <option v-for="item in studentOptions" :key="item.id" :value="String(item.id)">
                      {{ item.userNo }} {{ item.name }}（{{ item.className || '未分班' }}）
                    </option>
                  </select>
                </label>
                <span class="form-hint">
                  {{ loadingStudents ? '正在检索…' : `已列出 ${studentOptions.length} 名学生（仅数据范围内）` }}
                </span>
              </div>

              <div v-else class="form-field form-field--full">
                <label class="select-field select-field--plain" for="form-teacher">
                  <span>选择教师账号 <span class="form-required" aria-hidden="true">*</span></span>
                  <select id="form-teacher" v-model="form.userId" name="userId">
                    <option value="">—</option>
                    <option v-for="item in teacherOptions" :key="item.id" :value="String(item.id)">
                      {{ item.realName ?? item.username }}（{{ item.username }}）
                    </option>
                  </select>
                </label>
              </div>
            </template>

            <div v-if="!editingId" class="form-field">
              <label class="select-field select-field--plain" for="form-stage">
                <span>起始阶段</span>
                <select id="form-stage" v-model="form.currentStage" name="currentStage">
                  <option
                    v-for="item in stages.filter((s) => s.selectable || s.code === 6)"
                    :key="item.code"
                    :value="String(item.code)"
                  >
                    {{ item.code === 6 ? `${item.text}（终态）` : item.text }}
                  </option>
                </select>
              </label>
              <span class="form-hint">
                学生、教师均可补录起始阶段；选「正式党员（终态）」表示该人已是正式党员，
                学生不会再生成五阶段流程行。默认「入党申请」。
              </span>
            </div>

            <div class="form-field">
              <label class="form-label" for="form-branch">
                所在支部
              </label>
              <input
                id="form-branch"
                v-model="form.branchName"
                class="form-input"
                name="branchName"
                maxlength="100"
                list="branch-options"
                placeholder="选择或输入支部名称"
              >
              <datalist id="branch-options">
                <option v-for="item in branches" :key="item" :value="item" />
              </datalist>
            </div>

            <div class="form-field">
              <label class="form-label" for="form-join-date">
                入党/相关日期
              </label>
              <input
                id="form-join-date"
                v-model="form.joinDate"
                class="form-input"
                type="date"
                name="joinDate"
              >
            </div>

            <div class="form-field form-field--full">
              <label class="form-label" for="form-remark">备注</label>
              <textarea
                id="form-remark"
                v-model="form.remark"
                class="form-textarea"
                name="remark"
                rows="3"
                maxlength="500"
                placeholder="可填写补录说明、支部调整原因等"
              />
              <span class="form-hint">{{ form.remark.length }} / 500 字</span>
            </div>
          </div>
        </div>

        <footer>
          <AppButton @click="closeForm">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="saving">
            {{ editingId ? '保存修改' : '建档' }}
          </AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 批量导入党员档案 -->
    <dialog ref="importDialog" class="party-dialog party-dialog--import" @close="importError = ''">
      <div class="party-dialog__shell">
        <header>
          <div>
            <h2>批量导入党员档案</h2>
            <p>先下载模板填写，预览校验通过后再整批写入。</p>
          </div>
          <button type="button" aria-label="关闭" @click="closeImport">×</button>
        </header>

        <div class="party-dialog__body">
          <ol class="import-steps" aria-label="导入进度">
            <li :class="{ 'is-active': importStep === 1, 'is-done': importStep > 1 }">
              <span>1</span><strong>选择文件</strong>
            </li>
            <li :class="{ 'is-active': importStep === 2, 'is-done': importStep > 2 }">
              <span>2</span><strong>预览校验</strong>
            </li>
            <li :class="{ 'is-active': importStep === 3 }">
              <span>3</span><strong>导入结果</strong>
            </li>
          </ol>

          <p v-if="importError" class="form-error" role="alert">{{ importError }}</p>

          <template v-if="importStep === 1">
            <section class="import-block">
              <div class="import-block__head">
                <strong>1. 下载模板</strong>
                <AppButton size="s" :loading="importDownloading" @click="downloadImportTemplate">
                  下载模板
                </AppButton>
              </div>
              <p class="form-hint">
                模板包含“党员档案 / 填写说明 / 支部参照 / 阶段参照”。名单中的“预备党员”填 5，“正式党员”填 6。
              </p>
            </section>

            <section class="import-block">
              <strong>2. 选择导入模式</strong>
              <div class="radio-row import-modes">
                <label class="radio-option">
                  <input
                    :checked="importMode === 'SKIP_EXISTING'"
                    type="radio"
                    name="party-import-mode"
                    @change="changeImportMode('SKIP_EXISTING')"
                  >
                  <span>跳过已存在（推荐）</span>
                </label>
                <label class="radio-option">
                  <input
                    :checked="importMode === 'CREATE_ONLY'"
                    type="radio"
                    name="party-import-mode"
                    @change="changeImportMode('CREATE_ONLY')"
                  >
                  <span>仅新增</span>
                </label>
              </div>
              <p class="form-hint">
                {{ importMode === 'SKIP_EXISTING'
                  ? '已有入党档案的人员跳过，其余正常新增。'
                  : '已有入党档案的人员会报错，并阻止整批提交。' }}
              </p>
            </section>

            <section class="import-block">
              <strong>3. 选择 Excel 文件</strong>
              <input
                ref="importFileInput"
                class="visually-hidden"
                type="file"
                accept=".xlsx,.xls"
                @change="onImportFileSelected"
              >
              <div
                v-if="!importFile"
                class="import-drop"
                role="button"
                tabindex="0"
                @click="pickImportFile"
                @keydown.enter.prevent="pickImportFile"
                @keydown.space.prevent="pickImportFile"
              >
                <strong>点击选择 .xlsx 或 .xls 文件</strong>
                <small>单文件不超过 10MB，单次最多 2000 行</small>
              </div>
              <div v-else class="import-file">
                <div>
                  <strong>{{ importFile.name }}</strong>
                  <small>{{ importFileSizeText }}</small>
                </div>
                <AppButton size="s" :disabled="importPreviewing" @click="pickImportFile">重新选择</AppButton>
              </div>
            </section>

            <div v-if="importPreviewing" class="import-loading" role="status" aria-live="polite">
              <span class="import-spinner" aria-hidden="true"></span>
              <span>正在解析并校验文件…</span>
            </div>
          </template>

          <template v-else-if="importStep === 2 && importPreview">
            <ul class="import-summary">
              <li><strong>总计</strong><span>{{ importPreview.totalRows }} 行</span></li>
              <li class="is-create"><strong>新增</strong><span>{{ importPreview.createCount }}</span></li>
              <li class="is-skip"><strong>跳过</strong><span>{{ importPreview.skipCount }}</span></li>
              <li v-if="importPreview.errorCount" class="is-error">
                <strong>错误</strong><span>{{ importPreview.errorCount }}</span>
              </li>
              <li v-if="importPreview.warningCount" class="is-warning">
                <strong>提示</strong><span>{{ importPreview.warningCount }}</span>
              </li>
            </ul>
            <p class="import-tip" :class="{ 'is-error': !importPreview.canCommit }">
              {{ importPreview.canCommit
                ? '校验通过。确认后整批写入，任一行失败将全部回滚。'
                : `发现 ${importPreview.errorCount} 个错误，请修改文件后重新选择。` }}
            </p>

            <div class="import-table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>行号</th>
                    <th>姓名</th>
                    <th>学号/工号</th>
                    <th>人员</th>
                    <th>班级/学院</th>
                    <th>当前阶段</th>
                    <th>身份</th>
                    <th>处理</th>
                  </tr>
                </thead>
                <tbody>
                  <tr
                    v-for="row in importPreview.rows.slice(0, 200)"
                    :key="row.rowNum"
                    :class="{ 'is-error-row': !row.action }"
                  >
                    <td>{{ row.rowNum }}</td>
                    <td>{{ row.name || '—' }}</td>
                    <td>{{ row.userNo || '—' }}</td>
                    <td>{{ row.personTypeText || '—' }}</td>
                    <td>{{ row.unitName || '—' }}</td>
                    <td>{{ row.stageText || '—' }}</td>
                    <td>{{ row.identityText || '—' }}</td>
                    <td>
                      <span v-if="row.action === 'CREATE'" class="import-badge is-create">新增</span>
                      <span v-else-if="row.action === 'SKIP'" class="import-badge is-skip">跳过</span>
                      <span v-else class="import-badge is-error">错误</span>
                      <small v-if="row.reason" class="import-reason">{{ row.reason }}</small>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
            <p v-if="importPreview.rows.length > 200" class="form-hint">
              仅展示前 200 行，共 {{ importPreview.rows.length }} 行。
            </p>

            <div v-if="importIssues.length" class="import-issues">
              <strong>问题明细</strong>
              <ul>
                <li v-for="(issue, index) in importIssues.slice(0, 200)" :key="`${issue.rowNum}-${index}`">
                  <span class="import-badge" :class="issue.level === 'ERROR' ? 'is-error' : 'is-warning'">
                    {{ issue.level === 'ERROR' ? '错误' : '提示' }}
                  </span>
                  第 {{ issue.rowNum }} 行{{ issue.name || issue.userNo ? `（${issue.name || issue.userNo}）` : '' }}：{{ issue.reason }}
                </li>
              </ul>
              <p v-if="importIssues.length > 200" class="form-hint">
                仅展示前 200 条，共 {{ importIssues.length }} 条。
              </p>
            </div>
          </template>

          <template v-else-if="importStep === 3 && importResult">
            <section v-if="importResult.committed" class="import-result">
              <strong>导入完成</strong>
              <ul class="import-summary">
                <li class="is-create"><strong>新增</strong><span>{{ importResult.created }}</span></li>
                <li v-if="importResult.skipped" class="is-skip"><strong>跳过</strong><span>{{ importResult.skipped }}</span></li>
                <li><strong>耗时</strong><span>{{ importResult.durationMs }} ms</span></li>
              </ul>
              <p class="form-hint">
                当前阶段之前的阶段已按“已通过”补录；支部列表与档案列表已刷新。
              </p>
            </section>
            <section v-else class="import-result">
              <strong>本次未写入任何数据</strong>
              <p class="form-hint">提交前校验未通过，整批已回滚。请按问题明细修改后重新导入。</p>
            </section>

            <div v-if="importIssues.length" class="import-issues">
              <strong>问题明细</strong>
              <ul>
                <li v-for="(issue, index) in importIssues.slice(0, 200)" :key="`${issue.rowNum}-${index}`">
                  <span class="import-badge" :class="issue.level === 'ERROR' ? 'is-error' : 'is-warning'">
                    {{ issue.level === 'ERROR' ? '错误' : '提示' }}
                  </span>
                  第 {{ issue.rowNum }} 行{{ issue.name || issue.userNo ? `（${issue.name || issue.userNo}）` : '' }}：{{ issue.reason }}
                </li>
              </ul>
            </div>
          </template>
        </div>

        <footer>
          <template v-if="importStep === 1">
            <AppButton @click="closeImport">取消</AppButton>
            <AppButton
              variant="primary"
              :loading="importPreviewing"
              :disabled="!importFile"
              @click="runImportPreview"
            >
              预览校验
            </AppButton>
          </template>
          <template v-else-if="importStep === 2">
            <AppButton variant="ghost" :disabled="importCommitting" @click="importStep = 1">上一步</AppButton>
            <AppButton
              variant="primary"
              :loading="importCommitting"
              :disabled="!importPreview?.canCommit"
              @click="commitImport"
            >
              确认导入
            </AppButton>
          </template>
          <template v-else>
            <AppButton v-if="importResult?.committed" variant="ghost" @click="openImport">继续导入</AppButton>
            <AppButton variant="primary" @click="closeImport">完成</AppButton>
          </template>
        </footer>
      </div>
    </dialog>

    <!-- 详情：五阶段 × 步骤 × 材料审核 -->
    <dialog ref="detailDialog" class="party-dialog party-dialog--detail" @close="detailProfile = null">
      <div class="party-dialog__shell">
        <header>
          <div>
            <h2>入党流程详情</h2>
            <div class="detail-tabs" role="tablist" aria-label="详情页签">
              <button
                type="button"
                role="tab"
                :aria-selected="detailTab === 'profile'"
                :class="{ 'is-active': detailTab === 'profile' }"
                @click="detailTab = 'profile'"
              >
                个人信息
              </button>
              <button
                type="button"
                role="tab"
                :aria-selected="detailTab === 'materials'"
                :class="{ 'is-active': detailTab === 'materials' }"
                @click="detailTab = 'materials'"
              >
                党员材料
              </button>
            </div>
            <p v-if="detail">
              {{ detail.studentName ?? '—' }}（{{ detail.studentNo ?? '—' }}）· {{ detail.collegeName ?? '—' }}
              · 身份：{{ detail.derivedIdentityText ?? '—' }} · 当前阶段：
              {{ detail.finished ? '流程已完成（正式党员）' : (detail.currentStageText ?? '—') }}
            </p>
            <p v-else>{{ detailProfile?.personName ?? '—' }}</p>
          </div>
          <button type="button" aria-label="关闭" @click="closeDetail">×</button>
        </header>

        <div class="party-dialog__body">
          <AppSkeleton v-if="detailLoading" :lines="6" height="3rem" />
          <AppErrorState
            v-else-if="detailError"
            :error="detailError"
            title="流程详情加载失败"
            @retry="detailProfile && loadDetail(detailProfile.id)"
          />

          <template v-else>
            <section v-if="detailTab === 'profile'" class="profile-panel">
              <dl class="profile-grid">
                <div>
                  <dt>姓名</dt>
                  <dd>{{ detail?.studentName ?? detailProfile?.personName ?? '—' }}</dd>
                </div>
                <div>
                  <dt>人员类型</dt>
                  <dd>{{ detailProfile?.personType === 1 ? '教师' : '学生' }}</dd>
                </div>
                <div>
                  <dt>学号 / 工号</dt>
                  <dd>{{ detail?.studentNo ?? '—' }}</dd>
                </div>
                <div>
                  <dt>班级</dt>
                  <dd>{{ detailProfile?.className ?? '—' }}</dd>
                </div>
                <div>
                  <dt>学院</dt>
                  <dd>{{ detail?.collegeName ?? '—' }}</dd>
                </div>
                <div>
                  <dt>所在支部</dt>
                  <dd>{{ detailProfile?.branchName ?? '—' }}</dd>
                </div>
                <div>
                  <dt>入党日期</dt>
                  <dd>{{ detailProfile?.joinDate ?? '—' }}</dd>
                </div>
                <div>
                  <dt>身份</dt>
                  <dd>{{ detail?.derivedIdentityText ?? detailProfile?.derivedIdentityText ?? '—' }}</dd>
                </div>
                <div>
                  <dt>当前阶段</dt>
                  <dd>
                    {{ detail?.finished
                      ? '流程已完成（正式党员）'
                      : (detail?.currentStageText ?? detailProfile?.currentStageText ?? '—') }}
                  </dd>
                </div>
                <div class="profile-grid__full">
                  <dt>备注</dt>
                  <dd>{{ detailProfile?.remark || '—' }}</dd>
                </div>
              </dl>
            </section>

            <template v-else-if="detail">
              <p class="material-hint">
                可补传当前阶段及以前阶段的材料；已过审材料仍可查看。上传后由有审核权限的老师审核。
              </p>
              <section v-for="item in detail.stages" :key="item.stage" class="stage">
                <!-- 一级：大阶段（点击展开/收起） -->
                <button
                  type="button"
                  class="stage__toggle"
                  :aria-expanded="isStageOpen(item.stage, item.status) ? 'true' : 'false'"
                  @click="toggleStageOpen(item.stage, item.status)"
                >
                  <AppIcon
                    name="chevronRight"
                    :size="16"
                    class="stage__chevron"
                    :class="{ 'is-open': isStageOpen(item.stage, item.status) }"
                  />
                  <span class="stage__dot" :class="`stage__dot--${item.status ?? 'none'}`" aria-hidden="true" />
                  <span class="stage__name">{{ item.stageText }}</span>
                  <span class="tag" :class="stageTone(item.status)">{{ stageStatusText(item.status) }}</span>
                  <span class="stage__summary">{{ stageSummary(item) }}</span>
                </button>

                <!-- 二级：小阶段（步骤）——默认不显示图片 -->
                <ul v-if="isStageOpen(item.stage, item.status)" class="steps">
                  <li v-for="step in item.steps" :key="step.stepId" class="step">
                    <div class="step__row">
                      <strong class="step__name">{{ step.stepName }}</strong>
                      <span class="tag" :class="step.required === 1 ? 'tag--danger' : 'tag--off'">
                        {{ step.required === 1 ? '必答' : '可选' }}
                      </span>
                      <span v-if="step.timeHint" class="step__hint">{{ step.timeHint }}</span>
                      <span class="step__audit">{{ stepAuditSummary(step.materials) }}</span>
                      <AppButton
                        v-if="canUploadStep(item.stage)"
                        size="s"
                        :loading="uploadingStepId === step.stepId"
                        :disabled="step.materials.length >= MAX_MATERIALS_PER_STEP"
                        @click="pickUpload(step)"
                      >
                        上传材料
                      </AppButton>
                      <AppButton
                        size="s"
                        class="step__open"
                        :disabled="!step.materials.length"
                        @click="openMaterials(step.stepId)"
                      >
                        查看材料（{{ step.materials.length }}）
                      </AppButton>
                    </div>
                  </li>
                </ul>
              </section>
            </template>
          </template>
        </div>

        <footer>
          <AppButton @click="closeDetail">关闭</AppButton>
        </footer>
      </div>
    </dialog>

    <input
      ref="uploadInput"
      class="visually-hidden"
      type="file"
      accept="image/*"
      multiple
      @change="onUploadSelected"
    >

    <!-- 材料图片预览 -->
    <dialog ref="previewDialog" class="preview-dialog" @close="previewUrl = ''">
      <div class="preview-dialog__shell">
        <header>
          <p>{{ previewTitle }}</p>
          <button type="button" aria-label="关闭预览" @click="closePreview">×</button>
        </header>
        <img v-if="previewUrl" :src="previewUrl" :alt="previewTitle">
      </div>
    </dialog>

    <!-- 材料窗口：点步骤行右侧「查看材料（N）」弹出（图片 + 审核按钮） -->
    <dialog ref="materialsDialog" class="party-dialog" @close="materialsStepId = null">
      <div v-if="materialsStep" class="party-dialog__shell">
        <header>
          <div>
            <h2>{{ materialsStep.stepName }}</h2>
            <p>
              {{ materialsStageText }} · {{ materialsStep.required === 1 ? '必答' : '可选' }}
              · 共 {{ materialsStep.materials.length }} 张
              <template v-if="materialsStep.timeHint">· {{ materialsStep.timeHint }}</template>
            </p>
          </div>
          <button type="button" aria-label="关闭" @click="closeMaterials">×</button>
        </header>

        <div class="party-dialog__body">
          <div class="materials materials--dialog">
            <article v-for="material in materialsStep.materials" :key="material.id" class="material">
              <button type="button" class="material__thumb" @click="openPreview(material)">
                <img :src="material.imageUrl" :alt="`${materialsStep.stepName}材料`" loading="lazy">
              </button>
              <div class="material__meta">
                <span class="tag" :class="auditTone(material.auditStatus)">
                  {{ material.auditStatusText ?? '待审核' }}
                </span>
                <span class="material__by">
                  {{ material.uploaderName ?? '—' }} · {{ formatDateTime(material.uploadTime) }}
                </span>
              </div>
              <p v-if="material.auditOpinion" class="material__opinion">
                意见：{{ material.auditOpinion }}{{ material.auditByName ? `（${material.auditByName}）` : '' }}
              </p>

              <div v-if="canAudit && material.auditStatus !== 1" class="material__actions">
                <AppButton
                  size="s"
                  variant="primary"
                  :loading="auditPendingId === material.id"
                  @click="audit(material, true)"
                >
                  通过
                </AppButton>
                <AppButton
                  size="s"
                  variant="danger"
                  :disabled="auditPendingId === material.id"
                  @click="audit(material, false)"
                >
                  打回
                </AppButton>
              </div>

              <div v-if="rejectingId === material.id" class="reject">
                <label class="form-label" :for="`material-reject-${material.id}`">
                  打回原因 <span class="form-required" aria-hidden="true">*</span>
                </label>
                <textarea
                  :id="`material-reject-${material.id}`"
                  v-model="rejectOpinion"
                  class="form-textarea"
                  rows="2"
                  maxlength="200"
                  placeholder="写清问题，学生据此重新上传（打回必填）"
                />
                <div class="reject__actions">
                  <AppButton size="s" @click="rejectingId = null">取消</AppButton>
                  <AppButton
                    size="s"
                    variant="danger"
                    :loading="auditPendingId === material.id"
                    :disabled="!rejectOpinion.trim()"
                    @click="audit(material, false)"
                  >
                    确认打回
                  </AppButton>
                </div>
              </div>
            </article>
          </div>
        </div>

        <footer>
          <AppButton @click="closeMaterials">关闭</AppButton>
        </footer>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.party-page {
  max-width: 1600px;
}

.branches {
  margin-bottom: var(--space-4);
}

.branch-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 15rem), 1fr));
  gap: var(--space-3);
}

.branch-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
  min-height: 4.5rem;
  padding: var(--space-3);
  color: var(--color-text-secondary);
  text-align: left;
  background: var(--color-bg-canvas);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s);
  cursor: pointer;
  transition:
    border-color var(--duration-instant) var(--curve-standard),
    background-color var(--duration-instant) var(--curve-standard);
}

.branch-card strong {
  color: var(--color-text-primary);
  font-size: var(--font-size-m);
  overflow-wrap: anywhere;
}

.branch-card small {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.branch-card:hover {
  border-color: var(--color-border-control);
  background: var(--color-bg-hover);
}

.branch-card.is-active {
  color: var(--color-brand);
  background: var(--color-bg-selected);
  border-color: var(--color-brand);
}

.branch-card.is-active strong {
  color: var(--color-brand);
}

.branch-card:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
}

.branch-empty {
  margin: var(--space-3) 0 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
}

.detail-tabs {
  display: flex;
  gap: var(--space-1);
  margin-top: var(--space-2);
}

.detail-tabs button {
  padding: var(--space-1) var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-s);
  cursor: pointer;
}

.detail-tabs button:hover {
  color: var(--color-text-primary);
  background: var(--color-bg-hover);
}

.detail-tabs button.is-active {
  color: var(--color-brand);
  background: var(--color-bg-selected);
  border-color: var(--color-brand);
}

.profile-panel {
  padding: var(--space-2) 0;
}

.profile-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 18rem), 1fr));
  gap: var(--space-3) var(--space-4);
  margin: 0;
}

.profile-grid > div {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
  min-width: 0;
  padding-bottom: var(--space-2);
  border-bottom: 1px solid var(--color-border-subtle);
}

.profile-grid dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.profile-grid dd {
  margin: 0;
  color: var(--color-text-primary);
  font-size: var(--font-size-s);
  overflow-wrap: anywhere;
}

.profile-grid__full {
  grid-column: 1 / -1;
}

.material-hint {
  margin: 0 0 var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
}

.filters {
  margin-bottom: var(--space-4);
}

.filters__grid {
  display: grid;
  grid-template-columns: minmax(12rem, 1.6fr) repeat(4, minmax(9rem, 1fr)) auto;
  gap: var(--space-3);
  align-items: end;
}

.filters__actions {
  display: flex;
  gap: var(--space-2);
  white-space: nowrap;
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

.select-field select {
  min-height: 40px;
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

.select-field--plain {
  gap: var(--space-1);
}

.scope-note {
  display: flex;
  align-items: flex-start;
  gap: var(--space-2);
  margin: var(--space-3) 0 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
}

.scope-note--inline {
  margin: 0 0 var(--space-4);
}

.table-wrap {
  overflow-x: auto;
}

table {
  width: 100%;
  min-width: 62rem;
  border-collapse: collapse;
}

th,
td {
  box-sizing: border-box;
  height: 76px;
  padding: var(--space-3);
  text-align: left;
  vertical-align: middle;
  border-bottom: 1px solid var(--color-border-subtle);
}

th {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  background: var(--color-bg-sunken);
}

td strong,
td small {
  display: block;
}

td small {
  margin-top: var(--space-1);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.table__col-actions {
  white-space: nowrap;
}

.row-actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-1);
}

.tag {
  display: inline-flex;
  width: fit-content;
  padding: 2px var(--space-2);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  border-radius: var(--radius-pill);
  background: var(--color-bg-sunken);
}

.tag--brand {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.tag--ok {
  color: var(--color-success-text);
  background: var(--color-success-weak);
}

.tag--pending {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.tag--running {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.tag--danger {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.tag--off {
  color: var(--color-text-tertiary);
  background: var(--color-bg-sunken);
}

.party-dialog {
  width: min(44rem, calc(100vw - var(--space-6)));
  max-height: calc(100dvh - var(--space-6));
  padding: 0;
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-3);
}

.party-dialog--detail {
  width: min(64rem, calc(100vw - var(--space-6)));
}

.party-dialog::backdrop {
  background: var(--color-bg-overlay);
}

.party-dialog__shell {
  display: flex;
  flex-direction: column;
  max-height: inherit;
}

.party-dialog header,
.party-dialog footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-4) var(--space-5);
  border-bottom: 1px solid var(--color-border-subtle);
}

.party-dialog header h2,
.party-dialog header p {
  margin: 0;
}

.party-dialog header p {
  margin-top: var(--space-1);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.party-dialog header > button {
  color: var(--color-text-secondary);
  background: transparent;
  border: 0;
  font-size: var(--font-size-2xl);
}

.party-dialog__body {
  overflow-y: auto;
  padding: var(--space-5);
}

.party-dialog footer {
  justify-content: flex-end;
  border-top: 1px solid var(--color-border-subtle);
  border-bottom: 0;
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-4);
}

.form-field {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  min-width: 0;
}

.form-field--full {
  grid-column: 1 / -1;
}

fieldset.form-field {
  margin: 0;
  padding: 0;
  border: 0;
}

fieldset.form-field legend {
  padding: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
}

.form-label {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
}

.form-required {
  color: var(--color-danger-text);
}

.radio-row {
  display: flex;
  gap: var(--space-4);
}

.radio-option {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  font-size: var(--font-size-m);
}

.form-input,
.form-textarea {
  width: 100%;
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-primary);
  font-family: inherit;
  font-size: var(--font-size-m);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
  transition: border-color var(--duration-instant) var(--curve-standard);
}

.form-input {
  min-height: 40px;
}

.form-textarea {
  line-height: var(--line-height-normal);
  resize: vertical;
}

.form-input:focus-visible,
.form-textarea:focus-visible {
  border-color: var(--color-border-focus);
}

.select-field--plain select[multiple],
.select-field--plain select[size] {
  min-height: 8rem;
}

.form-hint {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.form-hint--warn {
  color: var(--color-warning-text);
}

.form-error {
  margin: 0 0 var(--space-4);
  padding: var(--space-3);
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
  border-radius: var(--radius-s);
}

/* ---- 详情：阶段 / 步骤 / 材料 ---- */
.stage + .stage {
  margin-top: var(--space-5);
}

.stage__toggle {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  width: 100%;
  padding: var(--space-2) var(--space-3);
  text-align: left;
  color: inherit;
  background: var(--color-bg-canvas);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s);
  transition: background-color var(--duration-instant) var(--curve-standard);
}

.stage__chevron {
  flex: none;
  color: var(--color-text-tertiary);
  transition: transform var(--duration-short) var(--curve-standard);
}

.stage__chevron.is-open {
  transform: rotate(90deg);
}

@media (hover: hover) {
  .stage__toggle:hover {
    background: var(--color-bg-hover);
  }
}

.stage__name {
  font-size: var(--font-size-m);
  font-weight: var(--font-weight-medium);
}

.stage__summary {
  margin-left: auto;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.stage__dot {
  width: 10px;
  height: 10px;
  flex: none;
  border-radius: var(--radius-pill);
  background: var(--color-border-control);
}

.stage__dot--0 {
  background: var(--color-brand);
}

.stage__dot--1 {
  background: var(--color-warning);
}

.stage__dot--2 {
  background: var(--color-success);
}

.steps {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: var(--space-2) 0 0;
  padding: 0;
  list-style: none;
}

.step {
  padding: var(--space-2) var(--space-3);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.step__row {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex-wrap: wrap;
}

.step__name {
  font-size: var(--font-size-s);
}

.step__audit {
  margin-left: auto;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.step__open {
  flex: none;
}

.step__hint {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.materials {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(11rem, 1fr));
  gap: var(--space-3);
  margin-top: var(--space-3);
  padding-top: var(--space-3);
  border-top: 1px dashed var(--color-border-subtle);
}

/* 弹窗里的材料网格：没有行内展开时的分隔线 */
.materials--dialog {
  margin-top: 0;
  padding-top: 0;
  border-top: 0;
}

.material {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding: var(--space-2);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s);
}

.material__thumb {
  display: block;
  width: 100%;
  height: 8rem;
  padding: 0;
  overflow: hidden;
  background: var(--color-bg-sunken);
  border: 0;
  border-radius: var(--radius-xs);
  cursor: zoom-in;
}

.material__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.material__meta {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
}

.material__by {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  overflow-wrap: anywhere;
}

.material__opinion {
  margin: 0;
  color: var(--color-danger-text);
  font-size: var(--font-size-xs);
  line-height: var(--line-height-normal);
  overflow-wrap: anywhere;
}

.material__actions,
.reject__actions {
  display: flex;
  gap: var(--space-2);
}

.reject {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding-top: var(--space-2);
  border-top: 1px dashed var(--color-border-subtle);
}

.preview-dialog {
  width: min(56rem, calc(100vw - var(--space-6)));
  max-height: calc(100dvh - var(--space-6));
  padding: 0;
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-3);
}

.preview-dialog::backdrop {
  background: var(--color-bg-overlay);
}

.preview-dialog__shell {
  display: flex;
  flex-direction: column;
  max-height: inherit;
}

.preview-dialog header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-3) var(--space-4);
  border-bottom: 1px solid var(--color-border-subtle);
}

.preview-dialog header p {
  margin: 0;
  font-size: var(--font-size-s);
}

.preview-dialog header > button {
  color: var(--color-text-secondary);
  background: transparent;
  border: 0;
  font-size: var(--font-size-2xl);
}

.preview-dialog img {
  width: 100%;
  max-height: calc(100dvh - var(--space-8));
  object-fit: contain;
  background: var(--color-bg-sunken);
}

/* ---------------------------------------------------------------------------
   批量导入党员档案
--------------------------------------------------------------------------- */
.party-dialog--import {
  width: min(60rem, calc(100vw - var(--space-6)));
}

.import-steps {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  margin: 0 0 var(--space-4);
  padding: 0;
  list-style: none;
}

.import-steps li {
  display: flex;
  flex: 1;
  align-items: center;
  gap: var(--space-2);
  min-width: 8rem;
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.import-steps li span {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 1.4rem;
  height: 1.4rem;
  font-size: var(--font-size-xs);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: 50%;
}

.import-steps li.is-active {
  color: var(--color-text-primary);
  background: var(--color-bg-sunken);
}

.import-steps li.is-active span {
  color: var(--color-text-inverse);
  background: var(--color-brand);
  border-color: var(--color-brand);
}

.import-steps li.is-done {
  color: var(--color-text-secondary);
}

.import-block {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin-bottom: var(--space-4);
}

.import-block__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
}

.import-modes {
  flex-wrap: wrap;
}

.import-drop {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
  padding: var(--space-6) var(--space-4);
  color: var(--color-text-secondary);
  text-align: center;
  background: var(--color-bg-canvas);
  border: 1px dashed var(--color-border-control);
  border-radius: var(--radius-m);
  cursor: pointer;
}

.import-drop:hover,
.import-drop:focus-visible {
  border-color: var(--color-brand);
  outline: none;
}

.import-drop small {
  color: var(--color-text-tertiary);
}

.import-file {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s);
}

.import-file small {
  display: block;
  margin-top: 2px;
  color: var(--color-text-tertiary);
}

.import-loading {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.import-spinner {
  width: 1rem;
  height: 1rem;
  border: 2px solid var(--color-border-control);
  border-top-color: var(--color-brand);
  border-radius: 50%;
  animation: import-spin 0.8s linear infinite;
}

@keyframes import-spin {
  to {
    transform: rotate(360deg);
  }
}

.import-summary {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  margin: 0 0 var(--space-3);
  padding: 0;
  list-style: none;
}

.import-summary li {
  display: inline-flex;
  align-items: baseline;
  gap: var(--space-2);
  padding: var(--space-2) var(--space-3);
  font-size: var(--font-size-s);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.import-summary li strong {
  color: var(--color-text-secondary);
  font-weight: var(--font-weight-medium);
}

.import-summary li.is-create span {
  color: var(--color-success-text);
}

.import-summary li.is-skip span,
.import-summary li.is-warning span {
  color: var(--color-warning-text);
}

.import-summary li.is-error span {
  color: var(--color-danger-text);
}

.import-tip {
  margin: 0 0 var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.import-tip.is-error {
  color: var(--color-danger-text);
}

.import-table-wrap {
  max-height: 20rem;
  overflow: auto;
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s);
}

.import-table-wrap table {
  min-width: 46rem;
  font-size: var(--font-size-s);
}

.import-table-wrap th {
  position: sticky;
  top: 0;
  background: var(--color-bg-sunken);
}

.import-table-wrap tr.is-error-row td {
  background: var(--color-danger-weak);
}

.import-badge {
  display: inline-flex;
  padding: 1px var(--space-2);
  font-size: var(--font-size-xs);
  border-radius: var(--radius-pill);
  background: var(--color-bg-sunken);
}

.import-badge.is-create {
  color: var(--color-success-text);
  background: var(--color-success-weak);
}

.import-badge.is-skip,
.import-badge.is-warning {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.import-badge.is-error {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.import-reason {
  display: block;
  margin-top: 2px;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.import-issues {
  margin-top: var(--space-4);
}

.import-issues ul {
  max-height: 12rem;
  margin: var(--space-2) 0 0;
  padding: 0;
  overflow-y: auto;
  list-style: none;
}

.import-issues li {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: var(--space-2);
  padding: var(--space-1) 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  border-bottom: 1px dashed var(--color-border-subtle);
}

.import-result {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

@media (max-width: 1200px) {
  .filters__grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 767px) {
  .filters__grid,
  .form-grid {
    grid-template-columns: 1fr;
  }

  .filters__actions {
    flex-wrap: wrap;
  }
}
</style>
