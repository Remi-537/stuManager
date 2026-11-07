<script setup lang="ts">
/**
 * 重点建档（/keyed，M12）。
 *
 * 教师侧：为本院/本班学生建档（类别 + 等级 + 原因）→ 追加跟踪帮扶时间线 → 解除。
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
  addKeyedRecord,
  createKeyedCase,
  deleteKeyedCase,
  fetchKeyedDetail,
  pageKeyedCases,
  resolveKeyedCase,
  updateKeyedCase,
  type KeyedCaseDetailVO,
  type KeyedCaseForm,
  type KeyedCaseVO,
} from '@/api/endpoints/keyed'
import {
  fetchClassOptions,
  fetchCollegeOptions,
  type ClassOption,
  type CollegeOption,
} from '@/api/endpoints/edu'
import { uploadFile } from '@/api/endpoints/file'
import { fetchStudents, type StudentVO } from '@/api/endpoints/student'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { formatDateTime, toCount, truncate } from '@/utils/format'
import {
  downloadUrl,
  fileExt,
  formatFileSize,
  isImageFile,
  previewUrl,
} from '@/utils/noticeFile'

const toast = useToast()
const confirm = useConfirm()
const userStore = useUserStore()

const canAdd = computed(() => userStore.hasPerm('keyed:case:add'))
const canUpdate = computed(() => userStore.hasPerm('keyed:case:update'))
const canResolve = computed(() => userStore.hasPerm('keyed:case:resolve'))
const canRecord = computed(() => userStore.hasPerm('keyed:record:add'))
const canDelete = computed(() => userStore.hasPerm('keyed:case:delete'))

const CATEGORY_OPTIONS = [
  { value: 1, label: '心理健康' },
  { value: 2, label: '宗教信仰' },
  { value: 3, label: '身体疾病' },
  { value: 4, label: '学业困难' },
  { value: 5, label: '行为困难' },
  { value: 6, label: '经济困难' },
  { value: 7, label: '其他' },
]
const LEVEL_OPTIONS = [
  { value: 1, label: '一般' },
  { value: 2, label: '重点' },
  { value: 3, label: '紧急' },
]
const STATUS_OPTIONS = [
  { value: 0, label: '在档' },
  { value: 1, label: '已解除' },
]

const categoryMap = Object.fromEntries(CATEGORY_OPTIONS.map((item) => [item.value, item.label]))
const levelMap = Object.fromEntries(LEVEL_OPTIONS.map((item) => [item.value, item.label]))

// ---------------------------------------------------------------------------
// 筛选 + 列表
// ---------------------------------------------------------------------------
const filters = reactive({
  category: null as number | null,
  level: null as number | null,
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

const rows = ref<KeyedCaseVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const error = ref<Error | null>(null)

function queryParams(includePage: boolean): Record<string, unknown> {
  const params: Record<string, unknown> = {
    category: filters.category ?? undefined,
    level: filters.level ?? undefined,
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
    const result = await pageKeyedCases(queryParams(true))
    rows.value = result.records ?? []
    total.value = toCount(result.total)
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('重点档案加载失败')
  } finally {
    loading.value = false
  }
}

function search(): void {
  pageNum.value = 1
  void loadList()
}

function resetFilters(): void {
  filters.category = null
  filters.level = null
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

async function loadFilterOptions(): Promise<void> {
  const [collegeList, classList] = await Promise.allSettled([
    fetchCollegeOptions(),
    fetchClassOptions(),
  ])
  colleges.value = collegeList.status === 'fulfilled' ? collegeList.value : []
  classes.value = classList.status === 'fulfilled' ? classList.value : []
}

// ---------------------------------------------------------------------------
// 详情
// ---------------------------------------------------------------------------
const detailDialog = ref<HTMLDialogElement | null>(null)
const previewDialog = ref<InstanceType<typeof FilePreviewDialog> | null>(null)
const detail = ref<KeyedCaseDetailVO | null>(null)
const detailLoading = ref(false)
const detailError = ref<Error | null>(null)
const detailId = ref<number | null>(null)

function openPreview(file: { name: string; url: string }): void {
  void previewDialog.value?.open(file)
}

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
    detail.value = await fetchKeyedDetail(detailId.value)
  } catch (caught) {
    detailError.value = caught instanceof Error ? caught : new Error('档案详情加载失败')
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
// 建档 / 编辑
// ---------------------------------------------------------------------------
interface SelectedStudent {
  id: number
  name: string
  studentNo: string | null
  className: string | null
}

const formDialog = ref<HTMLDialogElement | null>(null)
const editingId = ref<number | null>(null)
const formError = ref('')
const formSaving = ref(false)
const form = reactive({
  category: 1,
  level: 1,
  reason: '',
})
const selectedStudent = ref<SelectedStudent | null>(null)
const studentKeyword = ref('')
const studentResults = ref<StudentVO[]>([])
const studentLoading = ref(false)

// --- 附件 -------------------------------------------------------------------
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
/** 编辑时已有附件仍在加载：此时提交会覆盖附件，必须暂缓 */
const attachmentsLoading = ref(false)
/** 编辑时附件加载失败：本次保存不带 attachments，避免误清空已有附件 */
const attachmentLoadFailed = ref(false)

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

function openCreate(): void {
  editingId.value = null
  form.category = 1
  form.level = 1
  form.reason = ''
  selectedStudent.value = null
  studentKeyword.value = ''
  studentResults.value = []
  formAttachments.value = []
  uploadingAttachments.value = false
  attachmentsLoading.value = false
  attachmentLoadFailed.value = false
  formError.value = ''
  formDialog.value?.showModal()
}

async function openEdit(row: KeyedCaseVO): Promise<void> {
  editingId.value = row.id
  form.category = row.category
  form.level = row.level
  form.reason = row.reason
  selectedStudent.value = {
    id: row.studentId,
    name: row.studentName ?? '—',
    studentNo: row.studentNo,
    className: row.className,
  }
  studentKeyword.value = ''
  studentResults.value = []
  formError.value = ''
  formAttachments.value = []
  attachmentLoadFailed.value = false
  formDialog.value?.showModal()

  // 列表不返回附件：编辑时按需取详情，失败则本次保存不改动已有附件
  attachmentsLoading.value = true
  try {
    const data = await fetchKeyedDetail(row.id)
    if (editingId.value === row.id) {
      formAttachments.value = (data.attachments ?? []).map((item) => ({
        name: item.name,
        url: item.url,
        size: item.size,
      }))
    }
  } catch {
    if (editingId.value === row.id) {
      attachmentLoadFailed.value = true
      toast.warning('附件加载失败，本次保存不会修改已有附件')
    }
  } finally {
    if (editingId.value === row.id) attachmentsLoading.value = false
  }
}

function closeForm(): void {
  formDialog.value?.close()
}

async function searchStudents(): Promise<void> {
  studentLoading.value = true
  try {
    const result = await fetchStudents({
      keyword: studentKeyword.value.trim() || undefined,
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

function chooseStudent(student: StudentVO): void {
  if (student.classId === null) {
    toast.warning('该学生尚未分班，请先完成分班再建档')
    return
  }
  selectedStudent.value = {
    id: student.id,
    name: student.name,
    studentNo: student.userNo ?? student.username,
    className: student.className,
  }
  studentResults.value = []
  studentKeyword.value = ''
}

async function submitForm(): Promise<void> {
  formError.value = ''
  if (!selectedStudent.value) {
    formError.value = '请选择建档学生'
    return
  }
  if (!form.reason.trim()) {
    formError.value = '请填写建档原因'
    return
  }
  if (uploadingAttachments.value) {
    formError.value = '附件正在上传，请稍候'
    return
  }
  if (attachmentsLoading.value) {
    formError.value = '附件加载中，请稍候再保存'
    return
  }
  formSaving.value = true
  try {
    const payload: KeyedCaseForm = {
      studentId: selectedStudent.value.id,
      category: form.category,
      level: form.level,
      reason: form.reason.trim(),
    }
    // 编辑时附件加载失败则不提交 attachments（后端按 null 处理为不改动）
    if (!attachmentLoadFailed.value) {
      payload.attachments = formAttachments.value.map((item) => ({
        name: item.name,
        url: item.url,
        size: item.size,
      }))
    }
    if (editingId.value === null) {
      await createKeyedCase(payload)
      toast.success('重点档案已建立')
    } else {
      await updateKeyedCase(editingId.value, payload)
      toast.success('档案已保存')
    }
    closeForm()
    if (editingId.value !== null && detailId.value === editingId.value) void loadDetail()
    void loadList()
  } catch (caught) {
    formError.value = caught instanceof Error ? caught.message : '保存失败'
  } finally {
    formSaving.value = false
  }
}

// ---------------------------------------------------------------------------
// 解除
// ---------------------------------------------------------------------------
const resolveDialog = ref<HTMLDialogElement | null>(null)
const resolveTarget = ref<{ id: number; name: string } | null>(null)
const resolveReason = ref('')
const resolveError = ref('')
const resolveSaving = ref(false)

function openResolve(row: { id: number; studentName: string | null }): void {
  resolveTarget.value = { id: row.id, name: row.studentName ?? '该学生' }
  resolveReason.value = ''
  resolveError.value = ''
  resolveDialog.value?.showModal()
}

function closeResolve(): void {
  resolveDialog.value?.close()
}

async function submitResolve(): Promise<void> {
  if (!resolveTarget.value) return
  resolveError.value = ''
  if (!resolveReason.value.trim()) {
    resolveError.value = '请填写解除原因'
    return
  }
  resolveSaving.value = true
  try {
    await resolveKeyedCase(resolveTarget.value.id, { resolveReason: resolveReason.value.trim() })
    toast.success('档案已解除')
    const targetId = resolveTarget.value.id
    closeResolve()
    if (detailId.value === targetId) void loadDetail()
    void loadList()
  } catch (caught) {
    resolveError.value = caught instanceof Error ? caught.message : '解除失败'
  } finally {
    resolveSaving.value = false
  }
}

// ---------------------------------------------------------------------------
// 跟踪帮扶记录
// ---------------------------------------------------------------------------
const recordDialog = ref<HTMLDialogElement | null>(null)
const recordError = ref('')
const recordSaving = ref(false)
const recordForm = reactive({
  recordTime: '',
  content: '',
  effect: '',
})

function nowLocalInput(): string {
  const now = new Date()
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}T${pad(now.getHours())}:${pad(now.getMinutes())}`
}

/** datetime-local(YYYY-MM-DDTHH:mm) → 后端可解析的 ISO（补秒）。 */
function toIso(value: string): string {
  return value.length === 16 ? `${value}:00` : value
}

function openRecord(): void {
  recordForm.recordTime = nowLocalInput()
  recordForm.content = ''
  recordForm.effect = ''
  recordError.value = ''
  recordDialog.value?.showModal()
}

function closeRecord(): void {
  recordDialog.value?.close()
}

async function submitRecord(): Promise<void> {
  if (!detail.value) return
  recordError.value = ''
  if (!recordForm.recordTime) {
    recordError.value = '请选择帮扶时间'
    return
  }
  if (!recordForm.content.trim()) {
    recordError.value = '请填写帮扶内容'
    return
  }
  recordSaving.value = true
  try {
    await addKeyedRecord({
      keyedId: detail.value.id,
      recordTime: toIso(recordForm.recordTime),
      content: recordForm.content.trim(),
      effect: recordForm.effect.trim() || null,
    })
    toast.success('跟踪记录已添加')
    closeRecord()
    await loadDetail()
    void loadList()
  } catch (caught) {
    recordError.value = caught instanceof Error ? caught.message : '保存失败'
  } finally {
    recordSaving.value = false
  }
}

// ---------------------------------------------------------------------------
// 删除
// ---------------------------------------------------------------------------
async function remove(row: KeyedCaseVO): Promise<void> {
  const ok = await confirm.ask({
    title: '删除重点档案',
    message: `确定删除「${row.studentName ?? '该学生'}」的「${categoryText(row)}」档案吗？删除后可在回收站恢复。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  await deleteKeyedCase(row.id)
  toast.success('档案已删除')
  if (detailId.value === row.id) closeDetail()
  if (rows.value.length === 1 && pageNum.value > 1) pageNum.value -= 1
  void loadList()
}

// ---------------------------------------------------------------------------
// 展示
// ---------------------------------------------------------------------------
function categoryText(row: { category: number; categoryText: string | null }): string {
  return row.categoryText || categoryMap[row.category] || '未知'
}

function levelText(row: { level: number; levelText: string | null }): string {
  return row.levelText || levelMap[row.level] || '未知'
}

function statusTone(status: number): string {
  return status === 0 ? 'is-active' : 'is-resolved'
}

function levelTone(level: number): string {
  if (level === 3) return 'is-urgent'
  if (level === 2) return 'is-key'
  return ''
}

onMounted(() => {
  void loadFilterOptions()
  void loadList()
})
</script>

<template>
  <div class="crud-page">
    <StudentAffairsHeader current="keyed"
      title="重点建档"
      description="为本院/本班学生建立长期关注档案，持续记录跟踪帮扶并办结解除；学生不可见。"
    >
      <template #actions>
        <AppButton v-if="canAdd" variant="primary" icon="plus" @click="openCreate">新建档案</AppButton>
      </template>
    </StudentAffairsHeader>

    <AppCard divided>
      <template #title>重点档案</template>
      <template #description>{{ loading ? '正在加载…' : `共 ${total} 份档案` }}</template>

      <form class="crud-toolbar" role="search" @submit.prevent="search">
        <AppInput v-model="filters.keyword" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="学生姓名 / 学号 / 建档原因" />
        <label class="crud-field crud-toolbar__field">
          <span>类别</span>
          <select v-model.number="filters.category" @change="search">
            <option :value="null">全部类别</option>
            <option v-for="item in CATEGORY_OPTIONS" :key="item.value" :value="item.value">
              {{ item.label }}
            </option>
          </select>
        </label>
        <label class="crud-field crud-toolbar__field">
          <span>等级</span>
          <select v-model.number="filters.level" @change="search">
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
      <AppErrorState v-else-if="error" :error="error" title="重点档案加载失败" @retry="loadList" />
      <AppEmptyState
        v-else-if="!rows.length"
        compact
        icon="keyed"
        title="暂无重点档案"
        :description="canAdd ? '点击右上角「新建档案」为学生建档。' : '当前筛选下没有数据。'"
      />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th>学生</th>
              <th>类别 / 等级</th>
              <th>班级 / 学院</th>
              <th>建档原因</th>
              <th>状态</th>
              <th>跟踪</th>
              <th>建档人</th>
              <th>建档时间</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>
                <strong>{{ row.studentName || '—' }}</strong>
                <small>{{ row.studentNo || '—' }}</small>
              </td>
              <td>
                {{ categoryText(row) }}
                <small :class="levelTone(row.level)">{{ levelText(row) }}</small>
              </td>
              <td>
                {{ row.className || '—' }}
                <small>{{ row.collegeName || '—' }}</small>
              </td>
              <td class="keyed-reason" :title="row.reason">{{ truncate(row.reason, 36) }}</td>
              <td>
                <span class="keyed-status" :class="statusTone(row.status)">
                  {{ row.statusText || '未知' }}
                </span>
              </td>
              <td>{{ toCount(row.recordCount) }} 条</td>
              <td>{{ row.creatorName || '—' }}</td>
              <td>{{ formatDateTime(row.createTime) }}</td>
              <td>
                <div class="crud-row-actions">
                  <AppButton size="s" @click="openDetail(row)">详情</AppButton>
                  <AppButton v-if="canUpdate && row.status === 0" size="s" @click="openEdit(row)">编辑</AppButton>
                  <AppButton v-if="canResolve && row.status === 0" size="s" variant="ghost"
                    @click="openResolve(row)">解除</AppButton>
                  <AppButton v-if="canDelete" size="s" variant="danger" @click="remove(row)">删除</AppButton>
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

    <!-- 档案详情 -->
    <dialog ref="detailDialog" class="crud-dialog keyed-detail" aria-labelledby="keyed-detail-title">
      <article class="crud-dialog__body">
        <header class="crud-dialog__header">
          <div>
            <h2 id="keyed-detail-title" class="crud-dialog__title">
              {{ detail?.studentName || '重点档案详情' }}
            </h2>
            <p class="crud-dialog__desc">
              {{ detail ? `${categoryText(detail)} · ${detail.statusText || '—'}` : '加载中' }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeDetail">×</button>
        </header>

        <AppSkeleton v-if="detailLoading && !detail" :lines="6" height="2.5rem" />
        <AppErrorState v-else-if="detailError" :error="detailError" title="详情加载失败" @retry="loadDetail" />

        <template v-else-if="detail">
          <div class="keyed-detail__grid">
            <p><span>学生</span><strong>{{ detail.studentName || '—' }}</strong></p>
            <p><span>学号</span><strong>{{ detail.studentNo || '—' }}</strong></p>
            <p><span>班级</span><strong>{{ detail.className || '—' }}</strong></p>
            <p><span>学院</span><strong>{{ detail.collegeName || '—' }}</strong></p>
            <p><span>关注类别</span><strong>{{ categoryText(detail) }}</strong></p>
            <p><span>关注等级</span><strong :class="levelTone(detail.level)">{{ levelText(detail) }}</strong></p>
            <p><span>状态</span><strong>{{ detail.statusText || '—' }}</strong></p>
            <p><span>建档人</span><strong>{{ detail.creatorName || '—' }}</strong></p>
            <p><span>建档时间</span><strong>{{ formatDateTime(detail.createTime) }}</strong></p>
            <p><span>跟踪记录</span><strong>{{ detail.records?.length ?? 0 }} 条</strong></p>
          </div>

          <section class="keyed-section">
            <h3>建档原因</h3>
            <div class="keyed-text">{{ detail.reason }}</div>
          </section>

          <section v-if="detail.attachments?.length" class="keyed-section" aria-label="建档附件">
            <h3>附件（{{ detail.attachments.length }}）</h3>
            <ul class="keyed-attachments">
              <li v-for="file in detail.attachments" :key="file.id" class="keyed-attachment">
                <a
                  v-if="isImageFile(file)"
                  class="keyed-attachment__thumb"
                  :href="previewUrl(file)"
                  target="_blank"
                  rel="noopener"
                  :aria-label="`打开图片 ${file.name}`"
                >
                  <img :src="file.url" :alt="file.name" loading="lazy" />
                </a>
                <span v-else class="keyed-attachment__icon" aria-hidden="true">{{ fileExt(file.name) }}</span>
                <div class="keyed-attachment__info">
                  <strong :title="file.name">{{ file.name }}</strong>
                  <small>{{ formatFileSize(file.size) }}</small>
                </div>
                <div class="keyed-attachment__actions">
                  <button type="button" class="keyed-attachment__link" @click="openPreview(file)">预览</button>
                  <a class="keyed-attachment__link" :href="downloadUrl(file)" :download="file.name">下载</a>
                </div>
              </li>
            </ul>
          </section>

          <section v-if="detail.status === 1" class="keyed-section">
            <h3>解除信息</h3>
            <div class="keyed-text">
              {{ detail.resolveReason || '—' }}
              <small>
                {{ detail.resolveByName || '—' }} · {{ formatDateTime(detail.resolveTime) }}
              </small>
            </div>
          </section>

          <section class="keyed-section">
            <h3>跟踪帮扶时间线（{{ detail.records?.length ?? 0 }}）</h3>
            <ol v-if="detail.records?.length" class="keyed-timeline">
              <li v-for="record in detail.records" :key="record.id">
                <span class="keyed-timeline__dot" aria-hidden="true" />
                <div class="keyed-timeline__body">
                  <p class="keyed-timeline__meta">
                    {{ formatDateTime(record.recordTime) }} · {{ record.helperName || '—' }}
                  </p>
                  <p class="keyed-timeline__content">{{ record.content }}</p>
                  <p v-if="record.effect" class="keyed-timeline__effect">效果：{{ record.effect }}</p>
                </div>
              </li>
            </ol>
            <p v-else class="keyed-muted">暂无跟踪记录</p>
          </section>
        </template>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeDetail">关闭</AppButton>
          <AppButton v-if="detail && canUpdate && detail.status === 0" @click="openEdit(detail)">编辑</AppButton>
          <AppButton v-if="detail && canResolve && detail.status === 0" variant="ghost"
            @click="openResolve(detail)">解除</AppButton>
          <AppButton v-if="detail && canRecord && detail.status === 0" variant="primary" icon="plus"
            @click="openRecord">添加跟踪记录</AppButton>
        </footer>
      </article>
    </dialog>

    <!-- 新建 / 编辑 -->
    <dialog ref="formDialog" class="crud-dialog keyed-dialog" aria-labelledby="keyed-form-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitForm">
        <header class="crud-dialog__header">
          <div>
            <h2 id="keyed-form-title" class="crud-dialog__title">
              {{ editingId === null ? '新建重点档案' : '编辑重点档案' }}
            </h2>
            <p class="crud-dialog__desc">
              同一学生同一类别只允许一份在档档案；解除后再次出现同类问题请新建档案。
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeForm">×</button>
        </header>

        <div class="crud-form">
          <template v-if="editingId === null">
            <div class="keyed-student-search">
              <AppInput v-model="studentKeyword" label="学生" placeholder="输入姓名 / 学号后搜索"
                @enter="searchStudents" />
              <AppButton :loading="studentLoading" @click="searchStudents">搜索</AppButton>
            </div>

            <ul v-if="studentResults.length" class="keyed-student-picker">
              <li v-for="item in studentResults" :key="item.id">
                <span class="keyed-student-picker__name">{{ item.name }}</span>
                <span class="keyed-student-picker__meta">
                  {{ item.className || '未分班' }} · {{ item.userNo || item.username || '—' }}
                </span>
                <AppButton size="s" :disabled="selectedStudent?.id === item.id" @click="chooseStudent(item)">
                  {{ selectedStudent?.id === item.id ? '已选' : '选择' }}
                </AppButton>
              </li>
            </ul>
          </template>

          <div class="crud-field">
            <span>已选学生 <b aria-hidden="true">*</b></span>
            <p v-if="selectedStudent" class="keyed-selected">
              <strong>{{ selectedStudent.name }}</strong>
              <span>{{ selectedStudent.className || '未分班' }} · {{ selectedStudent.studentNo || '—' }}</span>
            </p>
            <p v-else class="keyed-muted">请先搜索并选择建档学生</p>
          </div>

          <div class="keyed-form-grid">
            <label class="crud-field">
              <span>关注类别 <b aria-hidden="true">*</b></span>
              <select v-model.number="form.category">
                <option v-for="item in CATEGORY_OPTIONS" :key="item.value" :value="item.value">
                  {{ item.label }}
                </option>
              </select>
            </label>
            <label class="crud-field">
              <span>关注等级 <b aria-hidden="true">*</b></span>
              <select v-model.number="form.level">
                <option v-for="item in LEVEL_OPTIONS" :key="item.value" :value="item.value">
                  {{ item.label }}
                </option>
              </select>
            </label>
          </div>

          <label class="crud-field">
            <span>建档原因 <b aria-hidden="true">*</b></span>
            <textarea v-model="form.reason" rows="5" maxlength="1000"
              placeholder="请客观描述建档原因、当前表现与已采取的帮扶措施" />
          </label>

          <div class="keyed-attachments-editor">
            <div class="keyed-attachments-editor__head">
              <span class="keyed-attachments-editor__label">附件</span>
              <AppButton
                size="s"
                icon="plus"
                :loading="uploadingAttachments || attachmentsLoading"
                :disabled="formSaving || formAttachments.length >= MAX_ATTACHMENTS"
                @click="pickAttachments"
              >添加附件</AppButton>
            </div>
            <p class="crud-hint">
              支持图片、PDF、Word、Excel、ZIP；单个不超过 10MB，最多 {{ MAX_ATTACHMENTS }} 个。
              <template v-if="attachmentsLoading">正在加载已有附件…</template>
            </p>
            <ul v-if="formAttachments.length" class="keyed-attachments">
              <li v-for="(file, index) in formAttachments" :key="file.url" class="keyed-attachment">
                <img
                  v-if="isImageFile(file)"
                  class="keyed-attachment__thumb keyed-attachment__thumb--static"
                  :src="file.url"
                  :alt="file.name"
                  loading="lazy"
                >
                <span v-else class="keyed-attachment__icon" aria-hidden="true">{{ fileExt(file.name) }}</span>
                <div class="keyed-attachment__info">
                  <strong :title="file.name">{{ file.name }}</strong>
                  <small>{{ formatFileSize(file.size) }}</small>
                </div>
                <AppButton
                  size="s"
                  variant="ghost"
                  :disabled="formSaving || uploadingAttachments"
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

          <p v-if="formError" class="crud-form-error" role="alert">{{ formError }}</p>
        </div>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeForm">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="formSaving">
            {{ editingId === null ? '建档' : '保存' }}
          </AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 解除 -->
    <dialog ref="resolveDialog" class="crud-dialog" aria-labelledby="keyed-resolve-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitResolve">
        <header class="crud-dialog__header">
          <div>
            <h2 id="keyed-resolve-title" class="crud-dialog__title">解除重点档案</h2>
            <p class="crud-dialog__desc">
              将「{{ resolveTarget?.name || '该学生' }}」的档案标记为已解除；解除是终态，不可回退。
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeResolve">×</button>
        </header>
        <div class="crud-form">
          <label class="crud-field">
            <span>解除原因 <b aria-hidden="true">*</b></span>
            <textarea v-model="resolveReason" rows="4" maxlength="500"
              placeholder="如：风险已消除，经评估不再需要继续关注" />
          </label>
          <p v-if="resolveError" class="crud-form-error" role="alert">{{ resolveError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeResolve">取消</AppButton>
          <AppButton type="submit" variant="danger" :loading="resolveSaving">确认解除</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 添加跟踪记录 -->
    <dialog ref="recordDialog" class="crud-dialog" aria-labelledby="keyed-record-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitRecord">
        <header class="crud-dialog__header">
          <div>
            <h2 id="keyed-record-title" class="crud-dialog__title">添加跟踪记录</h2>
            <p class="crud-dialog__desc">记录 append-only；提交后不可修改或删除。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeRecord">×</button>
        </header>
        <div class="crud-form">
          <label class="crud-field">
            <span>帮扶时间 <b aria-hidden="true">*</b></span>
            <input v-model="recordForm.recordTime" type="datetime-local" required>
          </label>
          <label class="crud-field">
            <span>帮扶内容 <b aria-hidden="true">*</b></span>
            <textarea v-model="recordForm.content" rows="5" maxlength="1000"
              placeholder="如：面谈了解近期状态、联系家长、转介心理咨询中心等" />
          </label>
          <AppInput v-model="recordForm.effect" label="帮扶效果" :maxlength="500" />
          <p v-if="recordError" class="crud-form-error" role="alert">{{ recordError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeRecord">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="recordSaving">保存记录</AppButton>
        </footer>
      </form>
    </dialog>

    <FilePreviewDialog ref="previewDialog" />
  </div>
</template>

<style scoped>
.keyed-status {
  display: inline-block;
  padding: 2px var(--space-2);
  border-radius: var(--radius-pill);
  font-size: var(--font-size-xs);
}

.keyed-status.is-active {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.keyed-status.is-resolved {
  color: var(--color-success-text, var(--color-brand));
  background: var(--color-brand-weak);
}

.keyed-reason {
  max-width: 16rem;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.keyed-muted {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.is-urgent {
  color: var(--color-danger-text);
}

.is-key {
  color: var(--color-warning-text);
}

.keyed-detail {
  width: min(52rem, calc(100vw - 2rem));
}

.keyed-dialog {
  width: min(42rem, calc(100vw - 2rem));
}

.keyed-detail__grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
  gap: var(--space-3);
  padding: var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.keyed-detail__grid p {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 0;
}

.keyed-detail__grid span {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.keyed-detail__grid strong {
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  overflow-wrap: anywhere;
}

.keyed-section {
  margin-top: var(--space-4);
}

.keyed-section h3 {
  margin: 0 0 var(--space-2);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-secondary);
}

.keyed-text {
  padding: var(--space-3);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  line-height: var(--line-height-relaxed);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.keyed-text small {
  display: block;
  margin-top: var(--space-2);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.keyed-timeline {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin: 0;
  padding: 0 0 0 var(--space-2);
  list-style: none;
}

.keyed-timeline li {
  display: flex;
  gap: var(--space-3);
}

.keyed-timeline__dot {
  flex: 0 0 auto;
  width: 0.6rem;
  height: 0.6rem;
  margin-top: 0.4rem;
  background: var(--color-brand);
  border-radius: 50%;
}

.keyed-timeline__body {
  flex: 1;
  min-width: 0;
}

.keyed-timeline__meta {
  margin: 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.keyed-timeline__content {
  margin: 2px 0 0;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.keyed-timeline__effect {
  margin: 2px 0 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.keyed-form-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
  gap: var(--space-3);
}

.keyed-student-search {
  display: flex;
  align-items: flex-end;
  gap: var(--space-2);
}

.keyed-student-search :deep(.app-input) {
  flex: 1;
}

.keyed-student-picker {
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

.keyed-student-picker li {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  font-size: var(--font-size-s);
}

.keyed-student-picker__name {
  flex: 0 0 auto;
  font-weight: var(--font-weight-medium);
}

.keyed-student-picker__meta {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.keyed-selected {
  display: flex;
  align-items: baseline;
  gap: var(--space-2);
  margin: 0;
  padding: var(--space-2) var(--space-3);
  font-size: var(--font-size-s);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.keyed-selected span {
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}

/* --- 附件 ----------------------------------------------------------------- */
.keyed-attachments {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.keyed-attachment {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-2) var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.keyed-attachment__thumb {
  display: block;
  flex: 0 0 auto;
  width: 40px;
  height: 40px;
  overflow: hidden;
  border-radius: var(--radius-xs);
}

.keyed-attachment__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.keyed-attachment__thumb--static {
  cursor: default;
}

.keyed-attachment__icon {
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

.keyed-attachment__info {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.keyed-attachment__info strong {
  overflow: hidden;
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.keyed-attachment__info small {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.keyed-attachment__actions {
  display: flex;
  flex: 0 0 auto;
  gap: var(--space-2);
}

.keyed-attachment__link {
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

.keyed-attachment__link:hover {
  text-decoration: underline;
}

.keyed-attachments-editor {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-border-subtle);
}

.keyed-attachments-editor__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
}

.keyed-attachments-editor__label {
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
