<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import AppButton from '@/components/AppButton.vue'
import AppActionMenu from '@/components/AppActionMenu.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppInput from '@/components/AppInput.vue'
import PeopleHeader from '@/components/people/PeopleHeader.vue'
import '@/styles/people.css'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { archiveStudent, batchArchiveStudents, createStudent, deleteStudent, downloadStudentTemplate, exportStudents, fetchArchiveCandidates, fetchArchiveLogs, fetchArchiveStudents, fetchClassOptions, fetchMyProfileChange, fetchPendingProfileChanges, fetchProfileEditConfig, fetchStudent, fetchStudents, importStudents, precheckImport, reviewProfileChange, setProfileEditConfig, submitProfileChange, updateStudent, type ArchiveLogVO, type ClassOption, type InitialCredentialVO, type ProfileChange, type StudentImportResult, type StudentVO } from '@/api/endpoints/student'
import { createClass } from '@/api/endpoints/edu'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { saveCredentialCsv } from '@/utils/credentials'

type GroupKey = 'basic' | 'academic' | 'contact' | 'other'
interface FieldMeta { key: keyof StudentVO; label: string; group: GroupKey; type?: 'text' | 'email'; self?: boolean }
interface MissingClassRow {
  item: NonNullable<StudentImportResult['missingClasses']>[number]
  mode: 'existing' | 'new'
  targetClassId: string
  newClassName: string
  newClassCode: string
  newGrade: string
}
const GROUPS: Array<{ key: GroupKey; label: string }> = [{ key: 'basic', label: '基本信息' }, { key: 'academic', label: '学籍信息' }, { key: 'contact', label: '联系方式' }, { key: 'other', label: '其他信息' }]
const POLITICAL_STATUSES = ['群众', '共青团员', '中共党员（预备党员）', '中共党员']

const FIELDS: FieldMeta[] = [
  { key: 'name', label: '姓名', group: 'basic', self: true }, { key: 'formerName', label: '曾用名', group: 'basic', self: true }, { key: 'englishName', label: '英文姓名', group: 'basic', self: true }, { key: 'gender', label: '性别', group: 'basic', self: true }, { key: 'birthDate', label: '出生日期', group: 'basic', self: true }, { key: 'idCard', label: '证件号码', group: 'basic', self: true }, { key: 'nationality', label: '民族', group: 'basic', self: true }, { key: 'politicalStatus', label: '政治面貌', group: 'basic', self: true }, { key: 'politicalJoinDate', label: '政治面貌加入时间', group: 'basic', self: true }, { key: 'householdAddress', label: '户口所在地', group: 'basic', self: true }, { key: 'bloodType', label: '血型', group: 'basic', self: true }, { key: 'studentCategory', label: '学生类别', group: 'basic', self: true },
  { key: 'schoolStudentId', label: '学号ID', group: 'academic' }, { key: 'userNo', label: '学号', group: 'academic' }, { key: 'username', label: '登录账号', group: 'academic' }, { key: 'collegeName', label: '学院', group: 'academic' }, { key: 'majorName', label: '专业', group: 'academic' }, { key: 'className', label: '班级', group: 'academic' }, { key: 'enrollYear', label: '入学年份', group: 'academic' }, { key: 'enrollmentDate', label: '入学日期', group: 'academic', self: true }, { key: 'educationLevel', label: '学历层次', group: 'academic', self: true }, { key: 'studyLength', label: '学制', group: 'academic', self: true }, { key: 'enrollmentType', label: '入学方式', group: 'academic', self: true }, { key: 'status', label: '学籍状态', group: 'academic' }, { key: 'dormBuilding', label: '宿舍楼', group: 'academic' }, { key: 'dormRoom', label: '宿舍号', group: 'academic' },
  { key: 'phone', label: '手机号码', group: 'contact', self: true }, { key: 'email', label: '电子邮箱', group: 'contact', type: 'email', self: true }, { key: 'contactAddress', label: '家庭地址', group: 'contact', self: true }, { key: 'homePhone', label: '家庭电话', group: 'contact', self: true }, { key: 'postalCode', label: '邮政编码', group: 'contact', self: true }, { key: 'qq', label: 'QQ号码', group: 'contact', self: true },
  { key: 'nativePlace', label: '籍贯', group: 'other', self: true }, { key: 'maritalStatus', label: '婚姻状况', group: 'other', self: true }, { key: 'heightCm', label: '身高（cm）', group: 'other', self: true }, { key: 'weightKg', label: '体重（kg）', group: 'other', self: true }, { key: 'healthStatus', label: '健康状况', group: 'other', self: true }, { key: 'religion', label: '宗教信仰', group: 'other', self: true }, { key: 'sourceProvince', label: '生源地', group: 'other', self: true }, { key: 'highSchool', label: '毕业中学', group: 'other', self: true }, { key: 'candidateNo', label: '考生号', group: 'other', self: true }, { key: 'admissionNoticeNo', label: '录取通知书编号', group: 'other' }, { key: 'foreignLanguage', label: '外语语种', group: 'other' }, { key: 'specialty', label: '考生特长', group: 'other' }, { key: 'volunteerNo', label: '志愿号', group: 'other' }, { key: 'admissionScore', label: '投档成绩', group: 'other' }, { key: 'candidateType', label: '考生类型', group: 'other' }, { key: 'examCategory', label: '报考科类', group: 'other' }, { key: 'candidateSource', label: '考生来源', group: 'other' }, { key: 'examType', label: '考试类型', group: 'other' }, { key: 'candidateCategory', label: '考生类别', group: 'other' }, { key: 'graduationCategory', label: '毕业类别', group: 'other' }, { key: 'highSchoolCode', label: '毕业中学代码', group: 'other' }, { key: 'nationality1', label: '民族1', group: 'other' }, { key: 'idType', label: '证件类型', group: 'other' }, { key: 'phone2', label: '联系手机2', group: 'other' }, { key: 'recipient', label: '收件人', group: 'other' }, { key: 'rewardsPunishments', label: '考生奖励和处分', group: 'other' }, { key: 'totalScore', label: '入学总分', group: 'other' }, { key: 'informationTechnologyScore', label: '信息技术', group: 'other' }, { key: 'bonusScore', label: '照顾分', group: 'other' }, { key: 'cultureTotalScore', label: '文化总分', group: 'other' }, { key: 'cultureAdmissionScore', label: '文化投档分', group: 'other' }, { key: 'majorBaseScore', label: '专业基准分', group: 'other' }, { key: 'createTime', label: '建档时间', group: 'other' }]

const userStore = useUserStore(), confirm = useConfirm(), toast = useToast()
const canUpdate = computed(() => userStore.hasPerm('system:student:update')), canDelete = computed(() => userStore.hasPerm('system:student:delete'))
const isStudent = computed(() => userStore.hasRole('student') && !canUpdate.value), isAdmin = computed(() => userStore.hasRole('admin')), isCounselor = computed(() => userStore.hasRole('counselor'))
const canCreate = computed(() => userStore.hasPerm('system:student:add')), canImport = canCreate, canExport = computed(() => !isStudent.value && userStore.hasPerm('system:student:list'))
const importReport = ref<StudentImportResult | null>(null), fileInput = ref<HTMLInputElement | null>(null)
const classResolveOpen = ref(false), classResolveDialogRef = ref<HTMLDialogElement | null>(null)
const pendingImportFile = ref<File | null>(null), missingClassRows = ref<MissingClassRow[]>([]), classResolving = ref(false)
const rows = ref<StudentVO[]>([]), total = ref(0), loading = ref(false), error = ref<Error | null>(null), pageNum = ref(1), pageSize = ref(10), keyword = ref(''), status = ref(''), classId = ref<number | ''>('')
const classes = ref<ClassOption[]>([]), viewMode = ref<'list' | 'review'>('list')
const profileEditEnabled = ref(false), latestChange = ref<ProfileChange | null>(null), personalEditing = ref(false), personalTab = ref<GroupKey>('basic')
const personalForm = reactive<Record<string, any>>({}), personalAvatarUrl = computed(() => userStore.user?.avatarUrl || rows.value[0]?.avatarUrl || null)
const detail = ref<StudentVO | null>(null), detailOpen = ref(false), detailDialogRef = ref<HTMLDialogElement | null>(null)
const editOpen = ref(false), editDialogRef = ref<HTMLDialogElement | null>(null), editForm = reactive<Record<string, any>>({})
const createOpen = ref(false), createDialogRef = ref<HTMLDialogElement | null>(null), createError = ref(''), creating = ref(false), createdCredential = ref<InitialCredentialVO | null>(null)
const createForm = reactive<Record<string, any>>({ studentNo: '', name: '', gender: 0, classId: '', enrollYear: '', phone: '', idCard: '', password: '', status: 0 })
const pendingChanges = ref<ProfileChange[]>([]), reviewChangeRow = ref<ProfileChange | null>(null), reviewStudent = ref<StudentVO | null>(null), reviewRemark = ref(''), reviewDialogRef = ref<HTMLDialogElement | null>(null), reviewing = ref(false)
const canArchiveList = computed(() => userStore.hasPerm('system:student:archive:list'))
const canArchiveManage = computed(() => userStore.hasPerm('system:student:archive:manage'))
const dataMode = ref<'active' | 'archived'>('active')
const archiveOpen = ref(false), archiveDialogRef = ref<HTMLDialogElement | null>(null), archiveTarget = ref<StudentVO | null>(null), archiveReason = ref(''), archiving = ref(false)
const batchOpen = ref(false), batchDialogRef = ref<HTMLDialogElement | null>(null), batchClassId = ref(''), batchReason = ref(''), batchCandidates = ref<StudentVO[]>([]), batchSelectedIds = ref<number[]>([]), batchLoading = ref(false), batchArchiving = ref(false)
const logsOpen = ref(false), logsDialogRef = ref<HTMLDialogElement | null>(null), logsStudent = ref<StudentVO | null>(null), archiveLogs = ref<ArchiveLogVO[]>([]), logsLoading = ref(false)
watch(detailOpen, async open => { await nextTick(); if (open && !detailDialogRef.value?.open) detailDialogRef.value?.showModal(); if (!open && detailDialogRef.value?.open) detailDialogRef.value.close() })
watch(createOpen, async open => { await nextTick(); if (open && !createDialogRef.value?.open) createDialogRef.value?.showModal(); if (!open && createDialogRef.value?.open) createDialogRef.value.close() })
watch(editOpen, async open => { await nextTick(); if (open && !editDialogRef.value?.open) editDialogRef.value?.showModal(); if (!open && editDialogRef.value?.open) editDialogRef.value.close() })
watch(archiveOpen, async open => { await nextTick(); if (open && !archiveDialogRef.value?.open) archiveDialogRef.value?.showModal(); if (!open && archiveDialogRef.value?.open) archiveDialogRef.value.close() })
watch(batchOpen, async open => { await nextTick(); if (open && !batchDialogRef.value?.open) batchDialogRef.value?.showModal(); if (!open && batchDialogRef.value?.open) batchDialogRef.value.close() })
watch(logsOpen, async open => { await nextTick(); if (open && !logsDialogRef.value?.open) logsDialogRef.value?.showModal(); if (!open && logsDialogRef.value?.open) logsDialogRef.value.close() })
watch(classResolveOpen, async open => { await nextTick(); if (open && !classResolveDialogRef.value?.open) classResolveDialogRef.value?.showModal(); if (!open && classResolveDialogRef.value?.open) classResolveDialogRef.value.close() })
const currentFields = computed(() => FIELDS.filter(f => f.group === personalTab.value)), reviewFields = computed(() => FIELDS.filter(f => f.self))
const excludedEditKeys = ['userNo', 'username', 'collegeName', 'majorName', 'className', 'status', 'createTime']
function genderText(v: unknown) { return Number(v) === 1 ? '男' : Number(v) === 2 ? '女' : '未知' }
function statusText(v: unknown) { return ['在读', '休学', '退学', '毕业', '入伍保留学籍'][Number(v)] ?? '未知' }
function display(v: unknown) { return v === null || v === undefined || v === '' ? '—' : String(v) }
function fieldValue(source: Partial<StudentVO> | null, field: FieldMeta) { if (!source) return '—'; const v = source[field.key]; return field.key === 'gender' ? genderText(v) : field.key === 'status' ? statusText(v) : display(v) }
function isChanged(field: FieldMeta) { return !!reviewChangeRow.value && !!reviewStudent.value && display(reviewChangeRow.value[field.key]) !== display(reviewStudent.value[field.key]) }

async function load() { loading.value = true; error.value = null; try { const query = { keyword: keyword.value.trim() || undefined, status: status.value === '' ? undefined : Number(status.value), filterClassId: classId.value === '' ? undefined : classId.value, pageNum: pageNum.value, pageSize: pageSize.value }; const result = dataMode.value === 'archived' ? await fetchArchiveStudents(query) : await fetchStudents(query); rows.value = result.records ?? []; total.value = result.total ?? 0; if (isStudent.value && rows.value[0]) { Object.assign(personalForm, rows.value[0]); const [config, change] = await Promise.all([fetchProfileEditConfig(), fetchMyProfileChange()]); profileEditEnabled.value = config.enabled; latestChange.value = change } if (isAdmin.value) profileEditEnabled.value = (await fetchProfileEditConfig()).enabled; if (isCounselor.value) pendingChanges.value = await fetchPendingProfileChanges() } catch (e) { error.value = e instanceof Error ? e : new Error('学生数据加载失败') } finally { loading.value = false } }
async function toggleProfileEdit() { await setProfileEditConfig(!profileEditEnabled.value); profileEditEnabled.value = !profileEditEnabled.value; toast.success(profileEditEnabled.value ? '已开放学生个人信息编辑' : '已关闭学生个人信息编辑') }
async function submitPersonal() { const payload = Object.fromEntries(FIELDS.filter(f => f.self).map(f => [f.key, personalForm[f.key] === '' ? null : personalForm[f.key]])); await submitProfileChange(payload); latestChange.value = await fetchMyProfileChange(); personalEditing.value = false; toast.success('个人信息已提交，等待辅导员审核') }
async function openDetail(row: StudentVO) { detail.value = await fetchStudent(row.id); detailOpen.value = true }
async function openEdit(row: StudentVO) { const full = await fetchStudent(row.id); Object.keys(editForm).forEach(k => delete editForm[k]); Object.assign(editForm, full, { classId: full.classId == null ? '' : String(full.classId) }); editOpen.value = true }
async function saveEdit() { if (!editForm.id || !String(editForm.name || '').trim()) return; const payload: Record<string, unknown> = { ...editForm };['id', 'userId', 'avatarUrl', 'collegeId', 'collegeName', 'majorId', 'majorName', 'className', 'createTime'].forEach(k => delete payload[k]); payload.studentNo = String(editForm.userNo || '').trim(); payload.classId = editForm.classId === '' ? null : Number(editForm.classId); await updateStudent(Number(editForm.id), payload); editOpen.value = false; toast.success('学生完整档案已更新'); await load() }

function openCreate(): void {
  Object.assign(createForm, { studentNo: '', name: '', gender: 0, classId: '', enrollYear: '', phone: '', idCard: '', password: '', status: 0 })
  createError.value = ''
  createOpen.value = true
}

async function submitCreate(): Promise<void> {
  if (creating.value) return
  const studentNo = String(createForm.studentNo || '').trim()
  const name = String(createForm.name || '').trim()
  if (studentNo.length < 3) { createError.value = '学号至少 3 位'; return }
  if (!name) { createError.value = '请填写学生姓名'; return }
  if (createForm.password && String(createForm.password).length < 6) { createError.value = '初始密码至少 6 位'; return }
  creating.value = true
  createError.value = ''
  try {
    createdCredential.value = await createStudent({
      studentNo,
      name,
      gender: Number(createForm.gender) || 0,
      classId: createForm.classId === '' ? null : Number(createForm.classId),
      enrollYear: String(createForm.enrollYear || '').trim() || null,
      phone: String(createForm.phone || '').trim() || null,
      idCard: String(createForm.idCard || '').trim() || null,
      password: createForm.password ? String(createForm.password) : undefined,
      status: Number(createForm.status) || 0,
    })
    createOpen.value = false
    dataMode.value = 'active'
    pageNum.value = 1
    toast.success(`学生「${name}」已建档，登录账号 ${studentNo}`)
    await load()
  } catch (caught) {
    createError.value = caught instanceof Error ? caught.message : '学生建档失败'
  } finally {
    creating.value = false
  }
}

function downloadCreatedCredential(): void {
  const item = createdCredential.value
  if (!item) return
  saveCredentialCsv('学生初始密码清单.csv', ['学号', '姓名', '初始密码'], [[item.account, item.realName, item.initialPassword]])
}
async function remove(row: StudentVO) { if (!await confirm.ask({ title: '删除学生档案', message: `确定将“${row.name}（${row.userNo}）”移入回收站吗？`, confirmText: '删除', tone: 'danger' })) return; await deleteStudent(row.id); toast.success('学生档案已移入回收站'); await load() }
async function openReview(change: ProfileChange) { reviewChangeRow.value = change; reviewStudent.value = await fetchStudent(change.studentId); reviewRemark.value = ''; reviewDialogRef.value?.showModal() }
async function decideReview(decision: 1 | 2) { if (!reviewChangeRow.value || reviewing.value) return; if (decision === 2 && !reviewRemark.value.trim()) { toast.warning('驳回时请填写审核意见'); return } reviewing.value = true; try { await reviewProfileChange(reviewChangeRow.value.id, decision, reviewRemark.value.trim() || undefined); toast.success(decision === 1 ? '学生信息变更已通过' : '学生信息变更已驳回'); reviewDialogRef.value?.close(); pendingChanges.value = await fetchPendingProfileChanges(); await load() } finally { reviewing.value = false } }
function switchDataMode(mode: 'active' | 'archived') {
  if (dataMode.value === mode) return
  dataMode.value = mode
  pageNum.value = 1
  rows.value = []
  total.value = 0
  void load()
}

function openArchive(row: StudentVO) {
  archiveTarget.value = row
  archiveReason.value = ''
  archiveOpen.value = true
}

async function submitArchive() {
  const row = archiveTarget.value
  if (!row) return
  if (!archiveReason.value.trim()) { toast.warning('请填写归档原因'); return }
  if (!await confirm.ask({
    title: '确认归档学生',
    message: `确定归档“${row.name}（${row.userNo || row.username || row.id}）”吗？归档后将从常规列表隐藏，数据仍可编辑但不可删除；在读学生归档后状态将变为“毕业”。`,
    confirmText: '确认归档',
    tone: 'danger',
  })) return
  archiving.value = true
  try {
    await archiveStudent(row.id, archiveReason.value.trim())
    toast.success('学生已归档，可在“归档数据”中查看')
    archiveOpen.value = false
    await load()
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '归档失败')
  } finally {
    archiving.value = false
  }
}

function openBatch() {
  batchClassId.value = ''
  batchReason.value = ''
  batchCandidates.value = []
  batchSelectedIds.value = []
  batchOpen.value = true
}

async function loadBatchCandidates() {
  if (!batchClassId.value) { toast.warning('请先选择班级'); return }
  batchLoading.value = true
  try {
    batchCandidates.value = await fetchArchiveCandidates(Number(batchClassId.value))
    batchSelectedIds.value = batchCandidates.value.map(item => item.id)
    if (!batchCandidates.value.length) toast.warning('该班级暂无待归档的毕业学生')
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '待归档名单加载失败')
  } finally {
    batchLoading.value = false
  }
}

function toggleAllBatch() {
  batchSelectedIds.value = batchSelectedIds.value.length === batchCandidates.value.length
    ? []
    : batchCandidates.value.map(item => item.id)
}

async function submitBatch() {
  if (!batchClassId.value) { toast.warning('请选择班级'); return }
  if (!batchSelectedIds.value.length) { toast.warning('请选择至少一名学生'); return }
  if (!batchReason.value.trim()) { toast.warning('请填写归档原因'); return }
  const target = classes.value.find(item => item.id === Number(batchClassId.value))
  if (!await confirm.ask({
    title: '确认整班归档',
    message: `确定将${target?.className || '所选班级'}的 ${batchSelectedIds.value.length} 名毕业学生归档吗？归档后将从常规列表隐藏。`,
    confirmText: '确认归档',
    tone: 'danger',
  })) return
  batchArchiving.value = true
  try {
    const count = await batchArchiveStudents({
      classId: Number(batchClassId.value),
      studentIds: batchSelectedIds.value,
      reason: batchReason.value.trim(),
    })
    toast.success(`已归档 ${count} 名学生`)
    batchOpen.value = false
    dataMode.value = 'archived'
    pageNum.value = 1
    await load()
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '整班归档失败')
  } finally {
    batchArchiving.value = false
  }
}

async function openArchiveLogs(row: StudentVO) {
  logsStudent.value = row
  archiveLogs.value = []
  logsOpen.value = true
  logsLoading.value = true
  try {
    archiveLogs.value = await fetchArchiveLogs(row.id)
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '归档记录加载失败')
  } finally {
    logsLoading.value = false
  }
}

function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  URL.revokeObjectURL(url)
}
function exportQuery() {
  return {
    keyword: keyword.value.trim() || undefined,
    status: status.value === '' ? undefined : Number(status.value),
    filterClassId: classId.value === '' ? undefined : classId.value,
  }
}
async function downloadTemplate(): Promise<void> {
  try { saveBlob(await downloadStudentTemplate(), '学生导入模板.xlsx') }
  catch (caught) { toast.error(caught instanceof Error ? caught.message : '模板下载失败') }
}
async function exportList(): Promise<void> {
  try {
    saveBlob(await exportStudents(exportQuery()), '学生花名册.xlsx')
    toast.success('学生花名册已导出')
  } catch (caught) { toast.error(caught instanceof Error ? caught.message : '导出失败') }
}
function defaultClassCode(): string {
  return 'IMP' + Math.random().toString(36).slice(2, 8).toUpperCase()
}

function classOptionsFor(item: MissingClassRow['item']): ClassOption[] {
  return classes.value.filter(c =>
    (!item.collegeName || c.collegeName === item.collegeName)
    && (!item.majorName || c.majorName === item.majorName))
}

async function onFileSelected(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  if (!/\.xlsx?$/i.test(file.name)) { toast.warning('请选择 .xlsx 或 .xls 文件'); return }
  try {
    // 先预检：只校验不落库，发现缺失班级时弹窗让用户选择已有班级或确认新建
    const precheck = await precheckImport(file)
    importReport.value = precheck
    if (precheck.missingClasses?.length) {
      pendingImportFile.value = file
      missingClassRows.value = precheck.missingClasses.map(item => {
        const matched = classOptionsFor(item)[0]
        return {
          item,
          mode: matched ? 'existing' : 'new',
          targetClassId: matched ? String(matched.id) : '',
          newClassName: item.className,
          newClassCode: defaultClassCode(),
          newGrade: item.gradeSuggestion || '',
        }
      })
      classResolveOpen.value = true
      return
    }
    await doImport(file, {})
  } catch (caught) { toast.error(caught instanceof Error ? caught.message : '导入失败') }
}

async function doImport(file: File, mappings: Record<string, number>): Promise<void> {
  importReport.value = await importStudents(file, mappings)
  const message = `导入完成：成功 ${importReport.value.success} 条，失败 ${importReport.value.fail} 条`
  if (importReport.value.fail) toast.warning(message)
  else toast.success(message)
  await load()
}

async function confirmClassResolve(): Promise<void> {
  const file = pendingImportFile.value
  if (!file) return
  const mappings: Record<string, number> = {}
  classResolving.value = true
  try {
    for (const row of missingClassRows.value) {
      if (row.mode === 'existing') {
        if (!row.targetClassId) { toast.warning(`请为班级「${row.item.className}」选择实际要使用的班级`); return }
        mappings[row.item.className] = Number(row.targetClassId)
      } else {
        if (!row.item.collegeId || !row.item.majorId) {
          toast.warning(`班级「${row.item.className}」的院系/专业不存在，无法新建，请改选已有班级`)
          return
        }
        if (!row.newClassName.trim() || !row.newClassCode.trim() || !row.newGrade.trim()) {
          toast.warning(`请补全班级「${row.item.className}」的新建信息`)
          return
        }
        const newId = await createClass({
          className: row.newClassName.trim(),
          classCode: row.newClassCode.trim(),
          grade: row.newGrade.trim(),
          collegeId: row.item.collegeId,
          majorId: row.item.majorId,
        })
        mappings[row.item.className] = newId
      }
    }
    await doImport(file, mappings)
    classResolveOpen.value = false
    pendingImportFile.value = null
    classes.value = await fetchClassOptions()
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '班级处理失败，未执行导入')
  } finally {
    classResolving.value = false
  }
}
function search() { pageNum.value = 1; void load() }
function downloadInitialCredentials(): void {
  const list = importReport.value?.initialCredentials ?? []
  if (!list.length) return
  saveCredentialCsv(
    '学生初始密码清单.csv',
    ['学号', '姓名', '初始密码'],
    list.map((item) => [item.studentNo, item.name, item.initialPassword]),
  )
}
onMounted(async () => { const [, opts] = await Promise.allSettled([load(), fetchClassOptions()]); if (opts.status === 'fulfilled') classes.value = opts.value })
</script>

<template>
  <div class="student-page people-page">
    <PeopleHeader current="student" :count="!isStudent && viewMode === 'list' ? total : undefined" :count-label="dataMode === 'archived' ? '条归档记录' : '条学生记录'" :loading="loading" :title="isStudent ? '我的信息' : '学生管理'"
      :description="isStudent ? '查看并维护个人档案；提交修改后由辅导员审核。' : '查看、维护学生完整档案，并处理个人信息变更申请。'"><template #actions>
        <template v-if="!isStudent">
          <AppButton v-if="canCreate" variant="primary" icon="plus" @click="openCreate">新增学生</AppButton>
          <AppButton v-if="canArchiveList && dataMode === 'archived'" @click="switchDataMode('active')">返回在册学生</AppButton>
          <AppActionMenu v-if="canArchiveList || canArchiveManage || canImport || canExport || isAdmin">
            <AppButton v-if="canArchiveList && dataMode === 'active'" variant="ghost" @click="switchDataMode('archived')">查看归档数据</AppButton>
            <AppButton v-if="canArchiveManage && dataMode === 'active'" variant="ghost" @click="openBatch">整班归档</AppButton>
            <AppButton v-if="canImport" variant="ghost" @click="downloadTemplate">下载学生模板</AppButton>
            <AppButton v-if="canImport" variant="ghost" @click="fileInput?.click()">导入学生</AppButton>
            <AppButton v-if="canExport" variant="ghost" @click="exportList">导出学生</AppButton>
            <AppButton v-if="isAdmin" :variant="profileEditEnabled ? 'danger' : 'ghost'" @click="toggleProfileEdit">{{ profileEditEnabled ? '关闭学生自助编辑' : '开放学生自助编辑' }}</AppButton>
          </AppActionMenu>
          <input ref="fileInput" class="visually-hidden" type="file" accept=".xlsx,.xls" @change="onFileSelected">
        </template>
        <AppButton v-if="isCounselor" :variant="viewMode === 'review' ? 'primary' : 'secondary'"
          @click="viewMode = viewMode === 'review' ? 'list' : 'review'">
          {{ viewMode === 'review' ? '返回学生列表' : `信息审核${pendingChanges.length ? `（${pendingChanges.length}）` : ''}` }}
        </AppButton>
      </template>
    </PeopleHeader>

    <aside v-if="isStudent" class="people-guidance"><strong>个人档案</strong><span>可查看学籍资料；提交个人信息修改后，待辅导员审核通过才会生效。</span></aside>
    <aside v-else-if="viewMode === 'review'" class="people-guidance"><strong>信息审核</strong><span>核对原始档案与变更申请后，再决定通过或驳回；当前待处理 {{ pendingChanges.length }} 项。</span></aside>
    <aside v-else class="people-guidance"><strong>档案管理</strong><span>{{ dataMode === 'archived' ? '当前为归档数据，恢复与查看操作按权限开放。' : '支持学生处28列学籍表；请先下载模板，导入前预检班级映射，部分成功会单独提示。' }}</span></aside>

    <section v-if="createdCredential" class="import-report" aria-live="polite">
      <div><strong>新建学生成功</strong><span>{{ createdCredential.realName }} · 登录账号
          {{ createdCredential.account }} · 初始密码 {{ createdCredential.initialPassword }}</span></div>
      <button type="button" aria-label="关闭新建结果" @click="createdCredential = null">×</button>
      <div class="import-credentials">
        <p><strong>初始凭据（仅显示一次）</strong><span>请转交本人；首次登录会强制改密。</span>
          <AppButton size="s" @click="downloadCreatedCredential">下载初始密码清单</AppButton></p>
      </div>
    </section>

    <section v-if="importReport" class="import-report" aria-live="polite">
      <div><strong>{{ importReport.mode === 'PRECHECK' ? '导入预检结果（尚未写入）' : importReport.fail ? '导入部分完成' : '最近一次导入' }}</strong><span>共 {{ importReport.total }} 条，成功 {{ importReport.success }} 条，失败 {{ importReport.fail }} 条</span></div>
      <button type="button" aria-label="关闭导入结果" @click="importReport = null">×</button>
      <ul v-if="importReport.errors.length"><li v-for="item in importReport.errors.slice(0, 8)" :key="`${item.rowNum}-${item.studentNo}`">第 {{ item.rowNum }} 行 · {{ item.studentNo || '无学号' }}：{{ item.reason }}</li></ul>
      <div v-if="importReport.initialCredentials?.length" class="import-credentials">
        <p><strong>初始密码（统一 123456）</strong><span>请转交本人；首次登录会强制改密。</span>
          <AppButton size="s" @click="downloadInitialCredentials">下载初始密码清单</AppButton>
        </p>
        <ul class="import-credentials__list">
          <li v-for="item in importReport.initialCredentials" :key="item.studentNo">
            <span>{{ item.studentNo }} · {{ item.name || '—' }}</span><code>{{ item.initialPassword }}</code>
          </li>
        </ul>
      </div>
    </section>

    <section v-if="isCounselor && viewMode === 'review'" class="review-page">
      <div class="review-head">
        <div>
          <h2>学生信息审核</h2>
          <p>逐项核对当前档案与申请内容，再执行通过或驳回。</p>
        </div><span>{{ pendingChanges.length }} 项待处理</span>
      </div>
      <div v-if="pendingChanges.length" class="review-list">
        <AppCard v-for="change in pendingChanges" :key="change.id" compact class="review-card">
          <div class="review-identity"><span>
              <AppIcon name="student" :size="22" />
            </span>
            <div><strong>{{ change.studentName }}</strong><small>{{ change.studentNo }} ·
                {{ change.className || '未分班' }}</small>
            </div>
          </div>
          <div class="review-time"><small>提交时间</small><strong>{{ change.submitTime }}</strong></div>
          <AppButton variant="primary" @click="openReview(change)">查看并审核</AppButton>
        </AppCard>
      </div>
      <AppEmptyState v-else icon="inbox" title="暂无待审核申请" description="所带班级学生提交信息变更后，将在这里集中处理。" />
    </section>

    <template v-else>
      <AppCard v-if="!isStudent" class="filters" compact>
        <form class="filter-bar" role="search" @submit.prevent="search">
          <AppInput v-model="keyword" label="关键词" label-hidden type="search" icon="search" placeholder="姓名 / 学号 / 账号" />
          <label class="select-field"><span>班级</span><select v-model="classId">
              <option value="">全部班级</option>
              <option v-for="item in classes" :key="item.id" :value="item.id">
                {{ item.className }}{{ item.collegeName ? `（${item.collegeName}）` : '' }}
              </option>
            </select></label>
          <label class="select-field"><span>学籍状态</span><select v-model="status">
              <option value="">全部状态</option>
              <option v-for="(text, index) in ['在读', '休学', '退学', '毕业', '入伍保留学籍']" :key="text" :value="index">{{ text }}
              </option>
            </select></label>
          <AppButton type="submit" variant="primary">查询</AppButton>
        </form>
      </AppCard>
      <AppCard v-if="isStudent && rows[0]" divided><template #title>我的个人信息</template><template
          #description>个人照可在右上角资料中更新；权威学籍字段仅供查看。</template>
        <div class="personal-hero">
          <div class="personal-photo"><img v-if="personalAvatarUrl" :src="personalAvatarUrl" alt="个人照">
            <AppIcon v-else name="account" :size="42" />
          </div>
          <div>
            <h2>{{ rows[0].name }}</h2>
            <p>{{ rows[0].userNo || '—' }} · {{ statusText(rows[0].status) }}</p><span v-if="latestChange?.status === 0"
              class="badge pending">信息待审核</span><span v-else-if="latestChange?.status === 2"
              class="badge rejected">上次申请已驳回：{{
                latestChange.reviewRemark }}</span>
          </div>
          <AppButton v-if="profileEditEnabled && latestChange?.status !== 0" class="personal-edit"
            @click="personalEditing = !personalEditing">{{ personalEditing ? '取消编辑' : '编辑个人信息' }}</AppButton>
        </div>
        <nav class="tabs"><button v-for="g in GROUPS" :key="g.key" type="button"
            :class="{ active: personalTab === g.key }" @click="personalTab = g.key">{{ g.label }}</button></nav>
        <form v-if="personalEditing" class="form-grid" @submit.prevent="submitPersonal"><template
            v-for="field in currentFields" :key="field.key"><label v-if="field.key === 'gender'"
              class="select-field"><span>{{ field.label }}</span><select v-model="personalForm.gender">
                <option :value="0">未知</option>
                <option :value="1">男</option>
                <option :value="2">女</option>
              </select></label>
            <label v-else-if="field.key === 'politicalStatus'" class="select-field"><span>政治面貌</span>
              <select v-model="personalForm.politicalStatus"><option value="">请选择</option>
                <option v-for="status in POLITICAL_STATUSES" :key="status" :value="status">{{ status }}</option>
              </select>
            </label>
            <AppInput v-else-if="field.self" :model-value="String(personalForm[field.key] ?? '')" @update:model-value="personalForm[field.key] = $event" :label="field.label"
              :type="field.type || 'text'" />
            <div v-else class="info-item"><span>{{ field.label }}</span><strong>{{ fieldValue(rows[0], field)
            }}</strong>
            </div>
          </template>
          <div class="form-actions">
            <AppButton type="submit" variant="primary">提交辅导员审核</AppButton>
          </div>
        </form>
        <dl v-else class="info-grid">
          <div v-for="field in currentFields" :key="field.key">
            <dt>{{ field.label }}</dt>
            <dd>{{ fieldValue(rows[0], field) }}</dd>
          </div>
        </dl>
      </AppCard>
      <AppCard v-else divided><template #title>{{ dataMode === 'archived' ? '归档学生' : '学生列表' }}</template><template #description>{{ loading ? '正在加载…' : `共 ${total} 条记录${dataMode === 'archived' ? '（已归档）' : ''}` }}</template>
        <AppSkeleton v-if="loading && !rows.length" :lines="5" height="3rem" />
        <AppErrorState v-else-if="error" :error="error" title="学生数据加载失败" @retry="load" />
        <AppEmptyState v-else-if="!rows.length" compact icon="student" title="暂无学生档案" />
        <div v-else class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>学生</th>
                <th>性别</th>
                <th>学院 / 专业</th>
                <th>班级</th>
                <th>学籍状态</th>
                <th>住宿</th>
                <th v-if="dataMode === 'archived'">归档信息</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in rows" :key="row.id">
                <td><strong>{{ row.name }}</strong><small>{{ row.userNo || row.username || '—' }}</small></td>
                <td>{{ genderText(row.gender) }}</td>
                <td>{{ row.collegeName || '—' }}<small>{{ row.majorName || '—' }}</small></td>
                <td>{{ row.className || '未分班' }}</td>
                <td><span class="status">{{ statusText(row.status) }}</span></td>
                <td>{{ row.dormBuilding ? `${row.dormBuilding} · ${row.dormRoom || '未分配'}` : '未安排' }}</td>
                <td v-if="dataMode === 'archived'">
                  <div class="archive-meta">
                    <strong>{{ row.archiveTime || '—' }}</strong>
                    <small>{{ row.archiveReason || '—' }}</small>
                    <small>操作人：{{ row.archiveByName || '—' }}</small>
                  </div>
                </td>
                <td class="actions">
                  <AppButton size="s" @click="openDetail(row)">查看详情</AppButton>
                  <AppButton v-if="canUpdate" size="s" @click="openEdit(row)">编辑</AppButton>
                  <template v-if="dataMode === 'archived'">
                    <AppButton size="s" @click="openArchiveLogs(row)">归档记录</AppButton>
                  </template>
                  <template v-else>
                    <AppButton v-if="canArchiveManage && [0, 1, 2, 3].includes(row.status)" size="s"
                      @click="openArchive(row)">归档</AppButton>
                    <AppButton v-if="canDelete" size="s" variant="danger" @click="remove(row)">删除</AppButton>
                  </template>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <AppPagination v-if="total" v-model:page-num="pageNum" v-model:page-size="pageSize" :total="total"
          :disabled="loading" @update:page-num="load" @update:page-size="load" />
      </AppCard>
    </template>

    <dialog ref="classResolveDialogRef" class="dialog wide" @close="classResolveOpen = false">
      <form @submit.prevent="confirmClassResolve">
        <header>
          <div>
            <h2>班级不存在，请确认处理方式</h2>
            <p>导入文件中以下班级在系统里不存在。你可以改选一个已有班级，或确认按原名称新建班级。</p>
          </div><button type="button" @click="classResolveOpen = false">×</button>
        </header>
        <div class="dialog-body">
          <div class="table-wrap batch-list">
            <table>
              <thead>
                <tr>
                  <th>原班级</th>
                  <th>所属院系</th>
                  <th>专业名称</th>
                  <th>影响行数</th>
                  <th>处理方式</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="row in missingClassRows" :key="row.item.className">
                  <td><strong>{{ row.item.className }}</strong></td>
                  <td>{{ row.item.collegeName || '—' }}</td>
                  <td>{{ row.item.majorName || '—' }}</td>
                  <td>{{ row.item.count }} 行<small>（第 {{ row.item.rowNumbers.slice(0, 6).join('、') }} 行）</small></td>
                  <td>
                    <div class="class-resolve-cell">
                      <select v-model="row.mode">
                        <option value="existing">使用已有班级</option>
                        <option value="new">新建班级</option>
                      </select>
                      <select v-if="row.mode === 'existing'" v-model="row.targetClassId">
                        <option value="">请选择实际要使用的班级</option>
                        <option v-for="item in classOptionsFor(row.item)" :key="item.id" :value="String(item.id)">
                          {{ item.className }} · {{ item.collegeName || '—' }}
                        </option>
                      </select>
                      <template v-else>
                        <input v-model="row.newClassName" placeholder="班级名称" aria-label="班级名称">
                        <input v-model="row.newClassCode" placeholder="班级编码" aria-label="班级编码">
                        <input v-model="row.newGrade" placeholder="年级，如 2023" aria-label="年级">
                        <small v-if="!row.item.collegeId || !row.item.majorId" class="class-resolve-error">
                          所属院系或专业不存在，无法新建，请改选已有班级
                        </small>
                      </template>
                    </div>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
          <p class="archive-hint">确认后会先保存班级映射（需要时创建班级），再执行正式导入；取消则不会导入任何数据。</p>
        </div>
        <footer>
          <AppButton type="button" @click="classResolveOpen = false">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="classResolving">确认并导入</AppButton>
        </footer>
      </form>
    </dialog>

    <dialog ref="createDialogRef" class="dialog wide" @close="createOpen = false">
      <form @submit.prevent="submitCreate">
        <header>
          <div>
            <h2>新增学生</h2>
            <p>同时创建登录账号（学号即账号）、学生角色与档案；初始密码留空时使用统一密码 123456，本人首次登录必须改密。</p>
          </div><button type="button" @click="createOpen = false">×</button>
        </header>
        <div class="dialog-body">
          <section>
            <h3>账号与学籍</h3>
            <div class="form-grid">
              <AppInput v-model="createForm.studentNo" label="学号 / 登录账号" required :maxlength="50"
                hint="3~50 位，全局唯一" />
              <AppInput v-model="createForm.name" label="姓名" required :maxlength="50" />
              <label class="select-field"><span>性别</span><select v-model.number="createForm.gender">
                  <option :value="0">未知</option>
                  <option :value="1">男</option>
                  <option :value="2">女</option>
                </select></label>
              <label class="select-field"><span>班级</span><select v-model="createForm.classId">
                  <option value="">未分班</option>
                  <option v-for="item in classes" :key="item.id" :value="String(item.id)">{{ item.className }} ·
                    {{ item.collegeName }}</option>
                </select></label>
              <label class="select-field"><span>学籍状态</span><select v-model.number="createForm.status">
                  <option v-for="(text, index) in ['在读', '休学', '退学', '毕业', '入伍保留学籍']" :key="text"
                    :value="index">{{ text }}</option>
                </select></label>
              <AppInput v-model="createForm.enrollYear" label="入学年份" :maxlength="10" hint="如 2026" />
            </div>
          </section>
          <section>
            <h3>联系方式与初始密码</h3>
            <div class="form-grid">
              <AppInput v-model="createForm.phone" label="手机号码" type="tel" :maxlength="20" />
              <AppInput v-model="createForm.idCard" label="身份证号" :maxlength="18" />
              <AppInput v-model="createForm.password" label="初始密码（可选）" type="password" revealable
                :maxlength="100" hint="留空使用 123456" />
            </div>
          </section>
          <p v-if="createError" class="create-error" role="alert">{{ createError }}</p>
        </div>
        <footer>
          <AppButton type="button" @click="createOpen = false">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="creating">确认建档</AppButton>
        </footer>
      </form>
    </dialog>

    <dialog ref="detailDialogRef" class="dialog" @close="detailOpen = false"><template v-if="detail">
        <header>
          <div>
            <h2>学生完整档案</h2>
            <p>{{ detail.name }} · {{ detail.userNo || '—' }}</p>
          </div><button type="button" @click="detailOpen = false">×</button>
        </header>
        <div class="dialog-body">
          <section v-for="g in GROUPS" :key="g.key">
            <h3>{{ g.label }}</h3>
            <dl class="info-grid">
              <div v-for="field in FIELDS.filter(x => x.group === g.key)" :key="field.key">
                <dt>{{ field.label }}</dt>
                <dd>{{ fieldValue(detail, field) }}</dd>
              </div>
            </dl>
          </section>
        </div>
        <footer>
          <AppButton variant="primary" @click="detailOpen = false">关闭</AppButton>
        </footer>
      </template>
    </dialog>
    <dialog ref="editDialogRef" class="dialog wide" @close="editOpen = false">
      <form v-if="editOpen" @submit.prevent="saveEdit">
        <header>
          <div>
            <h2>编辑学生完整档案</h2>
            <p>账号、学籍、联系方式及其他字段均可维护；登录密码请在系统管理的用户管理中重置。</p>
          </div><button type="button" @click="editOpen = false">×</button>
        </header>
        <div class="dialog-body">
          <section>
            <h3>账号与归属</h3>
            <div class="form-grid">
              <AppInput :model-value="String(editForm.userNo ?? '')" label="学号 / 登录账号" required @update:model-value="editForm.userNo = $event" />
              <label
                class="select-field"><span>班级</span><select v-model="editForm.classId">
                  <option value="">未分班</option>
                  <option v-for="item in classes" :key="item.id" :value="String(item.id)">{{ item.className }} ·
                    {{ item.collegeName }}</option>
                </select></label><label class="select-field"><span>学籍状态</span><select v-model="editForm.status">
                  <option v-for="(text, index) in ['在读', '休学', '退学', '毕业', '入伍保留学籍']" :key="text" :value="index">{{ text
                  }}
                  </option>
                </select></label>
            </div>
          </section>
          <section v-for="g in GROUPS" :key="g.key">
            <h3>{{ g.label }}</h3>
            <div class="form-grid"><template
                v-for="field in FIELDS.filter(x => x.group === g.key && !excludedEditKeys.includes(String(x.key)))"
                :key="field.key"><label v-if="field.key === 'gender'" class="select-field"><span>性别</span><select
                    v-model="editForm.gender">
                    <option :value="0">未知</option>
                    <option :value="1">男</option>
                    <option :value="2">女</option>
                  </select></label>
                <label v-else-if="field.key === 'politicalStatus'" class="select-field"><span>政治面貌</span>
                  <select v-model="editForm.politicalStatus"><option value="">请选择</option>
                    <option v-for="status in POLITICAL_STATUSES" :key="status" :value="status">{{ status }}</option>
                  </select>
                </label>
                <AppInput v-else :model-value="String(editForm[field.key] ?? '')" :label="field.label" :type="field.type || 'text'" @update:model-value="editForm[field.key] = $event" />
              </template>
            </div>
          </section>
        </div>
        <footer>
          <AppButton type="button" @click="editOpen = false">取消</AppButton>
          <AppButton type="submit" variant="primary">保存完整档案</AppButton>
        </footer>
      </form>
    </dialog>
    <dialog ref="reviewDialogRef" class="dialog wide" @close="reviewChangeRow = null"><template
        v-if="reviewChangeRow && reviewStudent">
        <header>
          <div>
            <h2>审核学生信息变更</h2>
            <p>{{ reviewChangeRow.studentName }} · {{ reviewChangeRow.studentNo }} · {{ reviewChangeRow.className ||
              '未分班' }}
            </p>
          </div><button type="button" @click="reviewDialogRef?.close()">×</button>
        </header>
        <div class="dialog-body">
          <div class="compare-head"><span>高亮与当前档案不同的字段</span><strong>{{ reviewFields.filter(isChanged).length }}
              项发生变化</strong></div>
          <div class="compare">
            <article v-for="field in reviewFields" :key="field.key" :class="{ changed: isChanged(field) }">
              <h3>{{ field.label }}<span v-if="isChanged(field)">已变更</span></h3>
              <div><small>当前档案</small>
                <p>{{ fieldValue(reviewStudent, field) }}</p>
              </div>
              <AppIcon name="chevronRight" :size="18" />
              <div><small>申请修改为</small>
                <p>{{ fieldValue(reviewChangeRow, field) }}</p>
              </div>
            </article>
          </div><label class="remark"><span>审核意见</span><textarea v-model="reviewRemark" rows="3"
              placeholder="通过时可选填；驳回时必须填写原因" /></label>
        </div>
        <footer>
          <AppButton :loading="reviewing" variant="danger" @click="decideReview(2)">驳回申请</AppButton>
          <AppButton :loading="reviewing" variant="primary" @click="decideReview(1)">通过并更新档案</AppButton>
        </footer>
      </template>
    </dialog>

    <dialog ref="archiveDialogRef" class="dialog" @close="archiveOpen = false">
      <form @submit.prevent="submitArchive">
        <header>
          <div>
            <h2>归档学生</h2>
            <p v-if="archiveTarget">{{ archiveTarget.name }} · {{ archiveTarget.userNo || archiveTarget.username || '—' }} ·
              {{ statusText(archiveTarget.status) }}</p>
          </div><button type="button" @click="archiveOpen = false">×</button>
        </header>
        <div class="dialog-body">
          <p class="archive-hint">归档后该学生将从常规列表隐藏，可在“归档数据”中查看与编辑；数据不可删除。在读学生归档后学籍状态将自动变为“毕业”，休学/退学保持原状态。</p>
          <label class="remark"><span>归档原因（必填）</span><textarea v-model="archiveReason" rows="3" maxlength="500"
              placeholder="例如：学生已毕业，档案转入历史库"></textarea></label>
        </div>
        <footer>
          <AppButton type="button" @click="archiveOpen = false">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="archiving">确认归档</AppButton>
        </footer>
      </form>
    </dialog>

    <dialog ref="batchDialogRef" class="dialog wide" @close="batchOpen = false">
      <form @submit.prevent="submitBatch">
        <header>
          <div>
            <h2>整班归档</h2>
            <p>仅“毕业”学生可整班归档；请先加载名单并逐人核对后再确认。</p>
          </div><button type="button" @click="batchOpen = false">×</button>
        </header>
        <div class="dialog-body">
          <section>
            <div class="form-grid">
              <label class="select-field"><span>班级</span><select v-model="batchClassId"
                  @change="batchCandidates = []; batchSelectedIds = []">
                  <option value="">请选择班级</option>
                  <option v-for="item in classes" :key="item.id" :value="String(item.id)">{{ item.className }} ·
                    {{ item.collegeName }}</option>
                </select></label>
              <div class="batch-actions">
                <AppButton type="button" :disabled="batchLoading" @click="loadBatchCandidates">
                  {{ batchLoading ? '加载中…' : '加载待归档名单' }}</AppButton>
              </div>
            </div>
          </section>
          <section v-if="batchCandidates.length">
            <div class="batch-toolbar">
              <strong>待归档学生（已选 {{ batchSelectedIds.length }} / {{ batchCandidates.length }}）</strong>
              <AppButton size="s" type="button" @click="toggleAllBatch">
                {{ batchSelectedIds.length === batchCandidates.length ? '清空选择' : '全选' }}</AppButton>
            </div>
            <div class="table-wrap batch-list">
              <table>
                <thead>
                  <tr>
                    <th>选择</th>
                    <th>学生</th>
                    <th>班级</th>
                    <th>学籍状态</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="row in batchCandidates" :key="row.id">
                    <td><input v-model="batchSelectedIds" type="checkbox" :value="row.id"
                        :aria-label="`选择 ${row.name}`"></td>
                    <td><strong>{{ row.name }}</strong><small>{{ row.userNo || row.username || '—' }}</small></td>
                    <td>{{ row.className || '未分班' }}</td>
                    <td>{{ statusText(row.status) }}</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </section>
          <section v-else>
            <AppEmptyState compact icon="student" title="暂无待归档学生"
              description="请选择班级并加载名单；仅毕业且未归档的学生会出现在这里。" />
          </section>
          <label class="remark"><span>归档原因（必填）</span><textarea v-model="batchReason" rows="3" maxlength="500"
              placeholder="例如：本届毕业班整班归档"></textarea></label>
        </div>
        <footer>
          <AppButton type="button" @click="batchOpen = false">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="batchArchiving"
            :disabled="!batchSelectedIds.length">确认归档（{{ batchSelectedIds.length }} 人）</AppButton>
        </footer>
      </form>
    </dialog>

    <dialog ref="logsDialogRef" class="dialog wide" @close="logsOpen = false">
      <header>
        <div>
          <h2>归档操作记录</h2>
          <p v-if="logsStudent">{{ logsStudent.name }} · {{ logsStudent.userNo || logsStudent.username || '—' }}</p>
        </div><button type="button" @click="logsOpen = false">×</button>
      </header>
      <div class="dialog-body">
        <AppSkeleton v-if="logsLoading" :lines="4" height="2.5rem" />
        <AppEmptyState v-else-if="!archiveLogs.length" compact icon="inbox" title="暂无归档记录" />
        <div v-else class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>操作时间</th>
                <th>操作人</th>
                <th>归档原因</th>
                <th>批次号</th>
                <th>来源</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="log in archiveLogs" :key="log.id">
                <td>{{ log.archiveTime }}</td>
                <td>{{ log.archiveByName || '—' }}</td>
                <td>{{ log.archiveReason }}</td>
                <td><small>{{ log.batchNo }}</small></td>
                <td>{{ log.source === 'CLASS' ? '整班' : '单条' }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
      <footer>
        <AppButton variant="primary" @click="logsOpen = false">关闭</AppButton>
      </footer>
    </dialog>
  </div>
</template>

<style scoped>
.student-page {
  max-width: 1500px
}

.filters {
  margin-bottom: var(--space-5)
}

.filters form,
.form-grid,
.info-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--space-3)
}

.filters form {
  grid-template-columns: minmax(16rem, 2.2fr) minmax(12rem, 1fr) minmax(9rem, .8fr) auto;
  align-items: end
}

/* 中等宽度：两列排布（关键字独占一行，班级/状态与查询按钮对齐），避免按钮被挤到下一行左侧 */
@media(max-width:900px) {
  .filters form {
    grid-template-columns: repeat(2, minmax(0, 1fr))
  }

  .filters form>:first-child {
    grid-column: 1 / -1
  }

  .filters form>:last-child {
    justify-self: end
  }
}

.select-field {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  min-width: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium)
}

.select-field select,
.remark textarea {
  min-height: 40px;
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s)
}

.personal-hero {
  display: flex;
  align-items: center;
  gap: var(--space-6);
  margin-bottom: var(--space-6);
  padding-bottom: var(--space-6);
  border-bottom: 1px solid var(--color-border-subtle)
}

.personal-photo {
  display: grid;
  place-items: center;
  width: 120px;
  height: 160px;
  flex: none;
  color: var(--color-brand);
  background: var(--color-brand-weak);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
  overflow: hidden
}

.personal-photo img {
  width: 100%;
  height: 100%;
  object-fit: cover
}

.personal-hero h2,
.personal-hero p {
  margin: 0
}

.personal-hero p {
  margin-top: var(--space-1);
  color: var(--color-text-tertiary)
}

.personal-edit {
  margin-left: auto
}

.badge {
  display: inline-flex;
  margin-top: var(--space-2);
  padding: var(--space-1) var(--space-3);
  border-radius: var(--radius-pill);
  font-size: var(--font-size-xs)
}

.pending {
  color: var(--color-warning-text);
  background: var(--color-warning-weak)
}

.rejected {
  color: var(--color-danger-text);
  background: var(--color-danger-weak)
}

.tabs {
  display: flex;
  gap: var(--space-1);
  margin-bottom: var(--space-5);
  overflow: auto;
  border-bottom: 1px solid var(--color-border-subtle)
}

.tabs button {
  padding: var(--space-2) var(--space-4);
  color: var(--color-text-secondary);
  white-space: nowrap;
  border-bottom: 2px solid transparent
}

.tabs button.active {
  color: var(--color-brand);
  font-weight: 600;
  border-bottom-color: var(--color-brand)
}

.info-grid {
  margin: 0
}

.info-grid>div,
.info-item {
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s)
}

.info-grid dt,
.info-item span {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs)
}

.info-grid dd,
.info-item strong {
  display: block;
  margin: var(--space-1) 0 0;
  font-weight: 600;
  overflow-wrap: anywhere
}

.form-actions {
  grid-column: 1/-1;
  display: flex;
  justify-content: flex-end
}

.table-wrap {
  overflow: auto
}

table {
  width: 100%;
  min-width: 70rem;
  table-layout: fixed;
  border-collapse: collapse
}

th,
td {
  height: 76px;
  padding: var(--space-3);
  text-align: left;
  border-bottom: 1px solid var(--color-border-subtle)
}

th {
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken)
}

td small {
  display: block;
  margin-top: 2px;
  color: var(--color-text-tertiary)
}

.status {
  padding: 2px var(--space-2);
  color: var(--color-success-text);
  background: var(--color-success-weak);
  border-radius: var(--radius-pill)
}

.actions {
  display: flex;
  gap: var(--space-1);
  white-space: nowrap
}

.review-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  margin-bottom: var(--space-4);
  padding: var(--space-5);
  background: linear-gradient(135deg, var(--color-brand-weak), var(--color-bg-surface));
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l)
}

.review-head h2,
.review-head p {
  margin: 0
}

.review-head p {
  margin-top: var(--space-1);
  color: var(--color-text-secondary)
}

.review-head>span {
  padding: var(--space-2) var(--space-3);
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
  border-radius: var(--radius-pill)
}

.review-list {
  display: grid;
  gap: var(--space-3)
}

.review-card :deep(.card__body) {
  display: grid;
  grid-template-columns: minmax(15rem, 2fr) minmax(12rem, 1fr) auto;
  align-items: center;
  gap: var(--space-4)
}

.review-identity {
  display: flex;
  align-items: center;
  gap: var(--space-3)
}

.review-identity>span {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  color: var(--color-brand);
  background: var(--color-brand-weak);
  border-radius: var(--radius-m)
}

.review-identity small,
.review-time small {
  display: block;
  color: var(--color-text-tertiary)
}

.dialog {
  width: min(92vw, 52rem);
  max-height: calc(100dvh - var(--space-6));
  padding: 0;
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-3)
}

.dialog.wide {
  width: min(94vw, 74rem)
}

.dialog::backdrop {
  background: var(--color-bg-overlay)
}

.dialog form {
  display: flex;
  flex-direction: column;
  max-height: inherit
}

.dialog header,
.dialog footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-4) var(--space-5);
  border-bottom: 1px solid var(--color-border-subtle)
}

.dialog header h2,
.dialog header p {
  margin: 0
}

.dialog header p {
  margin-top: var(--space-1);
  color: var(--color-text-tertiary)
}

.dialog header>button {
  font-size: var(--font-size-2xl)
}

.dialog footer {
  justify-content: flex-end;
  border-top: 1px solid var(--color-border-subtle);
  border-bottom: 0
}

.dialog-body {
  max-height: calc(100dvh - 12rem);
  overflow: auto;
  padding: var(--space-5)
}

.dialog-body section+section {
  margin-top: var(--space-6)
}

.dialog-body section h3 {
  margin: 0 0 var(--space-3)
}

.compare-head {
  display: flex;
  justify-content: space-between;
  margin-bottom: var(--space-4)
}

.compare {
  display: grid;
  gap: var(--space-2)
}

.compare article {
  display: grid;
  grid-template-columns: 9rem 1fr auto 1fr;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-3);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s)
}

.compare article.changed {
  background: var(--color-warning-weak);
  border-color: var(--color-warning-border)
}

.compare h3,
.compare p {
  margin: 0
}

.compare h3 span {
  margin-left: var(--space-2);
  padding: 1px var(--space-2);
  color: var(--color-warning-text);
  background: var(--color-bg-surface);
  border-radius: var(--radius-pill);
  font-size: var(--font-size-xs)
}

.compare small {
  color: var(--color-text-tertiary)
}

.remark {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin-top: var(--space-5);
  font-weight: 600
}

.remark textarea {
  resize: vertical
}

@media(max-width:900px) {

  .form-grid,
  .info-grid {
    grid-template-columns: repeat(2, 1fr)
  }

  .review-card :deep(.card__body) {
    grid-template-columns: 1fr auto
  }

  .review-time {
    display: none
  }

  .compare article {
    grid-template-columns: 7rem 1fr
  }

  .compare article>svg {
    display: none
  }
}

.import-report {
  margin-bottom: var(--space-5);
  padding: var(--space-3) var(--space-4);
  color: var(--color-success-text);
  background: var(--color-success-weak);
  border: 1px solid var(--color-success-border);
  border-radius: var(--radius-m)
}

.import-report>div {
  display: flex;
  gap: var(--space-3);
  flex-wrap: wrap
}

.import-report>button {
  float: right;
  margin-top: -1.5rem;
  color: inherit;
  background: transparent;
  border: 0;
  font-size: var(--font-size-xl)
}

.import-report ul {
  margin: var(--space-2) 0 0;
  padding-left: var(--space-5);
  color: var(--color-danger-text);
  font-size: var(--font-size-s)
}

.import-report>.import-credentials {
  display: block;
  margin-top: var(--space-3);
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-success-border)
}

.import-credentials>p {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  flex-wrap: wrap;
  margin: 0 0 var(--space-2);
  font-size: var(--font-size-s)
}

.import-report .import-credentials__list {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
  margin: 0;
  padding: 0;
  list-style: none;
  font-size: var(--font-size-s);
  color: var(--color-text-primary)
}

.import-credentials__list li {
  display: flex;
  align-items: center;
  gap: var(--space-3)
}

.import-credentials__list code {
  padding: 1px var(--space-2);
  font-family: var(--font-family-mono);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-xs);
  user-select: all
}

.archive-meta {
  display: flex;
  flex-direction: column;
  gap: 2px
}

.archive-meta strong {
  font-weight: 600
}

.archive-meta small {
  color: var(--color-text-tertiary)
}

.archive-hint {
  margin: 0 0 var(--space-3);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s)
}

.create-error {
  margin: var(--space-3) 0 0;
  color: var(--color-danger-text);
  font-size: var(--font-size-s)
}

.batch-actions {
  display: flex;
  align-items: flex-end
}

.batch-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  margin-bottom: var(--space-2)
}

.batch-list {
  max-height: 18rem;
  overflow: auto
}

.dialog textarea {
  width: 100%;
  box-sizing: border-box;
  resize: vertical
}

.class-resolve-cell {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
  min-width: 13rem
}

.class-resolve-cell select,
.class-resolve-cell input {
  width: 100%;
  box-sizing: border-box
}

.class-resolve-cell small {
  color: var(--color-text-tertiary)
}

.class-resolve-error {
  color: var(--color-danger) !important
}

@media(max-width:640px) {

  .filters form,
  .form-grid,
  .info-grid {
    grid-template-columns: 1fr
  }

  .personal-hero {
    align-items: flex-start;
    flex-wrap: wrap;
    gap: var(--space-4)
  }

  .personal-photo {
    width: 108px;
    height: 144px
  }

  .personal-edit {
    width: 100%;
    margin: 0
  }

  .review-head,
  .review-card :deep(.card__body) {
    align-items: flex-start;
    grid-template-columns: 1fr;
    flex-direction: column
  }

  .compare article {
    grid-template-columns: 1fr
  }

  .dialog {
    width: calc(100vw - var(--space-3))
  }

  .dialog-body {
    padding: var(--space-4)
  }
}
</style>
