<script setup lang="ts">
/**
 * 活动详情弹窗：概览 / 报名名单 / 签到 / PU 发放 / 档位配置。
 *
 * 这是活动模块的"操作中枢"：列表行只保留最常用的编辑与状态动作，
 * 签到码、补签、PU 发放这些现场操作都收进详情，避免表格里堆一排按钮。
 */
import { computed, nextTick, onBeforeUnmount, reactive, ref, watch } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  assignActivityPuRoles,
  cancelActivity,
  deleteActivity,
  fetchActivityPuRoles,
  fetchPuPending,
  fetchSignupPage,
  generateCheckinCode,
  getActivity,
  issueAllPu,
  issuePu,
  manualCheckin,
  manualCheckout,
  publishActivity,
  revokePu,
  type ActivityVO,
  type CheckinCodeVO,
  type PuPendingVO,
  type SignupVO,
} from '@/api/endpoints/activity'
import { BizError } from '@/api/http'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { formatDateTime, toCount } from '@/utils/format'
import {
  clearCachedCheckinCode,
  readCachedCheckinCode,
  writeCachedCheckinCode,
} from './checkinCodeCache'
import {
  canCancel,
  canDelete,
  canEdit,
  canPublish,
  capacityText,
  formatPu,
  SIGNUP_STATUS_OPTIONS,
  statusTone,
} from './utils'

const props = defineProps<{
  open: boolean
  activity: ActivityVO | null
  canManage: boolean
  canViewSignups: boolean
}>()

const emit = defineEmits<{
  close: []
  edit: [activity: ActivityVO]
  changed: []
}>()

type TabKey = 'overview' | 'signups' | 'checkin' | 'pu' | 'roles'

const toast = useToast()
const confirm = useConfirm()

const dialogRef = ref<HTMLDialogElement | null>(null)
const detail = ref<ActivityVO | null>(null)
const loading = ref(false)
const error = ref<Error | null>(null)
const tab = ref<TabKey>('overview')
const busy = ref(false)

const tabs = computed(() => {
  const list: Array<{ key: TabKey; label: string }> = [{ key: 'overview', label: '概览' }]
  if (props.canViewSignups) list.push({ key: 'signups', label: '报名名单' })
  if (props.canManage) {
    list.push({ key: 'checkin', label: '签到' })
    list.push({ key: 'pu', label: 'PU 发放' })
    list.push({ key: 'roles', label: 'PU 档位' })
  }
  return list
})

const activityId = computed(() => detail.value?.id ?? props.activity?.id ?? null)
const isDraftOrOpen = computed(() => detail.value?.status === 0 || detail.value?.status === 1)

// ---------------------------------------------------------------------------
// 打开 / 关闭
// ---------------------------------------------------------------------------

watch(
  () => props.open,
  async (open) => {
    if (!dialogRef.value) return
    if (open && props.activity) {
      detail.value = props.activity
      tab.value = 'overview'
      loaded.signups = false
      loaded.pu = false
      loaded.roles = false
      resetSignupState()
      resetPuState()
      resetRoleState()
      const cached = readCachedCheckinCode(props.activity.id)
      purpose.value = cached?.purpose ?? 1
      code.value = cached?.code ?? null
      codeError.value = ''
      stopTimer()
      if (!dialogRef.value.open) dialogRef.value.showModal()
      await nextTick()
      dialogRef.value.querySelector<HTMLElement>('button, input')?.focus()
      await loadDetail()
    } else if (!open && dialogRef.value.open) {
      dialogRef.value.close()
    }
  },
  { flush: 'post' },
)

onBeforeUnmount(stopTimer)

function close(): void {
  stopTimer()
  dialogRef.value?.close()
  emit('close')
}

function onDialogClose(): void {
  stopTimer()
  if (props.open) emit('close')
}

async function loadDetail(): Promise<void> {
  const id = activityId.value
  if (id === null) return
  loading.value = true
  error.value = null
  try {
    const fresh = await getActivity(id)
    // 弹窗可能已经切到另一个活动：旧响应不能覆盖新详情
    if (id !== activityId.value) return
    detail.value = fresh
  } catch (caught) {
    if (id !== activityId.value) return
    error.value = caught instanceof Error ? caught : new Error('活动详情加载失败')
  } finally {
    if (id === activityId.value) loading.value = false
  }
}

// ---------------------------------------------------------------------------
// 状态动作
// ---------------------------------------------------------------------------

function describeWriteError(caught: unknown): void {
  if (!(caught instanceof BizError)) {
    toast.error(caught instanceof Error ? caught.message : '操作失败，请稍后重试')
  }
}

async function doPublish(): Promise<void> {
  if (!detail.value || busy.value) return
  const ok = await confirm.ask({
    title: '发布活动',
    message: `发布「${detail.value.title}」后，本院学生即可在报名截止前报名。确定发布吗？`,
    confirmText: '发布',
  })
  if (!ok) return
  busy.value = true
  try {
    await publishActivity(detail.value.id)
    toast.success('活动已发布')
    await loadDetail()
    emit('changed')
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    busy.value = false
  }
}

async function doCancel(): Promise<void> {
  if (!detail.value || busy.value) return
  const ok = await confirm.ask({
    title: '取消活动',
    message: `取消「${detail.value.title}」后不可恢复，并会向已报名学生发送站内消息。确定取消吗？`,
    confirmText: '取消活动',
    tone: 'danger',
  })
  if (!ok) return
  busy.value = true
  try {
    await cancelActivity(detail.value.id)
    toast.success('活动已取消')
    await loadDetail()
    emit('changed')
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    busy.value = false
  }
}

async function doDelete(): Promise<void> {
  if (!detail.value || busy.value) return
  const ok = await confirm.ask({
    title: '删除活动',
    message: `确定删除${detail.value.status === 5 ? '已取消活动' : '草稿'}「${detail.value.title}」吗？删除后进入回收站，可恢复。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  busy.value = true
  try {
    await deleteActivity(detail.value.id)
    toast.success('活动已删除')
    emit('changed')
    close()
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    busy.value = false
  }
}

function emitEdit(): void {
  if (!detail.value) return
  emit('edit', detail.value)
  close()
}

// ---------------------------------------------------------------------------
// Tab 切换（懒加载）
// ---------------------------------------------------------------------------

const loaded = reactive({ signups: false, pu: false, roles: false })

function selectTab(next: TabKey): void {
  tab.value = next
  if (next === 'checkin') resumeAutoRefresh()
  else stopTimer()
  if (next === 'signups' && !loaded.signups) void loadSignups()
  if (next === 'pu' && !loaded.pu) void loadPu()
  if (next === 'roles' && !loaded.roles) void loadRoles()
}

// ---------------------------------------------------------------------------
// 报名名单
// ---------------------------------------------------------------------------

const signupRows = ref<SignupVO[]>([])
const signupTotal = ref(0)
const signupPageNum = ref(1)
const signupPageSize = ref(10)
const signupKeyword = ref('')
const signupAppliedKeyword = ref('')
const signupStatus = ref<number | null>(null)
const signupLoading = ref(false)
const signupError = ref<Error | null>(null)
const signupBusyId = ref<number | null>(null)

function resetSignupState(): void {
  signupRows.value = []
  signupTotal.value = 0
  signupPageNum.value = 1
  signupKeyword.value = ''
  signupAppliedKeyword.value = ''
  signupStatus.value = null
  signupError.value = null
}

async function loadSignups(): Promise<void> {
  const id = activityId.value
  if (id === null) return
  signupLoading.value = true
  signupError.value = null
  try {
    const result = await fetchSignupPage(id, {
      pageNum: signupPageNum.value,
      pageSize: signupPageSize.value,
      keyword: signupAppliedKeyword.value || undefined,
      status: signupStatus.value ?? undefined,
    })
    if (id !== activityId.value) return
    signupRows.value = result.records ?? []
    signupTotal.value = toCount(result.total)
    loaded.signups = true
  } catch (caught) {
    if (id !== activityId.value) return
    signupError.value = caught instanceof Error ? caught : new Error('报名名单加载失败')
  } finally {
    if (id === activityId.value) signupLoading.value = false
  }
}

function searchSignups(): void {
  signupAppliedKeyword.value = signupKeyword.value.trim()
  signupPageNum.value = 1
  void loadSignups()
}

function resetSignupSearch(): void {
  signupKeyword.value = ''
  signupAppliedKeyword.value = ''
  signupStatus.value = null
  signupPageNum.value = 1
  void loadSignups()
}

function onSignupPage(next: number): void {
  signupPageNum.value = next
  void loadSignups()
}

function onSignupPageSize(next: number): void {
  signupPageSize.value = next
  signupPageNum.value = 1
  void loadSignups()
}

async function doManualCheckin(row: SignupVO): Promise<void> {
  if (!detail.value || signupBusyId.value !== null) return
  const ok = await confirm.ask({
    title: '教师补签',
    message: `确认为「${row.studentName ?? row.studentNo ?? '该学生'}」补签吗？补签不校验签到时间窗，方式会记为教师补签。`,
    confirmText: '补签',
  })
  if (!ok) return
  signupBusyId.value = row.id
  try {
    await manualCheckin(detail.value.id, row.id, '管理端补签')
    toast.success('已补签')
    await loadSignups()
    loaded.pu = false
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    signupBusyId.value = null
  }
}

async function doManualCheckout(row: SignupVO): Promise<void> {
  if (!detail.value || signupBusyId.value !== null) return
  const ok = await confirm.ask({
    title: '教师补签退',
    message: `确认为「${row.studentName ?? row.studentNo ?? '该学生'}」补签退吗？补签退成功后才产生 PU 待发放。`,
    confirmText: '补签退',
  })
  if (!ok) return
  signupBusyId.value = row.id
  try {
    await manualCheckout(detail.value.id, row.id, '管理端补签退')
    toast.success('已补签退')
    await loadSignups()
    loaded.pu = false
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    signupBusyId.value = null
  }
}

// ---------------------------------------------------------------------------
// 签到码
// ---------------------------------------------------------------------------

const purpose = ref<1 | 2>(1)
const code = ref<CheckinCodeVO | null>(null)
const codeLoading = ref(false)
const codeError = ref('')
let refreshTimer: ReturnType<typeof setTimeout> | null = null

function stopTimer(): void {
  if (refreshTimer !== null) {
    clearTimeout(refreshTimer)
    refreshTimer = null
  }
}

function canAutoRefresh(): boolean {
  return props.open && tab.value === 'checkin' && code.value !== null
}

function scheduleRefresh(expireTime: string): void {
  stopTimer()
  if (!canAutoRefresh()) return
  const end = new Date(expireTime).getTime()
  const remainingMs = end - Date.now()
  // 时钟偏差导致算出已过期时，按一个完整 TTL 退避，避免连续请求
  const delay = Number.isFinite(remainingMs) && remainingMs > 0 ? remainingMs + 200 : 10_000
  refreshTimer = setTimeout(() => {
    refreshTimer = null
    if (canAutoRefresh() && !codeLoading.value) void generateCode()
  }, delay)
}

function resumeAutoRefresh(): void {
  if (!code.value) return
  const end = new Date(code.value.expireTime).getTime()
  if (!Number.isFinite(end) || end <= Date.now()) {
    void generateCode()
    return
  }
  scheduleRefresh(code.value.expireTime)
}

async function generateCode(): Promise<void> {
  if (!detail.value || codeLoading.value) return
  const id = detail.value.id
  const requestedPurpose = purpose.value
  stopTimer()
  codeLoading.value = true
  codeError.value = ''
  try {
    const fresh = await generateCheckinCode(id, requestedPurpose)
    // 请求期间切了活动或用途：丢弃过期响应，避免二维码与当前页签错位
    if (id !== detail.value?.id || requestedPurpose !== purpose.value) return
    code.value = fresh
    writeCachedCheckinCode(id, requestedPurpose, fresh)
    scheduleRefresh(fresh.expireTime)
  } catch (caught) {
    if (id !== detail.value?.id || requestedPurpose !== purpose.value) return
    code.value = null
    stopTimer()
    clearCachedCheckinCode(id)
    codeError.value = caught instanceof Error ? caught.message : '签到码生成失败'
  } finally {
    codeLoading.value = false
  }
}

function switchPurpose(next: 1 | 2): void {
  if (purpose.value === next) return
  purpose.value = next
  code.value = null
  codeError.value = ''
  stopTimer()
  if (detail.value) clearCachedCheckinCode(detail.value.id)
}

// ---------------------------------------------------------------------------
// PU 发放
// ---------------------------------------------------------------------------

const puRows = ref<PuPendingVO[]>([])
const puLoading = ref(false)
const puError = ref<Error | null>(null)
const puSelected = ref<number[]>([])
const puBusy = ref(false)

const eligibleRows = computed(() => puRows.value.filter((row) => row.eligible))
const issuedRows = computed(() => puRows.value.filter((row) => row.puStatus === 1))
const selectedEligible = computed(() => puSelected.value.filter((id) => eligibleRows.value.some((row) => row.signupId === id)))
const pendingScore = computed(() =>
  eligibleRows.value.reduce((sum, row) => sum + Number(row.puScore ?? 0), 0),
)

function resetPuState(): void {
  puRows.value = []
  puSelected.value = []
  puError.value = null
}

async function loadPu(): Promise<void> {
  const id = activityId.value
  if (id === null) return
  puLoading.value = true
  puError.value = null
  try {
    const rows = await fetchPuPending(id)
    if (id !== activityId.value) return
    puRows.value = rows
    puSelected.value = puSelected.value.filter((signupId) => puRows.value.some((row) => row.signupId === signupId && row.eligible))
    loaded.pu = true
  } catch (caught) {
    if (id !== activityId.value) return
    puError.value = caught instanceof Error ? caught : new Error('PU 名单加载失败')
  } finally {
    if (id === activityId.value) puLoading.value = false
  }
}

function togglePu(signupId: number, checked: boolean): void {
  if (checked) {
    if (!puSelected.value.includes(signupId)) puSelected.value = [...puSelected.value, signupId]
  } else {
    puSelected.value = puSelected.value.filter((id) => id !== signupId)
  }
}

function toggleAllPu(checked: boolean): void {
  puSelected.value = checked ? eligibleRows.value.map((row) => row.signupId) : []
}

async function issueSelected(): Promise<void> {
  if (!detail.value || puBusy.value) return
  const ids = selectedEligible.value
  if (!ids.length) {
    toast.warning('请先选择可发放的成员')
    return
  }
  const ok = await confirm.ask({
    title: '发放 PU',
    message: `确定为选中的 ${ids.length} 人发放 PU 吗？发放后计入学生学年合计，可在明细中撤销（冲正）。`,
    confirmText: '发放',
  })
  if (!ok) return
  puBusy.value = true
  try {
    const count = await issuePu(detail.value.id, ids, '管理端发放')
    toast.success(`已发放 ${count} 人`)
    puSelected.value = []
    await loadPu()
    emit('changed')
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    puBusy.value = false
  }
}

async function issueAll(): Promise<void> {
  if (!detail.value || puBusy.value) return
  if (!eligibleRows.value.length) {
    toast.warning('当前没有可发放的成员')
    return
  }
  const ok = await confirm.ask({
    title: '一键发放 PU',
    message: `确定为本活动全部 ${eligibleRows.value.length} 名可发放成员发放 PU 吗？`,
    confirmText: '全部发放',
  })
  if (!ok) return
  puBusy.value = true
  try {
    const count = await issueAllPu(detail.value.id, '管理端一键发放')
    toast.success(`已发放 ${count} 人`)
    await loadPu()
    emit('changed')
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    puBusy.value = false
  }
}

async function doRevoke(row: PuPendingVO): Promise<void> {
  if (row.ledgerId === null) return
  const ok = await confirm.ask({
    title: '撤销 PU',
    message: `确定撤销「${row.studentName ?? row.studentNo ?? '该学生'}」的 ${formatPu(row.puScore)} 分吗？系统会插入一条负值冲正流水，保留审计痕迹。`,
    confirmText: '撤销',
    tone: 'danger',
  })
  if (!ok) return
  try {
    await revokePu(row.ledgerId, '管理端撤销')
    toast.success('已撤销并冲正')
    await loadPu()
    emit('changed')
  } catch (caught) {
    describeWriteError(caught)
  }
}

// ---------------------------------------------------------------------------
// 活动参与身份（名称 + 分值均可自定义）
// ---------------------------------------------------------------------------

interface RoleDraft {
  key: number
  /** 已有身份 ID；null = 新建本活动专属身份 */
  puRoleId: number | null
  roleName: string
  score: string
}

const roleDrafts = ref<RoleDraft[]>([])
const roleLoading = ref(false)
const roleError = ref<Error | null>(null)
const roleSaving = ref(false)
let roleKey = 0

function createRoleDraft(roleName = '', score = '1', puRoleId: number | null = null): RoleDraft {
  return { key: ++roleKey, puRoleId, roleName, score }
}

function resetRoleState(): void {
  roleDrafts.value = []
  roleError.value = null
}

async function loadRoles(): Promise<void> {
  const id = activityId.value
  if (id === null) return
  roleLoading.value = true
  roleError.value = null
  try {
    const assigned = await fetchActivityPuRoles(id)
    if (id !== activityId.value) return
    roleDrafts.value = assigned.map((role) =>
      createRoleDraft(role.roleName, formatPu(role.puScore ?? role.defaultPu), role.puRoleId),
    )
    loaded.roles = true
  } catch (caught) {
    if (id !== activityId.value) return
    roleError.value = caught instanceof Error ? caught : new Error('PU 身份加载失败')
  } finally {
    if (id === activityId.value) roleLoading.value = false
  }
}

function addRoleDraft(): void {
  if (!isDraftOrOpen.value) return
  roleDrafts.value = [...roleDrafts.value, createRoleDraft()]
}

function removeRoleDraft(key: number): void {
  if (!isDraftOrOpen.value) return
  roleDrafts.value = roleDrafts.value.filter((row) => row.key !== key)
}

async function saveRoles(): Promise<void> {
  if (!detail.value || roleSaving.value) return
  const names = new Set<string>()
  for (const row of roleDrafts.value) {
    const name = row.roleName.trim()
    if (!name) {
      toast.warning('参与身份名称不能为空')
      return
    }
    if (name.length > 30) {
      toast.warning('参与身份名称最长 30 字')
      return
    }
    if (names.has(name)) {
      toast.warning(`参与身份名称不能重复：${name}`)
      return
    }
    names.add(name)
    const value = Number(row.score)
    if (!Number.isFinite(value) || value < 0 || value > 20) {
      toast.warning(`「${name}」的分值需为 0~20`)
      return
    }
    if (Math.abs(value * 2 - Math.round(value * 2)) > 1e-9) {
      toast.warning(`「${name}」的分值必须是 0.5 的倍数`)
      return
    }
  }
  const ok = await confirm.ask({
    title: '保存参与身份',
    message: roleDrafts.value.length
      ? `本活动将开放 ${roleDrafts.value.length} 个参与身份，学生报名时必须选择其一。确定保存吗？`
      : '不设置参与身份时，学生报名不选身份，按活动兜底 PU 分值计分。确定保存吗？',
    confirmText: '保存',
  })
  if (!ok) return
  roleSaving.value = true
  try {
    await assignActivityPuRoles(detail.value.id, {
      roles: roleDrafts.value.map((row) => ({
        ...(row.puRoleId === null ? {} : { puRoleId: row.puRoleId }),
        roleName: row.roleName.trim(),
        puScore: Number(row.score),
      })),
    })
    toast.success('参与身份已保存')
    await loadRoles()
    await loadDetail()
    emit('changed')
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    roleSaving.value = false
  }
}
</script>

<template>
  <dialog
    ref="dialogRef"
    class="activity-detail"
    aria-labelledby="activity-detail-title"
    @close="onDialogClose"
  >
    <div v-if="detail" class="activity-detail__body">
      <header class="activity-detail__header">
        <div class="activity-detail__heading">
          <div class="activity-detail__title-row">
            <h2 id="activity-detail-title" class="activity-detail__title">{{ detail.title }}</h2>
            <span class="activity-detail__status" :class="`is-${statusTone(detail.status)}`">
              {{ detail.statusText }}
            </span>
          </div>
          <p class="activity-detail__meta">
            {{ detail.categoryText }} · {{ formatDateTime(detail.startTime) }} 至 {{ formatDateTime(detail.endTime) }}
            · {{ detail.location || '地点待定' }}
          </p>
        </div>
        <button type="button" class="crud-dialog__close" aria-label="关闭详情" @click="close">×</button>
      </header>

      <nav class="activity-detail__tabs" aria-label="活动详情分区">
        <button
          v-for="item in tabs"
          :key="item.key"
          type="button"
          class="activity-detail__tab"
          :class="{ 'is-active': tab === item.key }"
          :aria-current="tab === item.key ? 'true' : undefined"
          @click="selectTab(item.key)"
        >
          {{ item.label }}
        </button>
      </nav>

      <AppSkeleton v-if="loading && !detail" :lines="4" height="2rem" />
      <AppErrorState v-else-if="error" :error="error" compact @retry="loadDetail" />

      <!-- 概览 -->
      <section v-else-if="tab === 'overview'" class="activity-detail__panel" aria-label="活动概览">
        <dl class="activity-detail__facts">
          <div><dt>主办学院</dt><dd>{{ detail.collegeName || '—' }}</dd></div>
          <div><dt>主办组织</dt><dd>{{ detail.orgUnitId ? '已绑定主办组织' : '学院 / 校级活动' }}</dd></div>
          <div><dt>发布人</dt><dd>{{ detail.publisherName || '—' }}</dd></div>
          <div><dt>创建时间</dt><dd>{{ formatDateTime(detail.createTime) }}</dd></div>
          <div><dt>报名截止</dt><dd>{{ formatDateTime(detail.signupDeadline) }}</dd></div>
          <div><dt>报名人数</dt><dd>{{ capacityText(detail) }}</dd></div>
          <div><dt>PU 兜底分值</dt><dd>{{ formatPu(detail.puScore) }} 分</dd></div>
          <div><dt>签退要求</dt><dd>{{ detail.needCheckout === 1 ? '需要签退（签退成功才计分）' : '不需要签退' }}</dd></div>
          <div><dt>签到时间窗</dt><dd>开始前 {{ detail.checkinAdvanceMinutes ?? 30 }} 分钟 ~ 开始后 {{ detail.checkinDelayMinutes ?? 30 }} 分钟</dd></div>
          <div><dt>签退时间窗</dt><dd>结束前 {{ detail.checkoutAdvanceMinutes ?? 0 }} 分钟 ~ 结束后 {{ detail.checkoutDelayMinutes ?? 30 }} 分钟</dd></div>
        </dl>

        <div class="activity-detail__content">
          <h3>活动详情</h3>
          <p v-if="detail.content">{{ detail.content }}</p>
          <p v-else class="activity-detail__empty-text">未填写活动详情。</p>
        </div>

        <div v-if="canManage" class="activity-detail__actions">
          <AppButton v-if="canEdit(detail)" size="s" @click="emitEdit">编辑</AppButton>
          <AppButton v-if="canPublish(detail)" size="s" variant="primary" :loading="busy" @click="doPublish">发布</AppButton>
          <AppButton v-if="canCancel(detail)" size="s" variant="danger" :loading="busy" @click="doCancel">取消活动</AppButton>
          <AppButton v-if="canDelete(detail)" size="s" variant="danger" :loading="busy" @click="doDelete">删除活动</AppButton>
        </div>
      </section>

      <!-- 报名名单 -->
      <section v-else-if="tab === 'signups'" class="activity-detail__panel" aria-label="报名名单">
        <form class="activity-detail__toolbar" role="search" @submit.prevent="searchSignups">
          <AppInput v-model="signupKeyword" label="搜索" type="search" placeholder="学生姓名或学号" />
          <label class="crud-field">
            <span>报名状态</span>
            <select v-model.number="signupStatus" @change="searchSignups">
              <option :value="null">全部状态</option>
              <option v-for="item in SIGNUP_STATUS_OPTIONS" :key="item.value" :value="item.value">
                {{ item.label }}
              </option>
            </select>
          </label>
          <div class="activity-detail__toolbar-actions">
            <AppButton type="submit">查询</AppButton>
            <AppButton variant="ghost" @click="resetSignupSearch">重置</AppButton>
          </div>
        </form>

        <AppSkeleton v-if="signupLoading && !signupRows.length" :lines="4" height="2rem" />
        <AppErrorState v-else-if="signupError" :error="signupError" compact @retry="loadSignups" />
        <AppEmptyState v-else-if="!signupRows.length" compact icon="activity" title="暂无报名"
          description="活动发布后，学生报名会显示在这里。" />
        <div v-else class="crud-table-wrap">
          <table class="crud-table">
            <thead>
              <tr>
                <th scope="col">学生</th>
                <th scope="col">学号</th>
                <th scope="col">班级</th>
                <th scope="col">报名状态</th>
                <th scope="col">报名时间</th>
                <th scope="col">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in signupRows" :key="row.id">
                <td><strong>{{ row.studentName || '—' }}</strong></td>
                <td>{{ row.studentNo || '—' }}</td>
                <td>{{ row.className || '—' }}</td>
                <td>{{ row.statusText }}</td>
                <td>{{ formatDateTime(row.signupTime) }}</td>
                <td>
                  <div class="crud-row-actions">
                    <AppButton
                      v-if="row.status === 1"
                      size="s"
                      :loading="signupBusyId === row.id"
                      @click="doManualCheckin(row)"
                    >
                      补签
                    </AppButton>
                    <AppButton
                      v-if="detail.needCheckout === 1 && row.status === 3"
                      size="s"
                      :loading="signupBusyId === row.id"
                      @click="doManualCheckout(row)"
                    >
                      补签退
                    </AppButton>
                    <span v-if="row.status !== 1 && !(detail.needCheckout === 1 && row.status === 3)" class="activity-detail__muted">—</span>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <AppPagination
          v-if="signupTotal"
          :page-num="signupPageNum"
          :page-size="signupPageSize"
          :total="signupTotal"
          :disabled="signupLoading"
          @update:page-num="onSignupPage"
          @update:page-size="onSignupPageSize"
        />
      </section>

      <!-- 签到码 -->
      <section v-else-if="tab === 'checkin'" class="activity-detail__panel" aria-label="签到与签退">
        <p class="activity-detail__hint">
          二维码每 10 秒自动刷新，生成新码会立即作废旧码。学生扫码后仍需登录，身份由登录态认定。
        </p>

        <div class="activity-detail__purpose" role="group" aria-label="二维码用途">
          <button type="button" :class="{ 'is-active': purpose === 1 }" :aria-pressed="purpose === 1" @click="switchPurpose(1)">签到码</button>
          <button type="button" :class="{ 'is-active': purpose === 2 }" :aria-pressed="purpose === 2" @click="switchPurpose(2)">签退码</button>
        </div>

        <div class="activity-detail__checkin">
          <AppButton variant="primary" icon="refresh" :loading="codeLoading" @click="generateCode">
            {{ code ? '重新生成' : '生成二维码' }}
          </AppButton>
          <p v-if="codeError" class="crud-form-error" role="alert">{{ codeError }}</p>

          <div v-if="code" class="activity-detail__qr">
            <img v-if="code.qrImageUrl" :src="code.qrImageUrl" :alt="purpose === 1 ? '签到二维码' : '签退二维码'" width="220" height="220">
            <div v-else class="activity-detail__qr-fallback">
              <p>二维码图片生成失败，可复制下面的内容生成二维码：</p>
              <code>{{ code.qrContent }}</code>
            </div>
          </div>
        </div>
      </section>

      <!-- PU 发放 -->
      <section v-else-if="tab === 'pu'" class="activity-detail__panel" aria-label="PU 发放">
        <div class="activity-detail__pu-summary">
          <span>签到/签退 <strong>{{ puRows.length }}</strong> 人</span>
          <span>可发放 <strong>{{ eligibleRows.length }}</strong> 人</span>
          <span>待发放合计 <strong>{{ formatPu(pendingScore) }}</strong> 分</span>
          <span>已到账 <strong>{{ issuedRows.length }}</strong> 人</span>
        </div>

        <div class="activity-detail__pu-actions">
          <AppButton size="s" :disabled="!selectedEligible.length" :loading="puBusy" @click="issueSelected">
            发放所选（{{ selectedEligible.length }}）
          </AppButton>
          <AppButton size="s" variant="primary" :disabled="!eligibleRows.length" :loading="puBusy" @click="issueAll">
            一键发放全部
          </AppButton>
          <AppRefreshButton size="s" label="刷新活动 PU" :loading="puLoading" @click="loadPu" />
        </div>

        <p v-if="detail.needCheckout === 1" class="activity-detail__hint">
          本活动需要签退：只签到不签退不会产生可发放 PU。
        </p>

        <AppSkeleton v-if="puLoading && !puRows.length" :lines="4" height="2rem" />
        <AppErrorState v-else-if="puError" :error="puError" compact @retry="loadPu" />
        <AppEmptyState v-else-if="!puRows.length" compact icon="inbox" title="暂无签到记录"
          description="学生扫码签到后，这里会出现待发放名单。" />
        <div v-else class="crud-table-wrap">
          <table class="crud-table">
            <thead>
              <tr>
                <th scope="col">
                  <input
                    type="checkbox"
                    :checked="eligibleRows.length > 0 && selectedEligible.length === eligibleRows.length"
                    :disabled="!eligibleRows.length"
                    aria-label="全选可发放成员"
                    @change="toggleAllPu(($event.target as HTMLInputElement).checked)"
                  >
                </th>
                <th scope="col">学生</th>
                <th scope="col">班级</th>
                <th scope="col">身份 / 分值</th>
                <th scope="col">签到状态</th>
                <th scope="col">PU 状态</th>
                <th scope="col">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in puRows" :key="row.signupId">
                <td>
                  <input
                    type="checkbox"
                    :checked="puSelected.includes(row.signupId)"
                    :disabled="!row.eligible"
                    :aria-label="`选择 ${row.studentName ?? row.studentNo ?? '学生'}`"
                    @change="togglePu(row.signupId, ($event.target as HTMLInputElement).checked)"
                  >
                </td>
                <td>
                  <strong>{{ row.studentName || '—' }}</strong>
                  <small>{{ row.studentNo || '—' }}</small>
                </td>
                <td>{{ row.className || '—' }}</td>
                <td>{{ row.roleName || '未选档位' }}<small>{{ formatPu(row.puScore) }} 分</small></td>
                <td>
                  {{ row.signupStatusText }}
                  <small v-if="row.checkinTime">签到：{{ formatDateTime(row.checkinTime) }}</small>
                  <small v-if="row.checkoutTime">签退：{{ formatDateTime(row.checkoutTime) }}</small>
                </td>
                <td>
                  {{ row.puStatusText || '未产生' }}
                  <small v-if="row.reason">{{ row.reason }}</small>
                  <small v-else-if="row.issueByName">发放人：{{ row.issueByName }}</small>
                </td>
                <td>
                  <AppButton
                    v-if="row.puStatus === 1 && row.ledgerId !== null"
                    size="s"
                    variant="danger"
                    @click="doRevoke(row)"
                  >
                    撤销
                  </AppButton>
                  <span v-else class="activity-detail__muted">—</span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <!-- 参与身份 -->
      <section v-else-if="tab === 'roles'" class="activity-detail__panel" aria-label="活动参与身份">
        <p class="activity-detail__hint">
          参与身份的名称与分值均可自定义；学生报名时必须选择其一。
          不设置任何身份时，按活动兜底 {{ formatPu(detail.puScore) }} 分计分。
        </p>

        <AppSkeleton v-if="roleLoading && !roleDrafts.length" :lines="4" height="2rem" />
        <AppErrorState v-else-if="roleError" :error="roleError" compact @retry="loadRoles" />
        <template v-else>
          <AppEmptyState
            v-if="!roleDrafts.length"
            compact
            icon="activity"
            title="尚未设置参与身份"
            description="学生报名时不选身份，直接按活动兜底 PU 分值计分。"
          />

          <ul v-if="roleDrafts.length" class="activity-detail__roles">
            <li v-for="(row, index) in roleDrafts" :key="row.key" class="activity-detail__role">
              <label class="crud-field activity-detail__role-name">
                <span>参与身份</span>
                <input
                  v-model="row.roleName"
                  type="text"
                  maxlength="30"
                  :disabled="!isDraftOrOpen || roleSaving"
                  :aria-label="`第 ${index + 1} 个参与身份名称`"
                  placeholder="如：观众 / 参赛者 / 志愿者"
                >
              </label>
              <label class="crud-field activity-detail__role-score">
                <span>分值</span>
                <input
                  v-model="row.score"
                  type="number"
                  min="0"
                  max="20"
                  step="0.5"
                  :disabled="!isDraftOrOpen || roleSaving"
                  :aria-label="`第 ${index + 1} 个参与身份的分值`"
                >
              </label>
              <button
                v-if="isDraftOrOpen"
                type="button"
                class="activity-detail__role-remove"
                :disabled="roleSaving"
                :aria-label="`删除第 ${index + 1} 个参与身份`"
                @click="removeRoleDraft(row.key)"
              >
                删除
              </button>
            </li>
          </ul>

          <div v-if="isDraftOrOpen" class="activity-detail__actions">
            <AppButton type="button" size="s" variant="ghost" :disabled="roleSaving" @click="addRoleDraft">
              ＋ 添加参与身份
            </AppButton>
            <span class="activity-detail__muted">共 {{ roleDrafts.length }} 个身份</span>
            <AppButton
              variant="primary"
              :loading="roleSaving"
              @click="saveRoles"
            >
              保存身份
            </AppButton>
          </div>
          <p v-if="!isDraftOrOpen" class="activity-detail__hint">
            活动已开始或已结束，参与身份不可再修改。
          </p>
        </template>
      </section>
    </div>
  </dialog>
</template>

<style scoped>
.activity-detail {
  width: min(64rem, calc(100vw - 2rem));
  max-height: calc(100dvh - 2rem);
  padding: 0;
  overflow: auto;
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
}

.activity-detail::backdrop {
  background: var(--color-bg-overlay);
}

.activity-detail__body {
  padding: var(--space-5);
}

.activity-detail__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
}

.activity-detail__title-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
}

.activity-detail__title {
  margin: 0;
  font-size: var(--font-size-xl);
}

.activity-detail__status {
  padding: 2px var(--space-2);
  font-size: var(--font-size-xs);
  border-radius: var(--radius-pill);
  background: var(--color-bg-sunken);
  color: var(--color-text-secondary);
}

.activity-detail__status.is-brand {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.activity-detail__status.is-info {
  color: var(--color-info-text);
  background: var(--color-info-weak);
}

.activity-detail__status.is-danger {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.activity-detail__meta {
  margin: var(--space-2) 0 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.activity-detail__tabs {
  display: flex;
  gap: var(--space-1);
  margin: var(--space-4) 0;
  border-bottom: 1px solid var(--color-border-subtle);
  overflow-x: auto;
}

.activity-detail__tab {
  min-height: 2.5rem;
  padding: 0 var(--space-3);
  color: var(--color-text-secondary);
  border-bottom: 2px solid transparent;
  white-space: nowrap;
}

.activity-detail__tab.is-active {
  color: var(--color-brand);
  font-weight: var(--font-weight-semibold);
  border-bottom-color: var(--color-brand);
}

.activity-detail__panel {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.activity-detail__facts {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 16rem), 1fr));
  gap: var(--space-3);
  margin: 0;
}

.activity-detail__facts > div {
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.activity-detail__facts dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.activity-detail__facts dd {
  margin: var(--space-1) 0 0;
  font-size: var(--font-size-s);
}

.activity-detail__content h3 {
  margin: 0 0 var(--space-2);
  font-size: var(--font-size-m);
}

.activity-detail__content p {
  margin: 0;
  color: var(--color-text-secondary);
  line-height: var(--line-height-relaxed);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.activity-detail__empty-text {
  color: var(--color-text-tertiary) !important;
}

.activity-detail__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  gap: var(--space-2);
  padding-top: var(--space-2);
}

.activity-detail__toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: var(--space-3);
}

.activity-detail__toolbar > :first-child {
  flex: 1 1 14rem;
}

.activity-detail__toolbar-actions {
  display: flex;
  gap: var(--space-2);
  margin-left: auto;
}

.activity-detail__muted {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.activity-detail__hint {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
}

.activity-detail__purpose {
  display: inline-flex;
  gap: var(--space-1);
  align-self: flex-start;
  padding: 2px;
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.activity-detail__purpose button {
  min-height: 2.25rem;
  padding: 0 var(--space-4);
  color: var(--color-text-secondary);
  border-radius: var(--radius-xs);
}

.activity-detail__purpose button.is-active {
  color: var(--color-brand);
  font-weight: var(--font-weight-semibold);
  background: var(--color-bg-surface);
}

.activity-detail__checkin {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: var(--space-3);
}

.activity-detail__qr {
  display: flex;
  flex-direction: column;
  align-items: center;
  align-self: center;
  gap: var(--space-2);
  padding: var(--space-4);
  background: var(--color-bg-canvas);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
}

.activity-detail__qr img {
  display: block;
  max-width: 100%;
  height: auto;
  background: var(--color-bg-surface);
  border-radius: var(--radius-s);
}

.activity-detail__qr-fallback {
  max-width: 28rem;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  text-align: center;
}

.activity-detail__qr-fallback code {
  display: block;
  margin-top: var(--space-2);
  padding: var(--space-2);
  overflow-wrap: anywhere;
  background: var(--color-bg-sunken);
  border-radius: var(--radius-xs);
}

.activity-detail__pu-summary {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-4);
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.activity-detail__pu-summary strong {
  color: var(--color-text-primary);
}

.activity-detail__pu-actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

.activity-detail__roles {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.activity-detail__role {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: var(--space-3);
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.activity-detail__role-name {
  flex: 1 1 14rem;
  min-width: 0;
}

.activity-detail__role-score {
  width: 7rem;
}

.activity-detail__role-name input,
.activity-detail__role-score input {
  min-height: 2.25rem;
  padding: 0 var(--space-2);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-xs);
}

.activity-detail__role-name input:focus-visible,
.activity-detail__role-score input:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
}

.activity-detail__role-remove {
  min-height: 2.25rem;
  padding: 0 var(--space-2);
  color: var(--color-danger-text);
  font-size: var(--font-size-s);
  border-radius: var(--radius-xs);
}

@media (max-width: 767px) {
  .activity-detail__body {
    padding: var(--space-3);
  }

  .activity-detail__role-name,
  .activity-detail__role-score {
    width: 100%;
    flex-basis: 100%;
  }
}
</style>
