<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-button v-if="store.hasPerm('system:role:add')" type="primary" @click="openCreate">新增角色</el-button>
    </div>

    <el-table :data="roles" border stripe v-loading="loading">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="roleCode" label="角色编码" width="140" />
      <el-table-column prop="roleName" label="角色名称" width="150" />
      <el-table-column prop="sort" label="排序" width="70" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 0 ? 'success' : 'danger'" size="small">
            {{ row.status === 0 ? '正常' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="remark" label="备注" />
      <el-table-column label="操作" width="260">
        <template #default="{ row }">
          <el-button v-if="store.hasPerm('system:role:update')" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="store.hasPerm('system:role:assign')" link type="warning" @click="openAssignMenu(row)">分配菜单</el-button>
          <el-button v-if="store.hasPerm('system:role:delete')" link type="danger" @click="handleDelete(row)">删除</el-button>
          <el-button v-if="store.hasPerm('system:role:delete')" link type="danger" @click="handleHardDelete(row)">彻底删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 新增/编辑：POST /api/system/role 或 PUT /api/system/role/{id} -->
    <el-dialog v-model="editVisible" :title="editForm.id ? '编辑角色' : '新增角色'" width="480px">
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-position="top">
        <el-form-item label="角色编码（2~50 位，不可修改）" prop="roleCode">
          <el-input v-model="editForm.roleCode" :disabled="!!editForm.id" placeholder="如 counselor" />
        </el-form-item>
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="editForm.roleName" placeholder="如 辅导员" />
        </el-form-item>
        <el-form-item label="排序" prop="sort">
          <el-input-number v-model="editForm.sort" :min="0" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="editForm.status">
            <el-radio :value="0">正常</el-radio>
            <el-radio :value="1">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="editForm.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 分配菜单：树形勾选，GET /system/menu/tree + GET role-menu/{id} 回显 + PUT 保存 -->
    <el-dialog v-model="menuDialogVisible" :title="`分配菜单 - ${current?.roleName}`" width="520px">
      <el-tree ref="menuTreeRef" :data="menuTree" node-key="id" show-checkbox default-expand-all
               :props="{ label: 'menuName', children: 'children' }">
        <template #default="{ data }">
          <span>{{ data.menuName }}</span>
          <el-tag size="small" :type="data.menuType === 'D' ? 'warning' : data.menuType === 'C' ? 'success' : 'info'"
                  class="ml8">{{ data.menuType }}</el-tag>
          <el-text v-if="data.perms" type="info" size="small" class="ml8">{{ data.perms }}</el-text>
        </template>
      </el-tree>
      <template #footer>
        <el-button @click="menuDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleAssignMenu">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listRoles, createRole, updateRole, deleteRole, hardDeleteRole } from '../api/role'
import { getMenuTree, getRoleMenuIds, assignRoleMenus } from '../api/menu'
import { useUserStore } from '../stores/user'

const store = useUserStore()

const roles = ref([])
const loading = ref(false)

const editVisible = ref(false)
const saving = ref(false)
const editFormRef = ref()
const editForm = reactive({ id: null, roleCode: '', roleName: '', sort: 0, status: 0, remark: '' })
const editRules = {
  roleCode: [
    { required: true, message: '请输入角色编码', trigger: 'blur' },
    { min: 2, max: 50, message: '编码长度 2~50 位', trigger: 'blur' },
  ],
  roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
}

const menuTree = ref([])
const menuTreeRef = ref()
const menuDialogVisible = ref(false)
const current = ref(null)

async function loadRoles() {
  loading.value = true
  try {
    roles.value = await listRoles()
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(editForm, { id: null, roleCode: '', roleName: '', sort: 0, status: 0, remark: '' })
  editVisible.value = true
}

function openEdit(row) {
  Object.assign(editForm, row)
  editVisible.value = true
}

async function handleSubmit() {
  await editFormRef.value.validate()
  saving.value = true
  try {
    const { id, roleCode, roleName, sort, status, remark } = editForm
    if (id) {
      await updateRole(id, { roleCode, roleName, sort, status, remark })
      ElMessage.success('修改成功')
    } else {
      await createRole({ roleCode, roleName, sort, status, remark })
      ElMessage.success('新增成功')
    }
    editVisible.value = false
    loadRoles()
  } finally {
    saving.value = false
  }
}

// ===== 删除（软删除：权限立即失效，列表自动过滤） =====
async function handleDelete(row) {
  await ElMessageBox.confirm(`确定删除角色「${row.roleName}」吗？删除后其用户将立即失去该角色权限。`, '警告', { type: 'warning' })
  await deleteRole(row.id)
  ElMessage.success('删除成功')
  loadRoles()
}

// ===== 彻底删除（物理删除，无需先软删；弹窗二次确认兜底不可恢复风险） =====
async function handleHardDelete(row) {
  await ElMessageBox.confirm(`彻底删除角色「${row.roleName}」？数据将被物理删除，此操作不可恢复！`, '警告', { type: 'error' })
  await hardDeleteRole(row.id)
  ElMessage.success('彻底删除成功')
  loadRoles()
}

async function openAssignMenu(row) {
  current.value = row
  if (!menuTree.value.length) menuTree.value = await getMenuTree()
  const ids = await getRoleMenuIds(row.id)   // 回显：当前已分配的菜单 ID
  menuDialogVisible.value = true
  // 等弹窗渲染完成再勾选（树节点是懒渲染的，直接 set 可能不生效）
  setTimeout(() => menuTreeRef.value?.setCheckedKeys(ids || []), 100)
}

async function handleAssignMenu() {
  saving.value = true
  try {
    const checked = menuTreeRef.value.getCheckedKeys()
    const half = menuTreeRef.value.getHalfCheckedKeys()
    // 勾选的全部子节点 + 半选父节点一起提交（覆盖式：后端先清空再插入）
    await assignRoleMenus(current.value.id, [...checked, ...half])
    ElMessage.success('分配成功')
    menuDialogVisible.value = false
  } finally {
    saving.value = false
  }
}

onMounted(loadRoles)
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.ml8 { margin-left: 8px; }
</style>
