<template>
  <el-card shadow="never">
    <el-form v-if="!isStudent" inline class="toolbar">
      <el-form-item label="学生姓名">
        <el-input v-model="query.keyword" placeholder="姓名模糊" clearable style="width: 140px" @keyup.enter="search" />
      </el-form-item>
      <el-form-item label="档案身份">
        <el-select v-model="query.profileType" placeholder="全部" clearable style="width: 110px">
          <el-option v-for="(t, c) in PROFILE_TYPES" :key="c" :label="t.text" :value="Number(c)" />
        </el-select>
      </el-form-item>
      <el-form-item label="人员类型">
        <el-select v-model="query.personType" placeholder="全部" clearable style="width: 100px">
          <el-option label="教师" :value="1" />
          <el-option label="学生" :value="2" />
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

    <!-- 学生视角：我的党团（个人卡片；无档案显示"暂无党团信息"） -->
    <template v-if="isStudent">
      <el-descriptions v-if="myProfile" :column="2" border>
        <el-descriptions-item label="姓名">{{ myProfile.studentName }}</el-descriptions-item>
        <el-descriptions-item label="班级">{{ myProfile.className || '-' }}</el-descriptions-item>
        <el-descriptions-item label="档案身份">
          <el-tag size="small" :type="(PROFILE_TYPES[myProfile.profileType] || {}).type || 'info'">{{ myProfile.profileTypeText }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="所在支部">{{ myProfile.branchName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="入团/入党日期">{{ myProfile.joinDate || '-' }}</el-descriptions-item>
        <el-descriptions-item label="当前阶段">
          <el-tag v-if="myProfile.currentStage" size="small" type="warning">{{ myProfile.currentStageText }}</el-tag>
          <el-tag v-else-if="myProfile.profileType === 1" size="small" type="success">流程已完成</el-tag>
          <span v-else>-</span>
        </el-descriptions-item>
        <!-- 阶段进度条（第 35 课需求）：横向展示入党五阶段推进到哪一步了 -->
        <el-descriptions-item label="阶段进度" :span="2">
          <!-- 映射规则：active = 当前 stage（1 入党申请人 ~ 5 正式党员）；流程已完成（无阶段且档案身份=党员）记 5，其余（如团员）未进入流程记 0 -->
          <ApprovalSteps :steps="PARTY_STAGES" :active="partyStageActive(myProfile)" />
        </el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ myProfile.remark || '-' }}</el-descriptions-item>
      </el-descriptions>
      <el-empty v-else description="暂无党团信息" />
    </template>

    <template v-else>
    <el-table :data="rows" border stripe v-loading="loading">
      <el-table-column label="姓名" width="110">
        <template #default="{ row }">{{ row.personName || row.studentName || '-' }}</template>
      </el-table-column>
      <el-table-column label="类型" width="80">
        <template #default="{ row }">
          <el-tag size="small" :type="row.personType === 1 ? 'warning' : 'success'">{{ row.personTypeText }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="className" label="班级" min-width="130">
        <template #default="{ row }">{{ row.className || '-' }}</template>
      </el-table-column>
      <el-table-column label="档案身份" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="(PROFILE_TYPES[row.profileType] || {}).type || 'info'">{{ row.profileTypeText }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="branchName" label="所在支部" min-width="150" show-overflow-tooltip />
      <el-table-column prop="joinDate" label="入团/入党日期" width="115">
        <template #default="{ row }">{{ row.joinDate || '-' }}</template>
      </el-table-column>
      <el-table-column label="当前阶段" width="110">
        <template #default="{ row }">
          <el-tag v-if="row.currentStage" size="small" type="warning">{{ row.currentStageText }}</el-tag>
          <el-tag v-else-if="row.profileType === 1" size="small" type="success">流程已完成</el-tag>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column prop="remark" label="备注" min-width="110" show-overflow-tooltip />
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <!-- 推进入党流程：有进行中阶段才可推（书记/院长；辅导员无权限按钮直接不显示） -->
          <el-button v-if="row.currentStage && store.hasPerm('party:process:advance')"
                     link type="primary" @click="openAdvance(row)">推进</el-button>
          <el-button v-if="store.hasPerm('party:profile:update')" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="store.hasPerm('party:profile:delete')" link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination v-if="!isStudent" class="pager" background layout="total, sizes, prev, pager, next"
                   :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   :page-sizes="[10, 20, 50]" @current-change="loadRows" @size-change="loadRows" />
    </template>

    <!-- 建档/编辑对话框 -->
    <el-dialog v-model="createVisible" :title="createForm.id ? '编辑党团档案' : '建党团档案'" width="520px">
      <el-form :model="createForm" label-position="top">
        <el-form-item label="人员类型" required>
          <el-radio-group v-model="createForm.personType" :disabled="!!createForm.id">
            <el-radio :value="2">学生</el-radio>
            <el-radio :value="1">教师</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="createForm.personType === 2 && !createForm.id" label="选择学生" required>
          <el-select v-model="createForm.studentId" filterable placeholder="选择学生（数据范围内）" style="width: 100%">
            <el-option v-for="s in studentOptions" :key="s.id" :label="`${s.userNo} ${s.name}`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="createForm.personType === 1 && !createForm.id" label="选择教师" required>
          <el-select v-model="createForm.userId" filterable placeholder="选择教师账号" style="width: 100%">
            <el-option v-for="t in teacherOptions" :key="t.id" :label="`${t.realName || t.username}（${t.username}）`" :value="t.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="档案身份">
          <el-select v-model="createForm.profileType" style="width: 100%">
            <el-option v-for="(t, c) in PROFILE_TYPES" :key="c" :label="t.text" :value="Number(c)" />
          </el-select>
          <span class="tip">新入学团员可不选，默认「团员」</span>
        </el-form-item>
        <el-form-item v-if="createForm.personType === 2 && !createForm.id" label="当前阶段">
          <el-select v-model="createForm.currentStage" style="width: 100%">
            <el-option v-for="(t, c) in STAGE_TEXTS" :key="c" :label="t" :value="Number(c)" />
          </el-select>
          <span class="tip">补录历史档案时可直接选择已处于的阶段（默认「入党申请人」）</span>
        </el-form-item>
        <el-form-item label="所在支部">
          <el-select v-model="createForm.branchName" filterable allow-create default-first-option
                     placeholder="选择或输入支部名称" style="width: 100%">
            <el-option v-for="b in branches" :key="b" :label="b" :value="b" />
          </el-select>
        </el-form-item>
        <el-form-item label="入团/入党日期">
          <el-date-picker v-model="createForm.joinDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="createForm.remark" type="textarea" :rows="2" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate">保存</el-button>
      </template>
    </el-dialog>

    <!-- 推进对话框 -->
    <el-dialog v-model="advanceVisible" title="推进入党流程" width="480px">
      <p class="dlg-tip">学生：{{ current.studentName }}——当前阶段：{{ current.currentStageText }}（完成本阶段后进入{{ nextStageText }}）</p>
      <el-form label-position="top">
        <el-form-item label="阶段意见">
          <el-input v-model="advanceForm.opinion" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="advanceVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitAdvance">确认推进</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { pagePartyProfiles, createPartyProfile, advancePartyProfile, branchOptions, updatePartyProfile, deletePartyProfile } from '../api/party'
import { pageStudents } from '../api/disc'
import { userOptions } from '../api/user'
import { useStudentFilters } from '../composables/useStudentFilters'
import { useUserStore } from '../stores/user'
import ApprovalSteps from '../components/ApprovalSteps.vue'

const store = useUserStore()

// 学生视角：我的党团（个人卡片；无档案显示"暂无党团信息"）
const isStudent = computed(() => store.roles.includes('student') || store.roles.includes('student_admin'))
const myProfile = computed(() => (isStudent.value ? rows.value[0] : null))

const PROFILE_TYPES = { 1: { text: '党员', type: 'success' }, 2: { text: '预备党员', type: 'warning' }, 3: { text: '团员', type: 'info' } }
const STAGE_TEXTS = { 1: '入党申请人', 2: '积极分子', 3: '发展对象', 4: '预备党员', 5: '正式党员' }

// ===== 阶段进度条（第 35 课：学生个人卡片展示入党五阶段推进） =====
/** 五阶段步骤标题（与 STAGE_TEXTS 一一对应，顺序即推进顺序） */
const PARTY_STAGES = ['入党申请人', '积极分子', '发展对象', '预备党员', '正式党员']
/** 阶段 → 已完成步数：有 currentStage 就取该阶段（active = stage）；流程已完成（无阶段且档案身份=党员）记 5；其余（如团员）未进入流程记 0 */
const partyStageActive = (profile) => {
  if (!profile) return 0
  if (profile.currentStage) return Number(profile.currentStage)
  return profile.profileType === 1 ? 5 : 0
}

// ===== 列表 =====
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ keyword: '', profileType: null, personType: null, filterCollegeId: null, filterClassId: null, pageNum: 1, pageSize: 10 })

// 学院/班级筛选下拉（第 30 课整改 1）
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
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.keyword) params.keyword = query.keyword
    if (query.profileType !== null && query.profileType !== undefined) params.profileType = query.profileType
    if (query.personType !== null && query.personType !== undefined) params.personType = query.personType
    appendStudentFilters(params, query)
    const page = await pagePartyProfiles(params)
    rows.value = page.records
    total.value = page.total
  } finally { loading.value = false }
}
function search() { query.pageNum = 1; loadRows() }
function resetQuery() { Object.assign(query, { keyword: '', profileType: null, personType: null, pageNum: 1 }); clearStudentFilters(query); loadRows() }

// ===== 建档 =====
const createVisible = ref(false)
const saving = ref(false)
const studentOptions = ref([])
const createForm = reactive({ id: null, personType: 2, studentId: null, userId: null, profileType: 3, currentStage: 1, branchName: '', joinDate: '', remark: '' })
const branches = ref([])
const teacherOptions = ref([])

/** 下拉数据：学生（数据范围）、教师账号、已存在支部 */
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

async function openCreate() {
  Object.assign(createForm, { id: null, personType: 2, studentId: null, userId: null, profileType: 3, currentStage: 1, branchName: '', joinDate: '', remark: '' })
  await loadOptions()
  createVisible.value = true
}

function openEdit(row) {
  Object.assign(createForm, {
    id: row.id, personType: row.personType ?? 2, studentId: row.studentId, userId: null,
    profileType: row.profileType, currentStage: row.currentStage ?? 1,
    branchName: row.branchName, joinDate: row.joinDate, remark: row.remark,
  })
  loadOptions()
  createVisible.value = true
}

async function submitCreate() {
  if (!createForm.id) {
    if (createForm.personType === 2 && !createForm.studentId) return ElMessage.warning('请选择学生')
    if (createForm.personType === 1 && !createForm.userId) return ElMessage.warning('请选择教师')
  }
  saving.value = true
  try {
    if (createForm.id) {
      await updatePartyProfile(createForm.id, { ...createForm })
      ElMessage.success('保存成功')
    } else {
      await createPartyProfile({ ...createForm })
      ElMessage.success('建档成功（学生默认生成流程阶段行）')
    }
    createVisible.value = false
    loadRows()
  } finally { saving.value = false }
}

/** 删除档案（软删除） */
async function handleDelete(row) {
  await ElMessageBox.confirm(`确定删除「${row.personName || row.studentName}」的党团档案吗？`, '提示', { type: 'warning' })
  await deletePartyProfile(row.id)
  ElMessage.success('删除成功')
  loadRows()
}

// ===== 推进 =====
const advanceVisible = ref(false)
const current = ref({})
const advanceForm = reactive({ opinion: '' })
const nextStageText = computed(() => STAGE_TEXTS[(current.value.currentStage || 0) + 1] || '正式党员（流程完成，档案联动转正）')

function openAdvance(row) {
  current.value = row
  advanceForm.opinion = ''
  advanceVisible.value = true
}

async function submitAdvance() {
  saving.value = true
  try {
    await advancePartyProfile(current.value.id, { opinion: advanceForm.opinion })
    ElMessage.success('已推进到下一阶段')
    advanceVisible.value = false
    loadRows()
  } finally { saving.value = false }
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
.dlg-tip { margin: 0 0 12px; color: #606266; font-size: 14px; }
.tip { display: block; margin-top: 4px; color: #909399; font-size: 12px; line-height: 1.5; }
</style>
