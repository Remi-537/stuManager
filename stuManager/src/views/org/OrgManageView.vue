<script setup lang="ts">
/**
 * 社团 / 学生会管理（M10）。
 *
 * 页面分三个工作区：
 *   ① 组织架构：组织树 + 详情 + 成员管理，非成员可直接申请加入；
 *   ② 我的组织：我加入的组织、可申请组织、成立/解散与入社/任职申请进度；
 *   ③ 审批中心：组织申请（org:approve）与成员申请（org:member:manage）。
 *
 * "我的组织"原为独立页面，与"我的申请"页签重复，现已合并到本页，不再单独占菜单。
 * 数据范围与写权限最终由后端复核：本页按钮只做体验层显隐。
 */
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import CampusHeader from '@/components/campus/CampusHeader.vue'
import '@/styles/campus.css'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  addOrgMember,
  approveMemberApply,
  approveOrgApply,
  createOrgUnit,
  deleteOrgMember,
  deleteOrgUnit,
  dissolveOrgUnit,
  fetchMemberApplyAuditPage,
  fetchMyMemberApplies,
  fetchMyOrgApplies,
  fetchMyOrgs,
  fetchOrgApplyAuditPage,
  fetchOrgDetail,
  fetchOrgMembers,
  fetchOrgTree,
  rejectMemberApply,
  rejectOrgApply,
  submitMemberApply,
  submitOrgApply,
  updateOrgMember,
  updateOrgUnit,
  type MyOrgVO,
  type OrgApplyVO,
  type OrgMemberApplyVO,
  type OrgMemberVO,
  type OrgUnitVO,
  type OrgUnitTreeVO,
} from '@/api/endpoints/org'
import { fetchCollegeOptions, type CollegeOption } from '@/api/endpoints/edu'
import { fetchStudents, type StudentVO } from '@/api/endpoints/student'
import { BizError } from '@/api/http'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { formatDate, formatDateTime, toCount, truncate } from '@/utils/format'

type TabKey = 'structure' | 'my' | 'audit'

const route = useRoute()
const router = useRouter()

const toast = useToast()
const confirm = useConfirm()
const userStore = useUserStore()

const canManage = computed(() => userStore.hasPerm('org:manage'))
const canViewMembers = computed(() => userStore.hasPerm('org:member:list'))
const canManageMembers = computed(() => userStore.hasPerm('org:member:manage'))
const canApply = computed(() => userStore.hasPerm('org:apply'))
/** 申请必须落到"学生档案"上：管理员/教师没有学生档案，不能发起入社/成立申请。 */
const canApplyAsStudent = computed(
  () => canApply.value && (userStore.isStudent || userStore.hasRole('club_leader')),
)
const canApproveOrg = computed(() => userStore.hasPerm('org:approve'))
const canAuditMembers = computed(() => userStore.hasPerm('org:member:manage'))
const canSearchStudents = computed(() => userStore.hasPerm('system:student:list'))
const isAdmin = computed(() => userStore.hasRole('admin'))
const isClubLeader = computed(() => userStore.hasRole('club_leader'))
const isCollegeWriter = computed(
  () => isAdmin.value || userStore.hasRole('secretary') || userStore.hasRole('student_admin'),
)
/** 组织负责人能改本组织信息，但不能直接新建/解散组织（须走申请审批）。 */
const canCreateUnit = computed(() => canManage.value && (isCollegeWriter.value || !isClubLeader.value))
const canDissolveUnit = computed(() => canManage.value && isCollegeWriter.value)

const canSeeMyTab = computed(() => canApplyAsStudent.value)
const canSeeAuditTab = computed(() => canApproveOrg.value || canAuditMembers.value)

/** 纯学生只有浏览/申请入口，活动统一走「我的活动」；管理身份才提示活动管理分组。 */
const pageDescription = computed(() =>
  canManage.value || canManageMembers.value || canApproveOrg.value
    ? '浏览组织架构、维护成员与审批；活动管理在左侧「社团学生会管理」分组内。'
    : '浏览本院社团与学生会、申请加入；活动报名请前往左侧「我的活动」。',
)

/** 深链 ?tab=my|audit（旧 /my-org 会重定向到 ?tab=my）；无权限时回落到组织架构。 */
function initialTab(): TabKey {
  const raw = route.query.tab
  const query = (Array.isArray(raw) ? raw[0] : raw) ?? ''
  if (query === 'my' && canSeeMyTab.value) return 'my'
  if (query === 'audit' && canSeeAuditTab.value) return 'audit'
  return 'structure'
}

const tab = ref<TabKey>(initialTab())

const tabs = computed(() => {
  const list: Array<{ key: TabKey; label: string }> = [{ key: 'structure', label: '组织架构' }]
  if (canSeeMyTab.value) list.push({ key: 'my', label: '我的组织' })
  if (canSeeAuditTab.value) list.push({ key: 'audit', label: '审批中心' })
  return list
})

function describeWriteError(caught: unknown): void {
  if (!(caught instanceof BizError)) {
    toast.error(caught instanceof Error ? caught.message : '操作失败，请稍后重试')
  }
}

function statusTone(status: number): 'normal' | 'muted' | 'danger' {
  if (status === 1) return 'normal'
  if (status === 2) return 'danger'
  return 'muted'
}

function applyTone(status: number): 'brand' | 'success' | 'danger' | 'muted' {
  if (status === 0) return 'brand'
  if (status === 1) return 'success'
  if (status === 2) return 'danger'
  return 'muted'
}

// ---------------------------------------------------------------------------
// 组织树 / 详情
// ---------------------------------------------------------------------------

const tree = ref<OrgUnitTreeVO[]>([])
const treeLoading = ref(false)
const treeError = ref<Error | null>(null)
const treeKeyword = ref('')
const selectedId = ref<number | null>(null)
const detail = ref<OrgUnitVO | null>(null)
const detailLoading = ref(false)
const detailError = ref<Error | null>(null)

interface FlatNode {
  node: OrgUnitTreeVO
  level: number
}

function flattenTree(nodes: OrgUnitTreeVO[], level = 0, out: FlatNode[] = []): FlatNode[] {
  for (const node of nodes) {
    out.push({ node, level })
    if (node.children?.length) flattenTree(node.children, level + 1, out)
  }
  return out
}

const flatNodes = computed(() => flattenTree(tree.value))

const visibleNodes = computed(() => {
  const keyword = treeKeyword.value.trim()
  if (!keyword) return flatNodes.value
  return flatNodes.value.filter(({ node }) => node.unitName.includes(keyword) || node.unitCode.includes(keyword))
})

async function loadTree(keepSelection = true): Promise<void> {
  treeLoading.value = true
  treeError.value = null
  try {
    tree.value = await fetchOrgTree()
    const all = flatNodes.value
    if (!all.length) {
      selectedId.value = null
      detail.value = null
      return
    }
    if (!keepSelection || selectedId.value === null || !all.some((item) => item.node.id === selectedId.value)) {
      selectedId.value = all[0].node.id
    }
    await loadDetail()
    if (canViewMembers.value) await loadMembers()
  } catch (caught) {
    treeError.value = caught instanceof Error ? caught : new Error('组织树加载失败')
  } finally {
    treeLoading.value = false
  }
}

async function selectUnit(id: number): Promise<void> {
  if (selectedId.value === id) return
  selectedId.value = id
  memberPageNum.value = 1
  await loadDetail()
  if (canViewMembers.value) await loadMembers()
}

/** 从「我的组织」卡片跳到组织架构并定位到该组织。 */
async function viewOrg(id: number): Promise<void> {
  await selectTab('structure')
  await selectUnit(id)
}

let detailSeq = 0

async function loadDetail(): Promise<void> {
  const id = selectedId.value
  if (id === null) return
  const seq = ++detailSeq
  detailLoading.value = true
  detailError.value = null
  try {
    const result = await fetchOrgDetail(id)
    if (seq !== detailSeq) return
    detail.value = result
  } catch (caught) {
    if (seq !== detailSeq) return
    detailError.value = caught instanceof Error ? caught : new Error('组织详情加载失败')
  } finally {
    if (seq === detailSeq) detailLoading.value = false
  }
}

// ---------------------------------------------------------------------------
// 成员
// ---------------------------------------------------------------------------

const members = ref<OrgMemberVO[]>([])
const memberTotal = ref(0)
const memberPageNum = ref(1)
const memberPageSize = ref(10)
const memberKeyword = ref('')
const memberAppliedKeyword = ref('')
const memberStatus = ref<number | null>(null)
const memberLoading = ref(false)
const memberListError = ref<Error | null>(null)
let memberSeq = 0

async function loadMembers(): Promise<void> {
  const id = selectedId.value
  if (id === null) return
  const seq = ++memberSeq
  memberLoading.value = true
  memberListError.value = null
  try {
    const result = await fetchOrgMembers(id, {
      pageNum: memberPageNum.value,
      pageSize: memberPageSize.value,
      keyword: memberAppliedKeyword.value || undefined,
      status: memberStatus.value ?? undefined,
    })
    if (seq !== memberSeq) return
    members.value = result.records ?? []
    memberTotal.value = toCount(result.total)
  } catch (caught) {
    if (seq !== memberSeq) return
    memberListError.value = caught instanceof Error ? caught : new Error('成员名单加载失败')
  } finally {
    if (seq === memberSeq) memberLoading.value = false
  }
}

function searchMembers(): void {
  memberAppliedKeyword.value = memberKeyword.value.trim()
  memberPageNum.value = 1
  void loadMembers()
}

function resetMemberSearch(): void {
  memberKeyword.value = ''
  memberAppliedKeyword.value = ''
  memberStatus.value = null
  memberPageNum.value = 1
  void loadMembers()
}

function onMemberPage(next: number): void {
  memberPageNum.value = next
  void loadMembers()
}

function onMemberPageSize(next: number): void {
  memberPageSize.value = next
  memberPageNum.value = 1
  void loadMembers()
}

// ---------------------------------------------------------------------------
// 组织新建/编辑
// ---------------------------------------------------------------------------

const unitDialogRef = ref<HTMLDialogElement | null>(null)
const unitDialogOpen = ref(false)
const unitEditing = ref<OrgUnitVO | null>(null)
const unitSaving = ref(false)
const unitError = ref('')
const collegeOptions = ref<CollegeOption[]>([])

const unitForm = reactive({
  unitName: '',
  unitCode: '',
  unitType: 1,
  parentId: null as number | null,
  collegeId: null as number | null,
  advisor: '',
  foundedDate: '',
  description: '',
  sort: '',
})

const parentOptions = computed(() =>
  flatNodes.value
    .filter(({ node }) => node.unitType === 2 || node.unitType === 3)
    .map(({ node }) => ({ id: node.id, name: node.unitName, unitType: node.unitType, type: node.unitTypeText })),
)

/** 只有学生会/团委的"部门"需要上级，且上级必须同类型；社团没有上级。 */
const unitParentOptions = computed(() =>
  parentOptions.value.filter((item) => item.unitType === unitForm.unitType),
)

const applyParentOptions = computed(() =>
  parentOptions.value.filter((item) => item.unitType === orgApplyForm.unitType),
)

function onUnitTypeChange(): void {
  if (unitForm.unitType === 1) unitForm.parentId = null
  else if (unitForm.parentId !== null && !unitParentOptions.value.some((item) => item.id === unitForm.parentId)) {
    unitForm.parentId = null
  }
}

function onApplyUnitTypeChange(): void {
  if (orgApplyForm.unitType === 1) orgApplyForm.parentId = null
  else if (orgApplyForm.parentId !== null && !applyParentOptions.value.some((item) => item.id === orgApplyForm.parentId)) {
    orgApplyForm.parentId = null
  }
}

async function loadColleges(): Promise<void> {
  if (!isAdmin.value) return
  try {
    collegeOptions.value = await fetchCollegeOptions()
  } catch {
    collegeOptions.value = []
  }
}

async function openUnitDialog(unit: OrgUnitVO | null): Promise<void> {
  unitEditing.value = unit
  unitError.value = ''
  if (unit) {
    unitForm.unitName = unit.unitName
    unitForm.unitCode = unit.unitCode
    unitForm.unitType = unit.unitType
    unitForm.parentId = unit.parentId || null
    unitForm.collegeId = unit.collegeId
    unitForm.advisor = unit.advisor ?? ''
    unitForm.foundedDate = unit.foundedDate ?? ''
    unitForm.description = unit.description ?? ''
    unitForm.sort = unit.sort === null ? '' : String(unit.sort)
  } else {
    unitForm.unitName = ''
    unitForm.unitCode = ''
    unitForm.unitType = detail.value?.unitType === 2 || detail.value?.unitType === 3 ? detail.value.unitType : 1
    unitForm.parentId = detail.value && detail.value.unitType !== 1 ? detail.value.id : null
    unitForm.collegeId = null
    unitForm.advisor = ''
    unitForm.foundedDate = ''
    unitForm.description = ''
    unitForm.sort = ''
    await loadColleges()
  }
  unitDialogOpen.value = true
  void nextTick(() => {
    if (!unitDialogRef.value?.open) unitDialogRef.value?.showModal()
  })
}

function closeUnitDialog(): void {
  unitDialogRef.value?.close()
  unitDialogOpen.value = false
}

async function saveUnit(): Promise<void> {
  if (unitSaving.value) return
  const name = unitForm.unitName.trim()
  if (!name) {
    unitError.value = '请填写组织名称'
    return
  }
  if (!unitEditing.value && isAdmin.value && unitForm.collegeId === null) {
    unitError.value = '请选择挂靠学院'
    return
  }
  // 社团没有上级；类型与上级不匹配时也不能提交（后端会拒绝）
  if (unitForm.unitType === 1) unitForm.parentId = null
  if (unitForm.unitType !== 1 && unitForm.parentId !== null
    && !unitParentOptions.value.some((item) => item.id === unitForm.parentId)) {
    unitError.value = '上级组织与所选类型不匹配'
    return
  }
  const sortText = unitForm.sort.trim()
  const sort = sortText === '' ? null : Number(sortText)
  if (sort !== null && !Number.isFinite(sort)) {
    unitError.value = '排序必须是数字'
    return
  }
  unitSaving.value = true
  unitError.value = ''
  try {
    if (unitEditing.value) {
      await updateOrgUnit(unitEditing.value.id, {
        unitName: name,
        unitType: unitForm.unitType,
        advisor: unitForm.advisor.trim() || null,
        foundedDate: unitForm.foundedDate || null,
        description: unitForm.description.trim() || null,
        sort,
      })
      toast.success('组织信息已保存')
    } else {
      await createOrgUnit({
        unitName: name,
        unitCode: unitForm.unitCode.trim() || null,
        unitType: unitForm.unitType,
        parentId: unitForm.parentId,
        collegeId: isAdmin.value ? unitForm.collegeId : null,
        advisor: unitForm.advisor.trim() || null,
        foundedDate: unitForm.foundedDate || null,
        description: unitForm.description.trim() || null,
        sort,
      })
      toast.success('组织已创建')
    }
    closeUnitDialog()
    await loadTree(true)
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    unitSaving.value = false
  }
}

async function dissolveUnit(): Promise<void> {
  if (!detail.value) return
  const target = detail.value
  const ok = await confirm.ask({
    title: '解散组织',
    message: `确定解散「${target.unitName}」吗？所有在册成员会被置为已退出，组织数据保留。`,
    confirmText: '解散',
    tone: 'danger',
  })
  if (!ok) return
  try {
    await dissolveOrgUnit(target.id)
    toast.success('组织已解散')
    await loadTree(true)
  } catch (caught) {
    describeWriteError(caught)
  }
}

async function removeUnit(): Promise<void> {
  if (!detail.value) return
  const target = detail.value
  const ok = await confirm.ask({
    title: '删除组织',
    message: `确定删除「${target.unitName}」吗？有子组织或在册成员时无法删除。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  try {
    await deleteOrgUnit(target.id)
    toast.success('组织已删除')
    selectedId.value = null
    await loadTree(false)
  } catch (caught) {
    describeWriteError(caught)
  }
}

// ---------------------------------------------------------------------------
// 成员新增 / 编辑 / 退出 / 删除
// ---------------------------------------------------------------------------

const memberDialogRef = ref<HTMLDialogElement | null>(null)
const memberDialogOpen = ref(false)
const memberEditing = ref<OrgMemberVO | null>(null)
const memberSaving = ref(false)
const memberError = ref('')
const studentKeyword = ref('')
const studentOptions = ref<StudentVO[]>([])
const studentSearching = ref(false)
const studentSearchError = ref('')

const memberForm = reactive({
  studentId: null as number | null,
  memberRole: 5,
  joinDate: '',
  remark: '',
  status: 1,
})

const ROLE_OPTIONS = [
  { value: 1, label: '正职（主席/部长/负责人/社长）' },
  { value: 2, label: '副职（副主席/副部长/副社长）' },
  { value: 3, label: '团委副书记' },
  { value: 4, label: '干事' },
  { value: 5, label: '成员' },
] as const

function openAddMember(): void {
  memberEditing.value = null
  memberForm.studentId = null
  memberForm.memberRole = 5
  memberForm.joinDate = ''
  memberForm.remark = ''
  memberForm.status = 1
  studentKeyword.value = ''
  studentOptions.value = []
  studentSearchError.value = ''
  memberError.value = ''
  memberDialogOpen.value = true
  void nextTick(() => {
    if (!memberDialogRef.value?.open) memberDialogRef.value?.showModal()
  })
}

function openEditMember(row: OrgMemberVO): void {
  memberEditing.value = row
  memberForm.studentId = row.studentId
  memberForm.memberRole = row.memberRole
  memberForm.joinDate = row.joinDate ?? ''
  memberForm.remark = row.remark ?? ''
  memberForm.status = row.status
  memberError.value = ''
  memberDialogOpen.value = true
  void nextTick(() => {
    if (!memberDialogRef.value?.open) memberDialogRef.value?.showModal()
  })
}

function closeMemberDialog(): void {
  memberDialogRef.value?.close()
  memberDialogOpen.value = false
}

async function searchStudents(): Promise<void> {
  const keyword = studentKeyword.value.trim()
  if (!keyword) {
    studentOptions.value = []
    return
  }
  studentSearching.value = true
  studentSearchError.value = ''
  try {
    const result = await fetchStudents({ keyword, pageNum: 1, pageSize: 20 })
    studentOptions.value = result.records ?? []
    if (!studentOptions.value.length) studentSearchError.value = '没有找到匹配的学生'
  } catch (caught) {
    studentSearchError.value = caught instanceof Error ? caught.message : '学生搜索失败'
  } finally {
    studentSearching.value = false
  }
}

async function saveMember(): Promise<void> {
  if (memberSaving.value || !selectedId.value) return
  if (!memberEditing.value && memberForm.studentId === null) {
    memberError.value = '请先搜索并选择学生'
    return
  }
  if (memberForm.memberRole < 1 || memberForm.memberRole > 5) {
    memberError.value = '请选择成员身份'
    return
  }
  memberSaving.value = true
  memberError.value = ''
  try {
    if (memberEditing.value) {
      await updateOrgMember(memberEditing.value.id, {
        memberRole: memberForm.memberRole,
        status: memberForm.status,
        remark: memberForm.remark.trim() || null,
      })
      toast.success('成员信息已保存')
    } else {
      await addOrgMember(selectedId.value, {
        studentId: memberForm.studentId as number,
        memberRole: memberForm.memberRole,
        joinDate: memberForm.joinDate || null,
        remark: memberForm.remark.trim() || null,
      })
      toast.success('成员已添加')
    }
    closeMemberDialog()
    await loadMembers()
    await loadDetail()
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    memberSaving.value = false
  }
}

async function quitMember(row: OrgMemberVO): Promise<void> {
  const ok = await confirm.ask({
    title: '成员退出',
    message: `确定将「${row.studentName ?? row.studentNo ?? '该成员'}」置为已退出吗？`,
    confirmText: '置退出',
    tone: 'danger',
  })
  if (!ok) return
  try {
    await updateOrgMember(row.id, { status: 2 })
    toast.success('已置为退出')
    await loadMembers()
  } catch (caught) {
    describeWriteError(caught)
  }
}

async function removeMember(row: OrgMemberVO): Promise<void> {
  const ok = await confirm.ask({
    title: '删除成员',
    message: `确定删除「${row.studentName ?? row.studentNo ?? '该成员'}」的成员记录吗？删除后该学生可重新申请加入。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  try {
    await deleteOrgMember(row.id)
    toast.success('成员记录已删除')
    await loadMembers()
    await loadDetail()
  } catch (caught) {
    describeWriteError(caught)
  }
}

// ---------------------------------------------------------------------------
// 我的申请 / 审批
// ---------------------------------------------------------------------------

const myOrgs = ref<MyOrgVO[]>([])
const myOrgApplies = ref<OrgApplyVO[]>([])
const myOrgApplyTotal = ref(0)
const myOrgApplyPage = ref(1)
const myOrgApplyLoading = ref(false)
const myOrgApplyError = ref<Error | null>(null)

const myMemberApplies = ref<OrgMemberApplyVO[]>([])
const myMemberApplyTotal = ref(0)
const myMemberApplyPage = ref(1)
const myMemberApplyLoading = ref(false)
const myMemberApplyError = ref<Error | null>(null)

const auditOrgApplies = ref<OrgApplyVO[]>([])
const auditOrgTotal = ref(0)
const auditOrgPage = ref(1)
const auditOrgLoading = ref(false)
const auditOrgError = ref<Error | null>(null)

const auditMemberApplies = ref<OrgMemberApplyVO[]>([])
const auditMemberTotal = ref(0)
const auditMemberPage = ref(1)
const auditMemberLoading = ref(false)
const auditMemberError = ref<Error | null>(null)

const auditStatus = ref<number | null>(0)

const myOrgMap = computed(() => new Map(myOrgs.value.map((org) => [org.unitId, org])))
const selectedMembership = computed(() =>
  selectedId.value === null ? undefined : myOrgMap.value.get(selectedId.value),
)
/** 非成员视角：本院仍在正常状态且我尚未加入的组织——都可直接发起入社申请。 */
const joinableOrgs = computed(() =>
  flatNodes.value
    .filter(({ node }) => node.status === 1 && !myOrgMap.value.has(node.id))
    .map(({ node }) => node),
)

async function loadMyOrgs(): Promise<void> {
  try {
    myOrgs.value = await fetchMyOrgs()
  } catch {
    myOrgs.value = []
  }
}

async function loadMyApplies(): Promise<void> {
    if (!canApplyAsStudent.value) return
    await Promise.all([loadMyOrgApplies(), loadMyMemberApplies()])
}

async function loadMyOrgApplies(): Promise<void> {
  myOrgApplyLoading.value = true
  myOrgApplyError.value = null
  try {
    const result = await fetchMyOrgApplies({ pageNum: myOrgApplyPage.value, pageSize: 10 })
    myOrgApplies.value = result.records ?? []
    myOrgApplyTotal.value = toCount(result.total)
  } catch (caught) {
    myOrgApplyError.value = caught instanceof Error ? caught : new Error('我的组织申请加载失败')
  } finally {
    myOrgApplyLoading.value = false
  }
}

async function loadMyMemberApplies(): Promise<void> {
  myMemberApplyLoading.value = true
  myMemberApplyError.value = null
  try {
    const result = await fetchMyMemberApplies({ pageNum: myMemberApplyPage.value, pageSize: 10 })
    myMemberApplies.value = result.records ?? []
    myMemberApplyTotal.value = toCount(result.total)
  } catch (caught) {
    myMemberApplyError.value = caught instanceof Error ? caught : new Error('我的入社/任职申请加载失败')
  } finally {
    myMemberApplyLoading.value = false
  }
}

async function loadAudit(): Promise<void> {
  await Promise.all([loadAuditOrg(), loadAuditMember()])
}

async function loadAuditOrg(): Promise<void> {
  if (!canApproveOrg.value) return
  auditOrgLoading.value = true
  auditOrgError.value = null
  try {
    const result = await fetchOrgApplyAuditPage({
      pageNum: auditOrgPage.value,
      pageSize: 10,
      status: auditStatus.value ?? undefined,
    })
    auditOrgApplies.value = result.records ?? []
    auditOrgTotal.value = toCount(result.total)
  } catch (caught) {
    auditOrgError.value = caught instanceof Error ? caught : new Error('组织申请加载失败')
  } finally {
    auditOrgLoading.value = false
  }
}

async function loadAuditMember(): Promise<void> {
  if (!canAuditMembers.value) return
  auditMemberLoading.value = true
  auditMemberError.value = null
  try {
    const result = await fetchMemberApplyAuditPage({
      pageNum: auditMemberPage.value,
      pageSize: 10,
      status: auditStatus.value ?? undefined,
    })
    auditMemberApplies.value = result.records ?? []
    auditMemberTotal.value = toCount(result.total)
  } catch (caught) {
    auditMemberError.value = caught instanceof Error ? caught : new Error('成员申请加载失败')
  } finally {
    auditMemberLoading.value = false
  }
}

// ---------------------------------------------------------------------------
// 申请弹窗
// ---------------------------------------------------------------------------

const orgApplyDialogRef = ref<HTMLDialogElement | null>(null)
const orgApplyOpen = ref(false)
const orgApplySaving = ref(false)
const orgApplyError = ref('')
const orgApplyForm = reactive({
  applyType: 1 as 1 | 2,
  unitName: '',
  unitType: 1,
  parentId: null as number | null,
  advisor: '',
  targetUnitId: null as number | null,
  reason: '',
})

const memberApplyDialogRef = ref<HTMLDialogElement | null>(null)
const memberApplyOpen = ref(false)
const memberApplySaving = ref(false)
const memberApplyError = ref('')
const memberApplyForm = reactive({
  applyType: 1 as 1 | 2,
  unitId: null as number | null,
  targetRole: 2,
  reason: '',
})

const leaderOrgs = computed(() => myOrgs.value.filter((org) => org.myRole === 1))
const allOrgOptions = computed(() =>
  flatNodes.value
    .filter(({ node }) => node.status === 1)
    .map(({ node }) => ({ id: node.id, name: node.unitName, type: node.unitTypeText })),
)

/** 入社可选全部组织；任职只能选自己已在册的组织（后端会再校验）。 */
const memberApplyOrgOptions = computed(() =>
  memberApplyForm.applyType === 2
    ? myOrgs.value.map((org) => ({ id: org.unitId, name: org.unitName, type: org.unitTypeText }))
    : allOrgOptions.value,
)

async function openOrgApplyDialog(prefillType: 1 | 2 = 1, targetUnitId: number | null = null): Promise<void> {
  await loadMyOrgs()
  orgApplyForm.applyType = prefillType
  orgApplyForm.unitName = ''
  orgApplyForm.unitType = 1
  orgApplyForm.parentId = null
  orgApplyForm.advisor = ''
  orgApplyForm.targetUnitId = targetUnitId
  orgApplyForm.reason = ''
  orgApplyError.value = ''
  orgApplyOpen.value = true
  void nextTick(() => {
    if (!orgApplyDialogRef.value?.open) orgApplyDialogRef.value?.showModal()
  })
}

function closeOrgApplyDialog(): void {
  orgApplyDialogRef.value?.close()
  orgApplyOpen.value = false
}

async function saveOrgApply(): Promise<void> {
  if (orgApplySaving.value) return
  if (!orgApplyForm.reason.trim()) {
    orgApplyError.value = '请填写申请理由'
    return
  }
  if (orgApplyForm.applyType === 1 && !orgApplyForm.unitName.trim()) {
    orgApplyError.value = '请填写组织名称'
    return
  }
  if (orgApplyForm.applyType === 1) {
    if (orgApplyForm.unitType === 1) orgApplyForm.parentId = null
    if (orgApplyForm.unitType !== 1 && orgApplyForm.parentId !== null
      && !applyParentOptions.value.some((item) => item.id === orgApplyForm.parentId)) {
      orgApplyError.value = '上级组织与所选类型不匹配'
      return
    }
  }
  if (orgApplyForm.applyType === 2 && orgApplyForm.targetUnitId === null) {
    orgApplyError.value = '请选择要解散的组织'
    return
  }
  orgApplySaving.value = true
  orgApplyError.value = ''
  try {
    await submitOrgApply(
      orgApplyForm.applyType === 1
        ? {
            applyType: 1,
            unitName: orgApplyForm.unitName.trim(),
            unitType: orgApplyForm.unitType,
            parentId: orgApplyForm.parentId,
            advisor: orgApplyForm.advisor.trim() || null,
            reason: orgApplyForm.reason.trim(),
          }
        : {
            applyType: 2,
            targetUnitId: orgApplyForm.targetUnitId,
            reason: orgApplyForm.reason.trim(),
          },
    )
    toast.success('申请已提交，等待院团委审批')
    closeOrgApplyDialog()
    await loadMyApplies()
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    orgApplySaving.value = false
  }
}

async function openMemberApplyDialog(applyType: 1 | 2, unitId?: number): Promise<void> {
  await loadMyOrgs()
  memberApplyForm.applyType = applyType
  memberApplyForm.unitId = unitId ?? null
  memberApplyForm.targetRole = 2
  memberApplyForm.reason = ''
  memberApplyError.value = ''
  memberApplyOpen.value = true
  void nextTick(() => {
    if (!memberApplyDialogRef.value?.open) memberApplyDialogRef.value?.showModal()
  })
}

function closeMemberApplyDialog(): void {
  memberApplyDialogRef.value?.close()
  memberApplyOpen.value = false
}

async function saveMemberApply(): Promise<void> {
  if (memberApplySaving.value) return
  if (memberApplyForm.unitId === null) {
    memberApplyError.value = '请选择目标组织'
    return
  }
  if (memberApplyForm.applyType === 2 && !memberApplyForm.targetRole) {
    memberApplyError.value = '请选择申请身份'
    return
  }
  if (!memberApplyForm.reason.trim()) {
    memberApplyError.value = '请填写申请理由'
    return
  }
  memberApplySaving.value = true
  memberApplyError.value = ''
  try {
    await submitMemberApply({
      applyType: memberApplyForm.applyType,
      unitId: memberApplyForm.unitId,
      targetRole: memberApplyForm.applyType === 2 ? memberApplyForm.targetRole : null,
      reason: memberApplyForm.reason.trim(),
    })
    toast.success('申请已提交，等待审批')
    closeMemberApplyDialog()
    await loadMyApplies()
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    memberApplySaving.value = false
  }
}

// ---------------------------------------------------------------------------
// 审批
// ---------------------------------------------------------------------------

const rejectDialogRef = ref<HTMLDialogElement | null>(null)
const rejectOpen = ref(false)
const rejectSaving = ref(false)
const rejectKind = ref<'org' | 'member'>('org')
const rejectId = ref<number | null>(null)
const rejectOpinion = ref('')
const rejectError = ref('')

function openReject(kind: 'org' | 'member', id: number): void {
  rejectKind.value = kind
  rejectId.value = id
  rejectOpinion.value = ''
  rejectError.value = ''
  rejectOpen.value = true
  void nextTick(() => {
    if (!rejectDialogRef.value?.open) rejectDialogRef.value?.showModal()
  })
}

function closeReject(): void {
  rejectDialogRef.value?.close()
  rejectOpen.value = false
}

async function saveReject(): Promise<void> {
  if (rejectSaving.value || rejectId.value === null) return
  const opinion = rejectOpinion.value.trim()
  if (!opinion) {
    rejectError.value = '请填写驳回意见'
    return
  }
  rejectSaving.value = true
  rejectError.value = ''
  try {
    if (rejectKind.value === 'org') await rejectOrgApply(rejectId.value, opinion)
    else await rejectMemberApply(rejectId.value, opinion)
    toast.success('已驳回')
    closeReject()
    await loadAudit()
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    rejectSaving.value = false
  }
}

async function approveOrg(row: OrgApplyVO): Promise<void> {
  const ok = await confirm.ask({
    title: '通过组织申请',
    message: `确定通过「${row.unitName || row.targetUnitName || '该申请'}」吗？${row.applyType === 1 ? '通过后将创建组织，申请人自动成为负责人。' : '通过后组织将解散。'}`,
    confirmText: '通过',
  })
  if (!ok) return
  try {
    await approveOrgApply(row.id)
    toast.success('已通过')
    await loadAudit()
    await loadTree(true)
  } catch (caught) {
    describeWriteError(caught)
  }
}

async function approveMember(row: OrgMemberApplyVO): Promise<void> {
  const ok = await confirm.ask({
    title: '通过成员申请',
    message: `确定通过「${row.studentName || '该学生'}」的${row.applyTypeText}申请吗？`,
    confirmText: '通过',
  })
  if (!ok) return
  try {
    await approveMemberApply(row.id)
    toast.success('已通过')
    await loadAudit()
  } catch (caught) {
    describeWriteError(caught)
  }
}

// ---------------------------------------------------------------------------
// Tab / 初始化
// ---------------------------------------------------------------------------

async function selectTab(next: TabKey): Promise<void> {
  if (!tabs.value.some((item) => item.key === next)) return
  if (tab.value === next) return
  tab.value = next
  const query = { ...route.query }
  if (next === 'structure') delete query.tab
  else query.tab = next
  void router.replace({ query })
  if (next === 'my') await loadMyApplies()
  if (next === 'audit') await loadAudit()
}

/** 浏览器前进/后退时查询串变了，页签要跟着走。 */
watch(
  () => route.query.tab,
  (raw) => {
    const query = (Array.isArray(raw) ? raw[0] : raw) ?? ''
    const next: TabKey = query === 'my' && canSeeMyTab.value
      ? 'my'
      : query === 'audit' && canSeeAuditTab.value
        ? 'audit'
        : 'structure'
    if (next !== tab.value) void selectTab(next)
  },
)

onMounted(async () => {
  await loadTree(false)
  await loadMyOrgs()
  if (canSeeMyTab.value) await loadMyApplies()
  if (canSeeAuditTab.value) await loadAudit()
})
</script>

<template>
  <div class="org-page campus-page">
    <CampusHeader current="org"
      title="社团与学生会"
      :description="pageDescription"
    >
      <template #actions>
        <AppRefreshButton label="刷新组织架构" :loading="treeLoading" @click="loadTree(true)" />
        <AppButton v-if="canCreateUnit" variant="primary" icon="plus" @click="openUnitDialog(null)">新建组织</AppButton>
      </template>
    </CampusHeader>
    <aside class="campus-guidance"><strong>组织范围</strong><span>组织成员、负责人及审批操作按当前身份开放；变更后重新读取服务端结果，不在前端绕过组织范围校验。</span></aside>

    <nav class="org-tabs" aria-label="社团与学生会分区">
      <button
        v-for="item in tabs"
        :key="item.key"
        type="button"
        :class="{ 'is-active': tab === item.key }"
        :aria-current="tab === item.key ? 'true' : undefined"
        @click="selectTab(item.key)"
      >
        {{ item.label }}
      </button>
    </nav>

    <!-- 组织架构 -->
    <template v-if="tab === 'structure'">
      <div class="org-layout">
        <AppCard compact class="org-tree-card">
          <template #title>组织架构</template>
          <template #description>{{ flatNodes.length }} 个组织</template>
          <AppInput v-model="treeKeyword" label="搜索组织" type="search" placeholder="名称或编号" label-hidden />
          <AppSkeleton v-if="treeLoading && !flatNodes.length" :lines="6" height="2rem" />
          <AppErrorState v-else-if="treeError" :error="treeError" compact @retry="loadTree(true)" />
          <AppEmptyState
            v-else-if="!visibleNodes.length"
            compact
            icon="org"
            title="暂无组织"
            :description="canApply ? '可以发起「成立组织」申请，由院团委审批后建档。' : '当前没有可浏览的组织。'"
          />
          <ul v-else class="org-tree" role="tree">
            <li v-for="item in visibleNodes" :key="item.node.id" role="none">
              <button
                type="button"
                role="treeitem"
                class="org-tree__item"
                :class="{ 'is-active': selectedId === item.node.id }"
                :style="{ paddingLeft: `${0.75 + item.level * 1.1}rem` }"
                :aria-current="selectedId === item.node.id ? 'true' : undefined"
                @click="selectUnit(item.node.id)"
              >
                <span class="org-tree__name">{{ item.node.unitName }}</span>
                <span class="org-tree__meta">
                  {{ item.node.unitTypeText }} · {{ item.node.memberCount ?? 0 }} 人
                  <span v-if="item.node.status !== 1" class="org-tree__status">{{ item.node.statusText }}</span>
                </span>
              </button>
            </li>
          </ul>
        </AppCard>

        <AppCard v-if="selectedId !== null" class="org-detail-card">
          <AppSkeleton v-if="detailLoading && !detail" :lines="5" height="2rem" />
          <AppErrorState v-else-if="detailError" :error="detailError" compact @retry="loadDetail" />
          <template v-else-if="detail">
            <div class="org-detail__head">
              <div>
                <h2 class="org-detail__title">
                  {{ detail.unitName }}
                  <span class="org-status" :class="`is-${statusTone(detail.status)}`">{{ detail.statusText }}</span>
                </h2>
                <p class="org-detail__sub">
                  {{ detail.unitTypeText }} · {{ detail.unitCode }}
                  <template v-if="detail.parentName"> · 上级：{{ detail.parentName }}</template>
                </p>
              </div>
              <div class="org-detail__actions">
                <template v-if="canApplyAsStudent && detail.status === 1">
                  <AppButton
                    v-if="!selectedMembership"
                    size="s"
                    variant="primary"
                    @click="openMemberApplyDialog(1, detail.id)"
                  >
                    申请加入
                  </AppButton>
                  <AppButton
                    v-else
                    size="s"
                    @click="openMemberApplyDialog(2, detail.id)"
                  >
                    申请任职
                  </AppButton>
                </template>
                <AppButton v-if="canManage" size="s" @click="openUnitDialog(detail)">编辑</AppButton>
                <AppButton
                  v-if="canDissolveUnit && detail.status === 1"
                  size="s"
                  variant="danger"
                  @click="dissolveUnit"
                >
                  解散
                </AppButton>
                <AppButton
                  v-if="canDissolveUnit && detail.status !== 1"
                  size="s"
                  variant="danger"
                  @click="removeUnit"
                >
                  删除
                </AppButton>
              </div>
            </div>

            <dl class="org-facts">
              <div><dt>挂靠学院</dt><dd>{{ detail.collegeName || '—' }}</dd></div>
              <div><dt>指导老师</dt><dd>{{ detail.advisor || '—' }}</dd></div>
              <div><dt>负责人</dt><dd>{{ detail.leaderNames || '暂无' }}</dd></div>
              <div><dt>在册人数</dt><dd>{{ detail.memberCount ?? 0 }} 人</dd></div>
              <div><dt>成立日期</dt><dd>{{ formatDate(detail.foundedDate) }}</dd></div>
              <div v-if="selectedMembership"><dt>我的身份</dt><dd>{{ selectedMembership.myRoleText }}</dd></div>
              <div><dt>创建时间</dt><dd>{{ formatDateTime(detail.createTime) }}</dd></div>
            </dl>

            <div class="org-detail__desc">
              <h3>组织简介</h3>
              <p>{{ detail.description || '暂无简介。' }}</p>
            </div>

            <section v-if="canViewMembers" class="org-members" aria-labelledby="org-members-title">
              <div class="org-members__head">
                <h3 id="org-members-title">成员名单</h3>
                <AppButton v-if="canManageMembers && canSearchStudents" size="s" @click="openAddMember">添加成员</AppButton>
              </div>

              <form class="org-members__tools filter-bar" role="search" @submit.prevent="searchMembers">
                <AppInput v-model="memberKeyword" label="搜索成员" type="search" placeholder="姓名或学号" />
                <label class="crud-field">
                  <span>状态</span>
                  <select v-model.number="memberStatus" @change="searchMembers">
                    <option :value="null">全部</option>
                    <option :value="1">在册</option>
                    <option :value="2">已退出</option>
                  </select>
                </label>
                <div class="org-members__toolbar-actions">
                  <AppButton type="submit">查询</AppButton>
                  <AppButton variant="ghost" @click="resetMemberSearch">重置</AppButton>
                </div>
              </form>

              <AppSkeleton v-if="memberLoading && !members.length" :lines="4" height="2rem" />
              <AppErrorState v-else-if="memberListError" :error="memberListError" compact @retry="loadMembers" />
              <AppEmptyState v-else-if="!members.length" compact icon="user" title="暂无成员" />
              <div v-else class="crud-table-wrap">
                <table class="crud-table">
                  <thead>
                    <tr>
                      <th scope="col">姓名</th>
                      <th scope="col">学号</th>
                      <th scope="col">班级</th>
                      <th scope="col">身份</th>
                      <th scope="col">加入日期</th>
                      <th scope="col">状态</th>
                      <th v-if="canManageMembers" scope="col">操作</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="row in members" :key="row.id">
                      <td><strong>{{ row.studentName || '—' }}</strong></td>
                      <td>{{ row.studentNo || '—' }}</td>
                      <td>{{ row.className || '—' }}</td>
                      <td>{{ row.memberRoleText }}</td>
                      <td>{{ formatDate(row.joinDate) }}</td>
                      <td>{{ row.statusText }}</td>
                      <td v-if="canManageMembers">
                        <div class="crud-row-actions">
                          <AppButton size="s" @click="openEditMember(row)">改身份</AppButton>
                          <AppButton v-if="row.status === 1" size="s" variant="danger" @click="quitMember(row)">置退出</AppButton>
                          <AppButton size="s" variant="danger" @click="removeMember(row)">删除</AppButton>
                        </div>
                      </td>
                    </tr>
                  </tbody>
                </table>
              </div>

              <AppPagination
                v-if="memberTotal"
                :page-num="memberPageNum"
                :page-size="memberPageSize"
                :total="memberTotal"
                :disabled="memberLoading"
                @update:page-num="onMemberPage"
                @update:page-size="onMemberPageSize"
              />
            </section>
          </template>
        </AppCard>
        <AppCard v-else class="org-detail-card">
          <AppEmptyState icon="org" title="选择一个组织" description="从左侧组织树选择组织查看详情与成员。" />
        </AppCard>
      </div>
    </template>

    <!-- 我的组织（原独立页面已并入此页签） -->
    <template v-else-if="tab === 'my'">
      <AppCard class="org-section" divided>
        <template #title>我加入的组织</template>
        <template #description>共 {{ myOrgs.length }} 个组织</template>
        <AppEmptyState
          v-if="!myOrgs.length"
          compact
          icon="myOrg"
          title="还没有加入任何组织"
          :description="canApplyAsStudent ? '可在下方浏览本院组织并申请加入。' : '组织审批通过后会显示在这里。'"
        />
        <ul v-else class="org-mine">
          <li v-for="org in myOrgs" :key="org.unitId" class="org-mine__card">
            <div class="org-mine__head">
              <h3>{{ org.unitName }}</h3>
              <span class="org-status is-brand">{{ org.unitTypeText }}</span>
            </div>
            <p class="org-mine__meta">{{ org.collegeName || '—' }} · {{ org.memberCount }} 名成员</p>
            <p class="org-mine__meta">我的身份：<strong>{{ org.myRoleText }}</strong> · 加入于 {{ formatDate(org.joinDate) }}</p>
            <div class="org-mine__actions">
              <AppButton size="s" @click="viewOrg(org.unitId)">查看组织</AppButton>
              <AppButton v-if="canApplyAsStudent" size="s" @click="openMemberApplyDialog(2, org.unitId)">申请任职</AppButton>
              <AppButton
                v-if="canApplyAsStudent && org.myRole === 1"
                size="s"
                variant="danger"
                @click="openOrgApplyDialog(2, org.unitId)"
              >
                申请解散
              </AppButton>
            </div>
          </li>
        </ul>
      </AppCard>

      <AppCard class="org-section" divided>
        <template #title>可申请加入的组织</template>
        <template #description>共 {{ joinableOrgs.length }} 个组织</template>
        <AppEmptyState
          v-if="!joinableOrgs.length"
          compact
          icon="org"
          title="暂无可申请的组织"
          description="你已加入本院全部在办组织，或当前没有可浏览的组织。"
        />
        <ul v-else class="org-browse">
          <li v-for="org in joinableOrgs" :key="org.id" class="org-browse__card">
            <div class="org-mine__head">
              <h3>{{ org.unitName }}</h3>
              <span class="org-status is-brand">{{ org.unitTypeText }}</span>
            </div>
            <p class="org-mine__meta">{{ org.collegeName || '—' }} · {{ org.memberCount ?? 0 }} 名成员</p>
            <p class="org-mine__meta">负责人：{{ org.leaderNames || '暂无' }}</p>
            <p v-if="org.description" class="org-browse__desc">{{ truncate(org.description, 60) }}</p>
            <div class="org-mine__actions">
              <AppButton
                v-if="canApplyAsStudent"
                size="s"
                variant="primary"
                @click="openMemberApplyDialog(1, org.id)"
              >
                申请加入
              </AppButton>
              <AppButton size="s" variant="ghost" @click="viewOrg(org.id)">查看详情</AppButton>
            </div>
          </li>
        </ul>
      </AppCard>

      <AppCard class="org-section">
        <template #title>发起组织申请</template>
        <template #description>成立/解散由院团委审批；入社/任职可在上方组织卡片直接发起。</template>
        <div class="org-apply-actions">
          <AppButton variant="primary" @click="openOrgApplyDialog(1)">申请成立组织</AppButton>
          <AppButton @click="openOrgApplyDialog(2)">申请解散组织</AppButton>
        </div>
      </AppCard>

      <AppCard class="org-section" divided>
        <template #title>组织成立 / 解散申请</template>
        <template #description>共 {{ myOrgApplyTotal }} 条</template>
        <AppSkeleton v-if="myOrgApplyLoading && !myOrgApplies.length" :lines="3" height="2rem" />
        <AppErrorState v-else-if="myOrgApplyError" :error="myOrgApplyError" compact @retry="loadMyOrgApplies" />
        <AppEmptyState v-else-if="!myOrgApplies.length" compact icon="inbox" title="暂无组织申请" />
        <div v-else class="crud-table-wrap">
          <table class="crud-table">
            <thead>
              <tr>
                <th scope="col">类型</th>
                <th scope="col">组织</th>
                <th scope="col">理由</th>
                <th scope="col">状态</th>
                <th scope="col">审批意见</th>
                <th scope="col">申请时间</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in myOrgApplies" :key="row.id">
                <td>{{ row.applyTypeText }}</td>
                <td>{{ row.unitName || row.targetUnitName || '—' }}</td>
                <td class="org-cell-wrap">{{ truncate(row.reason, 40) || '—' }}</td>
                <td><span class="org-status" :class="`is-${applyTone(row.status)}`">{{ row.statusText }}</span></td>
                <td class="org-cell-wrap">{{ row.reviewOpinion || '—' }}</td>
                <td>{{ formatDateTime(row.applyTime) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <AppPagination
          v-if="myOrgApplyTotal"
          :page-num="myOrgApplyPage"
          :page-size="10"
          :total="myOrgApplyTotal"
          :disabled="myOrgApplyLoading"
          @update:page-num="(page) => { myOrgApplyPage = page; loadMyOrgApplies() }"
        />
      </AppCard>

      <AppCard class="org-section" divided>
        <template #title>入社 / 任职申请</template>
        <template #description>共 {{ myMemberApplyTotal }} 条</template>
        <AppSkeleton v-if="myMemberApplyLoading && !myMemberApplies.length" :lines="3" height="2rem" />
        <AppErrorState v-else-if="myMemberApplyError" :error="myMemberApplyError" compact @retry="loadMyMemberApplies" />
        <AppEmptyState v-else-if="!myMemberApplies.length" compact icon="inbox" title="暂无入社/任职申请" />
        <div v-else class="crud-table-wrap">
          <table class="crud-table">
            <thead>
              <tr>
                <th scope="col">类型</th>
                <th scope="col">组织</th>
                <th scope="col">申请身份</th>
                <th scope="col">理由</th>
                <th scope="col">状态</th>
                <th scope="col">审批意见</th>
                <th scope="col">申请时间</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in myMemberApplies" :key="row.id">
                <td>{{ row.applyTypeText }}</td>
                <td>{{ row.unitName }}</td>
                <td>{{ row.targetRoleText || '—' }}</td>
                <td class="org-cell-wrap">{{ truncate(row.reason, 40) || '—' }}</td>
                <td><span class="org-status" :class="`is-${applyTone(row.status)}`">{{ row.statusText }}</span></td>
                <td class="org-cell-wrap">{{ row.reviewOpinion || '—' }}</td>
                <td>{{ formatDateTime(row.applyTime) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <AppPagination
          v-if="myMemberApplyTotal"
          :page-num="myMemberApplyPage"
          :page-size="10"
          :total="myMemberApplyTotal"
          :disabled="myMemberApplyLoading"
          @update:page-num="(page) => { myMemberApplyPage = page; loadMyMemberApplies() }"
        />
      </AppCard>
    </template>

    <!-- 审批中心 -->
    <template v-else-if="tab === 'audit'">
      <AppCard class="org-section">
        <template #title>待审批筛选</template>
        <div class="org-audit-filter">
          <label class="crud-field">
            <span>状态</span>
            <select v-model.number="auditStatus" @change="loadAudit">
              <option :value="0">只看待审批</option>
              <option :value="null">全部状态</option>
              <option :value="1">已通过</option>
              <option :value="2">已驳回</option>
            </select>
          </label>
          <AppRefreshButton label="刷新组织审批" :loading="auditOrgLoading || auditMemberLoading" @click="loadAudit" />
        </div>
      </AppCard>

      <AppCard v-if="canApproveOrg" class="org-section" divided>
        <template #title>组织成立 / 解散申请</template>
        <template #description>共 {{ auditOrgTotal }} 条</template>
        <AppSkeleton v-if="auditOrgLoading && !auditOrgApplies.length" :lines="3" height="2rem" />
        <AppErrorState v-else-if="auditOrgError" :error="auditOrgError" compact @retry="loadAuditOrg" />
        <AppEmptyState v-else-if="!auditOrgApplies.length" compact icon="inbox" title="暂无组织申请" />
        <div v-else class="crud-table-wrap">
          <table class="crud-table">
            <thead>
              <tr>
                <th scope="col">类型</th>
                <th scope="col">组织</th>
                <th scope="col">申请人</th>
                <th scope="col">学院</th>
                <th scope="col">理由</th>
                <th scope="col">状态</th>
                <th scope="col">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in auditOrgApplies" :key="row.id">
                <td>{{ row.applyTypeText }}</td>
                <td>{{ row.unitName || row.targetUnitName || '—' }}</td>
                <td>{{ row.applicantName || '—' }}</td>
                <td>{{ row.collegeName || '—' }}</td>
                <td class="org-cell-wrap">{{ truncate(row.reason, 36) || '—' }}</td>
                <td><span class="org-status" :class="`is-${applyTone(row.status)}`">{{ row.statusText }}</span></td>
                <td>
                  <div class="crud-row-actions">
                    <AppButton size="s" variant="primary" :disabled="row.status !== 0" @click="approveOrg(row)">通过</AppButton>
                    <AppButton size="s" variant="danger" :disabled="row.status !== 0" @click="openReject('org', row.id)">驳回</AppButton>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <AppPagination
          v-if="auditOrgTotal"
          :page-num="auditOrgPage"
          :page-size="10"
          :total="auditOrgTotal"
          :disabled="auditOrgLoading"
          @update:page-num="(page) => { auditOrgPage = page; loadAuditOrg() }"
        />
      </AppCard>

      <AppCard v-if="canAuditMembers" class="org-section" divided>
        <template #title>入社 / 任职申请</template>
        <template #description>共 {{ auditMemberTotal }} 条</template>
        <AppSkeleton v-if="auditMemberLoading && !auditMemberApplies.length" :lines="3" height="2rem" />
        <AppErrorState v-else-if="auditMemberError" :error="auditMemberError" compact @retry="loadAuditMember" />
        <AppEmptyState v-else-if="!auditMemberApplies.length" compact icon="inbox" title="暂无成员申请" />
        <div v-else class="crud-table-wrap">
          <table class="crud-table">
            <thead>
              <tr>
                <th scope="col">类型</th>
                <th scope="col">组织</th>
                <th scope="col">申请人</th>
                <th scope="col">目标身份</th>
                <th scope="col">理由</th>
                <th scope="col">状态</th>
                <th scope="col">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in auditMemberApplies" :key="row.id">
                <td>{{ row.applyTypeText }}</td>
                <td>{{ row.unitName }}</td>
                <td>{{ row.studentName || '—' }}</td>
                <td>{{ row.targetRoleText || '—' }}</td>
                <td class="org-cell-wrap">{{ truncate(row.reason, 36) || '—' }}</td>
                <td><span class="org-status" :class="`is-${applyTone(row.status)}`">{{ row.statusText }}</span></td>
                <td>
                  <div class="crud-row-actions">
                    <AppButton size="s" variant="primary" :disabled="row.status !== 0" @click="approveMember(row)">通过</AppButton>
                    <AppButton size="s" variant="danger" :disabled="row.status !== 0" @click="openReject('member', row.id)">驳回</AppButton>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <AppPagination
          v-if="auditMemberTotal"
          :page-num="auditMemberPage"
          :page-size="10"
          :total="auditMemberTotal"
          :disabled="auditMemberLoading"
          @update:page-num="(page) => { auditMemberPage = page; loadAuditMember() }"
        />
      </AppCard>
    </template>

    <!-- 组织新建/编辑 -->
    <dialog ref="unitDialogRef" class="crud-dialog org-dialog" aria-labelledby="org-unit-dialog-title" @close="unitDialogOpen = false">
      <form class="crud-dialog__body" novalidate @submit.prevent="saveUnit">
        <header class="crud-dialog__header">
          <div>
            <h2 id="org-unit-dialog-title" class="crud-dialog__title">{{ unitEditing ? '编辑组织' : '新建组织' }}</h2>
            <p class="crud-dialog__desc">编号与类型创建后不可改；部门通过上级组织表达层级。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeUnitDialog">×</button>
        </header>

        <div class="crud-form">
          <AppInput v-model="unitForm.unitName" label="组织名称" required :maxlength="100" />
          <AppInput v-if="!unitEditing" v-model="unitForm.unitCode" label="组织编号" :maxlength="50" hint="留空自动生成" />
          <div class="org-form-grid">
            <label class="crud-field">
              <span>组织类型</span>
              <select v-model.number="unitForm.unitType" :disabled="!!unitEditing" @change="onUnitTypeChange">
                <option :value="1">社团</option>
                <option :value="2">学生会</option>
                <option :value="3">团委</option>
              </select>
            </label>
            <label v-if="!unitEditing && unitForm.unitType !== 1" class="crud-field">
              <span>上级组织</span>
              <select v-model.number="unitForm.parentId">
                <option :value="null">无（顶层组织）</option>
                <option v-for="item in unitParentOptions" :key="item.id" :value="item.id">
                  {{ item.name }}（{{ item.type }}）
                </option>
              </select>
            </label>
          </div>
          <label v-if="!unitEditing && isAdmin" class="crud-field">
            <span>挂靠学院 <b aria-hidden="true">*</b></span>
            <select v-model.number="unitForm.collegeId">
              <option :value="null">请选择学院</option>
              <option v-for="item in collegeOptions" :key="item.id" :value="item.id">{{ item.collegeName }}</option>
            </select>
          </label>
          <div class="org-form-grid">
            <AppInput v-model="unitForm.advisor" label="指导老师" :maxlength="50" />
            <label class="crud-field">
              <span>成立日期</span>
              <input v-model="unitForm.foundedDate" type="date">
            </label>
          </div>
          <label class="crud-field">
            <span>组织简介</span>
            <textarea v-model="unitForm.description" class="org-textarea" rows="4" maxlength="500" />
          </label>
          <AppInput v-model="unitForm.sort" label="排序" inputmode="numeric" hint="数字越小越靠前" />
        </div>

        <p v-if="unitError" class="crud-form-error" role="alert">{{ unitError }}</p>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeUnitDialog">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="unitSaving">{{ unitEditing ? '保存' : '创建' }}</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 成员新增/编辑 -->
    <dialog ref="memberDialogRef" class="crud-dialog org-dialog" aria-labelledby="org-member-dialog-title" @close="memberDialogOpen = false">
      <form class="crud-dialog__body" novalidate @submit.prevent="saveMember">
        <header class="crud-dialog__header">
          <div>
            <h2 id="org-member-dialog-title" class="crud-dialog__title">{{ memberEditing ? '编辑成员' : '添加成员' }}</h2>
            <p class="crud-dialog__desc">身份只决定组织内权限，不会创建新的系统角色。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeMemberDialog">×</button>
        </header>

        <div class="crud-form">
          <template v-if="!memberEditing">
            <label class="crud-field">
              <span>搜索学生</span>
              <div class="org-student-search">
                <input v-model="studentKeyword" type="search" placeholder="输入姓名或学号" @keydown.enter.prevent="searchStudents">
                <AppButton size="s" type="button" :loading="studentSearching" @click="searchStudents">搜索</AppButton>
              </div>
            </label>
            <p v-if="studentSearchError" class="crud-form-error" role="alert">{{ studentSearchError }}</p>
            <label v-if="studentOptions.length" class="crud-field">
              <span>选择学生 <b aria-hidden="true">*</b></span>
              <select v-model.number="memberForm.studentId">
                <option :value="null">请选择</option>
                <option v-for="student in studentOptions" :key="student.id" :value="student.id">
                  {{ student.name }}（{{ student.userNo || '无学号' }} · {{ student.className || '未分班' }}）
                </option>
              </select>
            </label>
          </template>
          <p v-else class="org-member-target">
            学生：<strong>{{ memberEditing.studentName }}</strong>（{{ memberEditing.studentNo || '无学号' }}）
          </p>

          <label class="crud-field">
            <span>成员身份</span>
            <select v-model.number="memberForm.memberRole">
              <option v-for="item in ROLE_OPTIONS" :key="item.value" :value="item.value">{{ item.label }}</option>
            </select>
          </label>

          <template v-if="memberEditing">
            <label class="crud-field">
              <span>状态</span>
              <select v-model.number="memberForm.status">
                <option :value="1">在册</option>
                <option :value="2">已退出</option>
              </select>
            </label>
          </template>
          <label v-else class="crud-field">
            <span>加入日期</span>
            <input v-model="memberForm.joinDate" type="date">
          </label>

          <AppInput v-model="memberForm.remark" label="备注" :maxlength="255" hint="可记具体称谓，如“宣传部部长”" />
        </div>

        <p v-if="memberError" class="crud-form-error" role="alert">{{ memberError }}</p>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeMemberDialog">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="memberSaving">保存</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 组织成立/解散申请 -->
    <dialog ref="orgApplyDialogRef" class="crud-dialog org-dialog" aria-labelledby="org-apply-dialog-title" @close="orgApplyOpen = false">
      <form class="crud-dialog__body" novalidate @submit.prevent="saveOrgApply">
        <header class="crud-dialog__header">
          <div>
            <h2 id="org-apply-dialog-title" class="crud-dialog__title">发起组织申请</h2>
            <p class="crud-dialog__desc">提交后由院团委审批；成立通过后申请人自动成为负责人。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeOrgApplyDialog">×</button>
        </header>

        <div class="crud-form">
          <label class="crud-field">
            <span>申请类型</span>
            <select v-model.number="orgApplyForm.applyType">
              <option :value="1">成立组织</option>
              <option :value="2">解散组织</option>
            </select>
          </label>

          <template v-if="orgApplyForm.applyType === 1">
            <AppInput v-model="orgApplyForm.unitName" label="组织名称" required :maxlength="100" />
            <div class="org-form-grid">
              <label class="crud-field">
                <span>组织类型</span>
                <select v-model.number="orgApplyForm.unitType" @change="onApplyUnitTypeChange">
                  <option :value="1">社团</option>
                  <option :value="2">学生会</option>
                  <option :value="3">团委</option>
                </select>
              </label>
              <label v-if="orgApplyForm.unitType !== 1" class="crud-field">
                <span>上级组织</span>
                <select v-model.number="orgApplyForm.parentId">
                  <option :value="null">不选（成立顶层组织）</option>
                  <option v-for="item in applyParentOptions" :key="item.id" :value="item.id">{{ item.name }}（{{ item.type }}）</option>
                </select>
              </label>
            </div>
            <AppInput v-model="orgApplyForm.advisor" label="指导老师" :maxlength="50" />
          </template>

          <label v-else class="crud-field">
            <span>要解散的组织</span>
            <select v-model.number="orgApplyForm.targetUnitId">
              <option :value="null">请选择（仅限你任正职的组织）</option>
              <option v-for="org in leaderOrgs" :key="org.unitId" :value="org.unitId">{{ org.unitName }}</option>
            </select>
          </label>

          <label class="crud-field">
            <span>申请理由 <b aria-hidden="true">*</b></span>
            <textarea v-model="orgApplyForm.reason" class="org-textarea" rows="4" maxlength="500" />
          </label>
        </div>

        <p v-if="orgApplyError" class="crud-form-error" role="alert">{{ orgApplyError }}</p>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeOrgApplyDialog">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="orgApplySaving">提交申请</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 入社/任职申请 -->
    <dialog ref="memberApplyDialogRef" class="crud-dialog org-dialog" aria-labelledby="org-member-apply-title" @close="memberApplyOpen = false">
      <form class="crud-dialog__body" novalidate @submit.prevent="saveMemberApply">
        <header class="crud-dialog__header">
          <div>
            <h2 id="org-member-apply-title" class="crud-dialog__title">入社 / 任职申请</h2>
            <p class="crud-dialog__desc">入社由组织管理身份审批；任职还需该组织正职/团委副书记或院级审批。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeMemberApplyDialog">×</button>
        </header>

        <div class="crud-form">
          <label class="crud-field">
            <span>申请类型</span>
            <select v-model.number="memberApplyForm.applyType">
              <option :value="1">申请入社</option>
              <option :value="2">申请任职</option>
            </select>
          </label>
          <label class="crud-field">
            <span>目标组织</span>
            <select v-model.number="memberApplyForm.unitId">
              <option :value="null">请选择组织</option>
              <option v-for="item in memberApplyOrgOptions" :key="item.id" :value="item.id">{{ item.name }}（{{ item.type }}）</option>
            </select>
          </label>
          <label v-if="memberApplyForm.applyType === 2" class="crud-field">
            <span>申请身份</span>
            <select v-model.number="memberApplyForm.targetRole">
              <option :value="1">正职</option>
              <option :value="2">副职</option>
              <option :value="3">团委副书记</option>
            </select>
          </label>
          <label class="crud-field">
            <span>申请理由 <b aria-hidden="true">*</b></span>
            <textarea v-model="memberApplyForm.reason" class="org-textarea" rows="4" maxlength="500" />
          </label>
        </div>

        <p v-if="memberApplyError" class="crud-form-error" role="alert">{{ memberApplyError }}</p>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeMemberApplyDialog">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="memberApplySaving">提交申请</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 驳回意见 -->
    <dialog ref="rejectDialogRef" class="crud-dialog org-dialog" aria-labelledby="org-reject-title" @close="rejectOpen = false">
      <form class="crud-dialog__body" novalidate @submit.prevent="saveReject">
        <header class="crud-dialog__header">
          <div>
            <h2 id="org-reject-title" class="crud-dialog__title">驳回申请</h2>
            <p class="crud-dialog__desc">驳回意见会展示给申请人，请说明具体原因。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeReject">×</button>
        </header>
        <label class="crud-field">
          <span>驳回意见 <b aria-hidden="true">*</b></span>
          <textarea v-model="rejectOpinion" class="org-textarea" rows="4" maxlength="255" />
        </label>
        <p v-if="rejectError" class="crud-form-error" role="alert">{{ rejectError }}</p>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeReject">取消</AppButton>
          <AppButton type="submit" variant="danger" :loading="rejectSaving">确认驳回</AppButton>
        </footer>
      </form>
    </dialog>
  </div>
</template>

<style scoped>
.org-page {
  max-width: 1400px;
}

.org-tabs {
  display: flex;
  gap: var(--space-1);
  margin-bottom: var(--space-4);
  border-bottom: 1px solid var(--color-border-subtle);
  overflow-x: auto;
}

.org-tabs button {
  min-height: 2.5rem;
  padding: 0 var(--space-4);
  color: var(--color-text-secondary);
  border-bottom: 2px solid transparent;
  white-space: nowrap;
}

.org-tabs button.is-active {
  color: var(--color-brand);
  font-weight: var(--font-weight-semibold);
  border-bottom-color: var(--color-brand);
}

.org-layout {
  display: grid;
  grid-template-columns: minmax(15rem, 20rem) minmax(0, 1fr);
  gap: var(--space-4);
  align-items: start;
}

.org-tree-card {
  position: sticky;
  top: var(--space-4);
}

.org-tree {
  display: flex;
  flex-direction: column;
  gap: 2px;
  max-height: 60vh;
  margin: var(--space-3) 0 0;
  padding: 0;
  overflow-y: auto;
  list-style: none;
}

.org-tree__item {
  display: flex;
  flex-direction: column;
  gap: 1px;
  width: 100%;
  min-height: 2.5rem;
  padding: var(--space-2) var(--space-3);
  text-align: left;
  border-radius: var(--radius-s);
}

.org-tree__item:hover {
  background: var(--color-bg-hover);
}

.org-tree__item.is-active {
  color: var(--color-brand);
  background: var(--color-bg-selected);
}

.org-tree__name {
  font-weight: var(--font-weight-medium);
  overflow-wrap: anywhere;
}

.org-tree__meta {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.org-tree__status {
  margin-left: var(--space-1);
  color: var(--color-danger-text);
}

.org-detail-card {
  min-width: 0;
}

.org-detail__head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
}

.org-detail__title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
  margin: 0;
  font-size: var(--font-size-xl);
}

.org-detail__sub {
  margin: var(--space-1) 0 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.org-detail__actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

.org-status {
  display: inline-block;
  padding: 1px var(--space-2);
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-regular);
  border-radius: var(--radius-pill);
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
  white-space: nowrap;
}

.org-status.is-normal,
.org-status.is-success {
  color: var(--color-success-text);
  background: var(--color-success-weak);
}

.org-status.is-brand {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.org-status.is-danger {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.org-facts {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 14rem), 1fr));
  gap: var(--space-3);
  margin: var(--space-4) 0;
}

.org-facts > div {
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.org-facts dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.org-facts dd {
  margin: var(--space-1) 0 0;
  font-size: var(--font-size-s);
}

.org-detail__desc h3 {
  margin: 0 0 var(--space-2);
  font-size: var(--font-size-m);
}

.org-detail__desc p {
  margin: 0;
  color: var(--color-text-secondary);
  line-height: var(--line-height-relaxed);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.org-members {
  margin-top: var(--space-5);
  padding-top: var(--space-4);
  border-top: 1px solid var(--color-border-subtle);
}

.org-members__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
  margin-bottom: var(--space-3);
}

.org-members__head h3 {
  margin: 0;
  font-size: var(--font-size-m);
}

.org-members__tools {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: var(--space-3);
  margin-bottom: var(--space-3);
}

.org-members__tools > :first-child {
  flex: 1 1 14rem;
}

.org-members__toolbar-actions {
  display: flex;
  gap: var(--space-2);
  margin-left: auto;
}

.org-section + .org-section {
  margin-top: var(--space-4);
}

.org-apply-actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

.org-mine,
.org-browse {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 18rem), 1fr));
  gap: var(--space-4);
  margin: 0;
  padding: 0;
  list-style: none;
}

.org-mine__card,
.org-browse__card {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding: var(--space-4);
  background: var(--color-bg-canvas);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
}

.org-mine__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-2);
}

.org-mine__head h3 {
  margin: 0;
  font-size: var(--font-size-l);
  overflow-wrap: anywhere;
}

.org-mine__meta {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.org-mine__actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  margin-top: auto;
  padding-top: var(--space-2);
}

.org-browse__desc {
  margin: 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
  overflow-wrap: anywhere;
}

.org-audit-filter {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: var(--space-3);
}

.org-cell-wrap {
  max-width: 18rem;
  overflow-wrap: anywhere;
}

.org-dialog {
  width: min(40rem, calc(100vw - 2rem));
}

.org-form-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 12rem), 1fr));
  gap: var(--space-3);
}

.org-textarea {
  width: 100%;
  padding: var(--space-3);
  font: inherit;
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
  resize: vertical;
}

.org-textarea:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
}

.org-dialog input[type='date'] {
  min-height: 2.5rem;
  padding: 0 var(--space-3);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

.org-student-search {
  display: flex;
  gap: var(--space-2);
}

.org-student-search input {
  flex: 1 1 auto;
  min-height: 2.5rem;
  padding: 0 var(--space-3);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

.org-member-target {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

@media (max-width: 1024px) {
  .org-layout {
    grid-template-columns: 1fr;
  }

  .org-tree-card {
    position: static;
  }

  .org-tree {
    max-height: 18rem;
  }
}
</style>
