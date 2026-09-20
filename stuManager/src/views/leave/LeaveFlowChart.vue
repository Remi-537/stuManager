<script setup lang="ts">
/**
 * 请假审批流程图（点某条请假记录时展示"流程走到哪一步"）—— 第 57 课：按配置渲染 N 级。
 *
 * 【节点状态怎么来的 —— 全部可解释，不猜】
 *   ① 请假状态（LeaveStatus）：1 审批中 / 3 已批准 / 4 已驳回 / 7 已撤销；
 *   ② currentLevel：这单当前停在第几级（状态只管结论，级别管走到第几步）；
 *   ③ 层级配置（GET /leave/flow/levels）：级别数、每级的角色与天数上限 —— 节点标题与升级条件都来自它；
 *   ④ 审批留痕（仅审批端可读，需 leave:approve）：用于标注是哪一级驳回、由谁在何时处理；
 *   ⑤ 有权限审批人（GET /leave/apply/{id}/approvers，登录即可读）：节点下显示"该谁批"（含兜底角色）。
 *
 * 缺哪一层信息就如实降级：拿不到留痕就标「无记录」，拿不到配置就只画状态节点，绝不编造。
 *
 * 【与后端状态机的一致性】状态机只管结论：审批中 → {已批准, 已驳回, 已撤销}；
 * 升级到下一级**不是状态转移**，只是 currentLevel + 1（后端用 (状态,级别) 双重 CAS 防并发）。
 */
import { computed, onMounted, ref, watch } from 'vue'

import AppIcon from '@/components/AppIcon.vue'
import {
  LEAVE_STATUS,
  fetchFlowLevels,
  fetchLeaveApprovers,
  type LeaveApplyVO,
  type LeaveApproverVO,
  type LeaveApproveVO,
  type LeaveFlowLevelVO,
} from '@/api/endpoints/leave'
import type { IconName } from '@/components/icons'
import { formatDateTime } from '@/utils/format'

type StepState = 'done' | 'current' | 'todo' | 'bypass' | 'unknown' | 'stopped'

interface FlowStep {
  key: string
  label: string
  /** 责任方（自动 / 学生 / 各级角色） */
  owner: string
  kind: 'start' | 'task' | 'decision' | 'end'
  state: StepState
  /** 依据说明（时间、天数与上限的比较、留痕人） */
  meta?: string | null
  icon: IconName
  /** 该环节"有权限审批的人"（回答"该谁批"，不是"谁批过"） */
  approvers?: LeaveApproverVO[]
}

const props = withDefaults(
  defineProps<{
    row: LeaveApplyVO
    /** 审批留痕；学生端拿不到（需 leave:approve），传 undefined 即降级为「无记录」 */
    records?: LeaveApproveVO[] | null
  }>(),
  { records: null },
)

// ---------------------------------------------------------------------------
// 数据：层级配置 + 有权限审批人（拿不到就降级，不影响按状态渲染）
// ---------------------------------------------------------------------------
const levels = ref<LeaveFlowLevelVO[]>([])
const approvers = ref<LeaveApproverVO[]>([])

async function loadFlowConfig(): Promise<void> {
  try {
    levels.value = await fetchFlowLevels()
  } catch {
    levels.value = []
  }
}

async function loadApprovers(): Promise<void> {
  try {
    approvers.value = await fetchLeaveApprovers(props.row.id)
  } catch {
    approvers.value = []
  }
}

onMounted(() => {
  void loadFlowConfig()
  void loadApprovers()
})

// 弹窗复用同一个组件实例时（切换记录）也要重新取名单
watch(() => props.row.id, () => void loadApprovers(), { immediate: true })

const days = computed(() => Number(props.row.days ?? 0))
const currentLevel = computed(() => props.row.currentLevel ?? 1)
const status = computed(() => props.row.status)
const hasRecords = computed(() => Array.isArray(props.records))

const approversOf = (levelNo: number): LeaveApproverVO[] =>
  approvers.value.filter((item) => item.level === levelNo)

function recordOf(levelNo: number): LeaveApproveVO | null {
  return props.records?.find((item) => item.approveLevel === levelNo) ?? null
}

function recordMeta(record: LeaveApproveVO | null): string | null {
  if (!record) return null
  const who = record.approverName ?? `用户 #${record.approverId ?? '—'}`
  const when = record.approveTime ? formatDateTime(record.approveTime) : ''
  return when ? `${who} · ${when}` : who
}

// ---------------------------------------------------------------------------
// 单个审批节点的状态与依据
// ---------------------------------------------------------------------------
function levelState(levelNo: number): StepState {
  const record = recordOf(levelNo)
  const isCurrent = status.value === LEAVE_STATUS.PENDING && levelNo === currentLevel.value
  const passed = levelNo < currentLevel.value || status.value === LEAVE_STATUS.APPROVED

  if (record) return record.result === 1 ? 'done' : 'stopped'
  if (isCurrent) return 'current'
  if (status.value === LEAVE_STATUS.PENDING) return passed ? 'done' : 'todo'
  if (status.value === LEAVE_STATUS.APPROVED) return passed ? 'done' : 'bypass'
  // 驳回 / 撤销：停在哪一级无法从状态判断（学生端没有留痕）→ 有留痕则已在上面的 record 分支处理
  if (levelNo === currentLevel.value) return hasRecords.value ? 'bypass' : 'unknown'
  return levelNo < currentLevel.value ? 'done' : 'bypass'
}

function levelMeta(level: LeaveFlowLevelVO): string | null {
  const record = recordOf(level.levelNo)
  if (record) {
    const base = recordMeta(record)
    return record.result === 0 ? `驳回：${base ?? '—'}` : `同意：${base ?? '—'}`
  }
  const limit = level.maxDays === null ? '不设上限' : `本级负责 ≤${level.maxDays} 天`
  if (level.levelNo === currentLevel.value && status.value === LEAVE_STATUS.PENDING) {
    if (level.maxDays === null) return `${limit}；同意后即为最终批准`
    const over = days.value > Number(level.maxDays)
    return over
      ? `${limit}；请假 ${days.value} 天已超过上限，同意后进入下一级`
      : `${limit}；请假 ${days.value} 天未超上限，同意后即为最终批准`
  }
  return limit
}

// ---------------------------------------------------------------------------
// 主链路：开始 → 提交 → 第1级 → … → 第N级 → 已批准
// ---------------------------------------------------------------------------
const steps = computed<FlowStep[]>(() => {
  const start: FlowStep = {
    key: 'start',
    label: '开始',
    owner: '系统',
    kind: 'start',
    state: 'done',
    icon: 'start',
  }

  const apply: FlowStep = {
    key: 'apply',
    label: '提交请假申请',
    owner: '学生',
    kind: 'task',
    state: status.value === LEAVE_STATUS.DRAFT ? 'current' : 'done',
    meta: props.row.createTime ? formatDateTime(props.row.createTime) : null,
    icon: 'leave',
  }

  // 层级配置拉取失败时的降级节点：只表达"当前停在第几级"，不编造角色
  const fallbackLevel: FlowStep = {
    key: 'level-unknown',
    label: props.row.currentLevelText ?? '审批中',
    owner: '审批',
    kind: 'task',
    state: status.value === LEAVE_STATUS.PENDING ? 'current' : status.value === LEAVE_STATUS.APPROVED ? 'done' : 'unknown',
    meta: '流程配置读取失败，仅按单据状态展示',
    icon: 'approve',
  }

  const levelNodes: FlowStep[] = levels.value.map((level) => ({
    key: `level-${level.levelNo}`,
    label: level.levelText,
    owner: level.roleText || '审批',
    kind: 'task',
    state: levelState(level.levelNo),
    meta: levelMeta(level),
    icon: 'approve',
    approvers: approversOf(level.levelNo),
  }))

  const approved: FlowStep = {
    key: 'approved',
    label: '已批准',
    owner: '终态',
    kind: 'end',
    state:
      status.value === LEAVE_STATUS.APPROVED
        ? 'done'
        : status.value === LEAVE_STATUS.REJECTED || status.value === LEAVE_STATUS.CANCELED
          ? 'bypass'
          : 'todo',
    meta: status.value === LEAVE_STATUS.APPROVED ? '流程结束' : null,
    icon: 'check',
  }

  return [start, apply, ...(levelNodes.length ? levelNodes : [fallbackLevel]), approved]
})

/** 终止结果节点：只有实际发生的那一个才点亮 */
const outcome = computed(() => {
  if (props.row.status === LEAVE_STATUS.REJECTED) return 'rejected'
  if (props.row.status === LEAVE_STATUS.CANCELED) return 'canceled'
  return null
})

const banner = computed(() => {
  const levelText = props.row.currentLevelText ?? `第${currentLevel.value}级`
  switch (props.row.status) {
    case LEAVE_STATUS.PENDING:
      return { tone: 'running', text: `实例处理中 · 当前在「${levelText}」` }
    case LEAVE_STATUS.APPROVED:
      return { tone: 'done', text: '实例已结束 · 已批准' }
    case LEAVE_STATUS.REJECTED:
      return { tone: 'stopped', text: '实例已结束 · 已驳回' }
    case LEAVE_STATUS.CANCELED:
      return { tone: 'stopped', text: '实例已结束 · 已撤销（学生撤回）' }
    default:
      return { tone: 'running', text: '实例处理中 · 草稿' }
  }
})

/** 连接线的状态跟着"右侧节点"走：目标节点已完成 ⇒ 线为实色 */
const linkState = (index: number): string => {
  const state = steps.value[index]?.state
  if (state === 'done' || state === 'current') return 'flow__link--active'
  if (state === 'stopped') return 'flow__link--stopped'
  return 'flow__link--idle'
}

const STEPS_LABEL: Record<StepState, string> = {
  done: '已完成',
  current: '当前',
  todo: '未开始',
  bypass: '未进入',
  unknown: '无记录',
  stopped: '已终止',
}

const stateText = (state: StepState): string => STEPS_LABEL[state]
</script>

<template>
  <section class="flow" aria-labelledby="flow-heading">
    <div class="flow__head">
      <h3 id="flow-heading">审批流程</h3>
      <p class="flow__banner" :class="`flow__banner--${banner.tone}`">
        <AppIcon
          :name="banner.tone === 'running' ? 'clock' : banner.tone === 'done' ? 'check' : 'warning'"
          :size="16"
        />
        <span>{{ banner.text }}</span>
      </p>
    </div>

    <div class="flow__track" tabindex="0" role="group" aria-label="审批流程节点，可横向滚动查看">
      <ol class="flow__chain">
        <li v-for="(step, index) in steps" :key="step.key" class="flow__item">
          <span v-if="index > 0" class="flow__link" :class="linkState(index)" aria-hidden="true" />
          <div
            class="flow__node"
            :class="[`flow__node--${step.state}`, `flow__node--${step.kind}`]"
            :aria-current="step.state === 'current' ? 'step' : undefined"
          >
            <span class="flow__icon">
              <AppIcon :name="step.state === 'done' && step.kind !== 'start' ? 'check' : step.icon" :size="16" />
            </span>
            <span class="flow__texts">
              <span class="flow__label">{{ step.label }}</span>
              <span class="flow__owner">{{ step.owner }}</span>
              <span v-if="step.meta" class="flow__meta">{{ step.meta }}</span>
              <span v-if="step.approvers" class="flow__approvers">
                <span class="flow__approvers-label">可审批人</span>
                <template v-if="step.approvers.length">
                  <span
                    v-for="person in step.approvers"
                    :key="person.userId"
                    class="flow__approver"
                    :title="`${person.roleText} · ${person.sourceText}`"
                  >
                    {{ person.realName ?? `用户 #${person.userId}` }}
                    <em v-if="person.fallback === 1">（兜底）</em>
                  </span>
                </template>
                <span v-else class="flow__approvers-none">
                  未配置可审批人，请在「请假流程配置」中设置
                </span>
              </span>
            </span>
            <span class="flow__state">{{ stateText(step.state) }}</span>
          </div>
        </li>
      </ol>
    </div>

    <div class="flow__outcomes">
      <p class="flow__outcomes-title">终止分支</p>
      <div class="flow__outcome-list">
        <span class="flow__outcome" :class="outcome === 'rejected' ? 'flow__outcome--active' : ''">
          <AppIcon name="close" :size="14" />
          已驳回（任一级驳回即为终态）
        </span>
        <span class="flow__outcome" :class="outcome === 'canceled' ? 'flow__outcome--active' : ''">
          <AppIcon name="close" :size="14" />
          已撤销（学生本人撤回，仅审批中可撤回）
        </span>
      </div>
    </div>

    <ul class="flow__legend">
      <li class="flow__legend-item flow__legend-item--done">已完成</li>
      <li class="flow__legend-item flow__legend-item--current">当前节点</li>
      <li class="flow__legend-item flow__legend-item--todo">未开始</li>
      <li class="flow__legend-item flow__legend-item--bypass">未进入</li>
      <li class="flow__legend-item flow__legend-item--unknown">无记录</li>
      <li class="flow__legend-item flow__legend-item--stopped">已终止</li>
    </ul>
  </section>
</template>

<style scoped>
.flow {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.flow__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  flex-wrap: wrap;
}

.flow__head h3 {
  margin: 0;
  font-size: var(--font-size-m);
}

.flow__banner {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  margin: 0;
  padding: var(--space-1) var(--space-3);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  border-radius: var(--radius-pill);
}

.flow__banner--running {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.flow__banner--done {
  color: var(--color-success-text);
  background: var(--color-success-weak);
}

.flow__banner--stopped {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

/* 横向滚动容器：窄屏不挤压节点文案，也不让页面横向溢出 */
.flow__track {
  overflow-x: auto;
  padding: var(--space-3) var(--space-2);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-m);
}

.flow__chain {
  display: flex;
  align-items: stretch;
  gap: 0;
  margin: 0;
  padding: 0;
  list-style: none;
  min-width: max-content;
}

.flow__item {
  display: flex;
  align-items: center;
}

.flow__link {
  width: 28px;
  height: 2px;
  flex: none;
}

.flow__link--active {
  background: var(--color-brand);
}

.flow__link--stopped {
  background: var(--color-danger);
}

.flow__link--idle {
  background: var(--color-border-control);
  background-image: linear-gradient(90deg, var(--color-border-control) 60%, transparent 0);
  background-size: 8px 2px;
}

.flow__node {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  grid-template-areas:
    'icon texts'
    'state state';
  gap: var(--space-1) var(--space-2);
  align-items: center;
  min-width: 9.5rem;
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-secondary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s);
}

.flow__icon {
  grid-area: icon;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  color: currentColor;
  background: var(--color-bg-sunken);
  border-radius: var(--radius-pill);
}

.flow__texts {
  grid-area: texts;
  min-width: 0;
}

.flow__label,
.flow__owner,
.flow__meta {
  display: block;
}

.flow__label {
  color: inherit;
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
}

.flow__owner {
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
}

.flow__meta {
  margin-top: 2px;
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
  overflow-wrap: anywhere;
}

/* 可审批人：回答"该谁批"（与"谁批过"的审批留痕分开呈现） */
.flow__approvers {
  display: block;
  margin-top: var(--space-1);
  padding-top: var(--space-1);
  font-size: var(--font-size-xs);
  border-top: 1px dashed var(--color-border-subtle);
}

.flow__approvers-label {
  display: block;
  color: var(--color-text-tertiary);
}

.flow__approver {
  display: block;
  color: var(--color-text-primary);
  font-weight: var(--font-weight-medium);
}

.flow__approver em {
  color: var(--color-text-tertiary);
  font-style: normal;
  font-weight: var(--font-weight-regular);
}

.flow__approvers-none {
  display: block;
  color: var(--color-warning-text);
}

.flow__state {
  grid-area: state;
  justify-self: start;
  padding: 1px var(--space-2);
  font-size: var(--font-size-xs);
  border-radius: var(--radius-pill);
  background: var(--color-bg-sunken);
}

/* ---- 节点状态（颜色 + 文案 + 图标三重信号，不靠颜色单独表达） ---- */
.flow__node--done {
  color: var(--color-success-text);
  border-color: var(--color-success-border);
  background: var(--color-success-weak);
}

.flow__node--done .flow__icon {
  color: var(--color-text-inverse);
  background: var(--color-success);
}

.flow__node--current {
  color: var(--color-brand);
  border-color: var(--color-brand);
  border-width: 2px;
  box-shadow: var(--elevation-1);
}

.flow__node--current .flow__icon {
  color: var(--color-text-inverse);
  background: var(--color-brand);
}

.flow__node--current .flow__label {
  font-weight: var(--font-weight-semibold);
}

.flow__node--todo {
  border-style: dashed;
}

.flow__node--bypass,
.flow__node--unknown {
  border-style: dashed;
  color: var(--color-text-tertiary);
}

.flow__node--stopped {
  color: var(--color-danger-text);
  border-color: var(--color-danger-border);
  background: var(--color-danger-weak);
}

.flow__node--stopped .flow__icon {
  color: var(--color-text-inverse);
  background: var(--color-danger);
}

/* 开始节点：中性底色；判断/分支形状由 icons.ts 的 start / branch 图标表达 */
.flow__node--start {
  border-color: var(--color-border-control);
}

.flow__node--start .flow__icon {
  color: var(--color-text-inverse);
  background: var(--color-text-tertiary);
}

.flow__node--end.flow__node--done {
  border-width: 2px;
}

.flow__outcomes {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.flow__outcomes-title {
  margin: 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.flow__outcome-list {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

.flow__outcome {
  display: inline-flex;
  align-items: center;
  gap: var(--space-1);
  padding: var(--space-1) var(--space-3);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  background: var(--color-bg-canvas);
  border: 1px dashed var(--color-border-control);
  border-radius: var(--radius-pill);
}

.flow__outcome--active {
  color: var(--color-danger-text);
  font-weight: var(--font-weight-medium);
  background: var(--color-danger-weak);
  border-style: solid;
  border-color: var(--color-danger-border);
}

.flow__legend {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.flow__legend-item {
  display: inline-flex;
  align-items: center;
  gap: var(--space-1);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.flow__legend-item::before {
  content: '';
  width: 10px;
  height: 10px;
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-xs);
}

.flow__legend-item--done::before {
  background: var(--color-success-weak);
  border-color: var(--color-success-border);
}

.flow__legend-item--current::before {
  background: var(--color-brand-weak);
  border-color: var(--color-brand);
}

.flow__legend-item--todo::before {
  border-style: dashed;
}

.flow__legend-item--bypass::before,
.flow__legend-item--unknown::before {
  background: var(--color-bg-sunken);
  border-style: dashed;
}

.flow__legend-item--stopped::before {
  background: var(--color-danger-weak);
  border-color: var(--color-danger-border);
}

/* 窄屏：主链路改为纵向，连线转竖，避免必须横向滚动才能看全 */
@media (max-width: 767px) {
  .flow__chain {
    flex-direction: column;
    align-items: stretch;
    min-width: 0;
  }

  .flow__item {
    flex-direction: column;
    align-items: flex-start;
  }

  .flow__link {
    width: 2px;
    height: 18px;
    margin-left: var(--space-5);
  }

  .flow__link--idle {
    background-image: linear-gradient(180deg, var(--color-border-control) 60%, transparent 0);
    background-size: 2px 8px;
  }

  .flow__node {
    width: 100%;
    min-width: 0;
  }
}
</style>
