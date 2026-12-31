<script setup lang="ts">
import { computed, onMounted, watch } from 'vue'

import AppIcon from '@/components/AppIcon.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import type { IconName } from '@/components/icons'
import {
  LEAVE_STATUS, fetchFlowLevels, fetchLeaveApprovers,
  type LeaveApplyVO, type LeaveApproveVO,
} from '@/api/endpoints/leave'
import { useAsync } from '@/composables/useAsync'
import { formatDateTime } from '@/utils/format'

type StepState = 'done' | 'current' | 'todo' | 'skipped' | 'unknown' | 'stopped'

const props = defineProps<{ row: LeaveApplyVO; records?: LeaveApproveVO[] | null }>()
const configuration = useAsync(signal => fetchFlowLevels({ signal }))
const approverList = useAsync(signal => fetchLeaveApprovers(props.row.id, { signal }))
const status = computed(() => props.row.status)
const currentLevel = computed(() => props.row.currentLevel ?? 1)
const terminal = computed(() => status.value === LEAVE_STATUS.APPROVED
  || status.value === LEAVE_STATUS.REJECTED || status.value === LEAVE_STATUS.CANCELED)
const recordMap = computed(() => new Map((props.records ?? [])
  .filter(record => record.approveLevel !== null)
  .map(record => [record.approveLevel, record])))
const configuredLevels = computed(() => new Map((configuration.data.value ?? []).map(level => [level.levelNo, level])))

const stepLabels: Record<StepState, string> = {
  done: '已完成',
  current: '当前',
  todo: '待处理',
  skipped: '未进入',
  unknown: '无审批留痕',
  stopped: '已驳回',
}

function stateFor(level: number, record: LeaveApproveVO | undefined): StepState {
  if (record?.result === 1) return 'done'
  if (record?.result === 0) return 'stopped'
  if (status.value === LEAVE_STATUS.DRAFT) return 'todo'
  if (level < currentLevel.value) return 'done'
  if (level > currentLevel.value) return terminal.value ? 'skipped' : 'todo'
  if (status.value === LEAVE_STATUS.PENDING) return 'current'
  if (status.value === LEAVE_STATUS.APPROVED) return 'done'
  return status.value === LEAVE_STATUS.REJECTED ? 'unknown' : 'skipped'
}

const steps = computed(() => {
  // 配置可能在历史申请完成后改动，保留单据和审批留痕中实际存在的级别。
  const numbers = new Set([...configuredLevels.value.keys(), currentLevel.value])
  for (const number of recordMap.value.keys()) if (number !== null) numbers.add(number)
  return [...numbers].sort((a, b) => a - b).map((number) => {
    const config = configuredLevels.value.get(number)
    const record = recordMap.value.get(number)
    const state = stateFor(number, record)
    const limit = config ? (config.maxDays === null ? '不限天数' : '≤ ' + config.maxDays + ' 天') : null
    const next = state === 'current' && config
      ? (config.maxDays === null || props.row.days <= config.maxDays ? '同意后批准' : '同意后进入下一级')
      : null
    return {
      number, state, record, limit, next,
      label: config?.levelText || '第 ' + number + ' 级审批',
      role: config?.roleText ?? '',
      approvers: (approverList.data.value ?? []).filter(person => person.level === number),
    }
  })
})

const outcome = computed((): { label: string; icon: IconName; tone: string } => {
  if (status.value === LEAVE_STATUS.APPROVED) return { label: '已批准', icon: 'check', tone: 'done' }
  if (status.value === LEAVE_STATUS.REJECTED) return { label: '已驳回', icon: 'close', tone: 'stopped' }
  if (status.value === LEAVE_STATUS.CANCELED) return { label: '已撤销', icon: 'close', tone: 'stopped' }
  return { label: status.value === LEAVE_STATUS.DRAFT ? '草稿' : '审批中', icon: 'clock', tone: 'current' }
})

onMounted(configuration.run)
watch(() => props.row.id, () => {
  approverList.reset()
  void approverList.run()
}, { immediate: true })
</script>

<template>
  <section class="approval-timeline" aria-label="审批进度">
    <header class="approval-timeline__head">
      <h3>审批进度</h3>
      <span class="approval-timeline__badge" :class="'is-' + outcome.tone">
        <AppIcon :name="outcome.icon" :size="14" />{{ row.statusText || outcome.label }}
      </span>
    </header>

    <AppSkeleton v-if="configuration.loading.value" :lines="3" height="2rem" />
    <ol v-else :key="row.id" class="approval-timeline__list">
      <li class="approval-step" :class="status === LEAVE_STATUS.DRAFT ? 'is-current' : 'is-done'" style="--step-index: 0">
        <span class="approval-step__icon"><AppIcon name="leave" :size="16" /></span>
        <div class="approval-step__body">
          <strong>{{ status === LEAVE_STATUS.DRAFT ? '填写请假申请' : '提交请假申请' }}</strong>
          <time v-if="row.createTime" :datetime="row.createTime">{{ formatDateTime(row.createTime) }}</time>
        </div>
      </li>

      <li
        v-for="(step, index) in steps"
        :key="step.number"
        class="approval-step"
        :class="'is-' + step.state"
        :style="{ '--step-index': Math.min(index + 1, 6) }"
        :aria-current="step.state === 'current' ? 'step' : undefined"
      >
        <span class="approval-step__icon">
          <AppIcon :name="step.state === 'done' ? 'check' : step.state === 'stopped' ? 'close' : 'approve'" :size="16" />
        </span>
        <div class="approval-step__body">
          <div class="approval-step__title">
            <strong>{{ step.label }}</strong>
            <span class="approval-timeline__badge" :class="'is-' + step.state">{{ stepLabels[step.state] }}</span>
          </div>
          <p v-if="step.role || step.limit || step.next" class="approval-step__meta">
            <span v-if="step.role">{{ step.role }}</span>
            <span v-if="step.limit">{{ step.limit }}</span>
            <span v-if="step.next">{{ step.next }}</span>
          </p>
          <div v-if="step.record" class="approval-step__record">
            <span>{{ step.record.approverName || '审批人' }}</span>
            <time v-if="step.record.approveTime" :datetime="step.record.approveTime">{{ formatDateTime(step.record.approveTime) }}</time>
            <p v-if="step.record.opinion">{{ step.record.opinion }}</p>
          </div>
          <details v-if="step.approvers.length" class="approval-step__people" :open="step.state === 'current'">
            <summary>可审批人 · {{ step.approvers.length }} 人</summary>
            <ul>
              <li v-for="person in step.approvers" :key="person.userId" :title="person.roleText + ' · ' + person.sourceText">
                {{ person.realName ?? '用户 #' + person.userId }}<small v-if="person.fallback === 1">（兜底）</small>
              </li>
            </ul>
          </details>
        </div>
      </li>

      <li v-if="terminal" class="approval-step" :class="'is-' + outcome.tone" :style="{ '--step-index': Math.min(steps.length + 1, 6) }">
        <span class="approval-step__icon"><AppIcon :name="outcome.icon" :size="16" /></span>
        <div class="approval-step__body"><strong>{{ outcome.label }}</strong></div>
      </li>
    </ol>
  </section>
</template>

<style scoped>
.approval-timeline { display: grid; gap: 12px; min-width: 0; }
.approval-timeline__head { display: flex; justify-content: space-between; align-items: center; gap: 8px; flex-wrap: wrap; }
.approval-timeline__head h3 { margin: 0; font-size: 16px; }

.approval-timeline__list { margin: 0; padding: 0; list-style: none; }
.approval-step {
  position: relative;
  display: grid;
  grid-template-columns: 32px minmax(0, 1fr);
  align-items: start;
  gap: 12px;
  padding-block-end: 12px;
}
.approval-step:last-child { padding-block-end: 0; }
.approval-step:not(:last-child)::after {
  content: '';
  position: absolute;
  inset-block: 28px -4px;
  inset-inline-start: 15px;
  width: 2px;
  background: var(--line-strong);
  transform-origin: top;
}
.approval-step.is-done:not(:last-child)::after { background: var(--blue); }
.approval-step__icon {
  position: relative;
  z-index: 1;
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border: 1px solid var(--line-strong);
  border-radius: 50%;
  color: var(--ink-muted);
  background: var(--surface-solid);
}
.approval-step__body {
  min-width: 0;
  padding: 8px 12px;
  border: 1px solid var(--line);
  border-radius: var(--r-sm);
  background: var(--surface-solid);
  overflow-wrap: anywhere;
}
.approval-step.is-current .approval-step__body {
  border-color: color-mix(in srgb, var(--blue) 48%, var(--line));
  background: color-mix(in srgb, var(--blue) 7%, var(--surface-solid));
}
.approval-step__title, .approval-step__meta, .approval-step__record { display: flex; align-items: baseline; flex-wrap: wrap; gap: 4px 12px; }
.approval-step__title { justify-content: space-between; }
.approval-step__meta { margin: 4px 0 0; color: var(--ink-muted); font-size: 12px; }
.approval-step__body time { display: inline-block; margin-inline-start: 8px; color: var(--ink-muted); font-size: 12px; }
.approval-step__record { margin-block-start: 6px; }
.approval-step__record p { flex-basis: 100%; margin: 0; }
.approval-step__people { margin-block-start: 7px; font-size: 12px; }
.approval-step__people summary { width: fit-content; color: var(--ink-muted); cursor: pointer; }
.approval-step__people ul { display: flex; flex-wrap: wrap; gap: 5px; margin: 5px 0 0; padding: 0; list-style: none; }
.approval-step__people li { padding: 2px 8px; border-radius: var(--radius-pill); background: var(--groove-bg); }
.approval-step__people small { color: var(--ink-muted); }
.approval-timeline__badge {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 9px;
  color: var(--ink-muted);
  background: var(--groove-bg);
  border-radius: var(--radius-pill);
  font-size: 12px;
}
.is-done > .approval-step__icon, .approval-timeline__badge.is-done { color: var(--color-success-text); background: var(--color-success-weak); }
.is-current > .approval-step__icon, .approval-timeline__badge.is-current { color: var(--blue); background: var(--blue-soft); }
.is-stopped > .approval-step__icon, .approval-timeline__badge.is-stopped { color: var(--color-danger-text); background: var(--color-danger-weak); }

@media (prefers-reduced-motion: no-preference) {
  .approval-step__body, .approval-step__icon {
    animation: approval-arrive 240ms var(--ease-premium) calc(var(--step-index) * 45ms) backwards;
  }
  .approval-step:not(:last-child)::after {
    animation: approval-line 235ms var(--ease-premium) calc(var(--step-index) * 45ms) backwards;
  }
}
@keyframes approval-arrive { from { opacity: 0; transform: translateY(5px); } }
@keyframes approval-line { from { transform: scaleY(0); } }
</style>
