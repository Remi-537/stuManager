<template>
  <el-card shadow="never">
    <!-- 查询条件：GET /student/page?keyword=&filterCollegeId=&filterClassId=&status=&pageNum=&pageSize=
         （数据权限自动过滤行范围；学院/班级筛选必须用 filterCollegeId/filterClassId，
          collegeId/classId 是 Service 的数据范围字段，会被 applyScope 覆盖导致筛选失效） -->
    <el-form v-if="!isStudent" inline class="toolbar">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="姓名/学号/账号" clearable style="width: 180px"
                  @keyup.enter="search" />
      </el-form-item>
      <el-form-item label="所属学院">
        <el-select v-model="query.filterCollegeId" placeholder="全部" clearable filterable style="width: 170px">
          <el-option v-for="c in colleges" :key="c.id" :label="c.collegeName" :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="班级">
        <el-select v-model="query.filterClassId" placeholder="全部" clearable filterable style="width: 180px">
          <el-option v-for="c in classes" :key="c.id" :label="c.className" :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="学籍状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="(text, code) in STATUS_MAP" :key="code" :label="text" :value="Number(code)" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
      <el-form-item class="add-btn">
        <el-button v-if="store.hasPerm('system:student:add')" type="primary" plain @click="openCreate">新增学生</el-button>
        <el-upload v-if="store.hasPerm('system:student:add')" :auto-upload="false" :limit="1" accept=".xlsx,.xls"
                   :on-change="onFileChange" :show-file-list="false" class="upload-btn">
          <el-button type="primary" plain>选择导入文件</el-button>
        </el-upload>
        <el-button v-if="store.hasPerm('system:student:add') && file" @click="handleCheck">导入校验</el-button>
        <el-button v-if="store.hasPerm('system:student:add') && file" type="success" plain @click="handleImport">开始导入</el-button>
        <el-button v-if="store.hasPerm('system:student:add')" @click="downloadTemplate">下载模板</el-button>
        <el-button v-if="store.hasPerm('system:student:list')" type="warning" plain @click="exportStudents">导出花名册</el-button>
      </el-form-item>
    </el-form>

    <!-- 学生视角：我的信息（个人卡片，不是多行表格；导出的是个人信息） -->
    <template v-if="isStudent">
      <div class="toolbar">
        <el-button type="warning" plain @click="exportStudents">导出我的信息</el-button>
        <span class="tip">仅显示本人档案；如需修改联系方式请联系辅导员</span>
      </div>
      <el-descriptions v-if="myInfo" :column="2" border class="my-card">
        <el-descriptions-item label="学号">{{ myInfo.userNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="姓名">{{ myInfo.name }}</el-descriptions-item>
        <el-descriptions-item label="性别">{{ GENDER_MAP[myInfo.gender] || '未知' }}</el-descriptions-item>
        <el-descriptions-item label="学籍状态">
          <el-tag size="small" :type="statusType(myInfo.status)">{{ STATUS_MAP[myInfo.status] || '未知' }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="学院">{{ myInfo.collegeName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="专业">{{ myInfo.majorName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="班级">{{ myInfo.className || '-' }}</el-descriptions-item>
        <el-descriptions-item label="入学年份">{{ myInfo.enrollYear || '-' }}</el-descriptions-item>
        <el-descriptions-item label="联系电话">{{ myInfo.phone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="宿舍">{{ (myInfo.dormBuilding || '') + (myInfo.dormRoom || '') || '-' }}</el-descriptions-item>
        <el-descriptions-item label="生源地" :span="2">{{ myInfo.nativePlace || '-' }}</el-descriptions-item>
      </el-descriptions>
      <el-empty v-else description="暂无学生档案信息" />
    </template>

    <template v-else>
      <el-table :data="rows" border stripe v-loading="loading">
      <el-table-column prop="userNo" label="学号" width="120" />
      <el-table-column prop="name" label="姓名" width="100" />
      <el-table-column label="性别" width="70">
        <template #default="{ row }">{{ GENDER_MAP[row.gender] || '未知' }}</template>
      </el-table-column>
      <el-table-column label="班级" min-width="140">
        <template #default="{ row }">{{ row.className || '-' }}</template>
      </el-table-column>
      <el-table-column label="学院" min-width="130">
        <template #default="{ row }">{{ row.collegeName || '-' }}</template>
      </el-table-column>
      <el-table-column label="专业" min-width="140">
        <template #default="{ row }">{{ row.majorName || '-' }}</template>
      </el-table-column>
      <el-table-column prop="enrollYear" label="入学年份" width="90" />
      <el-table-column label="学籍状态" width="110">
        <template #default="{ row }">
          <el-tag size="small" :type="statusType(row.status)">{{ STATUS_MAP[row.status] || '未知' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="phone" label="电话" width="130" />
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <el-button v-if="store.hasPerm('system:student:update')" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="store.hasPerm('system:student:delete')" link type="danger" @click="handleSoft(row)">删除</el-button>
          <el-button v-if="store.hasPerm('system:student:delete')" link type="danger" @click="handleHard(row)">彻底删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination v-if="!isStudent" class="pager" background layout="total, sizes, prev, pager, next, jumper"
                   :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   :page-sizes="[10, 20, 50]" @current-change="loadStudents" @size-change="loadStudents" />
    </template>

    <!-- 新增/编辑档案：POST /student 或 PUT /student/{id}（学号=登录账号，编辑不可改；事务双写） -->
    <el-dialog v-model="formVisible" :title="form.id ? `编辑学生 - ${form.name}` : '新增学生（建档）'" width="560px">
      <el-form :model="form" label-position="top">
        <el-form-item label="学号" required>
          <el-input v-model="form.studentNo" :disabled="!!form.id"
                    placeholder="学号即登录账号（3~50 位），建档后不可改" />
        </el-form-item>
        <el-form-item label="姓名" required>
          <el-input v-model="form.name" placeholder="学生姓名" />
        </el-form-item>
        <el-form-item label="性别">
          <el-radio-group v-model="form.gender">
            <el-radio :value="1">男</el-radio>
            <el-radio :value="2">女</el-radio>
            <el-radio :value="0">未知</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="出生日期">
          <el-date-picker v-model="form.birthDate" type="date" placeholder="选择出生日期"
                          value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="身份证号">
          <el-input v-model="form.idCard" placeholder="18 位身份证号（列表接口自动脱敏展示）" />
        </el-form-item>
        <el-form-item label="联系电话">
          <!-- 列表/详情返回的是脱敏值（如 138****0001）：保持原样提交=后端跳过不修改；填完整新号码才会更新 -->
          <el-input v-model="form.phone" placeholder="已脱敏显示；不改请保持原样，填写完整新号码即修改" />
        </el-form-item>
        <el-form-item label="籍贯">
          <el-input v-model="form.nativePlace" placeholder="如 山东济南" />
        </el-form-item>
        <el-form-item label="所在班级">
          <el-select v-model="form.classId" clearable filterable placeholder="选择班级（可空=未分班）" style="width: 100%">
            <el-option v-for="c in classes" :key="c.id" :label="`${c.collegeName || ''} / ${c.className}`" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="入学年份">
          <el-input v-model="form.enrollYear" placeholder="如 2024" />
        </el-form-item>
        <el-form-item label="学籍状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option v-for="(text, code) in STATUS_MAP" :key="code" :label="text" :value="Number(code)" />
          </el-select>
        </el-form-item>
        <el-form-item label="宿舍">
          <div class="dorm-row">
            <el-input v-model="form.dormBuilding" placeholder="宿舍楼" />
            <el-input v-model="form.dormRoom" placeholder="宿舍号" />
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 导入结果：成功 N 行 / 失败 M 行 + 逐行失败原因（坏行不影响好行） -->
    <el-dialog v-model="resultVisible" title="导入结果" width="560px">
      <p class="result-summary">
        共 {{ importResult.total }} 行，成功
        <b class="ok">{{ importResult.success }}</b> 行，失败
        <b class="bad">{{ importResult.fail }}</b> 行
      </p>
      <el-table v-if="importResult.errors && importResult.errors.length" :data="importResult.errors" border size="small" max-height="320">
        <el-table-column prop="rowNum" label="Excel 行号" width="90" />
        <el-table-column prop="studentNo" label="学号" width="140">
          <template #default="{ row }">{{ row.studentNo || '-' }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="失败原因" min-width="220" />
      </el-table>
      <template #footer>
        <el-button type="primary" @click="resultVisible = false">知道了</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  pageStudents, createStudent, updateStudent, deleteStudent, hardDeleteStudent,
  importStudents, checkImportStudents, importTemplateUrl, buildExportUrl,
} from '../api/student'
import { collegeOptions } from '../api/college'
import { classOptions } from '../api/class'
import { useUserStore } from '../stores/user'

const store = useUserStore()

// 学生视角：页面渲染"我的信息"个人卡片（不是多行表格），导出的是个人信息
const isStudent = computed(() => store.roles.includes('student') || store.roles.includes('student_admin'))
const myInfo = computed(() => (isStudent.value ? rows.value[0] : null))

// ===== 字典对照（与后端 stu_student 的注释口径一致） =====
const GENDER_MAP = { 0: '未知', 1: '男', 2: '女' }
const STATUS_MAP = { 0: '在读', 1: '休学', 2: '退学', 3: '毕业', 4: '入伍保留学籍' }
const statusType = (code) => ({ 0: 'success', 1: 'warning', 2: 'danger', 3: 'info', 4: 'warning' }[code] || 'info')

// ===== 列表 =====
const rows = ref([])
const colleges = ref([])
const classes = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ keyword: '', filterCollegeId: null, filterClassId: null, status: null, pageNum: 1, pageSize: 10 })

async function loadStudents() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.keyword) params.keyword = query.keyword
    if (query.filterCollegeId !== null && query.filterCollegeId !== undefined) params.filterCollegeId = query.filterCollegeId
    if (query.filterClassId) params.filterClassId = query.filterClassId
    if (query.status !== null && query.status !== undefined) params.status = query.status
    const page = await pageStudents(params)
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

async function loadColleges() {
  try {
    // 用 /options（登录即可）：业务角色没有 system:college:list，调分页接口会弹"无权限"
    colleges.value = await collegeOptions()
  } catch (e) {
    colleges.value = []   // 无权限时静默降级（只影响下拉，不阻塞列表）
  }
}

async function loadClasses() {
  try {
    classes.value = await classOptions()
  } catch (e) {
    classes.value = []
  }
}

function search() {
  query.pageNum = 1
  loadStudents()
}

function resetQuery() {
  Object.assign(query, { keyword: '', filterCollegeId: null, filterClassId: null, status: null, pageNum: 1 })
  loadStudents()
}

// ===== 新增 / 编辑 =====
const formVisible = ref(false)
const saving = ref(false)
const form = reactive({
  id: null, studentNo: '', name: '', gender: 1, birthDate: '', idCard: '', phone: '',
  nativePlace: '', classId: null, enrollYear: '', status: 0, dormBuilding: '', dormRoom: '',
})

function openCreate() {
  Object.assign(form, {
    id: null, studentNo: '', name: '', gender: 1, birthDate: '', idCard: '', phone: '',
    nativePlace: '', classId: null, enrollYear: '', status: 0, dormBuilding: '', dormRoom: '',
  })
  formVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id, studentNo: row.userNo, name: row.name, gender: row.gender, birthDate: row.birthDate,
    idCard: '', phone: row.phone, nativePlace: row.nativePlace, classId: row.classId,
    enrollYear: row.enrollYear, status: row.status, dormBuilding: row.dormBuilding, dormRoom: row.dormRoom,
  })
  // 身份证列表接口是脱敏的（前4后4），回显置空=不修改；详情需单独拉取（作业：详情接口）
  formVisible.value = true
}

async function handleSubmit() {
  if (!form.studentNo.trim()) return ElMessage.warning('学号不能为空')
  if (!form.name.trim()) return ElMessage.warning('姓名不能为空')
  saving.value = true
  try {
    const payload = { ...form, studentNo: form.studentNo.trim(), name: form.name.trim() }
    if (payload.id) {
      await updateStudent(payload.id, payload)   // 学号仅占位随 DTO 必填提交，后端不生效
    } else {
      await createStudent(payload)
    }
    ElMessage.success('保存成功')
    formVisible.value = false
    loadStudents()
  } finally {
    saving.value = false
  }
}

// ===== 删除（软删 / 彻底删除，同全项目三层安全阀口径） =====
async function handleSoft(row) {
  await ElMessageBox.confirm(`确定删除学生「${row.name}」吗？将进入回收站。`, '提示', { type: 'warning' })
  await deleteStudent(row.id)
  ElMessage.success('删除成功')
  loadStudents()
}

async function handleHard(row) {
  await ElMessageBox.confirm(`彻底删除学生「${row.name}」？数据将被物理删除，此操作不可恢复！`, '警告', { type: 'error' })
  await hardDeleteStudent(row.id)
  ElMessage.success('彻底删除成功')
  loadStudents()
}

// ===== 批量导入（逐行容错：坏行不影响好行，返回逐行错误明细） =====
const file = ref(null)
const resultVisible = ref(false)
const importResult = reactive({ total: 0, success: 0, fail: 0, errors: [] })

function onFileChange(f) {
  file.value = f.raw
  ElMessage.success(`已选择文件：${f.name}`)
}

async function handleImport() {
  if (!file.value) return ElMessage.warning('请先选择 Excel 文件')
  try {
    const r = await importStudents(file.value)
    showImportResult(r)
  } catch (e) {
    /* 错误提示已由 http 拦截器弹出（如"Excel 读取失败，请检查文件格式"） */
  }
}

async function handleCheck() {
  if (!file.value) return ElMessage.warning('请先选择 Excel 文件')
  try {
    const r = await checkImportStudents(file.value)   // dry-run：只体检不建档
    showImportResult(r)
    if (r.fail === 0) ElMessage.success('校验通过，可以导入')
  } catch (e) {
    /* 同上 */
  }
}

function showImportResult(r) {
  Object.assign(importResult, r)
  resultVisible.value = true
  if (r.fail === 0) ElMessage.success(`全部通过：成功 ${r.success} 行`)
  else ElMessage.warning(`成功 ${r.success} 行，失败 ${r.fail} 行（详情见弹窗）`)
  loadStudents()
}

function downloadTemplate() {
  window.open(importTemplateUrl)   // 同源下载，Cookie 自动携带（含登录态）
}

function exportStudents() {
  window.open(buildExportUrl({ keyword: query.keyword, filterCollegeId: query.filterCollegeId, filterClassId: query.filterClassId, status: query.status }))
}

onMounted(() => {
  loadStudents()
  loadColleges()
  loadClasses()
})
</script>

<style scoped>
.toolbar { margin-bottom: 12px; flex-wrap: wrap; }
.add-btn { margin-left: auto; display: flex; gap: 8px; align-items: center; }
.upload-btn { display: inline-block; }
.dorm-row { display: flex; gap: 8px; width: 100%; }
.pager { margin-top: 14px; justify-content: flex-end; }
.result-summary { margin: 0 0 12px; font-size: 14px; }
.result-summary .ok { color: #67c23a; }
.result-summary .bad { color: #f56c6c; }
</style>
