<template>
  <el-card shadow="never">
    <!-- 查询条件：GET /api/edu/college/page?keyword=&pageNum=&pageSize= -->
    <el-form inline class="toolbar">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="学院编码/名称" clearable style="width: 200px"
                  @keyup.enter="search" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
      <el-form-item class="add-btn">
        <el-button v-if="store.hasPerm('system:college:add')" type="primary" plain @click="openCreate">新增学院</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="colleges" border stripe v-loading="loading">
      <el-table-column prop="collegeCode" label="学院编码" width="110" />
      <el-table-column prop="collegeName" label="学院名称" min-width="160" />
      <el-table-column prop="sort" label="排序" width="80" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 0 ? 'success' : 'warning'" size="small">
            {{ row.status === 0 ? '正常' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <el-button v-if="store.hasPerm('system:college:update')" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="store.hasPerm('system:college:delete')" link type="danger" @click="handleSoft(row)">删除</el-button>
          <el-button v-if="store.hasPerm('system:college:delete')" link type="danger" @click="handleHard(row)">彻底删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                   :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   :page-sizes="[10, 20, 50]" @current-change="loadColleges" @size-change="loadColleges" />

    <!-- 新增/编辑学院：POST /api/edu/college 或 PUT /api/edu/college/{id} -->
    <el-dialog v-model="formVisible" :title="form.id ? `编辑学院 - ${form.collegeName}` : '新增学院'" width="460px">
      <el-form :model="form" label-position="top">
        <el-form-item label="学院编码" required>
          <el-input v-model="form.collegeCode" :disabled="!!form.id" placeholder="2~20 位，如 CS（编辑时不可改）" />
        </el-form-item>
        <el-form-item label="学院名称" required>
          <el-input v-model="form.collegeName" placeholder="如 计算机学院" />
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
import { pageColleges, createCollege, updateCollege, deleteCollege, hardDeleteCollege } from '../api/college'
import { useUserStore } from '../stores/user'

const store = useUserStore()

const colleges = ref([])
const total = ref(0)
const loading = ref(false)

const query = reactive({ keyword: '', pageNum: 1, pageSize: 10 })

async function loadColleges() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.keyword) params.keyword = query.keyword
    const page = await pageColleges(params)
    colleges.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  loadColleges()
}

function resetQuery() {
  Object.assign(query, { keyword: '', pageNum: 1 })
  loadColleges()
}

// ===== 新增 / 编辑 =====
const formVisible = ref(false)
const saving = ref(false)
const form = reactive({ id: null, collegeCode: '', collegeName: '', sort: 0, status: 0 })

function openCreate() {
  Object.assign(form, { id: null, collegeCode: '', collegeName: '', sort: 0, status: 0 })
  formVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id, collegeCode: row.collegeCode, collegeName: row.collegeName,
    sort: row.sort, status: row.status,
  })
  formVisible.value = true
}

async function handleSubmit() {
  saving.value = true
  try {
    const { id, collegeCode, collegeName, sort, status } = form
    if (id) {
      // 编辑：collegeCode 仅占位随 DTO 必填提交，后端不生效
      await updateCollege(id, { collegeCode, collegeName, sort, status })
    } else {
      await createCollege({ collegeCode, collegeName, sort, status })
    }
    ElMessage.success('保存成功')
    formVisible.value = false
    loadColleges()
  } finally {
    saving.value = false
  }
}

// ===== 删除（软删除；学院下有专业时后端 400 拒绝） =====
async function handleSoft(row) {
  await ElMessageBox.confirm(`确定删除学院「${row.collegeName}」吗？`, '提示', { type: 'warning' })
  await deleteCollege(row.id)
  ElMessage.success('删除成功')
  loadColleges()
}

// ===== 彻底删除（物理删除，无需先软删；弹窗二次确认兜底不可恢复风险） =====
async function handleHard(row) {
  await ElMessageBox.confirm(`彻底删除学院「${row.collegeName}」？数据将被物理删除，此操作不可恢复！`, '警告', { type: 'error' })
  await hardDeleteCollege(row.id)
  ElMessage.success('彻底删除成功')
  loadColleges()
}

onMounted(loadColleges)
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.add-btn { margin-left: auto; }
.pager { margin-top: 14px; justify-content: flex-end; }
</style>
