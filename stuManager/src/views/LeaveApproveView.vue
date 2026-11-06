<script setup lang="ts">
/**
 * 请假审批（/approve）—— M4 审批端（层级可配置）。
 *
 * 【层级可配带来什么变化】
 *   ① 页签按"配置的审批层级"动态生成（第1级 辅导员 / 第2级 学工书记 / …），不再是写死的一级/二级；
 *   ② 「待办」页签 = 只看**该我批的**（后端按我的角色 ∩ 各级配置角色算，院长/管理员兜底）；
 *   ③ 每行是否可批由后端算好（vo.canApprove）——前端不重复实现角色判断，避免两处口径不一致。
 *
 * 【深链】顶栏「我的待办」跳 /approve?todo=pending；也支持 ?level=2、?status=3|4|7。
 *
 * 【按钮显隐只是体验层】真正的授权由后端"状态机 + 级别角色闸 + 数据范围"三重校验兜底。
 */
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppInput from '@/components/AppInput.vue'
import LeaveHeader from '@/components/leave/LeaveHeader.vue'
import '@/styles/leave-workflow.css'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { fetchClassOptions, fetchCollegeOptions, type ClassOption, type CollegeOption } from '@/api/endpoints/edu'
import {
  LEAVE_STATUS,
  approveLeave,
  fetchFlowLevels,
  fetchLeaveApproveRecords,
  fetchLeaveApproves,
  leaveErrorMessage,
  type LeaveApplyVO,
  type LeaveApproveVO,
  type LeaveFlowLevelVO,
} from '@/api/endpoints/leave'
import { useAsync } from '@/composables/useAsync'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { formatDateTime } from '@/utils/format'
import LeaveFlowChart from './leave/LeaveFlowChart.vue'

const userStore = useUserStore()
const toast = useToast()
const route = useRoute()
const router = useRouter()

// ---------------------------------------------------------------------------
// 页签：待办 / 配置的每一级 / 已批准 / 已驳回 / 已撤销 / 全部
// ---------------------------------------------------------------------------
type TabKey = string   // 'todo' | 'level-N' | '3' | '4' | '7' | 'all'

const flowLevels = ref<LeaveFlowLevelVO[]>([])

const tabs = computed(() => [
  { key: 'todo', label: '待办' },
  ...flowLevels.value.map((level) => ({ key: `level-${level.levelNo}`, label: level.levelText })),
  { key: String(LEAVE_STATUS.APPROVED), label: '已批准' },
  { key: String(LEAVE_STATUS.REJECTED), label: '已驳回' },
  { key: String(LEAVE_STATUS.CANCELED), label: '已撤销' },
  { key: 'all', label: '全部' },
])

function initialTab(): TabKey {
  if (route.query.todo === 'pending') return 'todo'
  const level = typeof route.query.level === 'string' ? route.query.level : ''
  if (level) return `level-${level}`
  const status = typeof route.query.status === 'string' ? route.query.status : ''
  if (status === String(LEAVE_STATUS.APPROVED)) return String(LEAVE_STATUS.APPROVED)
  if (status === String(LEAVE_STATUS.REJECTED)) return String(LEAVE_STATUS.REJECTED)
  if (status === String(LEAVE_STATUS.CANCELED)) return String(LEAVE_STATUS.CANCELED)
  return 'all'
}

const activeTab = ref<TabKey>(initialTab())

/** 页签 → 查询参数（前端只传可见字段；级别集合由后端按角色翻译） */
function currentQuery(): {
  status?: number
  level?: number
  mine?: boolean
  keyword?: string
  filterCollegeId?: number
  filterClassId?: number
  pageNum?: number
  pageSize?: number
} {
  const base = {
    ...filterParams(),
    pageNum: pageNum.value,
    pageSize: pageSize.value,
  }
  if (activeTab.value === 'todo') {
    return { ...base, mine: true, status: LEAVE_STATUS.PENDING }
  }
  if (activeTab.value.startsWith('level-')) {
    return { ...base, status: LEAVE_STATUS.PENDING, level: Number(activeTab.value.slice('level-'.length)) }
  }
  if (activeTab.value === 'all') return base
  return { ...base, status: Number(activeTab.value) }
}

// ---------------------------------------------------------------------------
// 筛选条件
// ---------------------------------------------------------------------------
const keyword = ref('')
const collegeId = ref('')
const classId = ref('')
const colleges = ref<CollegeOption[]>([])
const classes = ref<ClassOption[]>([])
const pageNum = ref(1)
const pageSize = ref(10)

function filterParams(): { keyword?: string; filterCollegeId?: number; filterClassId?: number } {
  return {
    keyword: keyword.value.trim() || undefined,
    filterCollegeId: collegeId.value ? Number(collegeId.value) : undefined,
    filterClassId: classId.value ? Number(classId.value) : undefined,
  }
}

// ---------------------------------------------------------------------------
// 列表（useAsync 自带反向打断：切页签/翻页/离开页面都会 abort 上一次请求）
// ---------------------------------------------------------------------------
const list = useAsync((signal) => fetchLeaveApproves(currentQuery(), { signal }))

const rows = computed<LeaveApplyVO[]>(() => list.data.value?.records ?? [])
const total = computed(() => list.data.value?.total ?? 0)
const refreshing = computed(() => list.loading.value && list.settled.value)

const reload = (): Promise<void> => list.run()

async function reloadAll(): Promise<void> {
  await Promise.all([reload(), loadFlowLevels()])
}

async function loadFlowLevels(): Promise<void> {
  try {
    flowLevels.value = await fetchFlowLevels()
  } catch {
    flowLevels.value = []
  }
}

function selectTab(key: TabKey): void {
  if (activeTab.value === key) return
  activeTab.value = key
  pageNum.value = 1
  // 入口状态写回地址栏：刷新/复制链接后仍落在同一视图
  void router.replace({
    query:
      key === 'todo'
        ? { todo: 'pending' }
        : key === 'all'
          ? {}
          : key.startsWith('level-')
            ? { level: key.slice('level-'.length) }
            : { status: key },
  })
  void reload()
}

function search(): void {
  pageNum.value = 1
  void reload()
}

function resetFilters(): void {
  keyword.value = ''
  collegeId.value = ''
  classId.value = ''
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

// ---------------------------------------------------------------------------
// 数据范围提示与按钮可用性（后者由后端算好：row.canApprove）
// ---------------------------------------------------------------------------
const scopeHint = computed(() => {
  if (userStore.hasRole('admin')) return '数据范围：全校（管理员）'
  if (userStore.hasRole('dean') || userStore.hasRole('secretary')) return '数据范围：本院'
  if (userStore.hasRole('counselor')) return '数据范围：本人所带班级'
  return '当前账号没有可审批的数据范围，列表可能为空'
})

const canApprove = (row: LeaveApplyVO): boolean => row.canApprove === true

/** 非本级时的提示：直接说这单现在停在哪一级 */
function levelHint(row: LeaveApplyVO): string {
  if (row.status !== LEAVE_STATUS.PENDING) return '已结束'
  return row.currentLevelText ? `当前在「${row.currentLevelText}」` : '当前不在你的审批级别'
}

function statusTone(status: number): string {
  if (status === LEAVE_STATUS.APPROVED) return 'status--ok'
  if (status === LEAVE_STATUS.REJECTED) return 'status--danger'
  if (status === LEAVE_STATUS.PENDING) return 'status--pending'
  return 'status--off'
}

// ---------------------------------------------------------------------------
// 流程图弹窗（点整行记录打开）：只放流程图
// ---------------------------------------------------------------------------
const flowDialog = ref<HTMLDialogElement | null>(null)
const flowRow = ref<LeaveApplyVO | null>(null)

async function openFlow(row: LeaveApplyVO): Promise<void> {
  flowRow.value = row
  records.value = []
  recordsError.value = null
  flowDialog.value?.showModal()
  await loadRecords(row.id)
}

function closeFlow(): void {
  flowDialog.value?.close()
}

/** 从流程图直接转到详情弹窗（弹窗互斥：先关流程图再开详情） */
function switchToDetail(): void {
  const row = flowRow.value
  if (!row) return
  closeFlow()
  void openDetail(row)
}

// ---------------------------------------------------------------------------
// 详情 + 审批
// ---------------------------------------------------------------------------
const dialog = ref<HTMLDialogElement | null>(null)
const current = ref<LeaveApplyVO | null>(null)
const records = ref<LeaveApproveVO[]>([])
const recordsLoading = ref(false)
const recordsError = ref<Error | null>(null)
const decision = ref<'1' | '0'>('1')
const opinion = ref('')
const formError = ref('')
const { pending: approving, guard: guardApprove } = useSubmitGuard()

async function loadRecords(applyId: number): Promise<void> {
  recordsLoading.value = true
  recordsError.value = null
  try {
    records.value = await fetchLeaveApproveRecords(applyId)
  } catch (caught) {
    records.value = []
    recordsError.value = caught instanceof Error ? caught : new Error('审批记录加载失败')
  } finally {
    recordsLoading.value = false
  }
}

async function openDetail(row: LeaveApplyVO): Promise<void> {
  current.value = row
  decision.value = '1'
  opinion.value = ''
  formError.value = ''
  records.value = []
  dialog.value?.showModal()
  await loadRecords(row.id)
}

function closeDetail(): void {
  dialog.value?.close()
}

async function submitDecision(): Promise<void> {
  const row = current.value
  if (!row) return
  if (decision.value === '0' && !opinion.value.trim()) {
    formError.value = '驳回时请填写审批意见，学生会在站内消息里看到该意见'
    return
  }
  await guardApprove(async () => {
    formError.value = ''
    try {
      await approveLeave(row.id, {
        result: decision.value === '1' ? 1 : 0,
        opinion: opinion.value.trim() || undefined,
      })
      toast.success(decision.value === '1' ? '已同意该请假申请' : '已驳回该请假申请')
      closeDetail()
      await reload()
    } catch (caught) {
      formError.value = leaveErrorMessage(caught, '审批失败，请刷新后重试')
    }
  })
}

onMounted(async () => {
  const [, collegeOptions, classOptions] = await Promise.allSettled([
    reloadAll(),
    fetchCollegeOptions(),
    fetchClassOptions(),
  ])
  if (collegeOptions.status === 'fulfilled') colleges.value = collegeOptions.value
  if (classOptions.status === 'fulfilled') classes.value = classOptions.value
})
</script>

<template>
  <div class="approve-page leave-workflow">
    <LeaveHeader current="approve" :count="total" :loading="list.loading.value" :count-label="activeTab === 'todo' ? '条待我处理' : '条当前筛选记录'"
      title="请假审批"
      description="按级别处理学生的请假申请；每一级由管理员在「请假流程配置」里指定审批身份与天数上限。"
    >
      <template #actions>
        <AppButton variant="ghost" icon-only aria-label="刷新审批列表" icon="refresh" :loading="refreshing" @click="reloadAll" />
      </template>
    </LeaveHeader>
    <aside class="leave-workflow__note"><strong>审批权限</strong><span>待办只展示当前轮到你的申请；审批级别由流程配置决定，能否审批以服务端返回的按钮权限为准。</span></aside>

    <AppCard class="filters" compact>
      <form class="filters__grid" @submit.prevent="search">
        <AppInput
          v-model="keyword"
          label="学生姓名"
          label-hidden
          name="keyword"
          type="search"
          icon="search"
          placeholder="按学生姓名模糊查询"
        />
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
              {{ item.className }}<template v-if="item.collegeName">（{{ item.collegeName }}）</template>
            </option>
          </select>
        </div>
        <div class="filters__actions">
          <AppButton type="submit" variant="primary">查询</AppButton>
          <AppButton @click="resetFilters">重置</AppButton>
        </div>
      </form>
      <p class="scope-note">
        <AppIcon name="info" :size="16" />
        <span>{{ scopeHint }}；上方学院/班级下拉是在权限范围内的进一步筛选。</span>
      </p>
    </AppCard>

    <nav class="tabs" aria-label="请假审批视图">
      <button
        v-for="tab in tabs"
        :key="tab.key"
        type="button"
        class="tabs__item"
        :class="{ 'is-active': activeTab === tab.key }"
        :aria-current="activeTab === tab.key ? 'true' : undefined"
        @click="selectTab(tab.key)"
      >
        {{ tab.label }}
      </button>
    </nav>

    <AppCard class="approve-list" divided>
      <template #title>{{ tabs.find((tab) => tab.key === activeTab)?.label ?? '请假申请' }}</template>
      <template #description>
        <span v-if="list.loading.value && !list.settled.value">正在加载…</span>
        <span v-else-if="refreshing">正在更新数据…</span>
        <span v-else-if="activeTab === 'todo'">
          共 {{ total }} 条待我处理（当前级别由我负责的申请）
        </span>
        <span v-else>共 {{ total }} 条</span>
      </template>

      <p v-if="activeTab === 'todo'" class="scope-note scope-note--inline">
        <AppIcon name="info" :size="16" />
        <span>
          「待办」= 状态为审批中、且**当前级别配置了我的角色**的申请（院长/管理员为兜底，可批任意级别）。
          其它级别正在处理的单不会出现在这里，可点对应级别页签查看。
        </span>
      </p>

      <AppSkeleton v-if="list.loading.value && !list.settled.value" :lines="5" height="3rem" />
      <AppErrorState
        v-else-if="list.error.value"
        :error="list.error.value"
        title="审批列表加载失败"
        @retry="reload"
      />
      <AppEmptyState
        v-else-if="!rows.length"
        compact
        icon="approve"
        :title="activeTab === 'todo' ? '没有待你处理的申请' : '没有匹配的请假申请'"
        description="可以切换上方页签，或调整学院、班级与姓名筛选。"
      />
      <div v-else class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>学生</th>
              <th>类型</th>
              <th>起止时间</th>
              <th>天数</th>
              <th>事由</th>
              <th>当前环节</th>
              <th>申请时间</th>
              <th class="table__col-actions">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="row in rows"
              :key="row.id"
              class="action-row"
              title="点击查看审批流程图"
              @click="openFlow(row)"
            >
              <td>
                <strong>{{ row.studentName ?? '—' }}</strong>
                <small>{{ row.className ?? '未分班' }}</small>
              </td>
              <td>{{ row.leaveTypeText ?? '—' }}</td>
              <td>
                <span>{{ formatDateTime(row.startTime) }}</span>
                <small>至 {{ formatDateTime(row.endTime) }}</small>
              </td>
              <td>{{ row.days }} 天</td>
              <td><span class="cell-clip" :title="row.reason">{{ row.reason }}</span></td>
              <td>
                <span class="status" :class="statusTone(row.status)">{{ row.statusText }}</span>
              </td>
              <td>{{ formatDateTime(row.createTime) }}</td>
              <td>
                <div class="row-actions">
                  <AppButton
                    v-if="canApprove(row)"
                    size="s"
                    variant="primary"
                    @click.stop="openDetail(row)"
                  >
                    审批
                  </AppButton>
                  <span v-else class="table__hint" :title="levelHint(row)">非本级</span>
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

    <!-- 点整行记录打开：只有流程图（详情与审批在操作列按钮里） -->
    <dialog ref="flowDialog" class="approve-dialog approve-dialog--flow" @close="flowRow = null">
      <div v-if="flowRow" class="approve-dialog__shell">
        <header>
          <div>
            <h2>审批流程图</h2>
            <p>
              {{ flowRow.studentName ?? '—' }} · {{ flowRow.className ?? '未分班' }} ·
              {{ flowRow.leaveTypeText ?? '请假' }} {{ flowRow.days }} 天
            </p>
          </div>
          <button type="button" aria-label="关闭" @click="closeFlow">×</button>
        </header>
        <div class="approve-dialog__body">
          <AppSkeleton v-if="recordsLoading" :lines="3" height="3rem" />
          <LeaveFlowChart v-else :row="flowRow" :records="records" />
        </div>
        <footer>
          <AppButton @click="closeFlow">关闭</AppButton>
          <AppButton variant="primary" @click="switchToDetail">查看详情</AppButton>
        </footer>
      </div>
    </dialog>

    <dialog ref="dialog" class="approve-dialog" @close="current = null">
      <div v-if="current" class="approve-dialog__shell">
        <header>
          <div>
            <h2>请假详情与审批</h2>
            <p>{{ current.studentName ?? '—' }} · {{ current.className ?? '未分班' }}</p>
          </div>
          <button type="button" aria-label="关闭" @click="closeDetail">×</button>
        </header>

        <div class="approve-dialog__body">
          <dl class="detail-grid">
            <div>
              <dt>请假类型</dt>
              <dd>{{ current.leaveTypeText ?? '—' }}</dd>
            </div>
            <div>
              <dt>请假天数</dt>
              <dd>{{ current.days }} 天</dd>
            </div>
            <div>
              <dt>开始时间</dt>
              <dd>{{ formatDateTime(current.startTime) }}</dd>
            </div>
            <div>
              <dt>结束时间</dt>
              <dd>{{ formatDateTime(current.endTime) }}</dd>
            </div>
            <div>
              <dt>当前状态</dt>
              <dd><span class="status" :class="statusTone(current.status)">{{ current.statusText }}</span></dd>
            </div>
            <div>
              <dt>申请时间</dt>
              <dd>{{ formatDateTime(current.createTime) }}</dd>
            </div>
          </dl>

          <section class="detail-reason">
            <h3>请假事由</h3>
            <p>{{ current.reason }}</p>
          </section>

          <section class="timeline" aria-labelledby="timeline-heading">
            <h3 id="timeline-heading">审批记录</h3>
            <AppSkeleton v-if="recordsLoading" :lines="2" height="2rem" />
            <AppErrorState
              v-else-if="recordsError"
              :error="recordsError"
              title="审批记录加载失败"
              compact
              @retry="loadRecords(current.id)"
            />
            <p v-else-if="!records.length" class="timeline__empty">尚无审批记录，提交后等待审批。</p>
            <ol v-else class="timeline__list">
              <li v-for="record in records" :key="record.id" class="timeline__item">
                <span class="timeline__dot" aria-hidden="true" />
                <div>
                  <p class="timeline__head">
                    <strong>{{ record.approveLevelText ?? '审批' }}</strong>
                    <span class="status" :class="record.result === 1 ? 'status--ok' : 'status--danger'">
                      {{ record.resultText ?? '—' }}
                    </span>
                  </p>
                  <p class="timeline__meta">
                    {{ record.approverName ?? '审批人已删除' }} · {{ formatDateTime(record.approveTime) }}
                  </p>
                  <p v-if="record.opinion" class="timeline__opinion">意见：{{ record.opinion }}</p>
                </div>
              </li>
            </ol>
          </section>

          <section v-if="canApprove(current)" class="decision">
            <p v-if="formError" class="form-error" role="alert">{{ formError }}</p>
            <fieldset class="decision__group">
              <legend class="field__label">审批结论</legend>
              <label class="decision__option">
                <input v-model="decision" type="radio" name="decision" value="1">
                <span>同意</span>
              </label>
              <label class="decision__option">
                <input v-model="decision" type="radio" name="decision" value="0">
                <span>驳回</span>
              </label>
            </fieldset>
            <div class="field">
              <label class="field__label" for="approve-opinion">审批意见</label>
              <textarea
                id="approve-opinion"
                v-model="opinion"
                name="opinion"
                class="field__textarea"
                rows="3"
                maxlength="500"
                placeholder="驳回时必填；同意时可留空"
              />
              <span class="field__hint">{{ opinion.length }} / 500 字</span>
            </div>
            <p class="decision__hint">
              同意后：若请假天数超过**本级**的天数上限，会自动进入下一级审批；未超过则本级即为最终批准。
              具体每一级的天数上限见「请假流程配置」。
            </p>
          </section>
        </div>

        <footer>
          <AppButton @click="closeDetail">关闭</AppButton>
          <AppButton
            v-if="canApprove(current)"
            variant="primary"
            :loading="approving"
            @click="submitDecision"
          >
            提交审批
          </AppButton>
        </footer>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.approve-page {
  max-width: 1500px;
}

.filters {
  margin-bottom: var(--space-4);
}

.filters__grid {
  display: grid;
  grid-template-columns: minmax(14rem, 2fr) repeat(2, minmax(10rem, 1fr)) auto;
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

.tabs {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  margin-bottom: var(--space-4);
}

.tabs__item {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  min-height: 36px;
  padding: var(--space-1) var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-pill);
  transition:
    background-color var(--duration-instant) var(--curve-standard),
    color var(--duration-instant) var(--curve-standard);
}

.tabs__item.is-active {
  color: var(--color-brand);
  font-weight: var(--font-weight-semibold);
  background: var(--color-bg-selected);
  border-color: var(--color-brand);
}

@media (hover: hover) {
  .tabs__item:hover:not(.is-active) {
    background: var(--color-bg-hover);
  }
}

.table-wrap {
  overflow-x: auto;
}

table {
  width: 100%;
  min-width: 50rem;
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
td small,
td span {
  display: block;
}

td small {
  margin-top: var(--space-1);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

/* 事由可能很长：CSS 省略号限宽（完整内容在 title 里），避免表格被撑出横向滚动 */
.cell-clip {
  max-width: 10rem;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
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
  font-size: var(--font-size-s);
  align-self: center;
}

/* 整行点击 = 打开"审批流程图"弹窗；键盘/读屏用户走操作列的「查看详情」按钮 */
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

.approve-dialog {
  width: min(46rem, calc(100vw - var(--space-6)));
  max-height: calc(100dvh - var(--space-6));
  padding: 0;
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-3);
}

/* 流程图弹窗比详情略宽：流程图横向铺开更易读 */
.approve-dialog--flow {
  width: min(64rem, calc(100vw - var(--space-6)));
}

.approve-dialog::backdrop {
  background: var(--color-bg-overlay);
}

.approve-dialog__shell {
  display: flex;
  flex-direction: column;
  max-height: inherit;
}

.approve-dialog header,
.approve-dialog footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-4) var(--space-5);
  border-bottom: 1px solid var(--color-border-subtle);
}

.approve-dialog header h2,
.approve-dialog header p {
  margin: 0;
}

.approve-dialog header p {
  margin-top: var(--space-1);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.approve-dialog header > button {
  color: var(--color-text-secondary);
  background: transparent;
  border: 0;
  font-size: var(--font-size-2xl);
}

.approve-dialog__body {
  display: flex;
  flex-direction: column;
  gap: var(--space-5);
  overflow-y: auto;
  padding: var(--space-5);
}

.approve-dialog footer {
  justify-content: flex-end;
  border-top: 1px solid var(--color-border-subtle);
  border-bottom: 0;
}

.detail-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--space-3);
  margin: 0;
}

.detail-grid > div {
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.detail-grid dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.detail-grid dd {
  margin: var(--space-1) 0 0;
  font-weight: var(--font-weight-medium);
  overflow-wrap: anywhere;
}

.detail-reason h3,
.timeline h3 {
  margin: 0 0 var(--space-2);
  font-size: var(--font-size-m);
}

.detail-reason p {
  margin: 0;
  padding: var(--space-3);
  color: var(--color-text-primary);
  line-height: var(--line-height-relaxed);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
  overflow-wrap: anywhere;
}

.timeline__empty {
  margin: 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.timeline__list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin: 0;
  padding: 0;
  list-style: none;
}

.timeline__item {
  display: flex;
  gap: var(--space-3);
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.timeline__dot {
  width: 8px;
  height: 8px;
  flex: none;
  margin-top: var(--space-2);
  background: var(--color-brand);
  border-radius: var(--radius-pill);
}

.timeline__head {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin: 0;
}

.timeline__meta,
.timeline__opinion {
  margin: var(--space-1) 0 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  overflow-wrap: anywhere;
}

.timeline__opinion {
  color: var(--color-text-primary);
}

.decision {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  padding: var(--space-4);
  background: var(--color-brand-weak);
  border-radius: var(--radius-m);
}

.decision__group {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  margin: 0;
  padding: 0;
  border: 0;
}

.decision__option {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  font-size: var(--font-size-m);
}

.decision__hint {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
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

.field__hint {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.form-error {
  margin: 0;
  padding: var(--space-3);
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
  border-radius: var(--radius-s);
}

@media (max-width: 1100px) {
  .filters__grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .detail-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .filters__grid,
  .detail-grid {
    grid-template-columns: 1fr;
  }

  .filters__actions {
    flex-wrap: wrap;
  }
}
</style>
