<script setup lang="ts">
/**
 * 活动新增 / 编辑弹窗。
 *
 * 表单字段与后端 ActivityCreate 一一对应；`collegeId` 只在 admin 创建时出现，
 * `orgUnitId` 只在 club_leader（或已有组织）时出现。编辑时主办学院不可变更（后端也不接受）。
 */
import { computed, nextTick, reactive, ref, watch } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppInput from '@/components/AppInput.vue'
import {
  assignActivityPuRoles,
  createActivity,
  fetchActivityPuRoles,
  listEnabledPuRoles,
  updateActivity,
  type ActivityForm,
  type ActivityVO,
} from '@/api/endpoints/activity'
import { BizError } from '@/api/http'
import type { CollegeOption } from '@/api/endpoints/edu'
import type { MyOrgVO } from '@/api/endpoints/org'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { academicYearOptions, currentAcademicYear } from '@/utils/academicYear'
import { CATEGORY_OPTIONS, formatPu, fromLocalInput, toLocalInput, toNumberOrNull } from './utils'

const props = defineProps<{
  open: boolean
  /** null = 新增；否则为编辑目标 */
  activity: ActivityVO | null
  collegeOptions: CollegeOption[]
  orgOptions: MyOrgVO[]
  isAdmin: boolean
  /** 当前用户是 club_leader：主办组织必填 */
  requiresOrg: boolean
}>()

const emit = defineEmits<{ close: []; saved: [] }>()

const toast = useToast()
const { pending: saving, guard } = useSubmitGuard()
const dialogRef = ref<HTMLDialogElement | null>(null)
const formError = ref('')

const isEdit = computed(() => props.activity !== null)
/** 已发布活动不允许改学年（PU 归属已定格）。 */
const yearLocked = computed(() => isEdit.value && props.activity?.status !== 0)
const yearOptions = academicYearOptions()

const form = reactive({
  title: '',
  category: 1 as number,
  academicYear: currentAcademicYear(),
  startTime: '',
  endTime: '',
  signupDeadline: '',
  location: '',
  capacity: '',
  collegeId: null as number | null,
  orgUnitId: null as number | null,
  puScore: '0',
  needCheckout: false,
  checkinAdvance: '30',
  checkinDelay: '30',
  checkoutAdvance: '0',
  checkoutDelay: '30',
  content: '',
  remark: '',
})

// ---------------------------------------------------------------------------
// PU 参与身份：名称与分值都可自定义，随活动一起保存
// ---------------------------------------------------------------------------

interface RoleDraft {
  /** 本地行 key：新增行还没有 puRoleId，不能拿它做 v-for key */
  key: number
  /** 已有身份 ID；null = 新建本活动专属身份 */
  puRoleId: number | null
  roleName: string
  score: string
}

const roleDrafts = ref<RoleDraft[]>([])
const roleLoading = ref(false)
const roleError = ref('')
/** 身份是否成功加载：失败时保存活动不碰已有身份，避免误清空。 */
const rolesReady = ref(false)
let roleSeq = 0
let roleKey = 0

function createRoleDraft(roleName = '', score = '1', puRoleId: number | null = null): RoleDraft {
  return { key: ++roleKey, puRoleId, roleName, score }
}

async function loadRoles(activity: ActivityVO | null): Promise<void> {
  const seq = ++roleSeq
  roleLoading.value = true
  roleError.value = ''
  rolesReady.value = false
  roleDrafts.value = []
  try {
    if (activity) {
      // 编辑：只展示该活动已配置的身份，不再把全局模板全量铺开
      const assigned = await fetchActivityPuRoles(activity.id)
      if (seq !== roleSeq) return
      roleDrafts.value = assigned.map((role) =>
        createRoleDraft(role.roleName, formatPu(role.puScore ?? role.defaultPu), role.puRoleId),
      )
    } else {
      // 新增：用全局模板做起点，发布者可直接改名、改分、增删
      const templates = await listEnabledPuRoles()
      if (seq !== roleSeq) return
      roleDrafts.value = templates.map((role) =>
        createRoleDraft(role.roleName, formatPu(role.defaultPu), role.id),
      )
    }
    rolesReady.value = true
  } catch (caught) {
    if (seq !== roleSeq) return
    roleError.value = caught instanceof Error ? caught.message : 'PU 身份加载失败'
  } finally {
    if (seq === roleSeq) roleLoading.value = false
  }
}

function addRoleDraft(): void {
  roleDrafts.value = [...roleDrafts.value, createRoleDraft()]
}

function removeRoleDraft(key: number): void {
  roleDrafts.value = roleDrafts.value.filter((row) => row.key !== key)
}

function rolePayload(): Array<{ puRoleId?: number; roleName: string; puScore: number }> {
  return roleDrafts.value.map((row) => ({
    ...(row.puRoleId === null ? {} : { puRoleId: row.puRoleId }),
    roleName: row.roleName.trim(),
    puScore: Number(row.score),
  }))
}

/** 默认时间：明天 09:00–11:00，报名截止 08:30（让首次使用不必从空白开始）。 */
function defaultTimes(): { start: string; end: string; deadline: string } {
  const day = new Date()
  day.setDate(day.getDate() + 1)
  const date = `${day.getFullYear()}-${String(day.getMonth() + 1).padStart(2, '0')}-${String(day.getDate()).padStart(2, '0')}`
  return { start: `${date}T09:00`, end: `${date}T11:00`, deadline: `${date}T08:30` }
}

function fillFrom(activity: ActivityVO | null): void {
  const defaults = defaultTimes()
  if (!activity) {
    form.title = ''
    form.category = 1
    form.academicYear = currentAcademicYear()
    form.startTime = defaults.start
    form.endTime = defaults.end
    form.signupDeadline = defaults.deadline
    form.location = ''
    form.capacity = ''
    form.collegeId = null
    form.orgUnitId = props.orgOptions.length === 1 ? props.orgOptions[0].unitId : null
    form.puScore = '0'
    form.needCheckout = false
    form.checkinAdvance = '30'
    form.checkinDelay = '30'
    form.checkoutAdvance = '0'
    form.checkoutDelay = '30'
    form.content = ''
    form.remark = ''
  } else {
    form.title = activity.title
    form.category = activity.category
    form.academicYear = activity.academicYear ?? currentAcademicYear()
    form.startTime = toLocalInput(activity.startTime)
    form.endTime = toLocalInput(activity.endTime)
    form.signupDeadline = toLocalInput(activity.signupDeadline)
    form.location = activity.location ?? ''
    form.capacity = activity.capacity > 0 ? String(activity.capacity) : ''
    form.collegeId = activity.collegeId
    form.orgUnitId = activity.orgUnitId
    form.puScore = activity.puScore === null || activity.puScore === undefined ? '0' : String(activity.puScore)
    form.needCheckout = activity.needCheckout === 1
    form.checkinAdvance = String(activity.checkinAdvanceMinutes ?? 30)
    form.checkinDelay = String(activity.checkinDelayMinutes ?? 30)
    form.checkoutAdvance = String(activity.checkoutAdvanceMinutes ?? 0)
    form.checkoutDelay = String(activity.checkoutDelayMinutes ?? 30)
    form.content = activity.content ?? ''
    form.remark = activity.remark ?? ''
  }
  formError.value = ''
}

watch(
  () => props.open,
  async (open) => {
    if (!dialogRef.value) return
    if (open) {
      fillFrom(props.activity)
      void loadRoles(props.activity)
      if (!dialogRef.value.open) dialogRef.value.showModal()
      await nextTick()
      dialogRef.value.querySelector<HTMLInputElement>('input')?.focus()
    } else if (dialogRef.value.open) {
      dialogRef.value.close()
    }
  },
  { flush: 'post' },
)

function close(): void {
  dialogRef.value?.close()
  emit('close')
}

function onDialogClose(): void {
  if (props.open) emit('close')
}

function validate(): string {
  if (!form.title.trim()) return '请填写活动标题'
  if (form.title.trim().length > 100) return '活动标题最长 100 字'
  if (!form.academicYear) return '请选择所属学年'
  if (!form.startTime) return '请选择活动开始时间'
  if (!form.endTime) return '请选择活动结束时间'
  if (!form.signupDeadline) return '请选择报名截止时间'
  if (form.endTime <= form.startTime) return '活动结束时间必须晚于开始时间'
  if (form.signupDeadline > form.startTime) return '报名截止时间不能晚于活动开始时间'
  if (!isEdit.value && props.isAdmin && form.collegeId === null) return '请选择主办学院'
  if (roleLoading.value) return '正在加载 PU 档位，请稍候再保存'

  const capacity = toNumberOrNull(form.capacity)
  if (capacity !== null && (Number.isNaN(capacity) || capacity < 0)) return '名额必须是不小于 0 的数字'

  const puScore = toNumberOrNull(form.puScore)
  if (puScore === null || Number.isNaN(puScore) || puScore < 0 || puScore > 20) {
    return '兜底 PU 分值需为 0~20 的数字'
  }
  if (Math.abs(puScore * 2 - Math.round(puScore * 2)) > 1e-9) return 'PU 分值必须是 0.5 的倍数'

  const roleNames = new Set<string>()
  for (const row of roleDrafts.value) {
    const name = row.roleName.trim()
    if (!name) return '参与身份名称不能为空'
    if (name.length > 30) return '参与身份名称最长 30 字'
    if (roleNames.has(name)) return `参与身份名称不能重复：${name}`
    roleNames.add(name)
    const score = toNumberOrNull(row.score)
    if (score === null || Number.isNaN(score) || score < 0 || score > 20) {
      return `「${name}」的 PU 分值需为 0~20 的数字`
    }
    if (Math.abs(score * 2 - Math.round(score * 2)) > 1e-9) {
      return `「${name}」的 PU 分值必须是 0.5 的倍数`
    }
  }

  for (const [label, raw] of [
    ['可提前签到分钟', form.checkinAdvance],
    ['可延后签到分钟', form.checkinDelay],
    ['可提前签退分钟', form.checkoutAdvance],
    ['可延后签退分钟', form.checkoutDelay],
  ] as const) {
    const value = toNumberOrNull(raw)
    if (value === null || Number.isNaN(value) || value < 0) return `${label}必须是不小于 0 的数字`
  }

  if (props.requiresOrg && form.orgUnitId === null) return '请选择你负责的社团/学生会组织'
  return ''
}

async function submit(): Promise<void> {
  const invalid = validate()
  if (invalid) {
    formError.value = invalid
    return
  }
  formError.value = ''

  await guard(async () => {
    const payload: ActivityForm = {
      title: form.title.trim(),
      category: form.category,
      academicYear: form.academicYear,
      startTime: fromLocalInput(form.startTime),
      endTime: fromLocalInput(form.endTime),
      signupDeadline: fromLocalInput(form.signupDeadline),
      location: form.location.trim() || null,
      capacity: toNumberOrNull(form.capacity) ?? 0,
      orgUnitId: form.orgUnitId,
      puScore: toNumberOrNull(form.puScore) ?? 0,
      needCheckout: form.needCheckout ? 1 : 0,
      checkinAdvanceMinutes: toNumberOrNull(form.checkinAdvance),
      checkinDelayMinutes: toNumberOrNull(form.checkinDelay),
      checkoutAdvanceMinutes: toNumberOrNull(form.checkoutAdvance),
      checkoutDelayMinutes: toNumberOrNull(form.checkoutDelay),
      content: form.content.trim() || null,
      remark: form.remark.trim() || null,
    }

    const roleAssignment = rolesReady.value ? { roles: rolePayload() } : null
    let createdId: number | null = null
    try {
      if (props.activity) {
        await updateActivity(props.activity.id, payload)
        // 覆盖式保存：清空身份 = 本活动不区分身份，回落到兜底 PU
        if (roleAssignment) await assignActivityPuRoles(props.activity.id, roleAssignment)
        toast.success('活动已保存')
      } else {
        if (props.isAdmin) payload.collegeId = form.collegeId
        createdId = await createActivity(payload)
        if (roleAssignment && roleAssignment.roles.length) {
          await assignActivityPuRoles(createdId, roleAssignment)
        }
        toast.success('活动已创建（草稿），发布后学生可见')
      }
      emit('saved')
      close()
    } catch (error) {
      if (createdId !== null) {
        // 活动已落库：档位失败不能再让用户点一次「创建」，否则会生成重复活动
        toast.warning('活动已创建，但 PU 档位未保存成功，请在活动详情中重新配置')
        emit('saved')
        close()
      } else if (!(error instanceof BizError)) {
        formError.value = error instanceof Error ? error.message : '保存失败，请稍后重试'
      }
    }
  })
}
</script>

<template>
  <dialog ref="dialogRef" class="crud-dialog activity-form" aria-labelledby="activity-form-title" @close="onDialogClose">
    <form class="crud-dialog__body" novalidate @submit.prevent="submit">
      <header class="crud-dialog__header">
        <div>
          <h2 id="activity-form-title" class="crud-dialog__title">
            {{ isEdit ? '编辑活动' : '新增活动' }}
          </h2>
          <p class="crud-dialog__desc">
            创建后为草稿；发布前学生看不到。报名截止 ≤ 开始时间 &lt; 结束时间。
          </p>
        </div>
        <button type="button" class="crud-dialog__close" aria-label="关闭" @click="close">×</button>
      </header>

      <div class="crud-form">
        <AppInput v-model="form.title" label="活动标题" required :maxlength="100" placeholder="如：2026 年秋季运动会" />

        <div class="activity-form__grid">
          <label class="crud-field">
            <span>活动类别</span>
            <select v-model.number="form.category">
              <option v-for="item in CATEGORY_OPTIONS" :key="item.value" :value="item.value">
                {{ item.label }}
              </option>
            </select>
          </label>
          <label class="crud-field">
            <span>所属学年 <b aria-hidden="true">*</b></span>
            <select v-model="form.academicYear" :disabled="yearLocked">
              <option v-for="year in yearOptions" :key="year" :value="year">{{ year }}</option>
            </select>
            <small class="crud-hint">
              {{ yearLocked ? '活动已发布，学年不可变更' : '默认当前学年；本活动产生的 PU 归入该学年' }}
            </small>
          </label>
          <AppInput v-model="form.location" label="活动地点" :maxlength="100" placeholder="如：东区体育场" />
        </div>

        <div class="activity-form__grid">
          <label class="crud-field">
            <span>报名截止时间 <b aria-hidden="true">*</b></span>
            <input v-model="form.signupDeadline" type="datetime-local" required>
          </label>
          <label class="crud-field">
            <span>活动开始时间 <b aria-hidden="true">*</b></span>
            <input v-model="form.startTime" type="datetime-local" required>
          </label>
          <label class="crud-field">
            <span>活动结束时间 <b aria-hidden="true">*</b></span>
            <input v-model="form.endTime" type="datetime-local" required>
          </label>
          <AppInput v-model="form.capacity" label="名额上限" inputmode="numeric" hint="留空或 0 表示不限" />
        </div>

        <div v-if="isAdmin || orgOptions.length" class="activity-form__grid">
          <label v-if="isAdmin" class="crud-field">
            <span>主办学院 <b v-if="!isEdit" aria-hidden="true">*</b></span>
            <select v-model.number="form.collegeId" :disabled="isEdit">
              <option :value="null">请选择学院</option>
              <option v-for="item in collegeOptions" :key="item.id" :value="item.id">
                {{ item.collegeName }}
              </option>
            </select>
            <small class="crud-hint">{{ isEdit ? '活动归属以创建时为准，编辑不可变更' : '管理员创建必须指定主办学院' }}</small>
          </label>

          <label v-if="orgOptions.length" class="crud-field">
            <span>主办组织 <b v-if="requiresOrg" aria-hidden="true">*</b></span>
            <select v-model.number="form.orgUnitId">
              <option :value="null">{{ requiresOrg ? '请选择你负责的组织' : '不指定（学院/校级活动）' }}</option>
              <option v-for="item in orgOptions" :key="item.unitId" :value="item.unitId">
                {{ item.unitName }}（{{ item.myRoleText }}）
              </option>
            </select>
          </label>
        </div>

        <fieldset class="crud-field activity-form__pu">
          <legend>PU 与签到设置</legend>
          <div class="activity-form__grid">
            <AppInput v-model="form.puScore" label="兜底 PU 分值" inputmode="decimal" hint="0~20，0.5 步进；开放档位时以档位为准" />
            <label class="crud-check activity-form__checkout">
              <input v-model="form.needCheckout" type="checkbox">
              <span>需要签退（签退成功才计分）</span>
            </label>
          </div>

          <div class="activity-form__roles">
            <div class="activity-form__roles-head">
              <span>参与身份</span>
              <small v-if="roleLoading">正在加载…</small>
            </div>
            <p v-if="roleError" class="crud-form-error" role="alert">{{ roleError }}</p>
            <p v-else-if="!roleLoading && !roleDrafts.length" class="crud-hint">
              暂未设置参与身份；学生报名时不选身份，按兜底 PU 分值计分。
            </p>
            <ul v-if="roleDrafts.length" class="activity-form__role-list">
              <li v-for="(row, index) in roleDrafts" :key="row.key" class="activity-form__role">
                <label class="activity-form__role-name">
                  <span class="visually-hidden">第 {{ index + 1 }} 个参与身份名称</span>
                  <input
                    v-model="row.roleName"
                    type="text"
                    maxlength="30"
                    placeholder="如：观众 / 参赛者 / 志愿者"
                  >
                </label>
                <label class="activity-form__role-score">
                  <span class="visually-hidden">{{ row.roleName || `第 ${index + 1} 个身份` }}的分值</span>
                  <input v-model="row.score" type="number" min="0" max="20" step="0.5">
                  <small>分</small>
                </label>
                <button
                  type="button"
                  class="activity-form__role-remove"
                  :aria-label="`删除第 ${index + 1} 个参与身份`"
                  @click="removeRoleDraft(row.key)"
                >
                  删除
                </button>
              </li>
            </ul>
            <div class="activity-form__roles-actions">
              <AppButton type="button" size="s" variant="ghost" @click="addRoleDraft">＋ 添加参与身份</AppButton>
              <small class="crud-hint">
                名称和分值均可自定义，学生报名时选择；不添加任何身份则按兜底 PU 计分。
              </small>
            </div>
          </div>

          <details class="activity-form__advanced">
            <summary>签到 / 签退时间窗（分钟，默认即可）</summary>
            <div class="activity-form__grid">
              <AppInput v-model="form.checkinAdvance" label="可提前签到" inputmode="numeric" />
              <AppInput v-model="form.checkinDelay" label="可延后签到" inputmode="numeric" />
              <AppInput v-model="form.checkoutAdvance" label="可提前签退" inputmode="numeric" />
              <AppInput v-model="form.checkoutDelay" label="可延后签退" inputmode="numeric" />
            </div>
          </details>
        </fieldset>

        <label class="crud-field">
          <span>活动详情</span>
          <textarea v-model="form.content" class="activity-form__textarea" rows="4" maxlength="2000" />
        </label>

        <AppInput v-model="form.remark" label="备注" :maxlength="255" hint="仅管理者可见，可留空" />
      </div>

      <p v-if="formError" class="crud-form-error" role="alert">{{ formError }}</p>

      <footer class="crud-dialog__footer">
        <AppButton variant="ghost" @click="close">取消</AppButton>
        <AppButton type="submit" variant="primary" :loading="saving">
          {{ isEdit ? '保存' : '创建草稿' }}
        </AppButton>
      </footer>
    </form>
  </dialog>
</template>

<style scoped>
.activity-form {
  width: min(46rem, calc(100vw - 2rem));
}

/* 表单较长：操作按钮吸底，滚到任何位置都能直接提交/取消 */
.activity-form .crud-dialog__footer {
  position: sticky;
  bottom: calc(-1 * var(--space-5));
  z-index: 1;
  margin: 0 calc(-1 * var(--space-5)) calc(-1 * var(--space-5));
  padding: var(--space-3) var(--space-5);
  background: var(--color-bg-surface);
  border-top: 1px solid var(--color-border-subtle);
}

.activity-form__grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 13rem), 1fr));
  gap: var(--space-4);
}

.activity-form__grid input[type='datetime-local'] {
  min-height: 2.5rem;
  padding: 0 var(--space-3);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

.activity-form__grid input[type='datetime-local']:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
}

.activity-form__grid b {
  color: var(--color-danger-text);
}

.activity-form__pu {
  gap: var(--space-3);
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s);
}

.activity-form__checkout {
  align-self: end;
}

.activity-form__roles {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding-top: var(--space-2);
  border-top: 1px dashed var(--color-border-subtle);
}

.activity-form__roles-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
}

.activity-form__role-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.activity-form__role {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
}

.activity-form__role-name {
  flex: 1 1 12rem;
}

.activity-form__role-name input,
.activity-form__role-score input {
  min-height: 2.25rem;
  padding: 0 var(--space-2);
  font: inherit;
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

.activity-form__role-name input {
  width: 100%;
}

.activity-form__role-name input:focus-visible,
.activity-form__role-score input:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
}

.activity-form__role-score {
  display: flex;
  align-items: center;
  gap: var(--space-1);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.activity-form__role-score input {
  width: 5rem;
}

.activity-form__role-remove {
  min-height: 2.25rem;
  padding: 0 var(--space-2);
  color: var(--color-danger-text);
  font-size: var(--font-size-s);
  border-radius: var(--radius-s);
}

.activity-form__roles-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
}

.activity-form__roles-actions .crud-hint {
  flex: 1 1 14rem;
}

.activity-form__advanced {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.activity-form__advanced summary {
  cursor: pointer;
  min-height: 2rem;
  line-height: 2rem;
}

.activity-form__advanced[open] summary {
  margin-bottom: var(--space-2);
}

.activity-form__textarea {
  width: 100%;
  padding: var(--space-3);
  font: inherit;
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
  resize: vertical;
}

.activity-form__textarea:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
}
</style>
