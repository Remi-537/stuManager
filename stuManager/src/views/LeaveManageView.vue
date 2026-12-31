<script setup lang="ts">
/**
 * 我的请假（/leave）—— M4 学生端。
 *
 * 交付范围（对应后端 LeaveApplyController）：
 *   ① 提交请假申请（类型取字典 leave_type，时间 ISO-8601，事由 ≤500 字）；
 *   ② 分页查看本人全部请假记录（数据范围恒为"本人"，由后端按登录态推导）；
 *   ③ 撤回尚未审批完成的申请（仅待辅导员/待书记可撤回，撤回后为终态）。
 *
 * 【已下线的能力】销假（整改移除）：已批准即终态，因此本页没有"销假"入口。
 *
 * 【口径诚实】顶栏"请假待办"只统计**进行中**的申请（待辅导员 + 待书记），
 * 而 `/leave/my/page` 没有任何状态筛选参数（后端契约），本列表是全部历史记录，
 * 两者条数本来就会不一致 —— 页面上明说，不静默。
 *
 * 【写后回读】提交/撤回成功后一律重新拉列表，状态以服务端为准，不做乐观更新。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { RouterLink } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppIcon from '@/components/AppIcon.vue'
import LeaveHeader from '@/components/leave/LeaveHeader.vue'
import '@/styles/leave-workflow.css'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { fetchDictOptions, type DictOption } from '@/api/endpoints/dict'
import {
  LEAVE_STATUS,
  applyLeave,
  fetchMyLeaves,
  leaveErrorMessage,
  withdrawLeave,
  type LeaveApplyVO,
} from '@/api/endpoints/leave'
import { useAsync } from '@/composables/useAsync'
import { useConfirm } from '@/composables/useConfirm'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { formatDateTime } from '@/utils/format'
import LeaveFlowChart from './leave/LeaveFlowChart.vue'

const toast = useToast()
const confirm = useConfirm()

// ---------------------------------------------------------------------------
// 列表：useAsync 自带"反向打断"（重新取数/离开页面时 abort 上一次请求）
// ---------------------------------------------------------------------------
const pageNum = ref(1)
const pageSize = ref(10)
const list = useAsync((signal) =>
  fetchMyLeaves({ pageNum: pageNum.value, pageSize: pageSize.value }, { signal }),
)

const rows = computed<LeaveApplyVO[]>(() => list.data.value?.records ?? [])
const total = computed(() => list.data.value?.total ?? 0)
const refreshing = computed(() => list.loading.value && list.settled.value)

function reload(): Promise<void> {
  return list.run()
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

/** 状态色调：只决定配色，文案一律用后端 statusText（编码入库、文案出库）。 */
function statusTone(status: number): string {
  if (status === LEAVE_STATUS.APPROVED) return 'status--ok'
  if (status === LEAVE_STATUS.REJECTED) return 'status--danger'
  if (status === LEAVE_STATUS.PENDING) return 'status--pending'
  return 'status--off'
}

/** 仅"审批中"的申请可撤回（与后端状态机 ALLOWED 一致：已批准/已驳回/已撤销都是终态）。 */
function canWithdraw(row: LeaveApplyVO): boolean {
  return row.status === LEAVE_STATUS.PENDING
}

// ---------------------------------------------------------------------------
// 字典：请假类型必须是字典里存在且启用的值（后端会二次校验）
// ---------------------------------------------------------------------------
const typeOptions = ref<DictOption[]>([])
const typeOptionsError = ref('')

async function loadLeaveTypes(): Promise<void> {
  try {
    typeOptions.value = await fetchDictOptions('leave_type')
    typeOptionsError.value = ''
  } catch {
    typeOptions.value = []
    typeOptionsError.value = '请假类型字典加载失败，请刷新页面重试'
  }
}

// ---------------------------------------------------------------------------
// 提交申请
// ---------------------------------------------------------------------------
const formDialog = ref<HTMLDialogElement | null>(null)
const formError = ref('')
const form = reactive({ leaveType: '', startTime: '', endTime: '', reason: '' })
const { pending: submitting, guard: guardSubmit } = useSubmitGuard()

/** `datetime-local` 的值形如 2026-09-01T08:00（无时区），与后端 LocalDateTime 入参口径一致。 */
function parseLocalInput(value: string): number | null {
  if (!value) return null
  const time = new Date(value).getTime()
  return Number.isFinite(time) ? time : null
}

/**
 * 预计天数（纯预览）：与后端 calcDays 同口径 —— 分钟差 ÷1440，按 0.5 天**向上取整**。
 * 权威值仍是服务端返回的 days，这里只避免用户提交前没有预期。
 */
const previewDays = computed<number | null>(() => {
  const start = parseLocalInput(form.startTime)
  const end = parseLocalInput(form.endTime)
  if (start === null || end === null || end <= start) return null
  return Math.ceil(((end - start) / 60_000 / 1440) * 2) / 2
})

function openForm(): void {
  Object.assign(form, { leaveType: typeOptions.value[0]?.dictValue ?? '', startTime: '', endTime: '', reason: '' })
  formError.value = ''
  formDialog.value?.showModal()
}

function closeForm(): void {
  formDialog.value?.close()
}

function validateForm(): string {
  if (!form.leaveType) return '请选择请假类型'
  if (!form.startTime) return '请选择开始时间'
  if (!form.endTime) return '请选择结束时间'
  const start = parseLocalInput(form.startTime)
  const end = parseLocalInput(form.endTime)
  if (start === null || end === null) return '时间格式不正确，请重新选择'
  if (end <= start) return '结束时间必须晚于开始时间'
  if (!form.reason.trim()) return '请填写请假事由'
  return ''
}

async function submit(): Promise<void> {
  const invalid = validateForm()
  if (invalid) {
    formError.value = invalid
    return
  }
  await guardSubmit(async () => {
    formError.value = ''
    try {
      await applyLeave({
        leaveType: form.leaveType,
        startTime: form.startTime,
        endTime: form.endTime,
        reason: form.reason.trim(),
      })
      toast.success('请假申请已提交，等待辅导员审批')
      closeForm()
      pageNum.value = 1
      await reload()
    } catch (caught) {
      // 后端文案直接透出（如"请假结束时间必须晚于开始时间"），前端不自造
      formError.value = leaveErrorMessage(caught, '提交失败，请稍后重试')
    }
  })
}

// ---------------------------------------------------------------------------
// 撤回
// ---------------------------------------------------------------------------
const { pending: withdrawing, guard: guardWithdraw } = useSubmitGuard()

async function withdraw(row: LeaveApplyVO): Promise<void> {
  const accepted = await confirm.ask({
    title: '撤回请假申请',
    message: `确定撤回 ${formatDateTime(row.startTime)} 起、共 ${row.days} 天的请假申请吗？撤回后不可恢复。`,
    confirmText: '撤回',
    tone: 'danger',
  })
  if (!accepted) return
  await guardWithdraw(async () => {
    try {
      await withdrawLeave(row.id)
      toast.success('请假申请已撤回')
      await reload()
    } catch {
      // 统一请求层已展示后端文案（如"该申请已被处理，请刷新后重试"）
    }
  })
}

// ---------------------------------------------------------------------------
// 审批流程弹窗：点某条记录看"流程走到哪一步"
//
// 学生端拿不到审批留痕（/leave/apply/{id}/approves 需要 leave:approve），
// 因此流程图按"状态 + 请假天数 + 真实阈值 leave.maxDays"推导，缺失处标「无记录」，
// 不编造审批人与时间；驳回意见走站内消息（页内给入口）。
// ---------------------------------------------------------------------------
const flowDialog = ref<HTMLDialogElement | null>(null)
const flowRow = ref<LeaveApplyVO | null>(null)

function openFlow(row: LeaveApplyVO): void {
  flowRow.value = row
  flowDialog.value?.showModal()
}

function closeFlow(): void {
  flowDialog.value?.close()
}

// 记录详情（只读）：表格里事由是省略号截断的，详情里看全文
const detailDialog = ref<HTMLDialogElement | null>(null)
const detailRow = ref<LeaveApplyVO | null>(null)

function openDetail(row: LeaveApplyVO): void {
  detailRow.value = row
  detailDialog.value?.showModal()
}

function closeDetail(): void {
  detailDialog.value?.close()
}

/** 详情里直接撤回：先关弹窗再走撤回确认（确认框需要独占焦点） */
function withdrawFromDetail(): void {
  const row = detailRow.value
  if (!row) return
  closeDetail()
  void withdraw(row)
}

onMounted(async () => {
  // 字典与列表互不依赖：一个失败不影响另一个渲染
  await Promise.allSettled([reload(), loadLeaveTypes()])
})
</script>

<template>
  <div class="leave-page leave-workflow">
    <LeaveHeader current="apply" :count="total" :loading="list.loading.value" count-label="条历史申请"
      title="我的请假"
      description="提交请假申请、查看本人全部请假记录，并撤回尚未审批完成的申请。"
    >
      <template #actions>
        <AppRefreshButton label="刷新请假记录" :loading="refreshing" @click="reload" />
        <AppButton variant="primary" icon="plus" @click="openForm">新建请假申请</AppButton>
      </template>
    </LeaveHeader>
    <aside class="leave-workflow__note"><strong>申请与撤回</strong><span>申请提交后以列表中服务端状态为准；只有审批中的申请可以撤回，已完成记录仍保留供查阅。</span></aside>

    <AppCard class="leave-list" divided>
      <template #title>我的请假记录</template>
      <template #description>
        <span v-if="list.loading.value && !list.settled.value">正在加载…</span>
        <span v-else-if="refreshing">正在更新数据…</span>
        <span v-else>共 {{ total }} 条记录</span>
      </template>

      <p class="scope-note">
        <AppIcon name="info" :size="16" />
        <span>
          本列表显示全部历史申请；顶栏「请假待办」只统计进行中（待辅导员 / 待书记）的记录，
          因此两者条数可能不一致。
        </span>
      </p>

      <AppSkeleton v-if="list.loading.value && !list.settled.value" :lines="5" height="3rem" />
      <AppErrorState
        v-else-if="list.error.value"
        :error="list.error.value"
        title="请假记录加载失败"
        @retry="reload"
      />
      <AppEmptyState
        v-else-if="!rows.length"
        compact
        icon="leave"
        title="暂无请假记录"
        description="需要请假时点击右上角「新建请假申请」提交，提交后由辅导员审批。"
      />
      <div v-else class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>请假类型</th>
              <th>起止时间</th>
              <th>天数</th>
              <th>事由</th>
              <th>状态</th>
              <th>申请时间</th>
              <th class="table__col-actions">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="row in rows"
              :key="row.id"
              class="action-row"
              title="点击查看审批流程"
              @click="openFlow(row)"
            >
              <td>{{ row.leaveTypeText ?? '—' }}</td>
              <td>
                <span>{{ formatDateTime(row.startTime) }}</span>
                <small>至 {{ formatDateTime(row.endTime) }}</small>
              </td>
              <td>{{ row.days }} 天</td>
              <td>
                <span class="cell-clip" :title="row.reason">{{ row.reason }}</span>
              </td>
              <td>
                <span class="status" :class="statusTone(row.status)">{{ row.statusText }}</span>
              </td>
              <td>{{ formatDateTime(row.createTime) }}</td>
              <td>
                <div class="row-actions">
                  <AppButton
                    v-if="canWithdraw(row)"
                    size="s"
                    variant="danger"
                    :loading="withdrawing"
                    @click.stop="withdraw(row)"
                  >
                    撤回
                  </AppButton>
                  <AppButton size="s" variant="ghost" @click.stop="openDetail(row)">查看详情</AppButton>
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

    <dialog ref="formDialog" class="leave-dialog" @close="formError = ''">
      <form class="leave-dialog__shell" method="dialog" @submit.prevent="submit">
        <header>
          <div>
            <h2>新建请假申请</h2>
            <p>提交后进入「待辅导员审批」；请假天数超过系统阈值时自动转学工书记二级审批。</p>
          </div>
          <button type="button" aria-label="关闭" @click="closeForm">×</button>
        </header>

        <div class="leave-dialog__body">
          <p v-if="formError" class="form-error" role="alert">{{ formError }}</p>

          <div class="form-grid">
            <div class="field">
              <label class="field__label" for="leave-type">
                请假类型 <span class="field__required" aria-hidden="true">*</span>
              </label>
              <select
                id="leave-type"
                v-model="form.leaveType"
                name="leaveType"
                class="field__input"
                required
                :disabled="!typeOptions.length"
              >
                <option v-if="!typeOptions.length" value="">暂无可选类型</option>
                <option v-for="item in typeOptions" :key="item.dictValue" :value="item.dictValue">
                  {{ item.dictLabel }}
                </option>
              </select>
              <span v-if="typeOptionsError" class="field__error" role="alert">{{ typeOptionsError }}</span>
            </div>

            <div class="field">
              <label class="field__label" for="leave-start">
                开始时间 <span class="field__required" aria-hidden="true">*</span>
              </label>
              <input
                id="leave-start"
                v-model="form.startTime"
                name="startTime"
                class="field__input"
                type="datetime-local"
                required
              >
            </div>

            <div class="field">
              <label class="field__label" for="leave-end">
                结束时间 <span class="field__required" aria-hidden="true">*</span>
              </label>
              <input
                id="leave-end"
                v-model="form.endTime"
                name="endTime"
                class="field__input"
                type="datetime-local"
                required
              >
            </div>

            <p class="days-preview" aria-live="polite">
              <AppIcon name="clock" :size="16" />
              <span v-if="previewDays !== null">
                预计 {{ previewDays }} 天（按 0.5 天步进向上取整，最终以后端计算为准）
              </span>
              <span v-else>填写完整且结束时间晚于开始时间后，这里显示预计天数</span>
            </p>
          </div>

          <div class="field">
            <label class="field__label" for="leave-reason">
              请假事由 <span class="field__required" aria-hidden="true">*</span>
            </label>
            <textarea
              id="leave-reason"
              v-model="form.reason"
              name="reason"
              class="field__textarea"
              rows="4"
              maxlength="500"
              required
              placeholder="请写明请假原因、去向与联系方式"
              aria-describedby="leave-reason-count"
            />
            <span id="leave-reason-count" class="field__hint">{{ form.reason.length }} / 500 字</span>
          </div>
        </div>

        <footer>
          <AppButton @click="closeForm">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="submitting" :disabled="!typeOptions.length">
            提交申请
          </AppButton>
        </footer>
      </form>
    </dialog>

    <dialog ref="flowDialog" class="leave-dialog leave-dialog--flow" aria-label="审批进度" @close="flowRow = null">
      <div v-if="flowRow" class="leave-dialog__shell">
        <header>
          <div>
            <h2>请假审批</h2>
            <p>
              {{ flowRow.leaveTypeText ?? '请假' }} · {{ flowRow.days }} 天 ·
              {{ formatDateTime(flowRow.startTime) }} 至 {{ formatDateTime(flowRow.endTime) }}
            </p>
          </div>
          <button type="button" aria-label="关闭" @click="closeFlow">×</button>
        </header>

        <div class="leave-dialog__body">
          <LeaveFlowChart :row="flowRow" />

          <p class="flow-note">
            <AppIcon name="info" :size="16" />
            <span>
              审批人是辅导员还是学工书记、以及驳回意见，都会通过站内消息通知你。
              <RouterLink class="flow-note__link" to="/message">去「我的消息」查看</RouterLink>
            </span>
          </p>
        </div>

        <footer>
          <AppButton variant="primary" @click="closeFlow">关闭</AppButton>
        </footer>
      </div>
    </dialog>

    <!-- 记录详情（只读）：操作列「查看详情」打开 -->
    <dialog ref="detailDialog" class="leave-dialog" @close="detailRow = null">
      <div v-if="detailRow" class="leave-dialog__shell">
        <header>
          <div>
            <h2>请假详情</h2>
            <p>{{ detailRow.leaveTypeText ?? '请假' }} · {{ detailRow.days }} 天</p>
          </div>
          <button type="button" aria-label="关闭" @click="closeDetail">×</button>
        </header>

        <div class="leave-dialog__body">
          <dl class="detail-facts">
            <div>
              <dt>请假类型</dt>
              <dd>{{ detailRow.leaveTypeText ?? '—' }}</dd>
            </div>
            <div>
              <dt>请假天数</dt>
              <dd>{{ detailRow.days }} 天</dd>
            </div>
            <div>
              <dt>开始时间</dt>
              <dd>{{ formatDateTime(detailRow.startTime) }}</dd>
            </div>
            <div>
              <dt>结束时间</dt>
              <dd>{{ formatDateTime(detailRow.endTime) }}</dd>
            </div>
            <div>
              <dt>当前状态</dt>
              <dd><span class="status" :class="statusTone(detailRow.status)">{{ detailRow.statusText }}</span></dd>
            </div>
            <div>
              <dt>申请时间</dt>
              <dd>{{ formatDateTime(detailRow.createTime) }}</dd>
            </div>
          </dl>

          <div class="detail-reason">
            <p class="detail-reason__label">请假事由</p>
            <p class="detail-reason__text">{{ detailRow.reason }}</p>
          </div>
        </div>

        <footer>
          <AppButton @click="closeDetail">关闭</AppButton>
          <AppButton
            v-if="canWithdraw(detailRow)"
            variant="danger"
            :loading="withdrawing"
            @click="withdrawFromDetail"
          >
            撤回申请
          </AppButton>
        </footer>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.leave-page {
  max-width: 1400px;
}

.scope-note {
  display: flex;
  align-items: flex-start;
  gap: var(--space-2);
  margin: 0 0 var(--space-4);
  padding: var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
  background: var(--color-info-weak);
  border-radius: var(--radius-s);
}

.table-wrap {
  overflow-x: auto;
}

table {
  width: 100%;
  /* auto 布局 + min-width：窄屏横向滚动，宽屏按内容自适应，避免固定百分比把操作列挤没 */
  min-width: 46rem;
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

td span,
td small {
  display: block;
}

/* 事由可能很长：用 CSS 省略号限制宽度（完整内容仍在 title 里），不让它把表格撑出横向滚动 */
.cell-clip {
  max-width: 14rem;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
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
  gap: var(--space-2);
}

.table__hint {
  color: var(--color-text-tertiary);
}

/* 整行可点开"审批流程"弹窗；键盘/读屏用户走操作列的「流程」按钮 */
.action-row {
  transition: background-color var(--duration-instant) var(--curve-standard);
}

@media (hover: hover) {
  .action-row {
    cursor: pointer;
  }

  .action-row:hover {
    background: var(--color-bg-hover);
  }
}

.status {
  display: inline-flex;
  width: fit-content;
  padding: 2px var(--space-2);
  font-size: var(--font-size-xs);
  border-radius: var(--radius-pill);
}

.status--ok {
  color: var(--color-success-text);
  background: var(--color-success-weak);
}

.status--pending {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.status--danger {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.status--off {
  color: var(--color-text-tertiary);
  background: var(--color-bg-sunken);
}

.leave-dialog {
  width: min(42rem, calc(100vw - var(--space-6)));
  max-height: calc(100dvh - var(--space-6));
  padding: 0;
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-3);
}

/* 纵向审批进度与申请信息共用弹窗宽度规则。 */
.leave-dialog--flow {
  width: min(44rem, calc(100vw - var(--space-6)));
}

.detail-facts {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-3);
  margin: 0;
}

.detail-facts > div {
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.detail-facts dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.detail-facts dd {
  margin: var(--space-1) 0 0;
  font-weight: var(--font-weight-medium);
}

.detail-reason {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.detail-reason__label {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
}

.detail-reason__text {
  margin: 0;
  padding: var(--space-3);
  color: var(--color-text-primary);
  line-height: var(--line-height-relaxed);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
  overflow-wrap: anywhere;
}

.flow-note {
  display: flex;
  align-items: flex-start;
  gap: var(--space-2);
  margin: 0;
  padding: var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
  background: var(--color-info-weak);
  border-radius: var(--radius-s);
}

.flow-note__link {
  color: var(--color-brand);
  font-weight: var(--font-weight-medium);
}

.flow-note__link:hover {
  text-decoration: underline;
}

.leave-dialog::backdrop {
  background: var(--color-bg-overlay);
}

.leave-dialog__shell {
  display: flex;
  flex-direction: column;
  max-height: inherit;
}

.leave-dialog header,
.leave-dialog footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-4) var(--space-5);
  border-bottom: 1px solid var(--color-border-subtle);
}

.leave-dialog header h2,
.leave-dialog header p {
  margin: 0;
}

.leave-dialog header p {
  margin-top: var(--space-1);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.leave-dialog header > button {
  color: var(--color-text-secondary);
  background: transparent;
  border: 0;
  font-size: var(--font-size-2xl);
}

.leave-dialog__body {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  overflow-y: auto;
  padding: var(--space-5);
}

.leave-dialog footer {
  justify-content: flex-end;
  border-top: 1px solid var(--color-border-subtle);
  border-bottom: 0;
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-4);
}

.field {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  min-width: 0;
}

.field__label {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
}

.field__required {
  margin-left: var(--space-1);
  color: var(--color-danger-text);
}

.field__input {
  width: 100%;
  min-height: 40px;
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
  transition: border-color var(--duration-instant) var(--curve-standard);
}

.field__input:disabled {
  color: var(--color-text-disabled);
  background: var(--color-bg-sunken);
  cursor: not-allowed;
}

.field__input:focus-visible {
  border-color: var(--color-border-focus);
}

.field__textarea {
  width: 100%;
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-primary);
  font-family: inherit;
  font-size: var(--font-size-m);
  line-height: var(--line-height-normal);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
  resize: vertical;
  transition: border-color var(--duration-instant) var(--curve-standard);
}

.field__textarea:focus-visible {
  border-color: var(--color-border-focus);
}

.field__error {
  color: var(--color-danger-text);
  font-size: var(--font-size-s);
}

.field__hint {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.days-preview {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  grid-column: 1 / -1;
  margin: 0;
  padding: var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.form-error {
  margin: 0;
  padding: var(--space-3);
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
  border-radius: var(--radius-s);
}

@media (max-width: 767px) {
  .form-grid {
    grid-template-columns: 1fr;
  }
}
</style>
