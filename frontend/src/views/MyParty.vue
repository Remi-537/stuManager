<template>
  <el-card shadow="never">
    <div v-loading="loading" class="myparty">
      <!-- ===== 群众（无入党流程档案）：引导卡 ===== -->
      <div v-if="!loading && !develop" class="guide-card">
        <div class="guide-emoji">🚩</div>
        <h3>入党申请</h3>
        <p class="guide-text">
          您当前尚未递交入党申请书。填写《入党申请书》并拍照上传，递交后系统将自动为您建立"入党申请人"档案，
          申请书将作为第一阶段的第一份材料进入党组织审核流程。
        </p>
        <el-button v-if="store.hasPerm('party:apply:submit')" type="danger" size="large" @click="openApply">
          递交入党申请书
        </el-button>
        <el-button v-else size="large" disabled>递交入党申请书</el-button>
      </div>

      <template v-else-if="develop">
        <!-- ===== 顶部横幅：打回 / 已提交待审 / 全通过待推进 ===== -->
        <el-alert v-if="banner" :type="banner.type" :closable="false" show-icon class="banner" :title="banner.text" />

        <!-- ===== 六节点步骤条：五阶段 + 正式党员终态 ===== -->
        <el-steps finish-status="success" align-center class="dev-steps">
          <el-step v-for="n in stepNodes" :key="n.title" :title="n.title" :status="n.status" :description="n.desc" />
        </el-steps>

        <!-- ===== 五个阶段卡片（纵向排列，点开为步骤 dialog） ===== -->
        <el-card v-for="st in stageList" :key="st.stage" shadow="hover" class="stage-card" :data-stage="st.stage">
          <div class="stage-row">
            <div class="stage-left">
              <span class="stage-title">{{ st.stageText }}</span>
              <el-tag v-if="st.stage === develop.currentStage && !develop.finished" size="small" class="cur-tag">当前阶段</el-tag>
              <el-tag :type="stageTagType(st.status)" size="small">{{ stageTagText(st.status) }}</el-tag>
              <div class="stage-summary">
                步骤 {{ (st.steps || []).length }} 项 · 必答 {{ requiredCount(st) }} 项 · 材料 {{ materialCount(st) }} 张
                <span v-if="missingCount(st) > 0 && isCurrent(st)" class="miss">缺必答 {{ missingCount(st) }} 项</span>
              </div>
            </div>
            <el-button :type="isCurrent(st) ? 'primary' : 'default'" plain @click="openStage(st.stage)">
              {{ isCurrent(st) ? '上传材料' : '查看步骤' }}
            </el-button>
          </div>
        </el-card>
        <p class="foot-tip">图片材料支持常用图片格式（大小/类型限制以服务端校验为准）；每个步骤最多 9 张。</p>
      </template>
    </div>

    <!-- 复用的隐藏文件选择器（上传申请书 / 步骤传图 / 替换图 都走它） -->
    <input ref="fileInputEl" type="file" accept="image/*" class="hidden-file" @change="onFilePicked" />

    <!-- ===== 递交入党申请书 dialog ===== -->
    <el-dialog v-model="applyVisible" title="递交入党申请书" width="480px">
      <el-form label-position="top">
        <el-form-item label="申请书照片" required>
          <div v-if="applyImg" class="apply-preview">
            <el-image :src="applyImg.url" fit="cover" class="apply-img" />
            <div class="apply-img-actions">
              <el-button link type="primary" :loading="uploading" @click="pickFile({ kind: 'apply' })">重新上传</el-button>
              <span class="tip">{{ applyImg.name || '' }}</span>
            </div>
          </div>
          <div v-else>
            <el-button type="primary" plain :loading="uploading" @click="pickFile({ kind: 'apply' })">选择并上传申请书照片</el-button>
            <span class="tip">拍照或扫描完整申请书（含本人签名），上传后即可递交</span>
          </div>
        </el-form-item>
        <el-form-item label="材料标题（可空，默认「入党申请书」）">
          <el-input v-model="applyTitle" maxlength="100" placeholder="如：2026年入党申请书" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" :disabled="!applyImg" @click="submitApply">递交申请</el-button>
      </template>
    </el-dialog>

    <!-- ===== 阶段步骤 dialog（当前阶段可上传/删除/替换并"提交审核"；其余阶段只读预览） ===== -->
    <el-dialog v-model="stageVisible" :title="dialogStage ? dialogStage.stageText : '阶段步骤'" width="860px" top="6vh">
      <div v-if="dialogStage" class="stage-dialog" v-loading="uploading">
        <div v-for="step in dialogStage.steps || []" :key="step.stepId" class="step-row">
          <div class="step-head">
            <span class="step-name">{{ step.stepName }}</span>
            <el-tag size="small" :type="step.required === 1 ? 'danger' : 'info'">{{ step.required === 1 ? '必答' : '可选' }}</el-tag>
            <el-tag v-if="step.onlyLeague && step.notApplicable" size="small" type="info" class="skip-tag">非团员免交</el-tag>
            <span v-if="step.timeHint" class="step-hint">{{ step.timeHint }}</span>
          </div>
          <div class="step-body">
            <div v-for="m in step.materials || []" :key="m.id" class="mat-thumb">
              <el-image :src="m.imageUrl" fit="cover" class="mat-img"
                        :preview-src-list="(step.materials || []).map((x) => x.imageUrl)" />
              <!-- 审核角标：待审橙 / 通过绿 / 打回红（打回 hover 看意见） -->
              <el-tooltip v-if="m.auditStatus === 2" placement="top"
                          :content="`打回原因：${m.auditOpinion || '-'}`">
                <span class="badge b-reject">打回</span>
              </el-tooltip>
              <span v-else class="badge" :class="m.auditStatus === 1 ? 'b-pass' : 'b-wait'">
                {{ m.auditStatusText || (m.auditStatus === 1 ? '通过' : '待审核') }}
              </span>
              <div class="mat-sub">{{ m.uploaderName || '' }} {{ fmtTime(m.uploadTime) }}</div>
              <div v-if="editable && m.auditStatus !== 1" class="mat-actions">
                <el-button v-if="store.hasPerm('party:material:edit')" link type="primary" size="small"
                           @click="pickFile({ kind: 'replace', materialId: m.id })">替换</el-button>
                <el-button v-if="store.hasPerm('party:material:delete')" link type="danger" size="small"
                           @click="removeMaterial(m)">删除</el-button>
              </div>
            </div>
            <div v-if="!(step.materials || []).length" class="mat-none">（尚无材料）</div>
            <el-tooltip v-if="editable && (step.materials || []).length >= 9" content="每个步骤最多 9 张" placement="top">
              <el-button size="small" disabled>上传图片</el-button>
            </el-tooltip>
            <el-button v-else-if="editable && store.hasPerm('party:material:add')" size="small" type="primary" plain
                       @click="pickFile({ kind: 'step', stepId: step.stepId }, true)">
              上传图片
            </el-button>
          </div>
        </div>

        <!-- 未到阶段后端可能不下发步骤明细 -->
        <el-empty v-if="!(dialogStage.steps || []).length" description="该阶段暂无可展示的步骤" :image-size="70" />
      </div>
      <template #footer>
        <div class="dlg-footer">
          <span v-if="dialogIsCurrent && missingNames.length" class="missing-tip">
            缺少必答材料：{{ missingNames.join('、') }}
          </span>
          <span class="footer-btns">
            <el-button @click="stageVisible = false">关闭</el-button>
            <el-button v-if="dialogIsCurrent" type="primary" :disabled="submitDisabled" :loading="submitting"
                       @click="handleSubmit">
              提交审核
            </el-button>
          </span>
        </div>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getMyDevelop, applyParty, addMaterial, updateMaterial, deleteMaterial, submitPartyProcess, uploadImage } from '../api/party'
import { useUserStore } from '../stores/user'

const store = useUserStore()

// ===== 数据：本人发展详情（无档案 data=null → 群众引导卡） =====
const loading = ref(false)
const develop = ref(null)

async function loadDevelop() {
  loading.value = true
  try {
    develop.value = await getMyDevelop()
  } finally { loading.value = false }
}
// 【第 49 课 E2E 教训】首次加载必须挂 onMounted——只在动作回调里 load 会让首屏永远 null（群众引导卡假象）
onMounted(loadDevelop)

/** 兜底阶段名（正常以后端 stages[].stageText 为准） */
const STAGE_FALLBACK = { 1: '入党申请人', 2: '入党积极分子', 3: '发展对象', 4: '预备党员', 5: '预备党员的考察转正', 6: '正式党员' }

/** 五个阶段卡片（按 stage 1~5 排全，缺位用占保证渲染稳定） */
const stageList = computed(() => {
  const raw = develop.value?.stages || []
  return [1, 2, 3, 4, 5].map((n) => raw.find((s) => s.stage === n) || { stage: n, stageText: STAGE_FALLBACK[n], status: null, steps: [] })
})

/** 六节点步骤条：1~5 阶段 + 正式党员终态（status 来自 stages[].status；finished 全绿） */
const stepNodes = computed(() => {
  const finished = !!develop.value?.finished
  const nodes = stageList.value.map((st, i) => {
    let status = 'wait'
    let desc = '未到'
    if (finished || st.status === 2) { status = 'success'; desc = '已完成' }
    else if (st.status === 1) { status = 'process'; desc = '待审核' }
    else if (st.status === 0) { status = 'process'; desc = '进行中' }
    return { title: st.stageText || STAGE_FALLBACK[i + 1], status, desc }
  })
  nodes.push({ title: STAGE_FALLBACK[6], status: finished ? 'success' : 'wait', desc: finished ? '已完成' : '终态' })
  return nodes
})

const isCurrent = (st) => develop.value && !develop.value.finished && st.stage === develop.value.currentStage
const requiredCount = (st) => (st.steps || []).filter((x) => x.required === 1).length
const materialCount = (st) => (st.steps || []).reduce((n, x) => n + (x.materials || []).length, 0)
/** 前端缺项口径（与后端校验同）：required=1 且非 notApplicable 的步骤需 ≥1 材料 */
const missingSteps = (st) => (st.steps || []).filter((x) => x.required === 1 && x.notApplicable !== true && !(x.materials || []).length)
const missingCount = (st) => missingSteps(st).length

/** 全部材料中被打回条数（打回后后端已把阶段自动回"进行中"，横幅转红提示修改） */
const rejectedCount = computed(() => {
  let n = 0
  for (const st of stageList.value) for (const step of st.steps || []) for (const m of step.materials || []) if (m.auditStatus === 2) n++
  return n
})

const stageTagType = (s) => (s === 2 ? 'success' : s === 1 ? 'warning' : s === 0 ? 'primary' : 'info')
const stageTagText = (s) => (s === 2 ? '已完成' : s === 1 ? '待审核' : s === 0 ? '进行中' : '未到')

/** 顶部横幅（优先级：打回红 > 全通过绿 > 已提交蓝） */
const banner = computed(() => {
  const d = develop.value
  if (!d || d.finished) return null
  if (rejectedCount.value > 0) {
    return { type: 'error', text: `${rejectedCount.value} 条材料被打回，请修改后重新提交` }
  }
  const cur = stageList.value.find((s) => isCurrent(s))
  if (cur) {
    const applicable = (cur.steps || []).filter((x) => x.required === 1 && x.notApplicable !== true)
    const allPassed = applicable.length > 0
      && applicable.every((x) => (x.materials || []).some((m) => m.auditStatus === 1))
      && missingSteps(cur).length === 0
    if (allPassed) return { type: 'success', text: '本阶段材料已全部通过，等待党组织推进下一阶段' }
  }
  if (d.currentStageStatus === 1) {
    return { type: 'info', text: '已提交，等待党组织审核' }
  }
  return null
})

/** 当前阶段 dialog 是否可编辑：仅 currentStage 且未处于"已提交待审"（待审时全阶段锁定） */
const editable = computed(() => {
  const d = develop.value
  return !!d && !d.finished && dialogIsCurrent.value && d.currentStageStatus === 0
})

// ===== 阶段步骤 dialog =====
const stageVisible = ref(false)
const dialogStageId = ref(null)
const dialogStage = computed(() => stageList.value.find((s) => s.stage === dialogStageId.value) || null)
const dialogIsCurrent = computed(() => !!develop.value && !develop.value.finished && dialogStageId.value === develop.value.currentStage)
const missingNames = computed(() => (dialogStage.value ? missingSteps(dialogStage.value).map((x) => x.stepName) : []))
const submitDisabled = computed(() => {
  const d = develop.value
  if (!d) return true
  return missingNames.value.length > 0 || d.currentStageStatus !== 0 || !store.hasPerm('party:process:apply')
})

function openStage(id) {
  dialogStageId.value = id
  stageVisible.value = true
}

async function handleSubmit() {
  if (submitDisabled.value) return
  submitting.value = true
  try {
    await submitPartyProcess(develop.value.profileId)
    ElMessage.success('已提交，等待党组织审核')
    await loadDevelop()
  } finally { submitting.value = false }
}

// ===== 上传（复用小组件逻辑：hidden input → /file/upload → /party/material；错误 toast 由 http 拦截器统一处理） =====
const fileInputEl = ref(null)
const uploading = ref(false)
const submitting = ref(false)
let uploadTarget = null // {kind:'apply'} | {kind:'step', stepId} | {kind:'replace', materialId}

function pickFile(target, multiple = false) {
  uploadTarget = target
  const el = fileInputEl.value
  el.multiple = !!multiple
  el.value = '' // 允许重选同一文件
  el.click()
}

async function onFilePicked(e) {
  const files = Array.from(e.target.files || [])
  const target = uploadTarget
  uploadTarget = null
  if (!files.length || !target) return
  uploading.value = true
  try {
    if (target.kind === 'apply') {
      applyImg.value = await uploadImage(files[0])
      ElMessage.success('照片已上传，可递交申请')
    } else if (target.kind === 'step') {
      await uploadToStep(target.stepId, files)
    } else if (target.kind === 'replace') {
      const r = await uploadImage(files[0])
      await updateMaterial(target.materialId, { imageUrl: r.url })
      ElMessage.success('已替换材料图片')
      await loadDevelop()
    }
  } finally {
    uploading.value = false
  }
}

/** 一步多图（≤9）：选多张依次传；某张失败（重复图/超数等）后端 400 文案由拦截器 toast，循环继续 */
async function uploadToStep(stepId, files) {
  const step = (dialogStage.value?.steps || []).find((s) => s.stepId === stepId)
  let count = (step?.materials || []).length
  let ok = 0
  for (const f of files) {
    if (count >= 9) { ElMessage.warning('每个步骤最多上传 9 张图片'); break }
    try {
      const r = await uploadImage(f)
      await addMaterial({ profileId: develop.value.profileId, stepId, imageUrl: r.url })
      count++; ok++
    } catch (err) { /* 拦截器已 toast 后端 msg，继续下一张 */ }
  }
  if (ok) {
    ElMessage.success(`已上传 ${ok} 张材料`)
    await loadDevelop()
  }
}

async function removeMaterial(m) {
  await ElMessageBox.confirm(`确定删除「${m.stepName}」的这则材料吗？`, '提示', { type: 'warning' })
  await deleteMaterial(m.id)
  ElMessage.success('已删除')
  await loadDevelop()
}

// ===== 递交入党申请书（群众 → 建档 + 申请书入阶段1步骤101） =====
const applyVisible = ref(false)
const applyImg = ref(null)
const applyTitle = ref('')

function openApply() {
  applyImg.value = null
  applyTitle.value = ''
  applyVisible.value = true
}

async function submitApply() {
  if (!applyImg.value) return ElMessage.warning('请先上传申请书照片')
  submitting.value = true
  try {
    await applyParty({ imageUrl: applyImg.value.url, ...(applyTitle.value ? { title: applyTitle.value } : {}) })
    ElMessage.success('入党申请书已递交，请在阶段一继续完善其余材料')
    applyVisible.value = false
    await loadDevelop()
  } finally { submitting.value = false }
}

const fmtTime = (t) => (t ? String(t).slice(5, 16) : '')
</script>

<style scoped>
.myparty { min-height: 240px; }
.guide-card { max-width: 640px; margin: 40px auto; text-align: center; padding: 24px 12px; }
.guide-emoji { font-size: 44px; }
.guide-card h3 { margin: 8px 0; }
.guide-text { color: #606266; font-size: 14px; line-height: 1.8; margin-bottom: 18px; }
.banner { margin-bottom: 14px; }
.dev-steps { margin-bottom: 18px; }
.stage-card { margin-bottom: 12px; }
.stage-row { display: flex; align-items: center; justify-content: space-between; }
.stage-title { font-size: 16px; font-weight: 600; margin-right: 8px; }
.cur-tag { margin-right: 6px; }
.stage-summary { color: #909399; font-size: 12px; margin-top: 6px; }
.miss { color: #f56c6c; margin-left: 8px; }
.foot-tip { color: #c0c4cc; font-size: 12px; text-align: center; }
.hidden-file { position: absolute; width: 0; height: 0; opacity: 0; }

.apply-preview { display: flex; align-items: center; gap: 12px; }
.apply-img { width: 160px; height: 110px; border-radius: 4px; border: 1px solid #ebeef5; }
.apply-img-actions { display: flex; flex-direction: column; gap: 4px; }
.tip { display: block; margin-top: 4px; color: #909399; font-size: 12px; line-height: 1.5; }

.stage-dialog { max-height: 62vh; overflow-y: auto; padding-right: 6px; }
.step-row { border: 1px solid #ebeef5; border-radius: 6px; padding: 10px 12px; margin-bottom: 10px; }
.step-head { display: flex; align-items: center; gap: 6px; margin-bottom: 8px; }
.step-name { font-weight: 600; font-size: 14px; }
.skip-tag { color: #909399; }
.step-hint { color: #909399; font-size: 12px; }
.step-body { display: flex; flex-wrap: wrap; gap: 10px; align-items: flex-start; }
.mat-thumb { position: relative; width: 96px; text-align: center; }
.mat-img { width: 88px; height: 88px; border-radius: 4px; border: 1px solid #ebeef5; }
.badge { position: absolute; top: -6px; right: 2px; font-size: 11px; line-height: 16px; padding: 0 5px; border-radius: 8px; color: #fff; cursor: default; }
.b-wait { background: #e6a23c; }
.b-pass { background: #67c23a; }
.b-reject { background: #f56c6c; }
.mat-sub { color: #c0c4cc; font-size: 11px; line-height: 1.4; word-break: break-all; }
.mat-actions { line-height: 1; }
.mat-none { color: #c0c4cc; font-size: 12px; }
.dlg-footer { display: flex; align-items: center; justify-content: flex-end; gap: 12px; }
.missing-tip { color: #f56c6c; font-size: 13px; margin-right: auto; text-align: left; }
.footer-btns { display: inline-flex; gap: 8px; }
</style>
