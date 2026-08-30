<template>
  <el-card shadow="never">
    <!-- 查询条件：GET /api/edu/major/page?keyword=&collegeId=&pageNum=&pageSize= -->
    <el-form inline class="toolbar">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="专业编码/名称" clearable style="width: 200px"
                  @keyup.enter="search" />
      </el-form-item>
      <el-form-item label="所属学院">
        <el-select v-model="query.collegeId" placeholder="全部" clearable filterable style="width: 180px">
          <el-option v-for="c in colleges" :key="c.id" :label="c.collegeName" :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
      <el-form-item class="add-btn">
        <el-button v-if="store.hasPerm('system:major:add')" type="primary" plain @click="openCreate">新增专业</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="majors" border stripe v-loading="loading">
      <el-table-column prop="majorCode" label="专业编码" width="110" />
      <el-table-column prop="majorName" label="专业名称" min-width="150" />
      <el-table-column prop="collegeName" label="所属学院" min-width="140">
        <template #default="{ row }">{{ row.collegeName || '-' }}</template>
      </el-table-column>
      <el-table-column prop="sort" label="排序" width="80" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 0 ? 'success' : 'warning'" size="small">
            {{ row.status === 0 ? '正常' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <!-- 操作列：编辑 / 删除 / 彻底删除 三个按钮同一行，均按权限显隐（管理员可见全部） -->
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <el-button v-if="store.hasPerm('system:major:update')" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="store.hasPerm('system:major:delete')" link type="danger" @click="handleSoft(row)">删除</el-button>
          <el-button v-if="store.hasPerm('system:major:delete')" link type="danger" @click="handleHard(row)">彻底删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 分页：total 用于算总页数，pageNum/pageSize 变化时重新查询 -->
    <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                   :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   :page-sizes="[10, 20, 50]" @current-change="loadMajors" @size-change="loadMajors" />

    <!-- 新增/编辑专业：POST /api/edu/major 或 PUT /api/edu/major/{id} -->
    <el-dialog v-model="formVisible" :title="form.id ? `编辑专业 - ${form.majorName}` : '新增专业'" width="460px">
      <el-form :model="form" label-position="top">
        <el-form-item label="专业编码" required>
          <el-input v-model="form.majorCode" :disabled="!!form.id" placeholder="2~20 位，如 SE（编辑时不可改）" />
        </el-form-item>
        <el-form-item label="专业名称" required>
          <el-input v-model="form.majorName" placeholder="如 软件工程" />
        </el-form-item>
        <el-form-item label="所属学院" required>
          <el-select v-model="form.collegeId" filterable placeholder="请选择学院" style="width: 100%">
            <el-option v-for="c in colleges" :key="c.id" :label="c.collegeName" :value="c.id" />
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
import { pageMajors, createMajor, updateMajor, deleteMajor, hardDeleteMajor } from '../api/major'
import { pageColleges } from '../api/college'
import { useUserStore } from '../stores/user'

const store = useUserStore()

const majors = ref([])
const colleges = ref([])
const total = ref(0)
const loading = ref(false)

// 查询分页条件（专业页不支持回收站视图：后端 page 恒查未删除）
const query = reactive({ keyword: '', collegeId: null, pageNum: 1, pageSize: 10 })

async function loadColleges() {
  try {
    const page = await pageColleges({ pageNum: 1, pageSize: 100 })
    colleges.value = page.records
  } catch (e) {
    colleges.value = []   // 无学院查询权限时静默降级（只影响下拉，不阻塞专业列表）
  }
}

async function loadMajors() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.keyword) params.keyword = query.keyword
    if (query.collegeId !== null && query.collegeId !== undefined) params.collegeId = query.collegeId
    const page = await pageMajors(params)
    majors.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  loadMajors()
}

function resetQuery() {
  Object.assign(query, { keyword: '', collegeId: null, pageNum: 1 })
  loadMajors()
}

// ===== 新增 / 编辑 =====
const formVisible = ref(false)
const saving = ref(false)
const form = reactive({ id: null, majorCode: '', majorName: '', collegeId: null, sort: 0, status: 0 })

function openCreate() {
  Object.assign(form, { id: null, majorCode: '', majorName: '', collegeId: null, sort: 0, status: 0 })
  formVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id, majorCode: row.majorCode, majorName: row.majorName,
    collegeId: row.collegeId, sort: row.sort, status: row.status,
  })
  formVisible.value = true
}

async function handleSubmit() {
  saving.value = true
  try {
    const { id, majorCode, majorName, collegeId, sort, status } = form
    if (id) {
      // 编辑：majorCode 仅占位随 DTO 必填提交，后端不生效
      await updateMajor(id, { majorCode, majorName, collegeId, sort, status })
    } else {
      await createMajor({ majorCode, majorName, collegeId, sort, status })
    }
    ElMessage.success('保存成功')
    formVisible.value = false
    loadMajors()
  } finally {
    saving.value = false
  }
}

// ===== 删除（软删除） =====
async function handleSoft(row) {
  await ElMessageBox.confirm(`确定删除专业「${row.majorName}」吗？`, '提示', { type: 'warning' })
  await deleteMajor(row.id)
  ElMessage.success('删除成功')
  loadMajors()
}

// ===== 彻底删除（物理删除，无需先软删；弹窗二次确认兜底不可恢复风险） =====
async function handleHard(row) {
  await ElMessageBox.confirm(`彻底删除专业「${row.majorName}」？数据将被物理删除，此操作不可恢复！`, '警告', { type: 'error' })
  await hardDeleteMajor(row.id)
  ElMessage.success('彻底删除成功')
  loadMajors()
}

onMounted(() => {
  loadMajors()
  loadColleges()
})
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.add-btn { margin-left: auto; }
.pager { margin-top: 14px; justify-content: flex-end; }
</style>
