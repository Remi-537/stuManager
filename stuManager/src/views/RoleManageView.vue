<script setup lang="ts">
import { enabledStatusText } from '@/utils/format'
/**
 * 角色管理（M2）：角色编码 / 名称 / 排序 / 状态 / 备注。
 *
 * 【为什么强调编码】role_code 是权限聚合与业务流程的关键字段
 *   （admin/dean/secretary/counselor/student/student_admin/club_leader），
 *   后端多处按编码判断数据范围与审批角色，因此**编码创建后不可修改**。
 * 【菜单授权不在这页做】本页只负责角色本身；勾选菜单在「菜单权限」页（覆盖式写入）。
 */
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppSegmented from '@/components/AppSegmented.vue'
import RoleLadder from '@/components/admin/RoleLadder.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import AdminWorkspaceHeader from '@/components/admin/AdminWorkspaceHeader.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { createRole, fetchRoles, removeRole, removeRoleHard, updateRole, type RoleVO } from '@/api/endpoints/role'
import { useConfirm } from '@/composables/useConfirm'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'

const toast = useToast()
const confirm = useConfirm()
const router = useRouter()
const userStore = useUserStore()

const canAdd = computed(() => userStore.hasPerm('system:role:add'))
const canUpdate = computed(() => userStore.hasPerm('system:role:update'))
const canDelete = computed(() => userStore.hasPerm('system:role:delete'))
const canAssign = computed(() => userStore.hasPerm('system:role:assign'))
const isAdmin = computed(() => userStore.hasRole('admin'))

const rows = ref<RoleVO[]>([])
const loading = ref(false)
const error = ref<Error | null>(null)

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    rows.value = (await fetchRoles()) ?? []
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('角色列表加载失败')
  } finally {
    loading.value = false
  }
}


// --- 新增 / 编辑 -------------------------------------------------------------
const dialogRef = ref<HTMLDialogElement | null>(null)
const formOpen = ref(false)
const editingId = ref<number | null>(null)
const formError = ref('')
const { pending: saving, guard } = useSubmitGuard()

const form = reactive<{ roleCode: string; roleName: string; sort: string; status: number; remark: string }>({
  roleCode: '',
  roleName: '',
  sort: '',
  status: 0,
  remark: '',
})

function openCreate(): void {
  editingId.value = null
  form.roleCode = ''
  form.roleName = ''
  form.sort = ''
  form.status = 0
  form.remark = ''
  formError.value = ''
  formOpen.value = true
  void nextTick(() => dialogRef.value?.showModal())
}

function openEdit(row: RoleVO): void {
  editingId.value = row.id
  form.roleCode = row.roleCode
  form.roleName = row.roleName
  form.sort = row.sort === null ? '' : String(row.sort)
  form.status = row.status ?? 0
  form.remark = row.remark ?? ''
  formError.value = ''
  formOpen.value = true
  void nextTick(() => dialogRef.value?.showModal())
}

function closeForm(): void {
  formOpen.value = false
  dialogRef.value?.close()
}

async function saveForm(): Promise<void> {
  await guard(async () => {
    const code = form.roleCode.trim()
    const name = form.roleName.trim()
    if (!code) {
      formError.value = '请填写角色编码'
      return
    }
    if (!name) {
      formError.value = '请填写角色名称'
      return
    }
    const sort = form.sort.trim() === '' ? null : Number(form.sort)
    if (sort !== null && Number.isNaN(sort)) {
      formError.value = '排序必须是数字'
      return
    }
    formError.value = ''
    const payload = {
      roleCode: code,
      roleName: name,
      sort,
      status: form.status,
      remark: form.remark.trim() || null,
    }
    if (editingId.value === null) {
      await createRole(payload)
      toast.success('角色已新增')
    } else {
      await updateRole(editingId.value, payload)
      toast.success('角色已保存')
    }
    closeForm()
    await load()
  })
}

async function remove(row: RoleVO): Promise<void> {
  const ok = await confirm.ask({
    title: '删除角色',
    message: `确定删除角色「${row.roleName}」吗？删除后该角色的权限立即失效，用户-角色关系保留，可在回收站恢复。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  await removeRole(row.id)
  toast.success('角色已删除')
  await load()
}

/** 彻底删除：仅管理员，且会同时清理用户-角色、角色-菜单关联，不可恢复。 */
async function removeHard(row: RoleVO): Promise<void> {
  const ok = await confirm.ask({
    title: '彻底删除角色',
    message: `确定彻底删除「${row.roleName}」吗？将同时清理该角色的用户关联与菜单关联，操作不可恢复。`,
    confirmText: '彻底删除',
    tone: 'danger',
  })
  if (!ok) return
  await removeRoleHard(row.id)
  toast.success('角色已彻底删除')
  await load()
}

/** 跳到「菜单权限」页并预选该角色。 */
function goAssign(row: RoleVO): void {
  void router.push({ path: '/menu', query: { roleId: String(row.id) } })
}

const view = ref<'table' | 'ladder'>('table')

onMounted(load)
</script>

<template>
  <div class="crud-page">
    <AdminWorkspaceHeader title="角色管理" description="维护角色编码、名称与状态；菜单权限在「菜单权限」页按角色勾选。">
      <template #actions>
        <AppSegmented
          v-model="view"
          label="角色视图"
          :options="[{ value: 'table', label: '表格' }, { value: 'ladder', label: '角色阶梯' }]"
        />
        <AppButton v-if="canAdd" variant="primary" icon="plus" @click="openCreate">新增角色</AppButton>
      </template>
    </AdminWorkspaceHeader>

    <AppCard divided>
      <template #title>角色列表</template>
      <template #description>{{ loading ? '正在加载…' : `共 ${rows.length} 个角色` }}</template>

      <AppSkeleton v-if="loading && !rows.length" :lines="5" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="角色列表加载失败" @retry="load" />
      <AppEmptyState v-else-if="!rows.length" compact icon="role" title="暂无角色" />
      <RoleLadder
        v-else-if="view === 'ladder'"
        :roles="rows"
        :can-assign="canAssign"
        @assign="goAssign"
        @members="router.push({ path: '/user', query: { roleCode: $event.roleCode } })"
      />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th scope="col">角色编码</th>
              <th scope="col">角色名称</th>
              <th scope="col">排序</th>
              <th scope="col">状态</th>
              <th scope="col">备注</th>
              <th scope="col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>{{ row.roleCode }}</td>
              <td><strong>{{ row.roleName }}</strong></td>
              <td>{{ row.sort ?? '—' }}</td>
              <td>{{ enabledStatusText(row.status) }}</td>
              <td>{{ row.remark ?? '—' }}</td>
              <td>
                <div class="crud-row-actions">
                  <AppButton v-if="canUpdate" size="s" @click="openEdit(row)">编辑</AppButton>
                  <AppButton v-if="canAssign" size="s" @click="goAssign(row)">菜单权限</AppButton>
                  <AppButton v-if="canDelete" size="s" variant="danger" @click="remove(row)">删除</AppButton>
                  <AppButton v-if="canDelete && isAdmin" size="s" variant="danger" @click="removeHard(row)">
                    彻底删除
                  </AppButton>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </AppCard>

    <dialog ref="dialogRef" class="crud-dialog" @close="formOpen = false">
      <form v-if="formOpen" class="crud-dialog__body" novalidate @submit.prevent="saveForm">
        <header class="crud-dialog__header">
          <div>
            <h2 class="crud-dialog__title">{{ editingId === null ? '新增角色' : '编辑角色' }}</h2>
            <p class="crud-dialog__desc">角色编码创建后不可修改（后端按编码判断数据范围与审批角色）。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeForm">×</button>
        </header>

        <div class="crud-form">
          <AppInput v-model="form.roleCode" label="角色编码" required :maxlength="50"
            hint="2~50 位，如 counselor" :disabled="editingId !== null" />
          <AppInput v-model="form.roleName" label="角色名称" required :maxlength="50" />
          <AppInput v-model="form.sort" label="排序" inputmode="numeric" hint="数字越小越靠前" />
          <label class="crud-field">
            <span>状态</span>
            <select v-model.number="form.status">
              <option :value="0">正常</option>
              <option :value="1">停用</option>
            </select>
          </label>
          <AppInput v-model="form.remark" label="备注" :maxlength="200" hint="可留空" />
        </div>

        <p v-if="formError" class="crud-form-error" role="alert">{{ formError }}</p>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeForm">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="saving">
            {{ editingId === null ? '新增' : '保存' }}
          </AppButton>
        </footer>
      </form>
    </dialog>
  </div>
</template>
