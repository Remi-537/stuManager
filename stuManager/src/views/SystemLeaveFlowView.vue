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
import { computed, nextTick, onMounted, reactive, ref, useId } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppInput from '@/components/AppInput.vue'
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
  id: number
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
const activeId = ref<number | null>(null)
const activeIndex = computed(() => form.levels.findIndex(level => level.id === activeId.value))
const activeLevel = computed(() => form.levels[activeIndex.value])
const editorId = useId()
const editor = ref<HTMLElement | null>(null)
let nextLevelId = 0

const roleOptions = computed(() =>
  APPROVER_ROLE_CODES.map((code) => ({
    code,
    name: roles.value.find((role) => role.roleCode === code)?.roleName ?? code,
  })),
)

const roleName = (code: string): string =>
  roleOptions.value.find((item) => item.code === code)?.name ?? code

async function load(): Promise<void> {
  const previousIndex = Math.max(0, activeIndex.value)
  loading.value = true
  error.value = null
  try {
    const [levels, roleList] = await Promise.all([fetchFlowLevels(), fetchRoles()])
    roles.value = roleList
    form.levels = levels.map((level) => ({
      id: ++nextLevelId,
      roleCodes: [...level.roleCodes],
      maxDays: level.maxDays === null ? '' : String(level.maxDays),
    }))
    activeId.value = form.levels[Math.min(previousIndex, form.levels.length - 1)]?.id ?? null
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('流程配置加载失败')
  } finally {
    loading.value = false
  }
}

function addLevel(): void {
  if (form.levels.length >= 10 || saving.value || loading.value) return
  const last = form.levels[form.levels.length - 1]
  if (last && last.maxDays.trim() === '') {
    const previous = Number(form.levels.at(-2)?.maxDays || 0)
    if (previous < 30) last.maxDays = String(Math.min(30, Math.max(7, previous + 1)))
  }
  const level = { id: ++nextLevelId, roleCodes: [], maxDays: '' }
  form.levels.push(level)
  activeId.value = level.id
  formError.value = ''
  void nextTick(() => editor.value?.focus({ preventScroll: true }))
}

function removeLevel(index: number): void {
  if (form.levels.length <= 1) return   // 至少留一级（后端也要求 ≥1）
  const removed = form.levels[index]
  form.levels.splice(index, 1)
  if (removed?.id === activeId.value) {
    activeId.value = form.levels[Math.min(index, form.levels.length - 1)]?.id ?? null
  }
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
function validate(): { message: string; level?: LevelForm } | null {
  if (!form.levels.length) return { message: '至少需要一个审批节点' }
  if (form.levels.length > 10) return { message: '审批节点最多 10 个' }
  let previous: number | null = null
  for (let i = 0; i < form.levels.length; i++) {
    const level = form.levels[i]
    const isLast = i === form.levels.length - 1
    if (!level.roleCodes.length) return { level, message: `第 ${i + 1} 级至少要选择一个审批角色` }
    const raw = level.maxDays.trim()
    if (raw === '') {
      if (!isLast) return { level, message: '只有最后一级可以不设天数上限' }
      continue
    }
    const value = Number(raw)
    if (!Number.isFinite(value) || value < 0 || value > 30) {
      return { level, message: `第 ${i + 1} 级的天数上限需为 0~30 之间的数字` }
    }
    if (previous !== null && value <= previous) {
      return { level, message: `第 ${i + 1} 级的天数上限应大于上一级` }
    }
    previous = value
  }
  return null
}

async function save(): Promise<void> {
  if (loading.value || saving.value || !canUpdate.value) return
  const invalid = validate()
  if (invalid) {
    formError.value = invalid.message
    if (invalid.level) activeId.value = invalid.level.id
    await nextTick()
    editor.value?.focus()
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
  <div class="advanced-page flow-config">
    <header class="advanced-toolbar flow-config__head reveal">
      <h1>请假流程配置</h1>
      <div class="advanced-toolbar__spacer" />
      <AppRefreshButton label="刷新流程配置" :loading="loading" :disabled="saving" @click="load" />
      <AppButton v-if="canUpdate" icon="plus" :disabled="loading || saving || form.levels.length >= 10" @click="addLevel">添加节点</AppButton>
      <AppButton v-if="canUpdate" variant="primary" :loading="saving" :disabled="loading || Boolean(error)" @click="save">保存配置</AppButton>
    </header>

    <AppSkeleton v-if="loading && !form.levels.length" :lines="5" height="3rem" />
    <AppErrorState v-else-if="error" :error="error" title="流程配置加载失败" @retry="load" />
    <AppEmptyState v-else-if="!form.levels.length" class="advanced-panel m-surface" title="尚未配置审批节点" icon="branch" />
    <div v-else class="flow-config__layout">
      <section class="flow-tree m-surface" aria-label="审批顺序">
        <h2>审批顺序</h2>
        <TransitionGroup name="flow-order" tag="ol" class="flow-tree__list">
          <li v-for="(level, index) in form.levels" :key="level.id" class="flow-tree__item">
            <button
              type="button"
              class="flow-tree__node"
              :aria-controls="editorId"
              :aria-pressed="level.id === activeId"
              @click="activeId = level.id"
            >
              <span class="flow-tree__index">{{ index + 1 }}</span>
              <span class="flow-tree__summary">
                <strong>{{ level.roleCodes.map(roleName).join('、') || '选择审批角色' }}</strong>
                <small>{{ level.maxDays.trim() ? '≤ ' + level.maxDays + ' 天' : index === form.levels.length - 1 ? '不限天数' : '未设上限' }}</small>
              </span>
              <AppIcon name="chevronRight" :size="16" />
            </button>
          </li>
        </TransitionGroup>
      </section>

      <section :id="editorId" ref="editor" class="flow-editor m-surface" tabindex="-1" aria-label="审批节点设置">
        <Transition name="flow-editor" mode="out-in">
          <div v-if="activeLevel" :key="activeLevel.id" class="flow-editor__node">
            <header class="advanced-toolbar flow-editor__head">
              <h2>第 {{ activeIndex + 1 }} 级审批</h2>
              <div class="advanced-toolbar__spacer" />
              <AppButton size="s" variant="ghost" :disabled="activeIndex === 0 || !canUpdate || saving || loading" @click="moveLevel(activeIndex, -1)">上移</AppButton>
              <AppButton size="s" variant="ghost" :disabled="activeIndex === form.levels.length - 1 || !canUpdate || saving || loading" @click="moveLevel(activeIndex, 1)">下移</AppButton>
              <AppButton size="s" variant="ghost" class="flow-editor__remove" :disabled="form.levels.length <= 1 || !canUpdate || saving || loading" @click="removeLevel(activeIndex)">删除</AppButton>
            </header>
            <fieldset class="flow-editor__roles" :disabled="!canUpdate || saving || loading">
              <legend>审批角色</legend>
              <label v-for="option in roleOptions" :key="option.code" class="flow-editor__role">
                <input
                  type="checkbox"
                  :checked="activeLevel.roleCodes.includes(option.code)"
                  @change="toggleRole(activeLevel, option.code)"
                >
                {{ option.name }}
              </label>
            </fieldset>
            <AppInput
              v-model="activeLevel.maxDays"
              label="本级天数上限"
              :name="'level-' + activeLevel.id + '-max-days'"
              inputmode="decimal"
              :placeholder="activeIndex === form.levels.length - 1 ? '不限天数' : '请输入天数'"
              :disabled="!canUpdate || saving || loading"
              @update:model-value="formError = ''"
            />
          </div>
        </Transition>
        <p v-if="formError" class="crud-form-error flow-editor__error" role="alert">{{ formError }}</p>
      </section>
    </div>
  </div>
</template>

<style scoped>
.flow-config__head h1 { margin: 0; font-size: 24px; }
.flow-config__layout { display: grid; grid-template-columns: minmax(230px, 330px) minmax(0, 1fr); gap: 16px; align-items: start; }
.flow-tree,
.flow-editor { padding: 18px; border-radius: var(--r-lg); }
.flow-tree h2, .flow-editor h2 { margin: 0; font-size: 16px; }
.flow-tree__list { position: relative; margin: 14px 0 0; padding: 0; list-style: none; }
.flow-tree__item { position: relative; padding-block-end: 13px; }
.flow-tree__item:last-child { padding-block-end: 0; }
.flow-tree__item:not(:last-child)::after {
  content: '';
  position: absolute;
  inset-block: 100% auto;
  inset-inline-start: 26px;
  height: 13px;
  translate: 0 -100%;
  border-inline-start: 2px solid var(--line-strong);
}
.flow-tree__node {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  min-height: 58px;
  padding: 8px 10px;
  border: 1px solid var(--line-strong);
  border-radius: var(--r-sm);
  color: var(--ink);
  background: var(--surface-solid);
  text-align: start;
  cursor: pointer;
}
.flow-tree__node[aria-pressed="true"] { border-color: var(--blue); background: var(--blue-soft); }
.flow-tree__index {
  display: grid;
  place-items: center;
  flex: 0 0 30px;
  height: 30px;
  border-radius: 50%;
  background: var(--groove-bg);
  font-variant-numeric: tabular-nums;
}
.flow-tree__node[aria-pressed="true"] .flow-tree__index { color: #fff; background: var(--blue-hover); }
.flow-tree__summary { display: grid; gap: 3px; flex: 1; overflow-wrap: anywhere; }
.flow-tree__summary small { color: var(--ink-muted); }
.flow-editor__node { display: grid; gap: 18px; }
.flow-editor__head { padding-block-end: 12px; border-bottom: 1px solid var(--line); }
.flow-editor__remove:not(:disabled) { color: var(--color-danger-text); }
.flow-editor__roles { display: flex; flex-wrap: wrap; gap: 8px; margin: 0; padding: 0; border: 0; }
.flow-editor__roles legend { margin-block-end: 8px; font-weight: 600; }
.flow-editor__role {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 10px;
  border: 1px solid var(--line-strong);
  border-radius: var(--r-xs);
  cursor: pointer;
}
.flow-editor__role:has(input:checked) { border-color: var(--blue); background: var(--blue-soft); }
.flow-editor__error { margin-block-start: 16px; }

@media (prefers-reduced-motion: no-preference) {
  .flow-order-move, .flow-order-enter-active, .flow-order-leave-active,
  .flow-editor-enter-active, .flow-editor-leave-active {
    transition: transform 220ms var(--ease-premium), opacity 160ms ease;
  }
  .flow-order-leave-active { position: absolute; width: 100%; pointer-events: none; }
  .flow-order-enter-from, .flow-order-leave-to { opacity: 0; transform: translateY(-5px); }
  .flow-editor-enter-from, .flow-editor-leave-to { opacity: 0; transform: translateX(6px); }
}
@media (max-width: 760px) {
  .flow-config__layout { grid-template-columns: minmax(0, 1fr); }
}
</style>
