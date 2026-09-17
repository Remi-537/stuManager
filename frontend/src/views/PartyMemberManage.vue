<template>
  <el-card shadow="never">
    <!-- 查询条（第 49 课：党员管理只出"入党流程档案"，profileType=1 固定；身份/阶段两列改由流程推导，不再互相矛盾） -->
    <el-form inline class="toolbar">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="姓名/学号模糊" clearable style="width: 150px" @keyup.enter="search" />
      </el-form-item>
      <el-form-item label="阶段">
        <el-select v-model="query.currentStage" placeholder="全部" clearable style="width: 140px">
          <el-option v-for="(t, c) in STAGE_TEXTS" :key="c" :label="t" :value="Number(c)" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.currentStageStatus" placeholder="全部" clearable style="width: 110px">
          <el-option label="进行中" :value="0" />
          <el-option label="待审核" :value="1" />
        </el-select>
      </el-form-item>
      <el-form-item label="学院">
        <el-select v-model="query.filterCollegeId" placeholder="全部" clearable filterable style="width: 160px">
          <el-option v-for="c in filterColleges" :key="c.id" :label="c.collegeName" :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="班级">
        <el-select v-model="query.filterClassId" placeholder="全部" clearable filterable style="width: 180px">
          <el-option v-for="c in filterClasses" :key="c.id" :label="c.className" :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
      <el-form-item class="add-btn">
        <el-button v-if="store.hasPerm('party:profile:add')" type="primary" plain @click="openCreate">建党团档案</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="rows" border stripe v-loading="loading">
      <el-table-column label="姓名" width="100">
        <template #default="{ row }">{{ row.studentName || row.personName || '-' }}</template>
      </el-table-column>
      <el-table-column prop="studentNo" label="学号" width="110">
        <template #default="{ row }">{{ row.studentNo || '-' }}</template>
      </el-table-column>
      <el-table-column prop="className" label="班级" min-width="130" show-overflow-tooltip>
        <template #default="{ row }">{{ row.className || '-' }}</template>
      </el-table-column>
      <el-table-column prop="collegeName" label="学院" min-width="140" show-overflow-tooltip>
        <template #default="{ row }">{{ row.collegeName || '-' }}</template>
      </el-table-column>
      <el-table-column label="身份" width="110">
        <template #default="{ row }">
          <!-- derivedIdentityText：身份由流程阶段推导（不再手填"党员/预备党员"，与当前阶段永不矛盾） -->
          <el-tag size="small" type="primary">{{ row.derivedIdentityText || '-' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="当前阶段" min-width="180">
        <template #default="{ row }">
          <template v-if="row.finished">
            <el-tag size="small" type="success">流程已完成（正式党员）</el-tag>
          </template>
          <template v-else-if="row.currentStage">
            <span class="stage-name">{{ row.currentStageText }}</span>
            <el-tag v-if="row.currentStageStatus === 1" size="small" type="warning" class="stage-tag">待审核</el-tag>
            <el-tag v-else size="small" type="primary" class="stage-tag">进行中</el-tag>
          </template>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column prop="stageProgressText" label="材料进度" min-width="110">
        <template #default="{ row }">{{ row.stageProgressText || '-' }}</template>
      </el-table-column>
      <el-table-column prop="createTime" label="登记时间" width="160">
        <template #default="{ row }">{{ row.createTime || '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openAudit(row)">查看详情</el-button>
          <!-- 推进：有进行中阶段才可推（书记/院长；辅导员无权限按钮不显示） -->
          <el-button v-if="row.currentStage && !row.finished && store.hasPerm('party:process:advance')"
                     link type="primary" @click="handleAdvance(row)">推进</el-button>
          <el-button v-if="store.hasPerm('party:profile:update')" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="store.hasPerm('party:profile:delete')" link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next"
                   :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   :page-sizes="[10, 20, 50]" @current-change="loadRows" @size-change="loadRows" />

    <!-- 建档/编辑对话框（第 49 课：类别单选"入党流程/团员"，选团员引导去团员管理页并禁用阶段字段；
         不再手填"党员/预备党员"身份，profileType 手选旧字段废除） -->
    <el-dialog v-model="formVisible" :title="form.id ? '编辑党团档案' : '建党团档案'" width="520px">
      <el-form :model="form" label-position="top">
        <el-form-item label="人员类型" required>
          <el-radio-group v-model="form.personType" :disabled="!!form.id">
            <el-radio :value="2">学生</el-radio>
            <el-radio :value="1">教师</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.personType === 2 && !form.id" label="选择学生" required>
          <el-select v-model="form.studentId" filterable placeholder="选择学生（数据范围内）" style="width: 100%">
            <el-option v-for="s in studentOptions" :key="s.id" :label="`${s.userNo} ${s.name}`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.personType === 1 && !form.id" label="选择教师" required>
          <el-select v-model="form.userId" filterable placeholder="选择教师账号" style="width: 100%">
            <el-option v-for="t in teacherOptions" :key="t.id" :label="`${t.realName || t.username}（${t.username}）`" :value="t.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="档案类别">
          <el-radio-group v-model="form.profileType" :disabled="!!form.id">
            <el-radio :value="1">入党流程档案</el-radio>
            <el-radio :value="3">团员档案</el-radio>
          </el-radio-group>
          <span v-if="form.profileType === 3" class="tip warn">
            团员档案请在「团员管理」页维护（本页列表不显示团员档案）；团员递交入党申请书由学生在自己端完成。
          </span>
        </el-form-item>
        <el-form-item v-if="form.personType === 2 && !form.id" label="当前阶段">
          <el-select v-model="form.currentStage" :disabled="form.profileType === 3" style="width: 100%">
            <el-option v-for="(t, c) in STAGE_TEXTS" :key="c" :label="t" :value="Number(c)" />
          </el-select>
          <span class="tip">补录历史档案时可直接选择已处于的阶段（默认「入党申请人」）；团员档案无阶段</span>
        </el-form-item>
        <el-form-item :label="form.profileType === 3 ? '团支部' : '所在支部'">
          <el-select v-model="form.branchName" filterable allow-create default-first-option
                     placeholder="选择或输入支部名称" style="width: 100%">
            <el-option v-for="b in branches" :key="b" :label="b" :value="b" />
          </el-select>
        </el-form-item>
        <el-form-item :label="form.profileType === 3 ? '入团日期' : '入党/相关日期'">
          <el-date-picker v-model="form.joinDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button v-if="form.profileType === 3 && !form.id" @click="goLeaguePage">去团员管理页</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 材料审查 dialog（查看详情）：阶段分组 → 步骤 → 材料图片，逐条"通过/打回" -->
    <el-dialog v-model="auditVisible" :title="`材料审查 - ${auditTitle}`" width="880px" top="6vh">
      <div v-loading="auditLoading" class="audit-body">
        <template v-if="auditDetail">
          <p class="dlg-tip">
            {{ auditDetail.studentName }}（{{ auditDetail.studentNo || '-' }}）· {{ auditDetail.collegeName || '-' }}
            · 身份：{{ auditDetail.derivedIdentityText || '-' }}
            · 当前阶段：{{ auditDetail.finished ? '流程已完成（正式党员）' : (auditDetail.currentStageText || '-') }}
          </p>
          <div v-for="st in auditDetail.stages || []" :key="st.stage" class="audit-stage" :data-stage="st.stage">
            <div class="audit-stage-title">
              <span class="stage-dot" :class="`dot-${st.status === null || st.status === undefined ? 'w' : st.status}`" />
              {{ st.stageText }}
              <el-tag v-if="st.status === 0" size="small" type="primary">进行中</el-tag>
              <el-tag v-else-if="st.status === 1" size="small" type="warning">待审核</el-tag>
              <el-tag v-else-if="st.status === 2" size="small" type="success">已完成</el-tag>
              <el-tag v-else size="small" type="info">未到</el-tag>
            </div>
            <div v-for="step in st.steps || []" :key="step.stepId" class="audit-step">
              <div class="step-title">
                {{ step.stepName }}
                <el-tag size="small" :type="step.required === 1 ? 'danger' : 'info'">{{ step.required === 1 ? '必答' : '可选' }}</el-tag>
                <el-tag v-if="step.onlyLeague && step.notApplicable" size="small" type="info">非团员免交</el-tag>
                <span v-if="step.timeHint" class="step-hint">{{ step.timeHint }}</span>
              </div>
              <div v-if="(step.materials || []).length" class="mat-row">
                <div v-for="m in step.materials" :key="m.id" class="mat-card">
                  <el-image :src="m.imageUrl" fit="cover" class="mat-img" :preview-src-list="step.materials.map((x) => x.imageUrl)" />
                  <div class="mat-meta">
                    <el-tag size="small" :type="AUDIT_TAG[m.auditStatus] || 'info'">{{ m.auditStatusText || '待审核' }}</el-tag>
                    <span class="mat-by">{{ m.uploaderName || '' }} {{ m.uploadTime || '' }}</span>
                  </div>
                  <div v-if="m.auditOpinion" class="mat-opinion">意见：{{ m.auditOpinion }}{{ m.auditByName ? `（${m.auditByName}）` : '' }}</div>
                  <div v-if="m.auditStatus !== 1 && store.hasPerm('party:material:audit')" class="mat-actions">
                    <el-button link type="success" size="small" @click="handleAudit(m, true)">通过</el-button>
                    <el-button link type="danger" size="small" @click="handleAudit(m, false)">打回</el-button>
                  </div>
                </div>
              </div>
              <div v-else class="mat-empty">（无材料）</div>
            </div>
          </div>
        </template>
      </div>
      <template #footer>
        <el-button @click="auditVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  pagePartyProfiles, createPartyProfile, updatePartyProfile, deletePartyProfile,
  branchOptions, getDevelopDetail, auditMaterial, advancePartyProcess,
} from '../api/party'
import { pageStudents } from '../api/disc'
import { userOptions } from '../api/user'
import { useStudentFilters } from '../composables/useStudentFilters'
import { useUserStore } from '../stores/user'

const store = useUserStore()
const router = useRouter()

/** 阶段文案（1~5 为进行中五阶段；6=正式党员为终态，档案 finished 后不再出现在"当前阶段"） */
const STAGE_TEXTS = { 1: '入党申请人', 2: '入党积极分子', 3: '发展对象', 4: '预备党员', 5: '预备党员的考察转正' }
/** 材料审核状态 → 标签色（0待审 1通过 2打回） */
const AUDIT_TAG = { 0: 'warning', 1: 'success', 2: 'danger' }

// ===== 列表 =====
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ keyword: '', currentStage: null, currentStageStatus: null, filterCollegeId: null, filterClassId: null, pageNum: 1, pageSize: 10 })

const {
  colleges: filterColleges,
  classes: filterClasses,
  loadStudentOptions: loadFilterOptions,
  appendStudentFilters,
  clearStudentFilters,
} = useStudentFilters()

async function loadRows() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize, profileType: 1 }
    if (query.keyword) params.keyword = query.keyword
    if (query.currentStage !== null && query.currentStage !== undefined) params.currentStage = query.currentStage
    if (query.currentStageStatus !== null && query.currentStageStatus !== undefined) params.currentStageStatus = query.currentStageStatus
    appendStudentFilters(params, query)
    const page = await pagePartyProfiles(params)
    rows.value = page.records
    total.value = page.total
  } finally { loading.value = false }
}
function search() { query.pageNum = 1; loadRows() }
function resetQuery() {
  Object.assign(query, { keyword: '', currentStage: null, currentStageStatus: null, pageNum: 1 })
  clearStudentFilters(query)
  loadRows()
}

// ===== 建档 / 编辑 =====
const formVisible = ref(false)
const saving = ref(false)
const studentOptions = ref([])
const teacherOptions = ref([])
const branches = ref([])
const form = reactive({ id: null, personType: 2, studentId: null, userId: null, profileType: 1, currentStage: 1, branchName: '', joinDate: '', remark: '' })

async function loadOptions() {
  try {
    const page = await pageStudents({ pageNum: 1, pageSize: 100 })
    studentOptions.value = page.records
  } catch (e) { studentOptions.value = [] }
  try {
    teacherOptions.value = await userOptions(1)
  } catch (e) { teacherOptions.value = [] }
  try {
    branches.value = await branchOptions()
  } catch (e) { branches.value = [] }
}

function openCreate() {
  Object.assign(form, { id: null, personType: 2, studentId: null, userId: null, profileType: 1, currentStage: 1, branchName: '', joinDate: '', remark: '' })
  loadOptions()
  formVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id, personType: row.personType ?? 2, studentId: row.studentId, userId: null,
    profileType: row.profileType ?? 1, currentStage: row.currentStage ?? 1,
    branchName: row.branchName, joinDate: row.joinDate, remark: row.remark,
  })
  loadOptions()
  formVisible.value = true
}

function goLeaguePage() {
  formVisible.value = false
  router.push('/league')
}

async function submitForm() {
  if (!form.id) {
    if (form.personType === 2 && !form.studentId) return ElMessage.warning('请选择学生')
    if (form.personType === 1 && !form.userId) return ElMessage.warning('请选择教师')
  }
  saving.value = true
  try {
    const payload = { ...form }
    if (payload.profileType === 3) delete payload.currentStage // 团员档案无阶段
    if (payload.id) {
      await updatePartyProfile(payload.id, payload)
      ElMessage.success('保存成功')
    } else {
      await createPartyProfile(payload)
      ElMessage.success('建档成功')
    }
    formVisible.value = false
    loadRows()
  } finally { saving.value = false }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确定删除「${row.studentName || row.personName}」的党团档案吗？`, '提示', { type: 'warning' })
  await deletePartyProfile(row.id)
  ElMessage.success('删除成功')
  loadRows()
}

// ===== 材料审查 dialog =====
const auditVisible = ref(false)
const auditLoading = ref(false)
const auditDetail = ref(null)
const auditTitle = ref('')

async function openAudit(row) {
  auditTitle.value = row.studentName || row.personName || ''
  auditDetail.value = null
  auditVisible.value = true
  auditLoading.value = true
  try {
    auditDetail.value = await getDevelopDetail(row.id)
  } finally { auditLoading.value = false }
}

/** 逐条审核：通过=confirm；打回=prompt 必填意见（后端把所属待审阶段自动回到"进行中"） */
async function handleAudit(m, pass) {
  if (pass) {
    await ElMessageBox.confirm(`确定通过「${m.stepName}」的这则材料吗？`, '材料审核', { type: 'success' })
    await auditMaterial(m.id, { pass: true })
    ElMessage.success('已通过')
  } else {
    const { value } = await ElMessageBox.prompt(`打回「${m.stepName}」的这则材料（必填意见）`, '材料打回', {
      inputPlaceholder: '请填写打回原因',
      inputValidator: (v) => (v && v.trim() ? true : '打回必须填写意见'),
      type: 'warning',
    })
    await auditMaterial(m.id, { pass: false, opinion: value.trim() })
    ElMessage.success('已打回，学生修改后可重新提交')
  }
  auditDetail.value = await getDevelopDetail(auditDetail.value.profileId)
  loadRows()
}

// ===== 推进（书记/院长；未审齐时后端 400，拦截器直接 toast "以下材料未审核通过：…"） =====
async function handleAdvance(row) {
  const next = STAGE_TEXTS[(row.currentStage || 0) + 1] || '正式党员（流程完成）'
  await ElMessageBox.confirm(
    `确定推进「${row.studentName || row.personName}」的入党流程吗？\n当前阶段：${row.currentStageText} → 下一阶段：${next}`,
    '推进入党流程', { type: 'warning' },
  )
  await advancePartyProcess(row.id)
  ElMessage.success('已推进到下一阶段')
  loadRows()
}

onMounted(() => {
  loadFilterOptions()
  loadRows()
})
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.add-btn { margin-left: auto; }
.pager { margin-top: 14px; justify-content: flex-end; }
.stage-name { margin-right: 6px; }
.stage-tag { vertical-align: middle; }
.dlg-tip { margin: 0 0 10px; color: #606266; font-size: 14px; }
.tip { display: block; margin-top: 4px; color: #909399; font-size: 12px; line-height: 1.5; }
.tip.warn { color: #e6a23c; }
.audit-body { max-height: 62vh; overflow-y: auto; padding-right: 6px; }
.audit-stage { margin-bottom: 14px; }
.audit-stage-title { font-weight: 600; font-size: 15px; margin-bottom: 8px; display: flex; align-items: center; gap: 6px; }
.stage-dot { width: 8px; height: 8px; border-radius: 50%; background: #c0c4cc; display: inline-block; }
.stage-dot.dot-0 { background: #409eff; }
.stage-dot.dot-1 { background: #e6a23c; }
.stage-dot.dot-2 { background: #67c23a; }
.audit-step { padding: 8px 12px; border: 1px solid #ebeef5; border-radius: 6px; margin-bottom: 8px; }
.step-title { display: flex; align-items: center; gap: 6px; font-size: 14px; margin-bottom: 6px; }
.step-hint { color: #909399; font-size: 12px; }
.mat-row { display: flex; flex-wrap: wrap; gap: 10px; }
.mat-card { width: 150px; border: 1px dashed #dcdfe6; border-radius: 6px; padding: 6px; }
.mat-img { width: 136px; height: 100px; border-radius: 4px; }
.mat-meta { display: flex; align-items: center; justify-content: space-between; margin-top: 4px; }
.mat-by { color: #909399; font-size: 12px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.mat-opinion { color: #f56c6c; font-size: 12px; margin-top: 2px; }
.mat-actions { margin-top: 2px; }
.mat-empty { color: #c0c4cc; font-size: 12px; }
</style>
