<template>
  <el-card shadow="never">
    <!-- 查询条件：GET /edu/class/page?keyword=&collegeId=&majorId=&grade=&pageNum=&pageSize= -->
    <el-form inline class="toolbar">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="班级编码/名称" clearable style="width: 180px"
                  @keyup.enter="search" />
      </el-form-item>
      <el-form-item label="所属学院">
        <el-select v-model="query.collegeId" placeholder="全部" clearable filterable style="width: 150px">
          <el-option v-for="c in colleges" :key="c.id" :label="c.collegeName" :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="所属专业">
        <el-select v-model="query.majorId" placeholder="全部" clearable filterable style="width: 170px">
          <el-option v-for="m in majors" :key="m.id" :label="m.majorName" :value="m.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="年级">
        <el-input v-model="query.grade" placeholder="如 2024" clearable style="width: 100px" @keyup.enter="search" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
      <el-form-item class="add-btn">
        <el-button v-if="store.hasPerm('system:class:add')" type="primary" plain @click="openCreate">新增班级</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="classes" border stripe v-loading="loading">
      <el-table-column prop="classCode" label="班级编码" width="100" />
      <el-table-column prop="className" label="班级名称" min-width="160" />
      <el-table-column prop="collegeName" label="所属学院" min-width="120">
        <template #default="{ row }">{{ row.collegeName || '-' }}</template>
      </el-table-column>
      <el-table-column prop="majorName" label="所属专业" min-width="140">
        <template #default="{ row }">{{ row.majorName || '-' }}</template>
      </el-table-column>
      <el-table-column prop="grade" label="年级" width="80" />
      <el-table-column prop="sort" label="排序" width="70" />
      <el-table-column label="状态" width="80">
        <template #default="{ row }">
          <el-tag :type="row.status === 0 ? 'success' : 'warning'" size="small">
            {{ row.status === 0 ? '正常' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <el-button v-if="store.hasPerm('system:class:update')" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="store.hasPerm('system:class:delete')" link type="danger" @click="handleSoft(row)">删除</el-button>
          <el-button v-if="store.hasPerm('system:class:delete')" link type="danger" @click="handleHard(row)">彻底删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                   :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   :page-sizes="[10, 20, 50]" @current-change="loadClasses" @size-change="loadClasses" />

    <!-- 新增/编辑班级：POST /edu/class 或 PUT /edu/class/{id}（后端校验"专业必须属于学院"） -->
    <el-dialog v-model="formVisible" :title="form.id ? `编辑班级 - ${form.className}` : '新增班级'" width="480px">
      <el-form :model="form" label-position="top">
        <el-form-item label="班级编码" required>
          <el-input v-model="form.classCode" :disabled="!!form.id" placeholder="2~20 位，如 SE2401（编辑时不可改）" />
        </el-form-item>
        <el-form-item label="班级名称" required>
          <el-input v-model="form.className" placeholder="如 2024级软件工程1班" />
        </el-form-item>
        <el-form-item label="年级" required>
          <el-input v-model="form.grade" placeholder="如 2024" />
        </el-form-item>
        <el-form-item label="所属学院" required>
          <el-select v-model="form.collegeId" filterable placeholder="请选择学院" style="width: 100%">
            <el-option v-for="c in colleges" :key="c.id" :label="c.collegeName" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="所属专业" required>
          <el-select v-model="form.majorId" filterable placeholder="请选择专业（须属于所选学院）" style="width: 100%">
            <el-option v-for="m in majors" :key="m.id" :label="m.majorName" :value="m.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="辅导员（绑定后该辅导员数据范围为该班）">
          <el-select v-model="form.counselorId" filterable clearable placeholder="可选：选择教师账号" style="width: 100%">
            <el-option v-for="t in teachers" :key="t.id" :label="`${t.realName || t.username}（${t.username}）`" :value="t.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="显示排序">
          <el-input-number v-model="form.sort" :min="0" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="0">正常</el-radio>
            <el-radio :value="1">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { pageClasses, createClass, updateClass, deleteClass, hardDeleteClass } from '../api/class'
import { pageColleges } from '../api/college'
import { pageMajors } from '../api/major'
import { pageUsers } from '../api/user'
import { useUserStore } from '../stores/user'

const store = useUserStore()

const classes = ref([])
const colleges = ref([])
const majors = ref([])
const total = ref(0)
const loading = ref(false)

const query = reactive({ keyword: '', collegeId: null, majorId: null, grade: '', pageNum: 1, pageSize: 10 })

async function loadColleges() {
  try {
    const page = await pageColleges({ pageNum: 1, pageSize: 100 })
    colleges.value = page.records
  } catch (e) {
    colleges.value = []   // 无权限时静默降级（只影响下拉，不阻塞班级列表）
  }
}

async function loadMajors() {
  try {
    const page = await pageMajors({ pageNum: 1, pageSize: 100 })
    majors.value = page.records
  } catch (e) {
    majors.value = []
  }
}

async function loadClasses() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.keyword) params.keyword = query.keyword
    if (query.collegeId !== null && query.collegeId !== undefined) params.collegeId = query.collegeId
    if (query.majorId !== null && query.majorId !== undefined) params.majorId = query.majorId
    if (query.grade) params.grade = query.grade
    const page = await pageClasses(params)
    classes.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  loadClasses()
}

function resetQuery() {
  Object.assign(query, { keyword: '', collegeId: null, majorId: null, grade: '', pageNum: 1 })
  loadClasses()
}

// ===== 新增 / 编辑 =====
const formVisible = ref(false)
const saving = ref(false)
const form = reactive({ id: null, classCode: '', className: '', grade: '', collegeId: null, majorId: null, counselorId: null, sort: 0, status: 0 })

// 教师下拉（绑定辅导员用；仅系统管理页使用，admin 拥有 system:user:list）
const teachers = ref([])
async function loadTeachers() {
  try {
    const page = await pageUsers({ userType: 1, pageNum: 1, pageSize: 200 })
    teachers.value = page.records
  } catch (e) {
    teachers.value = []
  }
}

function openCreate() {
  Object.assign(form, { id: null, classCode: '', className: '', grade: '', collegeId: null, majorId: null, counselorId: null, sort: 0, status: 0 })
  loadTeachers()
  formVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id, classCode: row.classCode, className: row.className, grade: row.grade,
    collegeId: row.collegeId, majorId: row.majorId, counselorId: row.counselorId, sort: row.sort, status: row.status,
  })
  loadTeachers()
  formVisible.value = true
}

async function handleSubmit() {
  saving.value = true
  try {
    const { id, classCode, className, grade, collegeId, majorId, counselorId, sort, status } = form
    if (id) {
      // 编辑：classCode 仅占位随 DTO 必填提交，后端不生效
      await updateClass(id, { classCode, className, grade, collegeId, majorId, counselorId, sort, status })
    } else {
      await createClass({ classCode, className, grade, collegeId, majorId, counselorId, sort, status })
    }
    ElMessage.success('保存成功')
    formVisible.value = false
    loadClasses()
  } finally {
    saving.value = false
  }
}

// ===== 删除（软删除） =====
async function handleSoft(row) {
  await ElMessageBox.confirm(`确定删除班级「${row.className}」吗？`, '提示', { type: 'warning' })
  await deleteClass(row.id)
  ElMessage.success('删除成功')
  loadClasses()
}

// ===== 彻底删除（物理删除，无需先软删；弹窗二次确认兜底不可恢复风险） =====
async function handleHard(row) {
  await ElMessageBox.confirm(`彻底删除班级「${row.className}」？数据将被物理删除，此操作不可恢复！`, '警告', { type: 'error' })
  await hardDeleteClass(row.id)
  ElMessage.success('彻底删除成功')
  loadClasses()
}

onMounted(() => {
  loadClasses()
  loadColleges()
  loadMajors()
})
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.add-btn { margin-left: auto; }
.pager { margin-top: 14px; justify-content: flex-end; }
</style>
