<script setup lang="ts">
/**
 * 违纪管理（M5）。
 *
 * 教师侧：登记事件 → 作出处分决定 → 告知生效；申诉处理、解除审批。
 * 学生侧：「我的违纪」只读本人记录，可对已生效处分提交申诉 / 申请解除。
 *
 * 数据范围由后端强制（本院/本班/本人）；按钮显隐只按权限点，越权仍由 Service 兜底。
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
import {
  approveRemove,
  createDiscCase,
  createDiscDecision,
  effectDecision,
  exportDiscCases,
  getDiscCaseDetail,
  handleAppeal,
  pageAppeals,
  pageDiscCases,
  pageRemoves,
  submitAppeal,
  submitRemoveApply,
  type DiscAppealVO,
  type DiscCaseDetailVO,
  type DiscCaseVO,
  type DiscRemoveVO,
} from '@/api/endpoints/disc'
import { fetchStudents, type StudentVO } from '@/api/endpoints/student'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { formatDateTime, toCount } from '@/utils/format'

type TabKey = 'cases' | 'appeals' | 'removes'

const toast = useToast()
const userStore = useUserStore()

const isStudent = computed(() => userStore.isStudent)
const canAddCase = computed(() => userStore.hasPerm('disc:case:add'))
const canDecision = computed(() => userStore.hasPerm('disc:decision:add'))
const canAppeal = computed(() => userStore.hasPerm('disc:appeal:add'))
const canAppealHandle = computed(() => userStore.hasPerm('disc:appeal:handle'))
const canRemoveApply = computed(() => userStore.hasPerm('disc:remove:add'))
const canRemoveApprove = computed(() => userStore.hasPerm('disc:remove:approve'))

const tabs = computed(() => {
  const list: Array<{ key: TabKey; label: string }> = [
    { key: 'cases', label: isStudent.value ? '我的违纪' : '违纪事件' },
  ]
  if (canAppealHandle.value) list.push({ key: 'appeals', label: '申诉处理' })
  if (canRemoveApprove.value) list.push({ key: 'removes', label: '解除申请' })
  return list
})

const tab = ref<TabKey>('cases')
const keyword = ref('')
const status = ref<number | null>(null)
const pageNum = ref(1)
const pageSize = ref(10)
const total = ref(0)
const loading = ref(false)
const exporting = ref(false)

async function exportList(): Promise<void> {
  if (exporting.value) return
  exporting.value = true
  try {
    const blob = await exportDiscCases({ keyword: keyword.value.trim() || undefined, status: status.value ?? undefined })
    const url = URL.createObjectURL(blob)
    const anchor = document.createElement('a')
    anchor.href = url
    anchor.download = '违纪记录.xlsx'
    document.body.appendChild(anchor)
    anchor.click()
    anchor.remove()
    setTimeout(() => URL.revokeObjectURL(url), 1000)
    toast.success('违纪记录已导出')
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '导出失败，请重试')
  } finally {
    exporting.value = false
  }
}
const error = ref<Error | null>(null)
const rows = ref<Array<DiscCaseVO | DiscAppealVO | DiscRemoveVO>>([])

const statusOptions = computed(() => {
  if (tab.value === 'appeals') {
    return [
      { value: 0, label: '待处理' },
      { value: 1, label: '已处理' },
    ]
  }
  if (tab.value === 'removes') {
    return [
      { value: 0, label: '待审批' },
      { value: 1, label: '已批准' },
      { value: 2, label: '已驳回' },
    ]
  }
  return [
    { value: 0, label: '待处理' },
    { value: 1, label: '已处分' },
    { value: 2, label: '已处理（无处分）' },
  ]
})

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const query = {
      keyword: keyword.value.trim() || undefined,
      status: status.value ?? undefined,
      pageNum: pageNum.value,
      pageSize: pageSize.value,
    }
    if (tab.value === 'appeals') {
      const result = await pageAppeals(query)
      rows.value = result.records ?? []
      total.value = toCount(result.total)
    } else if (tab.value === 'removes') {
      const result = await pageRemoves(query)
      rows.value = result.records ?? []
      total.value = toCount(result.total)
    } else {
      const result = await pageDiscCases(query)
      rows.value = result.records ?? []
      total.value = toCount(result.total)
    }
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('违纪记录加载失败')
  } finally {
    loading.value = false
  }
}

function changeTab(next: TabKey): void {
  if (tab.value === next) return
  tab.value = next
  keyword.value = ''
  status.value = null
  pageNum.value = 1
  rows.value = []
  void load()
}

function search(): void {
  pageNum.value = 1
  void load()
}

function reset(): void {
  keyword.value = ''
  status.value = null
  pageNum.value = 1
  void load()
}

function onPage(next: number): void {
  pageNum.value = next
  void load()
}

function onPageSize(next: number): void {
  pageSize.value = next
  pageNum.value = 1
  void load()
}

function caseRow(row: DiscCaseVO | DiscAppealVO | DiscRemoveVO): DiscCaseVO {
  return row as DiscCaseVO
}

function appealRow(row: DiscCaseVO | DiscAppealVO | DiscRemoveVO): DiscAppealVO {
  return row as DiscAppealVO
}

function removeRow(row: DiscCaseVO | DiscAppealVO | DiscRemoveVO): DiscRemoveVO {
  return row as DiscRemoveVO
}

// ---------------------------------------------------------------------------
// 详情与动作
// ---------------------------------------------------------------------------
const detailDialog = ref<HTMLDialogElement | null>(null)
const detail = ref<DiscCaseDetailVO | null>(null)
const detailLoading = ref(false)

const effectiveDecision = computed(() => {
  const current = detail.value
  return current && current.decisionId && current.decisionStatus === 1 ? current : null
})

const canDecisionNow = computed(() => canDecision.value && detail.value?.status === 0)
const canEffectNow = computed(
  () => canDecision.value && Boolean(detail.value?.decisionId) && detail.value?.decisionStatus === 0,
)
const canAppealNow = computed(() => canAppeal.value && effectiveDecision.value !== null)
const canRemoveNow = computed(() => canRemoveApply.value && effectiveDecision.value !== null)

async function openDetail(id: number): Promise<void> {
  detailLoading.value = true
  try {
    detail.value = await getDiscCaseDetail(id)
    detailDialog.value?.showModal()
  } catch {
    // 全局拦截器已提示
  } finally {
    detailLoading.value = false
  }
}

async function refreshDetail(): Promise<void> {
  if (!detail.value) return
  detail.value = await getDiscCaseDetail(detail.value.id)
  void load()
}

function closeDetail(): void {
  detailDialog.value?.close()
}

// ---------------------------------------------------------------------------
// 登记违纪
// ---------------------------------------------------------------------------
const createDialog = ref<HTMLDialogElement | null>(null)
const createForm = reactive({
  keyword: '',
  studentId: null as number | null,
  students: [] as StudentVO[],
  occurTime: '',
  location: '',
  description: '',
})
const createError = ref('')
const studentLoading = ref(false)

function openCreate(): void {
  createForm.keyword = ''
  createForm.studentId = null
  createForm.students = []
  createForm.occurTime = ''
  createForm.location = ''
  createForm.description = ''
  createError.value = ''
  createDialog.value?.showModal()
}

async function searchStudents(): Promise<void> {
  studentLoading.value = true
  try {
    const result = await fetchStudents({
      keyword: createForm.keyword.trim() || undefined,
      pageNum: 1,
      pageSize: 20,
    })
    createForm.students = result.records ?? []
  } catch {
    createForm.students = []
  } finally {
    studentLoading.value = false
  }
}

async function submitCreate(): Promise<void> {
  createError.value = ''
  if (!createForm.studentId) {
    createError.value = '请选择违纪学生'
    return
  }
  if (!createForm.occurTime) {
    createError.value = '请选择违纪发生时间'
    return
  }
  if (!createForm.description.trim()) {
    createError.value = '请填写违纪事实描述'
    return
  }
  try {
    await createDiscCase({
      studentId: createForm.studentId,
      occurTime: toIso(createForm.occurTime),
      location: createForm.location.trim() || null,
      description: createForm.description.trim(),
    })
    toast.success('违纪事件已登记')
    createDialog.value?.close()
    void load()
  } catch (caught) {
    createError.value = caught instanceof Error ? caught.message : '登记失败'
  }
}

// ---------------------------------------------------------------------------
// 处分决定
// ---------------------------------------------------------------------------
const decisionDialog = ref<HTMLDialogElement | null>(null)
const decisionForm = reactive({
  discLevel: 3,
  decisionNo: '',
  decisionDate: today(),
  validPeriod: '12',
  remark: '',
})
const decisionError = ref('')

const levelOptions = [
  { value: 0, label: '无（仅记录违规，不予处分）' },
  { value: 1, label: '警告' },
  { value: 2, label: '严重警告' },
  { value: 3, label: '记过' },
  { value: 4, label: '留校察看' },
  { value: 5, label: '开除学籍' },
]

function openDecision(): void {
  decisionForm.discLevel = 3
  decisionForm.decisionNo = ''
  decisionForm.decisionDate = today()
  decisionForm.validPeriod = '12'
  decisionForm.remark = ''
  decisionError.value = ''
  decisionDialog.value?.showModal()
}

async function submitDecision(): Promise<void> {
  decisionError.value = ''
  if (!detail.value) return
  if (decisionForm.discLevel !== 0 && !decisionForm.decisionNo.trim()) {
    decisionError.value = '请填写处分文号'
    return
  }
  try {
    await createDiscDecision(detail.value.id, {
      discLevel: decisionForm.discLevel,
      decisionNo: decisionForm.discLevel === 0 ? '' : decisionForm.decisionNo.trim(),
      decisionDate: decisionForm.decisionDate,
      validPeriod: decisionForm.discLevel !== 0 && decisionForm.validPeriod ? Number(decisionForm.validPeriod) : null,
      remark: decisionForm.remark.trim() || null,
    })
    toast.success(decisionForm.discLevel === 0 ? '违纪事件已处理，不予处分' : '处分决定已提交')
    decisionDialog.value?.close()
    await refreshDetail()
  } catch (caught) {
    decisionError.value = caught instanceof Error ? caught.message : '提交失败'
  }
}

async function doEffect(): Promise<void> {
  const decisionId = detail.value?.decisionId
  if (!decisionId) return
  try {
    await effectDecision(decisionId)
    toast.success('处分已告知生效')
    await refreshDetail()
  } catch {
    // 全局拦截器已提示
  }
}

// ---------------------------------------------------------------------------
// 申诉 / 解除申请
// ---------------------------------------------------------------------------
const appealDialog = ref<HTMLDialogElement | null>(null)
const appealForm = reactive({ reason: '' })
const appealError = ref('')

function openAppeal(): void {
  appealForm.reason = ''
  appealError.value = ''
  appealDialog.value?.showModal()
}

async function submitAppealForm(): Promise<void> {
  appealError.value = ''
  const decisionId = effectiveDecision.value?.decisionId
  if (!decisionId) return
  if (!appealForm.reason.trim()) {
    appealError.value = '请填写申诉理由'
    return
  }
  try {
    await submitAppeal({ decisionId, reason: appealForm.reason.trim() })
    toast.success('申诉已提交')
    appealDialog.value?.close()
    await refreshDetail()
  } catch (caught) {
    appealError.value = caught instanceof Error ? caught.message : '提交失败'
  }
}

const removeDialog = ref<HTMLDialogElement | null>(null)
const removeForm = reactive({ reason: '' })
const removeError = ref('')

function openRemove(): void {
  removeForm.reason = ''
  removeError.value = ''
  removeDialog.value?.showModal()
}

async function submitRemoveForm(): Promise<void> {
  removeError.value = ''
  const decisionId = effectiveDecision.value?.decisionId
  if (!decisionId) return
  if (!removeForm.reason.trim()) {
    removeError.value = '请填写解除理由'
    return
  }
  try {
    await submitRemoveApply({ decisionId, reason: removeForm.reason.trim() })
    toast.success('解除申请已提交')
    removeDialog.value?.close()
    await refreshDetail()
  } catch (caught) {
    removeError.value = caught instanceof Error ? caught.message : '提交失败'
  }
}

// ---------------------------------------------------------------------------
// 申诉处理 / 解除审批
// ---------------------------------------------------------------------------
const handleDialog = ref<HTMLDialogElement | null>(null)
const handleForm = reactive({ result: 1, remark: '' })
const handleId = ref<number | null>(null)
const handleError = ref('')

function openHandle(row: DiscAppealVO): void {
  handleId.value = row.id
  handleForm.result = 1
  handleForm.remark = ''
  handleError.value = ''
  handleDialog.value?.showModal()
}

async function submitHandle(): Promise<void> {
  if (!handleId.value) return
  try {
    await handleAppeal(handleId.value, {
      result: handleForm.result,
      remark: handleForm.remark.trim() || null,
    })
    toast.success('申诉已处理')
    handleDialog.value?.close()
    void load()
  } catch (caught) {
    handleError.value = caught instanceof Error ? caught.message : '处理失败'
  }
}

const approveDialog = ref<HTMLDialogElement | null>(null)
const approveForm = reactive({ result: 1, remark: '' })
const approveId = ref<number | null>(null)
const approveError = ref('')

function openApprove(row: DiscRemoveVO): void {
  approveId.value = row.id
  approveForm.result = 1
  approveForm.remark = ''
  approveError.value = ''
  approveDialog.value?.showModal()
}

async function submitApprove(): Promise<void> {
  if (!approveId.value) return
  try {
    await approveRemove(approveId.value, {
      result: approveForm.result,
      remark: approveForm.remark.trim() || null,
    })
    toast.success('解除申请已审批')
    approveDialog.value?.close()
    void load()
  } catch (caught) {
    approveError.value = caught instanceof Error ? caught.message : '审批失败'
  }
}

// ---------------------------------------------------------------------------
// 小工具
// ---------------------------------------------------------------------------
function today(): string {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
}

/** datetime-local(YYYY-MM-DDTHH:mm) → 后端可解析的 ISO（补秒）。 */
function toIso(value: string): string {
  return value.length === 16 ? `${value}:00` : value
}

onMounted(() => {
  void load()
})
</script>

<template>
  <div class="crud-page">
    <StudentAffairsHeader current="disc"
      :title="isStudent ? '我的违纪' : '违纪管理'"
      :description="
        isStudent
          ? '查看本人违纪记录；对已生效处分可提交申诉或申请解除。'
          : '登记违纪事件、作出并生效处分决定，处理申诉与解除申请。'
      "
    >
      <template #actions>
        <AppButton v-if="tab === 'cases' && userStore.hasPerm('disc:case:list')" variant="ghost" :loading="exporting" @click="exportList">一键导出</AppButton>
        <AppButton v-if="canAddCase" variant="primary" @click="openCreate">登记违纪</AppButton>
      </template>
    </StudentAffairsHeader>

    <nav v-if="tabs.length > 1" class="disc-tabs" aria-label="违纪管理视图">
      <button
        v-for="item in tabs"
        :key="item.key"
        type="button"
        class="disc-tabs__btn"
        :class="{ 'is-active': tab === item.key }"
        :aria-current="tab === item.key ? 'page' : undefined"
        @click="changeTab(item.key)"
      >
        {{ item.label }}
      </button>
    </nav>

    <AppCard class="section" divided>
      <form class="crud-toolbar" role="search" @submit.prevent="search">
        <AppInput v-model="keyword" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="学生姓名" />
        <label class="crud-field crud-toolbar__field">
          <span>状态</span>
          <select v-model.number="status" @change="search">
            <option :value="null">全部状态</option>
            <option v-for="item in statusOptions" :key="item.value" :value="item.value">
              {{ item.label }}
            </option>
          </select>
        </label>
        <div class="crud-toolbar__actions">
          <AppButton type="submit">查询</AppButton>
          <AppButton variant="ghost" @click="reset">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="loading && !rows.length" :lines="6" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="违纪记录加载失败" @retry="load" />
      <AppEmptyState
        v-else-if="!rows.length"
        compact
        icon="disc"
        :title="tab === 'cases' ? '暂无违纪记录' : tab === 'appeals' ? '暂无申诉' : '暂无解除申请'"
        :description="
          tab === 'cases' && canAddCase
            ? '点击右上角「登记违纪」创建事件；作出处分决定后进入处分流程。'
            : '当前筛选下没有记录。'
        "
      />

      <div v-else class="crud-table-wrap">
        <table v-if="tab === 'cases'" class="crud-table">
          <thead>
            <tr>
              <th>学生</th>
              <th>发生时间</th>
              <th>事实</th>
              <th>处分</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>
                <strong>{{ caseRow(row).studentName || '—' }}</strong>
                <small>{{ caseRow(row).className || '—' }}</small>
              </td>
              <td>{{ formatDateTime(caseRow(row).occurTime) }}</td>
              <td class="disc-fact">{{ caseRow(row).description }}</td>
              <td>
                <span v-if="caseRow(row).discLevelText">{{ caseRow(row).discLevelText }}</span>
                <span v-else>—</span>
                <small v-if="caseRow(row).decisionStatusText">{{ caseRow(row).decisionStatusText }}</small>
              </td>
              <td>
                <span class="disc-status" :class="caseRow(row).status !== 0 ? 'is-done' : 'is-pending'">
                  {{ caseRow(row).statusText || '—' }}
                </span>
              </td>
              <td>
                <div class="crud-row-actions">
                  <AppButton size="s" @click="openDetail(row.id)">详情</AppButton>
                </div>
              </td>
            </tr>
          </tbody>
        </table>

        <table v-else-if="tab === 'appeals'" class="crud-table">
          <thead>
            <tr>
              <th>学生</th>
              <th>处分文号</th>
              <th>申诉理由</th>
              <th>状态</th>
              <th>提交时间</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>
                <strong>{{ appealRow(row).studentName || '—' }}</strong>
                <small>{{ appealRow(row).className || '—' }}</small>
              </td>
              <td>{{ appealRow(row).decisionNo || '—' }}</td>
              <td class="disc-fact">{{ appealRow(row).reason }}</td>
              <td>
                <span class="disc-status" :class="appealRow(row).status === 0 ? 'is-pending' : 'is-done'">
                  {{ appealRow(row).statusText || '—' }}
                </span>
              </td>
              <td>{{ formatDateTime(appealRow(row).createTime) }}</td>
              <td>
                <div class="crud-row-actions">
                  <AppButton v-if="appealRow(row).status === 0" size="s" variant="primary"
                    @click="openHandle(appealRow(row))">处理</AppButton>
                </div>
              </td>
            </tr>
          </tbody>
        </table>

        <table v-else class="crud-table">
          <thead>
            <tr>
              <th>学生</th>
              <th>处分文号</th>
              <th>解除理由</th>
              <th>状态</th>
              <th>申请时间</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>
                <strong>{{ removeRow(row).studentName || '—' }}</strong>
                <small>{{ removeRow(row).className || '—' }}</small>
              </td>
              <td>{{ removeRow(row).decisionNo || '—' }}</td>
              <td class="disc-fact">{{ removeRow(row).reason }}</td>
              <td>
                <span class="disc-status" :class="removeRow(row).status === 0 ? 'is-pending' : 'is-done'">
                  {{ removeRow(row).statusText || '—' }}
                </span>
              </td>
              <td>{{ formatDateTime(removeRow(row).createTime) }}</td>
              <td>
                <div class="crud-row-actions">
                  <AppButton v-if="removeRow(row).status === 0" size="s" variant="primary"
                    @click="openApprove(removeRow(row))">审批</AppButton>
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
        @update:page-num="onPage"
        @update:page-size="onPageSize"
      />
    </AppCard>

    <!-- 详情 -->
    <dialog ref="detailDialog" class="crud-dialog disc-detail" aria-labelledby="disc-detail-title">
      <div class="crud-dialog__body">
        <header class="crud-dialog__header">
          <div>
            <h2 id="disc-detail-title" class="crud-dialog__title">违纪事件详情</h2>
            <p class="crud-dialog__desc">处分决定、申诉与解除记录一次取全。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeDetail">×</button>
        </header>

        <AppSkeleton v-if="detailLoading" :lines="6" height="2rem" />
        <template v-else-if="detail">
          <dl class="disc-detail__facts">
            <div><dt>学生</dt><dd>{{ detail.studentName || '—' }}（{{ detail.className || '—' }}）</dd></div>
            <div><dt>发生时间</dt><dd>{{ formatDateTime(detail.occurTime) }}</dd></div>
            <div><dt>地点</dt><dd>{{ detail.location || '—' }}</dd></div>
            <div><dt>状态</dt><dd>{{ detail.statusText || '—' }}</dd></div>
            <div class="is-wide"><dt>事实描述</dt><dd>{{ detail.description }}</dd></div>
          </dl>

          <section class="disc-block">
            <h3>处分决定</h3>
            <dl v-if="detail.decisionId" class="disc-detail__facts">
              <div><dt>文号</dt><dd>{{ detail.decisionNo || '—' }}</dd></div>
              <div><dt>级别</dt><dd>{{ detail.discLevelText || '—' }}</dd></div>
              <div><dt>状态</dt><dd>{{ detail.decisionStatusText || '—' }}</dd></div>
              <div><dt>决定日期</dt><dd>{{ detail.decisionDate || '—' }}</dd></div>
              <div><dt>期限（月）</dt><dd>{{ detail.validPeriod ?? '—' }}</dd></div>
            </dl>
            <p v-else class="disc-muted">尚未作出处分决定。</p>
          </section>

          <section class="disc-block">
            <h3>申诉记录</h3>
            <p v-if="!detail.appeals?.length" class="disc-muted">暂无申诉。</p>
            <ul v-else class="disc-timeline">
              <li v-for="item in detail.appeals" :key="item.id">
                <strong>{{ item.statusText || '—' }}</strong>
                <span>{{ formatDateTime(item.createTime) }}</span>
                <p>{{ item.reason }}</p>
                <p v-if="item.remark" class="disc-muted">处理意见：{{ item.remark }}</p>
              </li>
            </ul>
          </section>

          <section class="disc-block">
            <h3>解除申请</h3>
            <p v-if="!detail.removes?.length" class="disc-muted">暂无解除申请。</p>
            <ul v-else class="disc-timeline">
              <li v-for="item in detail.removes" :key="item.id">
                <strong>{{ item.statusText || '—' }}</strong>
                <span>{{ formatDateTime(item.createTime) }}</span>
                <p>{{ item.reason }}</p>
                <p v-if="item.remark" class="disc-muted">审批意见：{{ item.remark }}</p>
              </li>
            </ul>
          </section>

          <footer class="crud-dialog__footer disc-actions">
            <AppButton v-if="canDecisionNow" variant="primary" @click="openDecision">作出处分决定</AppButton>
            <AppButton v-if="canEffectNow" variant="primary" @click="doEffect">告知生效</AppButton>
            <AppButton v-if="canAppealNow" @click="openAppeal">提交申诉</AppButton>
            <AppButton v-if="canRemoveNow" @click="openRemove">申请解除</AppButton>
            <AppButton variant="ghost" @click="closeDetail">关闭</AppButton>
          </footer>
        </template>
      </div>
    </dialog>

    <!-- 登记违纪 -->
    <dialog ref="createDialog" class="crud-dialog" aria-labelledby="disc-create-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitCreate">
        <header class="crud-dialog__header">
          <div>
            <h2 id="disc-create-title" class="crud-dialog__title">登记违纪事件</h2>
            <p class="crud-dialog__desc">登记后为“待处理”，作出处分决定后进入处分流程。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="createDialog?.close()">×</button>
        </header>

        <div class="crud-form">
          <div class="disc-student-search">
            <AppInput v-model="createForm.keyword" label="学生" placeholder="姓名 / 学号" @enter="searchStudents" />
            <AppButton :loading="studentLoading" @click="searchStudents">搜索</AppButton>
          </div>
          <label class="crud-field">
            <span>选择违纪学生</span>
            <select v-model.number="createForm.studentId">
              <option :value="null">请选择学生</option>
              <option v-for="item in createForm.students" :key="item.id" :value="item.id">
                {{ item.name }}（{{ item.className || '未分班' }}）
              </option>
            </select>
          </label>
          <label class="crud-field">
            <span>违纪发生时间 <b aria-hidden="true">*</b></span>
            <input v-model="createForm.occurTime" type="datetime-local" required>
          </label>
          <AppInput v-model="createForm.location" label="违纪地点" :maxlength="100" />
          <label class="crud-field">
            <span>违纪事实 <b aria-hidden="true">*</b></span>
            <textarea v-model="createForm.description" rows="4" maxlength="1000" />
          </label>
          <p v-if="createError" class="crud-form-error" role="alert">{{ createError }}</p>
        </div>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="createDialog?.close()">取消</AppButton>
          <AppButton type="submit" variant="primary">登记</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 处分决定 -->
    <dialog ref="decisionDialog" class="crud-dialog" aria-labelledby="disc-decision-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitDecision">
        <header class="crud-dialog__header">
          <div>
            <h2 id="disc-decision-title" class="crud-dialog__title">作出处分决定</h2>
            <p class="crud-dialog__desc">提交后为“决定中”，需再执行“告知生效”。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="decisionDialog?.close()">×</button>
        </header>

        <div class="crud-form">
          <label class="crud-field">
            <span>处分级别</span>
            <select v-model.number="decisionForm.discLevel">
              <option v-for="item in levelOptions" :key="item.value" :value="item.value">{{ item.label }}</option>
            </select>
          </label>
          <p v-if="decisionForm.discLevel === 0" class="disc-muted">无需填写处分文号和期限；提交后直接生效，计入评奖资格校验，并可申诉或申请解除。</p>
          <AppInput v-if="decisionForm.discLevel !== 0" v-model="decisionForm.decisionNo" label="处分文号" required :maxlength="50"
            placeholder="如：校学字〔2026〕12号" />
          <label class="crud-field">
            <span>决定日期</span>
            <input v-model="decisionForm.decisionDate" type="date" required>
          </label>
          <AppInput v-if="decisionForm.discLevel !== 0" v-model="decisionForm.validPeriod" label="处分期限（月）" inputmode="numeric"
            hint="开除学籍可留空；其余建议填写 1~120" />
          <AppInput v-model="decisionForm.remark" label="备注" :maxlength="500" />
          <p v-if="decisionError" class="crud-form-error" role="alert">{{ decisionError }}</p>
        </div>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="decisionDialog?.close()">取消</AppButton>
          <AppButton type="submit" variant="primary">提交决定</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 申诉 -->
    <dialog ref="appealDialog" class="crud-dialog" aria-labelledby="disc-appeal-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitAppealForm">
        <header class="crud-dialog__header">
          <div>
            <h2 id="disc-appeal-title" class="crud-dialog__title">提交申诉</h2>
            <p class="crud-dialog__desc">仅可申诉本人已生效的处分决定。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="appealDialog?.close()">×</button>
        </header>
        <div class="crud-form">
          <label class="crud-field">
            <span>申诉理由 <b aria-hidden="true">*</b></span>
            <textarea v-model="appealForm.reason" rows="4" maxlength="1000" />
          </label>
          <p v-if="appealError" class="crud-form-error" role="alert">{{ appealError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="appealDialog?.close()">取消</AppButton>
          <AppButton type="submit" variant="primary">提交</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 解除申请 -->
    <dialog ref="removeDialog" class="crud-dialog" aria-labelledby="disc-remove-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitRemoveForm">
        <header class="crud-dialog__header">
          <div>
            <h2 id="disc-remove-title" class="crud-dialog__title">申请解除处分</h2>
            <p class="crud-dialog__desc">提交后由学院审批；批准时处分状态联动为“已解除”。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="removeDialog?.close()">×</button>
        </header>
        <div class="crud-form">
          <label class="crud-field">
            <span>解除理由 <b aria-hidden="true">*</b></span>
            <textarea v-model="removeForm.reason" rows="4" maxlength="1000" />
          </label>
          <p v-if="removeError" class="crud-form-error" role="alert">{{ removeError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="removeDialog?.close()">取消</AppButton>
          <AppButton type="submit" variant="primary">提交</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 申诉处理 -->
    <dialog ref="handleDialog" class="crud-dialog" aria-labelledby="disc-handle-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitHandle">
        <header class="crud-dialog__header">
          <div>
            <h2 id="disc-handle-title" class="crud-dialog__title">处理申诉</h2>
            <p class="crud-dialog__desc">撤销处分会联动处分决定状态为“已解除”。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="handleDialog?.close()">×</button>
        </header>
        <div class="crud-form">
          <label class="crud-field">
            <span>处理结果</span>
            <select v-model.number="handleForm.result">
              <option :value="1">维持原决定</option>
              <option :value="0">撤销处分</option>
            </select>
          </label>
          <AppInput v-model="handleForm.remark" label="处理意见" :maxlength="500" />
          <p v-if="handleError" class="crud-form-error" role="alert">{{ handleError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="handleDialog?.close()">取消</AppButton>
          <AppButton type="submit" variant="primary">提交</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 解除审批 -->
    <dialog ref="approveDialog" class="crud-dialog" aria-labelledby="disc-approve-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitApprove">
        <header class="crud-dialog__header">
          <div>
            <h2 id="disc-approve-title" class="crud-dialog__title">审批解除申请</h2>
            <p class="crud-dialog__desc">批准时处分状态联动为“已解除”；驳回后学生可重新申请。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="approveDialog?.close()">×</button>
        </header>
        <div class="crud-form">
          <label class="crud-field">
            <span>审批结果</span>
            <select v-model.number="approveForm.result">
              <option :value="1">批准</option>
              <option :value="0">驳回</option>
            </select>
          </label>
          <AppInput v-model="approveForm.remark" label="审批意见" :maxlength="500" />
          <p v-if="approveError" class="crud-form-error" role="alert">{{ approveError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="approveDialog?.close()">取消</AppButton>
          <AppButton type="submit" variant="primary">提交</AppButton>
        </footer>
      </form>
    </dialog>
  </div>
</template>

<style scoped>
.section {
  margin-top: var(--space-4);
}

.disc-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  margin-bottom: var(--space-4);
}

.disc-tabs__btn {
  min-height: 2.25rem;
  padding: 0 var(--space-4);
  color: var(--color-text-secondary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-pill);
}

.disc-tabs__btn.is-active {
  color: var(--color-brand);
  background: var(--color-bg-selected);
  border-color: var(--color-brand);
}

.disc-fact {
  max-width: 22rem;
  overflow-wrap: anywhere;
}

.disc-status {
  display: inline-block;
  padding: 2px var(--space-2);
  border-radius: var(--radius-pill);
  font-size: var(--font-size-xs);
}

.disc-status.is-pending {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.disc-status.is-done {
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
}

.disc-detail {
  width: min(44rem, calc(100vw - 2rem));
}

.disc-detail__facts {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
  gap: var(--space-3);
  margin: 0;
}

.disc-detail__facts > div {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
}

.disc-detail__facts .is-wide {
  grid-column: 1 / -1;
}

.disc-detail__facts dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.disc-detail__facts dd {
  margin: 0;
  color: var(--color-text-primary);
  overflow-wrap: anywhere;
}

.disc-block {
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-border-subtle);
}

.disc-block h3 {
  margin: 0 0 var(--space-2);
  font-size: var(--font-size-m);
}

.disc-muted {
  margin: 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.disc-timeline {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin: 0;
  padding: 0;
  list-style: none;
}

.disc-timeline li {
  padding: var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.disc-timeline li > span {
  margin-left: var(--space-2);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.disc-timeline p {
  margin: var(--space-2) 0 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  overflow-wrap: anywhere;
}

.disc-student-search {
  display: flex;
  align-items: flex-end;
  gap: var(--space-2);
}

.disc-student-search :deep(.app-field) {
  flex: 1 1 auto;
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

.disc-actions {
  flex-wrap: wrap;
}
</style>
