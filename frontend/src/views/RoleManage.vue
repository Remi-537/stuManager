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

    <!-- 新增/编辑/分配菜单共用一个对话框（对话框里只有一棵 el-tree，避免同名节点重复）：
         · create/edit：POST /system/role、PUT /system/role/{id}，menuIds 随角色一起提交（后端同事务落 sys_role_menu）
         · assign：只走专用授权口 PUT /system/menu/role-menu/{id}
         菜单树数据源与 MenuManage 同一个接口 GET /system/menu/tree。
         destroy-on-close：关闭即销毁树，下次打开才会按新的 default-checked-keys 重新回显。 -->
    <el-dialog v-model="editVisible" :title="dialogTitle" :width="isAssign ? '520px' : '560px'" destroy-on-close>
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-position="top">
        <template v-if="!isAssign">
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
        </template>
        <!-- 树接口要求 system:role:assign，没这个权限的人不渲染树（后端 create/update 带 menuIds 也会校验该权限） -->
        <el-form-item v-if="canAssign" :label="treeLabel">
          <div class="menu-tree">
            <el-tree ref="menuTreeRef" :data="menuTree" node-key="id" show-checkbox default-expand-all
                     :default-checked-keys="checkedMenuIds"
                     :props="{ label: 'menuName', children: 'children' }">
              <template #default="{ data }">
                <span>{{ data.menuName }}</span>
                <el-tag size="small" :type="data.menuType === 'D' ? 'warning' : data.menuType === 'C' ? 'success' : 'info'"
                        class="ml8">{{ data.menuType }}</el-tag>
                <el-text v-if="data.perms" type="info" size="small" class="ml8">{{ data.perms }}</el-text>
              </template>
            </el-tree>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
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

// 对话框三种模式：create 新增 / edit 编辑 / assign 只分配菜单（走专用授权口）
const mode = ref('create')
const current = ref(null)
const isAssign = computed(() => mode.value === 'assign')
const dialogTitle = computed(() => (isAssign.value
  ? `分配菜单 - ${current.value?.roleName}`
  : (editForm.id ? '编辑角色' : '新增角色')))
// 两种模式保存的语义不同，标签必须讲清楚，否则用户以为勾空就是清空权限
const treeLabel = computed(() => (isAssign.value
  ? '菜单权限（保存即覆盖该角色原有权限；一个都不勾 = 保持原权限不变）'
  : '菜单权限（勾选后随角色一起保存；一个都不勾 = 本次不改动原有权限）'))

const menuTree = ref([])
const menuTreeRef = ref()
// 回显用的勾选键（只放叶子节点，原因见 toLeafChecked 注释）
const checkedMenuIds = ref([])
// 树接口 GET /system/menu/tree 要 system:role:assign，没这个权限就不渲染树
const canAssign = computed(() => store.hasPerm('system:role:assign'))

async function loadRoles() {
  loading.value = true
  try {
    roles.value = await listRoles()
  } finally {
    loading.value = false
  }
}

/** 收集菜单树里所有「叶子节点」id（没有 children 就是叶子：目录/菜单下面通常挂按钮） */
const leafIds = computed(() => {
  const set = new Set()
  const walk = (nodes) => (nodes || []).forEach((n) => {
    if (n.children && n.children.length) walk(n.children)
    else set.add(n.id)
  })
  walk(menuTree.value)
  return set
})

/**
 * 回显只勾叶子节点，父节点交给 Element Plus 自己推导（子全勾→父自动勾，半勾→半选）。
 * 为什么不能把后端返回的 menuIds 原样丢给 default-checked-keys：
 * 它内部走 node.setChecked(true, deep=true)，父节点一勾就把自己的全部子孙都勾上——
 * 只授权了 1 个子菜单的角色，回显会被放大成整棵目录全选，点保存就是越权。
 */
function toLeafChecked(ids) {
  return (ids || []).filter((id) => leafIds.value.has(id))
}

/**
 * 提交口径 = 全勾节点 + 半选父节点。
 * 半选父节点不入库，侧边栏就少一级目录、子页面点不开（本项目已知坑，两个入口必须一致）。
 */
function collectMenuIds() {
  const tree = menuTreeRef.value
  if (!tree) return []
  return [...new Set([...tree.getCheckedKeys(), ...tree.getHalfCheckedKeys()])]
}

/** 懒加载菜单树（三个入口共用一份数据）；拉不到只影响勾选，别把对话框卡住 */
async function ensureMenuTree() {
  if (!canAssign.value || menuTree.value.length) return
  try {
    menuTree.value = await getMenuTree()
  } catch {
    ElMessage.warning('菜单树加载失败，本次不调整菜单权限')
  }
}

/** 回显某角色已授权菜单（失败就留空：空勾选 = 不提交 menuIds = 原权限保持不变） */
async function echoRoleMenus(roleId) {
  if (!canAssign.value) {
    checkedMenuIds.value = []
    return
  }
  try {
    checkedMenuIds.value = toLeafChecked(await getRoleMenuIds(roleId))
  } catch {
    checkedMenuIds.value = []
    ElMessage.warning('该角色已授权菜单加载失败，可关闭后重新打开')
  }
}

async function openCreate() {
  mode.value = 'create'
  current.value = null
  Object.assign(editForm, { id: null, roleCode: '', roleName: '', sort: 0, status: 0, remark: '' })
  checkedMenuIds.value = []
  await ensureMenuTree()
  editVisible.value = true
}

async function openEdit(row) {
  mode.value = 'edit'
  current.value = row
  Object.assign(editForm, row)
  await ensureMenuTree()
  await echoRoleMenus(row.id)
  editVisible.value = true
}

async function openAssignMenu(row) {
  mode.value = 'assign'
  current.value = row
  Object.assign(editForm, row)
  await ensureMenuTree()
  await echoRoleMenus(row.id)
  editVisible.value = true
}

/** 保存分派：分配菜单模式走专用授权口，其余走角色新增/修改（menuIds 一并提交） */
async function handleSave() {
  if (isAssign.value) {
    await handleAssignMenu()
    return
  }
  await handleSubmit()
}

async function handleSubmit() {
  await editFormRef.value.validate()
  saving.value = true
  try {
    const { id, roleCode, roleName, sort, status, remark } = editForm
    const payload = { roleCode, roleName, sort, status, remark }
    if (canAssign.value) {
      const menuIds = collectMenuIds()
      // 空集合不传：后端约定 menuIds 为空 = 本次不动菜单关联（专用授权接口同样拒绝清空）
      if (menuIds.length) payload.menuIds = menuIds
    }
    if (id) {
      await updateRole(id, payload)
      ElMessage.success('修改成功')
    } else {
      await createRole(payload)
      ElMessage.success('新增成功')
    }
    editVisible.value = false
    loadRoles()
  } finally {
    saving.value = false
  }
}

/** 专用授权入口：覆盖式 PUT /system/menu/role-menu/{roleId}（只改权限，不动角色基本信息） */
async function handleAssignMenu() {
  const menuIds = collectMenuIds()
  if (!menuIds.length) {
    ElMessage.warning('请至少勾选一个菜单')
    return
  }
  saving.value = true
  try {
    await assignRoleMenus(current.value.id, menuIds)
    ElMessage.success('分配成功')
    editVisible.value = false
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

onMounted(loadRoles)
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.ml8 { margin-left: 8px; }
/* 菜单树限高滚动：89 项菜单全展开会把对话框撑到屏幕外 */
.menu-tree {
  width: 100%;
  max-height: 300px;
  overflow: auto;
  border: 1px solid var(--el-border-color);
  border-radius: 4px;
  padding: 8px;
}
</style>
