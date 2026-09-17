<template>
  <el-card shadow="never">
    <!-- 第 49 课：团员管理独立成页（profileType=3），与入党流程档案互不干扰 -->
    <el-alert type="info" :closable="false" show-icon class="page-tip"
              title="团员档案与入党流程相互独立；团员递交入党申请书在学生端完成" />

    <el-form inline class="toolbar">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="姓名/学号模糊" clearable style="width: 150px" @keyup.enter="search" />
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
        <el-button v-if="store.hasPerm('party:profile:add')" type="primary" plain @click="openCreate">建团员档案</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="rows" border stripe v-loading="loading">
      <el-table-column label="姓名" width="110">
        <template #default="{ row }">{{ row.studentName || row.personName || '-' }}</template>
      </el-table-column>
      <el-table-column prop="studentNo" label="学号" width="120">
        <template #default="{ row }">{{ row.studentNo || '-' }}</template>
      </el-table-column>
      <el-table-column prop="className" label="班级" min-width="140" show-overflow-tooltip>
        <template #default="{ row }">{{ row.className || '-' }}</template>
      </el-table-column>
      <el-table-column prop="collegeName" label="学院" min-width="150" show-overflow-tooltip>
        <template #default="{ row }">{{ row.collegeName || '-' }}</template>
      </el-table-column>
      <el-table-column prop="branchName" label="团支部" min-width="160" show-overflow-tooltip>
        <template #default="{ row }">{{ row.branchName || '-' }}</template>
      </el-table-column>
      <el-table-column prop="joinDate" label="入团日期" width="120">
        <template #default="{ row }">{{ row.joinDate || '-' }}</template>
      </el-table-column>
      <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip>
        <template #default="{ row }">{{ row.remark || '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button v-if="store.hasPerm('party:profile:update')" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="store.hasPerm('party:profile:delete')" link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next"
                   :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   :page-sizes="[10, 20, 50]" @current-change="loadRows" @size-change="loadRows" />

    <!-- 建档/编辑对话框：只有团字段（团支部/入团日期/备注），无任何阶段字段 -->
    <el-dialog v-model="formVisible" :title="form.id ? '编辑团员档案' : '建团员档案'" width="520px">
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
        <el-form-item label="团支部">
          <el-select v-model="form.branchName" filterable allow-create default-first-option
                     placeholder="选择或输入团支部名称" style="width: 100%">
            <el-option v-for="b in branches" :key="b" :label="b" :value="b" />
          </el-select>
        </el-form-item>
        <el-form-item label="入团日期">
          <el-date-picker v-model="form.joinDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { pagePartyProfiles, createPartyProfile, updatePartyProfile, deletePartyProfile, branchOptions } from '../api/party'
import { pageStudents } from '../api/disc'
import { userOptions } from '../api/user'
import { useStudentFilters } from '../composables/useStudentFilters'
import { useUserStore } from '../stores/user'

const store = useUserStore()

// ===== 列表（固定 profileType=3 团员档案） =====
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ keyword: '', filterCollegeId: null, filterClassId: null, pageNum: 1, pageSize: 10 })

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
    const params = { pageNum: query.pageNum, pageSize: query.pageSize, profileType: 3 }
    if (query.keyword) params.keyword = query.keyword
    appendStudentFilters(params, query)
    const page = await pagePartyProfiles(params)
    rows.value = page.records
    total.value = page.total
  } finally { loading.value = false }
}
function search() { query.pageNum = 1; loadRows() }
function resetQuery() {
  Object.assign(query, { keyword: '', pageNum: 1 })
  clearStudentFilters(query)
  loadRows()
}

// ===== 建档 / 编辑（只有团字段；profileType 固定 3） =====
const formVisible = ref(false)
const saving = ref(false)
const studentOptions = ref([])
const teacherOptions = ref([])
const branches = ref([])
const form = reactive({ id: null, personType: 2, studentId: null, userId: null, profileType: 3, branchName: '', joinDate: '', remark: '' })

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
  Object.assign(form, { id: null, personType: 2, studentId: null, userId: null, profileType: 3, branchName: '', joinDate: '', remark: '' })
  loadOptions()
  formVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id, personType: row.personType ?? 2, studentId: row.studentId, userId: null,
    profileType: 3, branchName: row.branchName, joinDate: row.joinDate, remark: row.remark,
  })
  loadOptions()
  formVisible.value = true
}

async function submitForm() {
  if (!form.id) {
    if (form.personType === 2 && !form.studentId) return ElMessage.warning('请选择学生')
    if (form.personType === 1 && !form.userId) return ElMessage.warning('请选择教师')
  }
  saving.value = true
  try {
    if (form.id) {
      await updatePartyProfile(form.id, { ...form })
      ElMessage.success('保存成功')
    } else {
      await createPartyProfile({ ...form })
      ElMessage.success('建档成功')
    }
    formVisible.value = false
    loadRows()
  } finally { saving.value = false }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确定删除「${row.studentName || row.personName}」的团员档案吗？`, '提示', { type: 'warning' })
  await deletePartyProfile(row.id)
  ElMessage.success('删除成功')
  loadRows()
}

onMounted(() => {
  loadFilterOptions()
  loadRows()
})
</script>

<style scoped>
.page-tip { margin-bottom: 12px; }
.toolbar { margin-bottom: 12px; }
.add-btn { margin-left: auto; }
.pager { margin-top: 14px; justify-content: flex-end; }
</style>
