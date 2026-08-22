<template>
  <el-card shadow="never">
    <!-- 查询条件：GET /api/demo/user/list?keyword=&userType=&deleted=&pageNum=&pageSize= -->
    <el-form inline class="toolbar">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="账号/姓名/学号工号" clearable style="width: 200px"
                  @keyup.enter="search" />
      </el-form-item>
      <el-form-item label="类型">
        <el-select v-model="query.userType" placeholder="全部" clearable style="width: 110px">
          <el-option label="教师" :value="1" />
          <el-option label="学生" :value="2" />
        </el-select>
      </el-form-item>
      <el-form-item label="删除状态">
        <el-select v-model="query.deleted" style="width: 110px">
          <el-option label="正常" :value="0" />
          <el-option label="已删除" :value="1" />
          <el-option label="全部" :value="''" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
      <el-form-item class="batch-btns">
        <el-button type="danger" plain :disabled="!selectedIds.length" @click="handleBatchSoft">批量删除</el-button>
        <el-button type="danger" :disabled="!selectedIds.length" @click="handleBatchHard">批量彻底删除</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="users" border stripe v-loading="loading" @selection-change="onSelectionChange">
      <el-table-column type="selection" width="45" />
      <el-table-column prop="userNo" label="学号/工号" width="110">
        <template #default="{ row }">{{ row.userNo || '-' }}</template>
      </el-table-column>
      <el-table-column prop="username" label="登录账号" width="140" />
      <el-table-column prop="realName" label="姓名" width="120" />
      <el-table-column label="类型" width="80">
        <template #default="{ row }">
          <el-tag :type="row.userType === 1 ? 'warning' : 'success'" size="small">
            {{ row.userType === 1 ? '教师' : '学生' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="角色" min-width="140">
        <template #default="{ row }">
          <el-tag v-for="r in row.roles" :key="r" size="small" type="info" class="mr4">{{ r }}</el-tag>
          <span v-if="!row.roles?.length" class="muted">未分配</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag v-if="row.deleted === 1" type="danger" size="small">已删除</el-tag>
          <el-tag v-else :type="row.status === 0 ? 'success' : 'warning'" size="small">
            {{ row.status === 0 ? '正常' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button v-if="store.hasPerm('system:user:list')" link type="info" @click="openDetail(row)">详情</el-button>
          <el-button v-if="store.hasPerm('system:user:update') && row.deleted !== 1" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="store.hasPerm('system:user:assign') && row.deleted !== 1" link type="warning" @click="openAssign(row)">分配角色</el-button>
          <el-button v-if="store.hasPerm('system:user:delete') && row.deleted !== 1" link type="danger" @click="handleSoft(row)">删除</el-button>
          <el-button v-if="store.hasPerm('system:user:delete') && row.deleted === 1" link type="danger" @click="handleHard(row)">彻底删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 分页：total 用于算总页数，pageNum/pageSize 变化时重新查询 -->
    <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                   :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   :page-sizes="[10, 20, 50]" @current-change="loadUsers" @size-change="loadUsers" />

    <!-- 用户详情：GET /api/demo/user/{id} -->
    <el-dialog v-model="detailVisible" title="用户详情" width="520px">
      <el-descriptions :column="1" border v-if="detail">
        <el-descriptions-item label="学号/工号">{{ detail.userNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="登录账号">{{ detail.username }}</el-descriptions-item>
        <el-descriptions-item label="姓名">{{ detail.realName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="类型">{{ detail.userType === 1 ? '教师' : '学生' }}</el-descriptions-item>
        <el-descriptions-item label="角色">{{ detail.roles?.join('、') || '未分配' }}</el-descriptions-item>
        <el-descriptions-item label="联系电话">{{ detail.phone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="邮箱">{{ detail.email || '-' }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ detail.deleted === 1 ? '已删除' : detail.status === 0 ? '正常' : '停用' }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ detail.createTime }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>

    <!-- 编辑用户：PUT /api/demo/user/{id} -->
    <el-dialog v-model="editVisible" :title="`编辑用户 - ${editForm.realName || editForm.username}`" width="460px">
      <el-form ref="editFormRef" :model="editForm" label-position="top">
        <el-form-item label="姓名">
          <el-input v-model="editForm.realName" placeholder="请输入姓名" />
        </el-form-item>
        <el-form-item label="用户类型">
          <el-radio-group v-model="editForm.userType">
            <el-radio :value="1">教师</el-radio>
            <el-radio :value="2">学生</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="学号/工号">
          <el-input v-model="editForm.userNo" placeholder="学生填学号，教师填工号" />
        </el-form-item>
        <el-form-item label="联系电话">
          <el-input v-model="editForm.phone" placeholder="请输入联系电话" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="editForm.email" placeholder="请输入邮箱" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="editForm.status">
            <el-radio :value="0">正常</el-radio>
            <el-radio :value="1">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 分配角色：POST /api/demo/user/{id}/roles -->
    <el-dialog v-model="assignVisible" :title="`分配角色 - ${current?.realName || current?.username}`" width="480px">
      <el-checkbox-group v-model="selectedRoleIds">
        <el-checkbox v-for="r in roles" :key="r.id" :value="r.id" class="role-item">
          {{ r.roleName }}（{{ r.roleCode }}）
        </el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleAssign">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  pageUsers, getUser, updateUser, assignRoles,
  deleteUser, hardDeleteUser, batchDeleteUsers, batchHardDeleteUsers,
} from '../api/user'
import { listRoles } from '../api/role'
import { useUserStore } from '../stores/user'

const store = useUserStore()

const users = ref([])
const roles = ref([])
const total = ref(0)
const loading = ref(false)

// 查询分页条件（删除状态默认"正常"）
const query = reactive({ keyword: '', userType: null, deleted: 0, pageNum: 1, pageSize: 10 })

async function loadUsers() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.keyword) params.keyword = query.keyword
    if (query.userType !== null && query.userType !== undefined) params.userType = query.userType
    // deleted 空字符串 = 全部（后端不传该参数即全部）
    if (query.deleted !== '' && query.deleted !== null && query.deleted !== undefined) params.deleted = query.deleted
    const page = await pageUsers(params)
    users.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  loadUsers()
}

function resetQuery() {
  Object.assign(query, { keyword: '', userType: null, deleted: 0, pageNum: 1 })
  loadUsers()
}

// ===== 多选（批量删除） =====
const selectedIds = ref([])
function onSelectionChange(rows) {
  selectedIds.value = rows.map((r) => r.id)
}

async function handleBatchSoft() {
  if (!selectedIds.value.length) return
  await ElMessageBox.confirm(`确定批量删除选中的 ${selectedIds.value.length} 个用户吗？（进入回收站，可恢复前不可登录）`, '提示', { type: 'warning' })
  await batchDeleteUsers(selectedIds.value)
  // 引导去回收站（同单个删除）
  try {
    await ElMessageBox.confirm('已移入回收站。是否前往回收站继续操作（可彻底删除）？', '提示', {
      confirmButtonText: '前往回收站', cancelButtonText: '稍后再说', type: 'success',
    })
    query.deleted = 1
  } catch (e) {
    ElMessage.success('批量删除成功（已进入回收站）')
  }
  loadUsers()
}

async function handleBatchHard() {
  if (!selectedIds.value.length) return
  await ElMessageBox.confirm(`彻底删除 ${selectedIds.value.length} 个用户？此操作不可恢复！（仅已进入回收站的用户可彻底删除）`, '警告', { type: 'error' })
  await batchHardDeleteUsers(selectedIds.value)
  ElMessage.success('批量彻底删除成功')
  loadUsers()
}

// ===== 详情 / 编辑 / 删除 =====
const detailVisible = ref(false)
const detail = ref(null)
async function openDetail(row) {
  detail.value = await getUser(row.id)
  detailVisible.value = true
}

const editVisible = ref(false)
const saving = ref(false)
const editForm = reactive({ id: null, realName: '', userType: 2, userNo: '', phone: '', email: '', status: 0 })
function openEdit(row) {
  Object.assign(editForm, {
    id: row.id, realName: row.realName, userType: row.userType, userNo: row.userNo,
    phone: row.phone, email: row.email, status: row.status,
  })
  editVisible.value = true
}

async function handleEdit() {
  saving.value = true
  try {
    const { id, realName, userType, userNo, phone, email, status } = editForm
    await updateUser(id, { realName, userType, userNo, phone, email, status })
    ElMessage.success('保存成功')
    editVisible.value = false
    loadUsers()
  } finally {
    saving.value = false
  }
}

async function handleSoft(row) {
  await ElMessageBox.confirm(`确定删除用户「${row.realName || row.username}」吗？删除后不可登录。`, '提示', { type: 'warning' })
  await deleteUser(row.id)
  // 引导去回收站：当前筛选是"正常"，已删行会从列表消失——不引导用户会"找不到人"
  try {
    await ElMessageBox.confirm('已移入回收站。是否前往回收站继续操作（可彻底删除）？', '提示', {
      confirmButtonText: '前往回收站', cancelButtonText: '稍后再说', type: 'success',
    })
    query.deleted = 1   // 切换到"已删除"视图
  } catch (e) {
    ElMessage.success('删除成功（已进入回收站）')   // 用户选"稍后再说"
  }
  loadUsers()
}

async function handleHard(row) {
  await ElMessageBox.confirm(`彻底删除「${row.realName || row.username}」？此操作不可恢复！`, '警告', { type: 'error' })
  await hardDeleteUser(row.id)
  ElMessage.success('彻底删除成功')
  loadUsers()
}

// ===== 分配角色 =====
const assignVisible = ref(false)
const current = ref(null)
const selectedRoleIds = ref([])
async function openAssign(row) {
  current.value = row
  if (!roles.value.length) roles.value = await listRoles()
  selectedRoleIds.value = roles.value
    .filter((r) => row.roles?.includes(r.roleCode))
    .map((r) => r.id)
  assignVisible.value = true
}

async function handleAssign() {
  saving.value = true
  try {
    await assignRoles(current.value.id, selectedRoleIds.value)
    ElMessage.success('分配成功')
    assignVisible.value = false
    loadUsers()
  } finally {
    saving.value = false
  }
}

onMounted(loadUsers)
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.batch-btns { margin-left: auto; }
.pager { margin-top: 14px; justify-content: flex-end; }
.mr4 { margin-right: 4px; }
.muted { color: #909399; font-size: 12px; }
.role-item { display: block; margin: 6px 0; }
</style>
