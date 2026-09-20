<script setup lang="ts">
/**
 * 我的入党（/my-party）—— 学生端入党流程。第 49 课的"五阶段三十九步材料图片审核制"。
 *
 * 【学生在这一页做什么】
 *   ① 还没有档案（群众）→ 递交入党申请书（上传申请书照片，后端一步完成建档 + 开阶段1 + 登记材料）；
 *   ② 已有档案 → 看六节点进度条与五张阶段卡，为**当前阶段**的每一步上传材料（≤9 张/步）；
 *   ③ 必答步骤齐了 → 「提交阶段审核」把阶段交给老师（提交后冻结，不能再改）；
 *   ④ 材料被打回 → 阶段自动退回"进行中"，按老师的意见重新上传再提交。
 *
 * 【为什么不用前端硬拦截】"材料未齐全：×、×"是后端契约文案（docs/19 铁律），
 * 前端只做**提示**（列出本阶段还差哪几步），点提交仍以后端判定为准，避免两套规则打架。
 *
 * 【冻结与锁定（后端规则，前端如实反映）】
 *   - 阶段已提交待审 ⇒ 整阶段冻结（不能传/改/删）；
 *   - 材料已通过审核 ⇒ 该张锁定（要改需联系老师）；
 *   - 只能操作**当前阶段**的步骤（未到的阶段不可上传）。
 */
import { computed, onMounted, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppInput from '@/components/AppInput.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { uploadFile } from '@/api/endpoints/file'
import {
  addPartyMaterial,
  applyParty,
  deletePartyMaterial,
  fetchMyDevelop,
  submitPartyStage,
  updatePartyMaterial,
  type PartyDevelopDetailVO,
  type PartyDevelopStageVO,
  type PartyDevelopStepVO,
  type PartyMaterialVO,
} from '@/api/endpoints/party'
import { useConfirm } from '@/composables/useConfirm'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { formatDateTime } from '@/utils/format'

const toast = useToast()
const confirm = useConfirm()

/** 每步材料上限（与后端 PartyServiceImpl.MAX_MATERIALS_PER_STEP 一致，仅用于提示） */
const MAX_PER_STEP = 9

// ---------------------------------------------------------------------------
// 取数
// ---------------------------------------------------------------------------
const detail = ref<PartyDevelopDetailVO | null>(null)
const loading = ref(false)
const error = ref<Error | null>(null)

async function reload(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    // 无档案时后端返回 data=null（不是错误）——据此切到"递交入党申请书"引导
    detail.value = await fetchMyDevelop()
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('入党流程加载失败')
  } finally {
    loading.value = false
  }
}

const currentStage = computed<PartyDevelopStageVO | null>(() => {
  if (!detail.value?.currentStage) return null
  return detail.value.stages.find((item) => item.stage === detail.value?.currentStage) ?? null
})

/** 当前阶段是否可编辑（进行中 = 0；待审 = 1 已冻结） */
const editable = computed(
  () => !!currentStage.value && detail.value?.currentStageStatus === 0 && !detail.value?.finished,
)

/** 本阶段"计入必答"但还没传材料的步骤名（群众自动排除"仅团员"步骤） */
const missingSteps = computed<string[]>(() => {
  const stage = currentStage.value
  if (!stage) return []
  return stage.steps
    .filter((step) => step.required === 1 && !step.notApplicable)
    .filter((step) => step.materials.length === 0)
    .map((step) => step.stepName)
})

function stageStatusText(status: number | null | undefined): string {
  if (status === 2) return '已完成'
  if (status === 1) return '待审核'
  if (status === 0) return '进行中'
  return '未到'
}

function stageTone(status: number | null | undefined): string {
  if (status === 2) return 'tag--ok'
  if (status === 1) return 'tag--pending'
  if (status === 0) return 'tag--brand'
  return 'tag--off'
}

function auditTone(status: number | null | undefined): string {
  if (status === 1) return 'tag--ok'
  if (status === 2) return 'tag--danger'
  return 'tag--pending'
}

// ---------------------------------------------------------------------------
// 阶段卡展开/收起（默认只展开当前阶段，避免 39 步一次铺开）
// ---------------------------------------------------------------------------
const expanded = ref<Record<number, boolean>>({})

function isExpanded(stage: PartyDevelopStageVO): boolean {
  if (stage.stage in expanded.value) return expanded.value[stage.stage]
  return stage.stage === detail.value?.currentStage
}

function toggleStage(stage: PartyDevelopStageVO): void {
  expanded.value = { ...expanded.value, [stage.stage]: !isExpanded(stage) }
}

/**
 * 步骤行**不直接显示图片**：点该行右侧「查看材料（N）」弹出该步骤的材料窗口。
 * 弹窗只存 stepId —— 上传/换图/删除后 reload，窗口内容自动跟着刷新，不会拿到旧引用。
 */
const materialsStepId = ref<number | null>(null)
const materialsDialog = ref<HTMLDialogElement | null>(null)

const materialsStep = computed<PartyDevelopStepVO | null>(() => {
  if (materialsStepId.value === null) return null
  for (const stage of detail.value?.stages ?? []) {
    const hit = stage.steps.find((step) => step.stepId === materialsStepId.value)
    if (hit) return hit
  }
  return null
})

function openMaterials(stepId: number): void {
  materialsStepId.value = stepId
  materialsDialog.value?.showModal()
}

function closeMaterials(): void {
  materialsDialog.value?.close()
}

// ---------------------------------------------------------------------------
// 上传材料（当前阶段 + 未冻结 + 非"仅团员不适用"）
// ---------------------------------------------------------------------------
const addInput = ref<HTMLInputElement | null>(null)
const replaceInput = ref<HTMLInputElement | null>(null)
const pendingStep = ref<PartyDevelopStepVO | null>(null)
const pendingMaterial = ref<PartyMaterialVO | null>(null)
const uploadingStepId = ref<number | null>(null)
const replacingId = ref<number | null>(null)

/**
 * 这一步现在能不能上传/换图/删除。
 *
 * 【为什么不只看"阶段进行中"】必须同时限定**就是当前阶段的那几步** ——
 * 已完成的阶段（历史阶段）虽然是"进行中之外"，但 editable 只表达"当前阶段可写"，
 * 若不加阶段归属判断，历史阶段的步骤也会出现「上传材料」按钮，点下去后端必然 400
 * （「当前阶段不包含该步骤，不能上传」）—— 实测踩到过。
 */
const editableStepIds = computed<Set<number>>(() => {
  const ids = new Set<number>()
  const stage = currentStage.value
  if (!editable.value || !stage) return ids
  for (const step of stage.steps) {
    if (!step.notApplicable) ids.add(step.stepId)
  }
  return ids
})

function canEditStep(step: PartyDevelopStepVO): boolean {
  return editableStepIds.value.has(step.stepId)
}

function openAdd(step: PartyDevelopStepVO): void {
  pendingStep.value = step
  addInput.value?.click()
}

function openReplace(material: PartyMaterialVO): void {
  pendingMaterial.value = material
  replaceInput.value?.click()
}

async function onFilesSelected(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const files = [...(input.files ?? [])]
  input.value = ''
  const step = pendingStep.value
  const profileId = detail.value?.profileId
  if (!files.length || !step || !profileId) return
  if (step.materials.length + files.length > MAX_PER_STEP) {
    toast.warning(`「${step.stepName}」最多上传 ${MAX_PER_STEP} 张，当前已有 ${step.materials.length} 张`)
    return
  }
  uploadingStepId.value = step.stepId
  try {
    for (const file of files) {
      const uploaded = await uploadFile(file)
      await addPartyMaterial({
        profileId,
        stepId: step.stepId,
        imageUrl: uploaded.url,   // 原样回传，后端按前缀白名单校验
        title: step.stepName,
      })
    }
    toast.success(`已上传 ${files.length} 张，等待老师审核`)
    await reload()
  } catch (caught) {
    // 重复图/超限/非当前阶段等由后端给明确文案（如「该图片已上传，请勿重复」）
    if (caught instanceof Error) toast.error(caught.message)
  } finally {
    uploadingStepId.value = null
    pendingStep.value = null
  }
}

async function onReplaceSelected(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  const material = pendingMaterial.value
  if (!file || !material) return
  replacingId.value = material.id
  try {
    const uploaded = await uploadFile(file)
    await updatePartyMaterial(material.id, { imageUrl: uploaded.url })
    toast.success('材料已替换，等待老师重新审核')
    await reload()
  } catch (caught) {
    if (caught instanceof Error) toast.error(caught.message)
  } finally {
    replacingId.value = null
    pendingMaterial.value = null
  }
}

async function removeMaterial(material: PartyMaterialVO): Promise<void> {
  const accepted = await confirm.ask({
    title: '删除材料',
    message: `确定删除「${material.stepName ?? '该步骤'}」的这张材料吗？删除后需要重新上传。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!accepted) return
  try {
    await deletePartyMaterial(material.id)
    toast.success('材料已删除')
    await reload()
  } catch (caught) {
    if (caught instanceof Error) toast.error(caught.message)
  }
}

// ---------------------------------------------------------------------------
// 提交阶段审核
// ---------------------------------------------------------------------------
const { pending: submitting, guard: guardSubmit } = useSubmitGuard()

async function submitStage(): Promise<void> {
  const profileId = detail.value?.profileId
  const stage = currentStage.value
  if (!profileId || !stage) return
  const accepted = await confirm.ask({
    title: '提交阶段审核',
    message: `确定提交「${stage.stageText}」的 ${stage.steps.length} 个步骤材料给老师审核吗？提交后本阶段将被冻结，不能再修改。`,
    confirmText: '提交审核',
  })
  if (!accepted) return
  await guardSubmit(async () => {
    try {
      await submitPartyStage(profileId)
      toast.success('已提交，等待老师审核')
      await reload()
    } catch (caught) {
      // 材料未齐全时后端返回「材料未齐全：×、×」，原文透出
      if (caught instanceof Error) toast.error(caught.message)
    }
  })
}

// ---------------------------------------------------------------------------
// 递交入党申请书（还没有档案时）
// ---------------------------------------------------------------------------
const applyDialog = ref<HTMLDialogElement | null>(null)
const applyPreview = ref('')
const applyTitle = ref('入党申请书')
const applyError = ref('')
const applyInput = ref<HTMLInputElement | null>(null)
const uploadingApply = ref(false)
const { pending: applying, guard: guardApply } = useSubmitGuard()

function openApply(): void {
  applyPreview.value = ''
  applyTitle.value = '入党申请书'
  applyError.value = ''
  applyDialog.value?.showModal()
}

function closeApply(): void {
  applyDialog.value?.close()
}

async function onApplyFile(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  uploadingApply.value = true
  applyError.value = ''
  try {
    const uploaded = await uploadFile(file)
    applyPreview.value = uploaded.url
  } catch (caught) {
    applyError.value = caught instanceof Error ? caught.message : '图片上传失败'
  } finally {
    uploadingApply.value = false
  }
}

async function submitApply(): Promise<void> {
  if (!applyPreview.value) {
    applyError.value = '请先上传入党申请书照片'
    return
  }
  await guardApply(async () => {
    applyError.value = ''
    try {
      await applyParty({ imageUrl: applyPreview.value, title: applyTitle.value.trim() || undefined })
      toast.success('入党申请书已递交，进入「入党申请」阶段')
      closeApply()
      await reload()
    } catch (caught) {
      applyError.value = caught instanceof Error ? caught.message : '递交失败，请稍后重试'
    }
  })
}

// ---------------------------------------------------------------------------
// 图片预览
// ---------------------------------------------------------------------------
const previewDialog = ref<HTMLDialogElement | null>(null)
const previewUrl = ref('')
const previewTitle = ref('')

function openPreview(material: PartyMaterialVO): void {
  previewUrl.value = material.imageUrl
  previewTitle.value = `${material.stepName ?? '材料'}${material.title ? ' · ' + material.title : ''}`
  previewDialog.value?.showModal()
}

function closePreview(): void {
  previewDialog.value?.close()
}

onMounted(reload)
</script>

<template>
  <div class="my-party">
    <AppPageHeader
      title="我的入党"
      description="按阶段上传材料，老师审核通过后由学院推进到下一阶段；进度与打回意见都在这里。"
    >
      <template #actions>
        <AppButton icon="refresh" :loading="loading" @click="reload">刷新</AppButton>
      </template>
    </AppPageHeader>

    <AppSkeleton v-if="loading && !detail" :lines="6" height="3rem" />
    <AppErrorState v-else-if="error" :error="error" title="入党流程加载失败" @retry="reload" />

    <!-- 还没有档案：递交入党申请书 -->
    <AppCard v-else-if="!detail" class="apply-card">
      <template #title>还没有入党流程档案</template>
      <template #description>递交入党申请书后，系统会自动为你建立档案并进入「入党申请」阶段</template>
      <div class="apply-guide">
        <span class="apply-guide__icon" aria-hidden="true">
          <AppIcon name="myParty" :size="30" />
        </span>
        <div>
          <p class="apply-guide__lead">入党流程共五个阶段，全程线上递交材料：</p>
          <ol class="apply-guide__steps">
            <li>入党申请（申请书、谈话、公示）</li>
            <li>入党积极分子的确定和培养教育</li>
            <li>发展对象的确定和考察</li>
            <li>预备党员的接收</li>
            <li>预备党员的教育考察和转正</li>
          </ol>
          <p class="apply-guide__hint">
            每份材料都要拍清楚并上传原图；带"必答"的步骤全部传齐后才能提交审核。
          </p>
        </div>
      </div>
      <template #actions>
        <AppButton variant="primary" icon="plus" @click="openApply">递交入党申请书</AppButton>
      </template>
    </AppCard>

    <template v-else>
      <!-- 概览：身份 + 当前阶段 + 支部 -->
      <AppCard class="overview" compact>
        <div class="overview__main">
          <span class="overview__badge">{{ detail.derivedIdentityText ?? '入党申请人' }}</span>
          <div>
            <p class="overview__stage">
              {{ detail.finished ? '流程已完成（正式党员）' : (detail.currentStageText ?? '尚未进入流程') }}
              <span
                v-if="!detail.finished && currentStage"
                class="tag"
                :class="stageTone(detail.currentStageStatus)"
              >
                {{ stageStatusText(detail.currentStageStatus) }}
              </span>
            </p>
            <p class="overview__meta">
              {{ detail.studentName ?? '—' }}（{{ detail.studentNo ?? '—' }}）· {{ detail.collegeName ?? '—' }}
              <template v-if="detail.isLeagueMember === false">· 群众（仅团员步骤自动跳过）</template>
            </p>
          </div>
        </div>
      </AppCard>

      <!-- 六节点进度条：五个阶段 + 完成 -->
      <AppCard class="progress-card" divided>
        <template #title>流程进度</template>
        <template #description>点下方阶段卡可展开查看每一步的材料</template>
        <div class="progress" role="group" aria-label="入党流程进度">
          <div
            v-for="(item, index) in detail.stages"
            :key="item.stage"
            class="progress__node"
            :class="`progress__node--${item.status ?? 'none'}`"
          >
            <span class="progress__dot" aria-hidden="true">{{ index + 1 }}</span>
            <span class="progress__text">{{ item.stageText }}</span>
            <span class="progress__state">{{ stageStatusText(item.status) }}</span>
          </div>
          <div class="progress__node" :class="`progress__node--${detail.finished ? 2 : 'none'}`">
            <span class="progress__dot" aria-hidden="true">✓</span>
            <span class="progress__text">转为正式党员</span>
            <span class="progress__state">{{ detail.finished ? '已完成' : '未到' }}</span>
          </div>
        </div>
      </AppCard>

      <!-- 冻结提示 -->
      <p v-if="detail.currentStageStatus === 1 && !detail.finished" class="notice notice--pending">
        <AppIcon name="clock" :size="16" />
        <span>
          当前阶段已提交待审，材料暂时冻结，等待老师审核。如需修改，请联系辅导员或学工书记打回。
        </span>
      </p>

      <!-- 当前阶段操作区 -->
      <AppCard v-if="currentStage && !detail.finished" class="submit-card" divided>
        <template #title>提交「{{ currentStage.stageText }}」</template>
        <template #description>
          本阶段共 {{ currentStage.steps.length }} 个步骤，其中必答
          {{ currentStage.steps.filter((s) => s.required === 1 && !s.notApplicable).length }} 个
        </template>
        <p v-if="detail.currentStageStatus === 1" class="submit-hint">已提交待审，等待老师审核中。</p>
        <p v-else-if="missingSteps.length" class="submit-hint submit-hint--warn">
          还差这些必答步骤没有材料：{{ missingSteps.join('、') }} —— 传齐后即可提交。
        </p>
        <p v-else class="submit-hint submit-hint--ok">必答步骤材料已齐，可以提交给老师审核了。</p>
        <template #actions>
          <AppButton
            variant="primary"
            :loading="submitting"
            :disabled="detail.currentStageStatus === 1"
            @click="submitStage"
          >
            提交阶段审核
          </AppButton>
        </template>
      </AppCard>

      <!-- 五张阶段卡 -->
      <AppCard
        v-for="item in detail.stages"
        :key="item.stage"
        class="stage-card"
        :class="{ 'stage-card--current': item.stage === detail.currentStage }"
        divided
      >
        <template #title>
          <span class="stage-card__title">
            第 {{ item.stage }} 阶段 · {{ item.stageText }}
            <span class="tag" :class="stageTone(item.status)">{{ stageStatusText(item.status) }}</span>
          </span>
        </template>
        <template #description>
          {{
            item.steps.filter((s) => s.materials.length > 0).length
          }} / {{ item.steps.filter((s) => s.required === 1 && !s.notApplicable).length }} 个必答步骤已上传材料
        </template>
        <template #actions>
          <AppButton size="s" @click="toggleStage(item)">
            {{ isExpanded(item) ? '收起' : '展开' }}
          </AppButton>
        </template>

        <div v-if="isExpanded(item)" class="steps">
          <article v-for="step in item.steps" :key="step.stepId" class="step">
            <header class="step__head">
              <strong>{{ step.stepName }}</strong>
              <span class="tag" :class="step.required === 1 ? 'tag--danger' : 'tag--off'">
                {{ step.required === 1 ? '必答' : '可选' }}
              </span>
              <span v-if="step.onlyLeague === 1 && step.notApplicable" class="tag tag--off">非团员免交</span>
              <span v-if="step.materials.length" class="tag tag--brand">
                已传 {{ step.materials.length }}/{{ MAX_PER_STEP }}
              </span>
              <span v-if="step.timeHint" class="step__hint">{{ step.timeHint }}</span>
            </header>

            <div class="step__actions">
              <AppButton
                v-if="canEditStep(step)"
                size="s"
                variant="primary"
                icon="plus"
                :loading="uploadingStepId === step.stepId"
                :disabled="step.materials.length >= MAX_PER_STEP"
                @click="openAdd(step)"
              >
                上传材料
              </AppButton>
              <AppButton
                size="s"
                :disabled="!step.materials.length"
                @click="openMaterials(step.stepId)"
              >
                查看材料（{{ step.materials.length }}）
              </AppButton>
              <span v-if="canEditStep(step)" class="step__limit">
                每步最多 {{ MAX_PER_STEP }} 张，可一次选多张
              </span>
            </div>
            <p v-if="step.notApplicable" class="step__empty">本步骤对群众不适用，无需上传</p>
            <p v-else-if="!step.materials.length" class="step__empty">还没有材料</p>
          </article>
        </div>
      </AppCard>
    </template>

    <input ref="addInput" class="visually-hidden" type="file" accept="image/*" multiple @change="onFilesSelected">
    <input ref="replaceInput" class="visually-hidden" type="file" accept="image/*" @change="onReplaceSelected">

    <!-- 递交入党申请书 -->
    <dialog ref="applyDialog" class="party-dialog" @close="applyError = ''">
      <div class="party-dialog__shell">
        <header>
          <div>
            <h2>递交入党申请书</h2>
            <p>上传手写入党申请书的照片（拍清楚、别反光）；提交后自动建立档案并进入「入党申请」阶段。</p>
          </div>
          <button type="button" aria-label="关闭" @click="closeApply">×</button>
        </header>
        <div class="party-dialog__body">
          <p v-if="applyError" class="form-error" role="alert">{{ applyError }}</p>
          <div class="apply-upload">
            <button type="button" class="apply-upload__box" @click="applyInput?.click()">
              <img v-if="applyPreview" :src="applyPreview" alt="入党申请书预览">
              <span v-else>
                <AppIcon name="plus" :size="22" />
                {{ uploadingApply ? '正在上传…' : '选择申请书照片' }}
              </span>
            </button>
            <AppInput v-model="applyTitle" label="材料标题" name="applyTitle" hint="默认「入党申请书」" :maxlength="100" />
          </div>
          <input
            ref="applyInput"
            class="visually-hidden"
            type="file"
            accept="image/*"
            @change="onApplyFile"
          >
        </div>
        <footer>
          <AppButton @click="closeApply">取消</AppButton>
          <AppButton
            variant="primary"
            :loading="applying"
            :disabled="!applyPreview || uploadingApply"
            @click="submitApply"
          >
            递交
          </AppButton>
        </footer>
      </div>
    </dialog>

    <!-- 图片预览 -->
    <dialog ref="previewDialog" class="preview-dialog" @close="previewUrl = ''">
      <div class="preview-dialog__shell">
        <header>
          <p>{{ previewTitle }}</p>
          <button type="button" aria-label="关闭预览" @click="closePreview">×</button>
        </header>
        <img v-if="previewUrl" :src="previewUrl" :alt="previewTitle">
      </div>
    </dialog>

    <!-- 材料窗口：点步骤行右侧「查看材料（N）」弹出（默认不显示图片） -->
    <dialog ref="materialsDialog" class="party-dialog party-dialog--materials" @close="materialsStepId = null">
      <div v-if="materialsStep" class="party-dialog__shell">
        <header>
          <div>
            <h2>{{ materialsStep.stepName }}</h2>
            <p>
              {{ materialsStep.required === 1 ? '必答' : '可选' }}
              · 共 {{ materialsStep.materials.length }} 张
              <template v-if="materialsStep.timeHint">· {{ materialsStep.timeHint }}</template>
            </p>
          </div>
          <button type="button" aria-label="关闭" @click="closeMaterials">×</button>
        </header>

        <div class="party-dialog__body">
          <div class="materials materials--dialog">
            <article v-for="material in materialsStep.materials" :key="material.id" class="material">
              <button type="button" class="material__thumb" @click="openPreview(material)">
                <img :src="material.imageUrl" :alt="`${materialsStep.stepName}材料`" loading="lazy">
              </button>
              <div class="material__meta">
                <span class="tag" :class="auditTone(material.auditStatus)">
                  {{ material.auditStatusText ?? '待审核' }}
                </span>
                <span class="material__by">{{ formatDateTime(material.uploadTime) }}</span>
              </div>
              <p v-if="material.auditOpinion" class="material__opinion">
                老师意见：{{ material.auditOpinion }}
              </p>
              <div v-if="canEditStep(materialsStep) && material.auditStatus !== 1" class="material__actions">
                <AppButton size="s" :loading="replacingId === material.id" @click="openReplace(material)">
                  换一张
                </AppButton>
                <AppButton size="s" variant="danger" @click="removeMaterial(material)">删除</AppButton>
              </div>
              <p v-else-if="material.auditStatus === 1" class="material__locked">已通过审核，不能再修改</p>
            </article>
          </div>
        </div>

        <footer>
          <AppButton @click="closeMaterials">关闭</AppButton>
        </footer>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.my-party {
  max-width: 1200px;
}

.apply-card {
  max-width: 760px;
}

.apply-guide {
  display: flex;
  gap: var(--space-4);
  align-items: flex-start;
}

.apply-guide__icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 56px;
  height: 56px;
  flex: none;
  color: var(--color-brand);
  background: var(--color-brand-weak);
  border-radius: var(--radius-m);
}

.apply-guide__lead {
  margin: 0 0 var(--space-2);
  font-weight: var(--font-weight-medium);
}

.apply-guide__steps {
  margin: 0;
  padding-left: var(--space-5);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  line-height: var(--line-height-relaxed);
}

.apply-guide__hint {
  margin: var(--space-3) 0 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.overview {
  margin-bottom: var(--space-5);
}

.overview__main {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  flex-wrap: wrap;
}

.overview__badge {
  padding: var(--space-1) var(--space-4);
  color: var(--color-text-inverse);
  font-size: var(--font-size-l);
  font-weight: var(--font-weight-semibold);
  background: var(--color-brand);
  border-radius: var(--radius-pill);
}

.overview__stage {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin: 0;
  flex-wrap: wrap;
  font-weight: var(--font-weight-medium);
}

.overview__meta {
  margin: var(--space-1) 0 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.progress-card {
  margin-bottom: var(--space-5);
}

.progress {
  display: flex;
  gap: var(--space-2);
  overflow-x: auto;
  padding-bottom: var(--space-2);
}

.progress__node {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-1);
  min-width: 8.5rem;
  padding: var(--space-3) var(--space-2);
  text-align: center;
  background: var(--color-bg-canvas);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
}

.progress__dot {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-semibold);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-pill);
}

.progress__text {
  color: var(--color-text-primary);
  font-size: var(--font-size-xs);
  line-height: var(--line-height-normal);
}

.progress__state {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.progress__node--0 {
  border-color: var(--color-brand);
  background: var(--color-brand-weak);
}

.progress__node--0 .progress__dot {
  color: var(--color-text-inverse);
  background: var(--color-brand);
}

.progress__node--1 {
  border-color: var(--color-warning-border);
  background: var(--color-warning-weak);
}

.progress__node--1 .progress__dot {
  color: var(--color-text-inverse);
  background: var(--color-warning);
}

.progress__node--2 {
  border-color: var(--color-success-border);
  background: var(--color-success-weak);
}

.progress__node--2 .progress__dot {
  color: var(--color-text-inverse);
  background: var(--color-success);
}

.notice {
  display: flex;
  align-items: flex-start;
  gap: var(--space-2);
  margin: 0 0 var(--space-4);
  padding: var(--space-3);
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
  border-radius: var(--radius-s);
}

.notice--pending {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.submit-card {
  margin-bottom: var(--space-5);
}

.submit-hint {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.submit-hint--warn {
  color: var(--color-warning-text);
}

.submit-hint--ok {
  color: var(--color-success-text);
}

.stage-card + .stage-card {
  margin-top: var(--space-4);
}

.stage-card--current {
  border-color: var(--color-brand);
  border-width: 2px;
}

.stage-card__title {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  flex-wrap: wrap;
}

.steps {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.step {
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-m);
}

.step__head {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex-wrap: wrap;
}

.step__hint {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.step__empty {
  margin: var(--space-2) 0 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.step__actions {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  margin-top: var(--space-3);
  flex-wrap: wrap;
}

.step__limit {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.materials {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(11rem, 1fr));
  gap: var(--space-3);
  margin-top: var(--space-3);
}

/* 弹窗里的材料网格：不需要行内展开时的上间距 */
.materials--dialog {
  margin-top: 0;
}

.material {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding: var(--space-2);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s);
}

.material__thumb {
  display: block;
  width: 100%;
  height: 8rem;
  padding: 0;
  overflow: hidden;
  background: var(--color-bg-sunken);
  border: 0;
  border-radius: var(--radius-xs);
  cursor: zoom-in;
}

.material__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.material__meta {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
}

.material__by,
.material__locked {
  margin: 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.material__opinion {
  margin: 0;
  color: var(--color-danger-text);
  font-size: var(--font-size-xs);
  line-height: var(--line-height-normal);
  overflow-wrap: anywhere;
}

.material__actions {
  display: flex;
  gap: var(--space-2);
}

.tag {
  display: inline-flex;
  width: fit-content;
  padding: 2px var(--space-2);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-pill);
}

.tag--brand {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.tag--ok {
  color: var(--color-success-text);
  background: var(--color-success-weak);
}

.tag--pending {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.tag--danger {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.tag--off {
  color: var(--color-text-tertiary);
  background: var(--color-bg-sunken);
}

.party-dialog {
  width: min(36rem, calc(100vw - var(--space-6)));
  max-height: calc(100dvh - var(--space-6));
  padding: 0;
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-3);
}

/* 材料窗口比表单宽：图片网格要铺得开 */
.party-dialog--materials {
  width: min(52rem, calc(100vw - var(--space-6)));
}

.party-dialog::backdrop {
  background: var(--color-bg-overlay);
}

.party-dialog__shell {
  display: flex;
  flex-direction: column;
  max-height: inherit;
}

.party-dialog header,
.party-dialog footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-4) var(--space-5);
  border-bottom: 1px solid var(--color-border-subtle);
}

.party-dialog header h2,
.party-dialog header p {
  margin: 0;
}

.party-dialog header p {
  margin-top: var(--space-1);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.party-dialog header > button {
  color: var(--color-text-secondary);
  background: transparent;
  border: 0;
  font-size: var(--font-size-2xl);
}

.party-dialog__body {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  overflow-y: auto;
  padding: var(--space-5);
}

.party-dialog footer {
  justify-content: flex-end;
  border-top: 1px solid var(--color-border-subtle);
  border-bottom: 0;
}

.apply-upload {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.apply-upload__box {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  min-height: 12rem;
  padding: 0;
  overflow: hidden;
  color: var(--color-text-secondary);
  background: var(--color-bg-canvas);
  border: 1px dashed var(--color-border-control);
  border-radius: var(--radius-m);
  cursor: pointer;
}

.apply-upload__box span {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  font-size: var(--font-size-m);
}

.apply-upload__box img {
  width: 100%;
  max-height: 20rem;
  object-fit: contain;
}

.form-error {
  margin: 0 0 var(--space-4);
  padding: var(--space-3);
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
  border-radius: var(--radius-s);
}

.preview-dialog {
  width: min(56rem, calc(100vw - var(--space-6)));
  max-height: calc(100dvh - var(--space-6));
  padding: 0;
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-3);
}

.preview-dialog::backdrop {
  background: var(--color-bg-overlay);
}

.preview-dialog__shell {
  display: flex;
  flex-direction: column;
  max-height: inherit;
}

.preview-dialog header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-3) var(--space-4);
  border-bottom: 1px solid var(--color-border-subtle);
}

.preview-dialog header p {
  margin: 0;
  font-size: var(--font-size-s);
}

.preview-dialog header > button {
  color: var(--color-text-secondary);
  background: transparent;
  border: 0;
  font-size: var(--font-size-2xl);
}

.preview-dialog img {
  width: 100%;
  max-height: calc(100dvh - var(--space-8));
  object-fit: contain;
  background: var(--color-bg-sunken);
}

@media (max-width: 767px) {
  .overview__main {
    align-items: flex-start;
  }
}
</style>
