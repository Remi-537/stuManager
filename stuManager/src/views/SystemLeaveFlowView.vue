<script setup lang="ts">
/**
 * 请假流程配置（系统管理 → M2）—— ：**层级数不限，每级可配角色与天数上限**。
 *
 * 【这一页在回答什么】这单该谁批、批到第几级，例如：
 *   第 1 级：辅导员 —— 负责 ≤3 天（3 天以内本级通过即结束）
 *   第 2 级：学工书记 —— 负责 ≤7 天
 *   第 3 级：院长 —— 不设上限（必须是最后一级）
 * 学生请假 5 天 ⇒ 依次经过第 1、2 级；请假 2 天 ⇒ 第 1 级通过即结束。
 *
 * 【不是摆设】后端 LeaveApplyServiceImpl 真读这张配置表：
 *   改角色 → 该级立刻换人；改天数 → 升级点跟着变（已有单元测试覆盖）。
 *
 * 【规则（前后端同口径，后端会再校验一次）】
 *   ① 每级至少一个角色；可选角色只有有"审批数据范围"的辅导员/院长/学工书记；
 *   ② 天数上限必须逐级递增（否则后一级永远进不去）；
 *   ③ 只有最后一级可以不设上限（中间级别留空 = 后级成为死配置）。
 *
 * 【兜底改不掉】管理员与院长在角色闸里恒放行；页面明确写出来，并说明流程图会给兜底人标注「（兜底）」。
 */
import { computed, onMounted, reactive, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppInput from '@/components/AppInput.vue'
import AdminWorkspaceHeader from '@/components/admin/AdminWorkspaceHeader.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { fetchFlowLevels, saveFlowLevels } from '@/api/endpoints/leave'
import { fetchRoles, type RoleVO } from '@/api/endpoints/role'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'

const toast = useToast()
const userStore = useUserStore()
const canUpdate = computed(() => userStore.hasPerm('system:config:update'))

/**
 * 允许被配置成审批人的角色：只有这三个角色有"审批"语义的数据范围
 * （辅导员=本班、院长/学工书记=本院）。学生/学生管理员/社团负责人配了也批不了（数据范围复核会 404）。
 * 管理员是硬编码兜底角色，不放进选项（免得看起来像"可选审批人"）。
 */
const APPROVER_ROLE_CODES = ['counselor', 'dean', 'secretary'] as const

interface LevelForm {
  roleCodes: string[]
  /** 天数上限（字符串便于输入框绑定；空串 = 不设上限，仅最后一级允许） */
  maxDays: string
}

const loading = ref(false)
const error = ref<Error | null>(null)
const roles = ref<RoleVO[]>([])
const form = reactive<{ levels: LevelForm[] }>({ levels: [] })
const formError = ref('')
const { pending: saving, guard } = useSubmitGuard()

const roleOptions = computed(() =>
  APPROVER_ROLE_CODES.map((code) => ({
    code,
    name: roles.value.find((role) => role.roleCode === code)?.roleName ?? code,
  })),
)

const roleName = (code: string): string =>
  roleOptions.value.find((item) => item.code === code)?.name ?? code

/** 当前生效的流程摘要（卡片副标题）：第1级 辅导员（≤3 天） → 第2级 学工书记（不限） */
const currentSummary = computed(() => {
  if (!form.levels.length) return '（未配置）'
  return form.levels
    .map((level, index) => {
      const roleText = level.roleCodes.map(roleName).join('、') || '未选择角色'
      const limit = level.maxDays.trim() === '' ? '不限' : `≤${level.maxDays} 天`
      return `第${index + 1}级 ${roleText}（${limit}）`
    })
    .join(' → ')
})

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const [levels, roleList] = await Promise.all([fetchFlowLevels(), fetchRoles()])
    roles.value = roleList
    form.levels = levels.map((level) => ({
      roleCodes: [...level.roleCodes],
      maxDays: level.maxDays === null ? '' : String(level.maxDays),
    }))
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('流程配置加载失败')
  } finally {
    loading.value = false
  }
}

function addLevel(): void {
  const last = form.levels[form.levels.length - 1]
  // 新级别接在最后：把原来的"不设上限"改成有上限，否则新级别永远进不去
  if (last && last.maxDays.trim() === '') last.maxDays = '7'
  form.levels.push({ roleCodes: [], maxDays: '' })
  formError.value = ''
}

function removeLevel(index: number): void {
  if (form.levels.length <= 1) return   // 至少留一级（后端也要求 ≥1）
  form.levels.splice(index, 1)
  formError.value = ''
}

function moveLevel(index: number, delta: number): void {
  const target = index + delta
  if (target < 0 || target >= form.levels.length) return
  const [item] = form.levels.splice(index, 1)
  form.levels.splice(target, 0, item)
  formError.value = ''
}

function toggleRole(level: LevelForm, code: string): void {
  const index = level.roleCodes.indexOf(code)
  if (index >= 0) level.roleCodes.splice(index, 1)
  else level.roleCodes.push(code)
  formError.value = ''
}

/** 与后端 LeaveFlowLevelServiceImpl.validate 同口径的前端预校验（后端仍会再校验一次） */
function validate(): string {
  if (!form.levels.length) return '至少需要一个审批层级'
  if (form.levels.length > 10) return '层级最多 10 级（再多流程图就看不清了）'
  let previous: number | null = null
  for (let i = 0; i < form.levels.length; i++) {
    const level = form.levels[i]
    const isLast = i === form.levels.length - 1
    if (!level.roleCodes.length) return `第 ${i + 1} 级至少要选择一个审批角色`
    const raw = level.maxDays.trim()
    if (raw === '') {
      if (!isLast) return '只有最后一级可以不设天数上限'
      continue
    }
    const value = Number(raw)
    if (!Number.isFinite(value) || value < 0 || value > 30) {
      return `第 ${i + 1} 级的天数上限需为 0~30 之间的数字`
    }
    if (previous !== null && value <= previous) {
      return `天数上限必须逐级递增（第 ${i + 1} 级不大于上一级）`
    }
    previous = value
  }
  return ''
}

async function save(): Promise<void> {
  const invalid = validate()
  if (invalid) {
    formError.value = invalid
    return
  }
  await guard(async () => {
    formError.value = ''
    try {
      await saveFlowLevels(
        form.levels.map((level) => ({
          roleCodes: level.roleCodes,
          maxDays: level.maxDays.trim() === '' ? null : Number(level.maxDays),
        })),
      )
      toast.success('请假审批流程已保存')
      await load()   // 写后回读：以服务端为准（含级别序号重排）
    } catch (caught) {
      formError.value = caught instanceof Error ? caught.message : '保存失败，请稍后重试'
    }
  })
}

onMounted(load)
</script>

<template>
  <div class="flow-config">
    <AdminWorkspaceHeader
      title="请假流程配置"
      description="按级别配置请假审批：每一级由哪些身份审批、负责到多少天，超过则自动进入下一级。"
    >
      <template #actions>
        <AppRefreshButton label="刷新流程配置" :loading="loading" @click="load" />
        <AppButton v-if="canUpdate" icon="plus" @click="addLevel">增加一级</AppButton>
        <AppButton variant="primary" :loading="saving" :disabled="!canUpdate" @click="save">
          保存配置
        </AppButton>
      </template>
    </AdminWorkspaceHeader>

    <AppSkeleton v-if="loading && !form.levels.length" :lines="6" height="2.5rem" />
    <AppErrorState v-else-if="error" :error="error" title="流程配置加载失败" @retry="load" />

    <template v-else>
      <AppCard class="config-card" divided>
        <template #title>审批层级</template>
        <template #description>当前生效：{{ currentSummary }}</template>

        <p v-if="formError" class="form-error" role="alert">{{ formError }}</p>

        <AppEmptyState
          v-if="!form.levels.length"
          compact
          icon="branch"
          title="尚未配置审批层级"
          description="点击右上角「增加一级」开始配置；至少要有一级审批。"
        />

        <ol v-else class="levels">
          <li v-for="(level, index) in form.levels" :key="index" class="level">
            <div class="level__head">
              <span class="level__badge">第 {{ index + 1 }} 级</span>
              <span v-if="index === 0" class="level__tag">学生提交后先由本级审批</span>
              <span v-if="index === form.levels.length - 1" class="level__tag level__tag--last">
                最后一级（可不设天数上限）
              </span>
              <div class="level__ops">
                <AppButton
                  size="s"
                  variant="ghost"
                  icon="chevronLeft"
                  aria-label="上移该级别"
                  :disabled="index === 0 || !canUpdate"
                  @click="moveLevel(index, -1)"
                />
                <AppButton
                  size="s"
                  variant="ghost"
                  icon="chevronRight"
                  aria-label="下移该级别"
                  :disabled="index === form.levels.length - 1 || !canUpdate"
                  @click="moveLevel(index, 1)"
                />
                <AppButton
                  size="s"
                  variant="danger"
                  :disabled="form.levels.length <= 1 || !canUpdate"
                  @click="removeLevel(index)"
                >
                  删除
                </AppButton>
              </div>
            </div>

            <div class="level__body">
              <fieldset class="level__roles" :disabled="!canUpdate || saving">
                <legend>审批角色 <span class="level__required" aria-hidden="true">*</span></legend>
                <div class="config-options">
                  <label v-for="option in roleOptions" :key="`${index}-${option.code}`" class="config-option">
                    <input
                      type="checkbox"
                      :name="`level-${index + 1}-${option.code}`"
                      :checked="level.roleCodes.includes(option.code)"
                      :disabled="!canUpdate || saving"
                      @change="toggleRole(level, option.code)"
                    >
                    <span>{{ option.name }}</span>
                  </label>
                </div>
              </fieldset>

              <div class="level__days">
                <AppInput
                  v-model="level.maxDays"
                  label="本级负责天数上限"
                  :name="`level-${index + 1}-max-days`"
                  inputmode="numeric"
                  :placeholder="index === form.levels.length - 1 ? '留空 = 不设上限' : '如 3'"
                  :hint="
                    index === form.levels.length - 1
                      ? '留空表示本级可批任意天数（只能是最后一级）'
                      : '请假天数超过该值 → 自动进入下一级'
                  "
                  :disabled="!canUpdate || saving"
                />
              </div>
            </div>
          </li>
        </ol>
      </AppCard>

      <AppCard class="config-card" divided>
        <template #title>生效规则（不静默的说明）</template>
        <ul class="rules">
          <li>
            <AppIcon name="info" :size="16" />
            <span>
              <strong>配置的是角色，具体到人按数据范围算</strong>：辅导员=本人所带班级的学生，
              院长/学工书记=本院学生，管理员=全部。请假流程图会用真实姓名列出"这单该谁批"。
            </span>
          </li>
          <li>
            <AppIcon name="info" :size="16" />
            <span>
              <strong>天数上限逐级递增</strong>：例如 第1级 ≤3 天、第2级 ≤7 天、第3级不限 ——
              请假 5 天依次经过第 1、2 级；请假 2 天在第 1 级通过即结束。
            </span>
          </li>
          <li>
            <AppIcon name="info" :size="16" />
            <span>
              <strong>兜底角色改不掉</strong>：管理员（系统最高权限）与院长（业务兜底）在任意级别都恒放行；
              流程图会给这些人标注「（兜底）」，不会让你以为"名单外的人批不了"。
            </span>
          </li>
          <li>
            <AppIcon name="warning" :size="16" />
            <span>
              <strong>已提交的申请不受影响</strong>：单据停在原来那一级，改配置只影响之后的审批动作与新提交的申请；
              若把某一级删掉而恰好有单据停在那里，审批会被明确拒绝并提示联系管理员（不会静默卡单）。
            </span>
          </li>
        </ul>
      </AppCard>
    </template>
  </div>
</template>

<style scoped>
.flow-config {
  max-width: 1100px;
}

.config-card + .config-card {
  margin-top: var(--space-5);
}

.levels {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  margin: 0;
  padding: 0;
  list-style: none;
}

.level {
  padding: var(--space-4);
  background: var(--color-bg-canvas);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
}

.level__head {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  flex-wrap: wrap;
  margin-bottom: var(--space-3);
}

.level__badge {
  padding: var(--space-1) var(--space-3);
  color: var(--color-text-inverse);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  background: var(--color-brand);
  border-radius: var(--radius-pill);
}

.level__tag {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.level__tag--last {
  color: var(--color-success-text);
}

.level__ops {
  display: flex;
  gap: var(--space-1);
  margin-left: auto;
}

.level__body {
  display: grid;
  grid-template-columns: minmax(0, 2fr) minmax(14rem, 1fr);
  gap: var(--space-4);
  align-items: start;
}

.level__roles {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  border: 0;
}

.level__roles legend {
  padding: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
}

.level__required {
  color: var(--color-danger-text);
}

.config-options {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

.config-option {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  min-height: 36px;
  padding: var(--space-1) var(--space-3);
  color: var(--color-text-primary);
  font-size: var(--font-size-s);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-pill);
}

.config-option input {
  width: 16px;
  height: 16px;
}

.rules {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  margin: 0;
  padding: 0;
  list-style: none;
}

.rules li {
  display: flex;
  align-items: flex-start;
  gap: var(--space-2);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  line-height: var(--line-height-relaxed);
}

.rules strong {
  color: var(--color-text-primary);
}

.form-error {
  margin: 0 0 var(--space-4);
  padding: var(--space-3);
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
  border-radius: var(--radius-s);
}

@media (max-width: 900px) {
  .level__body {
    grid-template-columns: 1fr;
  }
}
</style>
