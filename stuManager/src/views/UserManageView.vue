<script setup lang="ts">
import { enabledStatusText } from '@/utils/format'
/**
 * 用户管理（M2）：账号、身份、归属学院、状态与角色分配。
 *
 * 【身份与角色正交】userType（1 教师/管理岗，2 学生）表示"本质身份"，
 *   角色表示"能干什么"；学生管理员就是 userType=2 但拿到管理角色，两者不能互相推断。
 * 【危险操作】删除分软删（进回收站可恢复）与彻底删除（同时清理用户-角色关联）；
 *   后端拒绝删除当前登录用户（400）。彻底删除仅管理员可见。
 * 【角色文案】SysUserVO.roles 是角色**编码**数组，这里用 /system/role/list 映射成名称；
 *   无 system:role:list 权限时降级为直接显示编码（不隐藏事实）。
 */
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import AdminWorkspaceHeader from '@/components/admin/AdminWorkspaceHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { fetchClassOptions, fetchCollegeOptions, type ClassOption, type CollegeOption } from '@/api/endpoints/edu'
import { fetchRoles, type RoleVO } from '@/api/endpoints/role'
import {
  assignUserRoles,
  createUser,
  fetchUserPage,
  removeUser,
  removeUserHard,
  updateUser,
  type SysUserVO,
} from '@/api/endpoints/user'
import { useConfirm } from '@/composables/useConfirm'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'

const toast = useToast()
const confirm = useConfirm()
const userStore = useUserStore()
const router = useRouter()

const canAdd = computed(() => userStore.hasPerm('system:user:add'))
const canUpdate = computed(() => userStore.hasPerm('system:user:update'))
const canDelete = computed(() => userStore.hasPerm('system:user:delete'))
const canAssign = computed(() => userStore.hasPerm('system:user:assign'))
const isAdmin = computed(() => userStore.hasRole('admin'))

// --- 基础下拉 ---------------------------------------------------------------
const collegeOptions = ref<CollegeOption[]>([])
const classOptions = ref<ClassOption[]>([])
const roles = ref<RoleVO[]>([])

const roleNameByCode = computed(() => {
  const map = new Map<string, string>()
  for (const role of roles.value) map.set(role.roleCode, role.roleName)
  return map
})

function roleLabel(codes: string[] | null): string {
  if (!codes || codes.length === 0) return '未分配'
  return codes.map((code) => roleNameByCode.value.get(code) ?? code).join('、')
}

async function loadOptions(): Promise<void> {
  const [colleges, classes] = await Promise.allSettled([fetchCollegeOptions(), fetchClassOptions()])
  collegeOptions.value = colleges.status === 'fulfilled' ? colleges.value : []
  classOptions.value = classes.status === 'fulfilled' ? classes.value : []
  if (canAssign.value || canUpdate.value) {
    try {
      roles.value = (await fetchRoles()) ?? []
    } catch {
      roles.value = []
    }
  }
}

// --- 列表 -------------------------------------------------------------------
const rows = ref<SysUserVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const appliedKeyword = ref('')
const userTypeFilter = ref<number | null>(null)
const statusFilter = ref<number | null>(null)
const loading = ref(false)
const error = ref<Error | null>(null)

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const result = await fetchUserPage({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: appliedKeyword.value,
      userType: userTypeFilter.value ?? undefined,
      status: statusFilter.value ?? undefined,
    })
    rows.value = result.records ?? []
    total.value = result.total ?? 0
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('用户列表加载失败')
  } finally {
    loading.value = false
  }
}

function search(): void {
  appliedKeyword.value = keyword.value.trim()
  pageNum.value = 1
  void load()
}

function resetSearch(): void {
  keyword.value = ''
  appliedKeyword.value = ''
  userTypeFilter.value = null
  statusFilter.value = null
  pageNum.value = 1
  void load()
}

function onPage(next: number): void {
  pageNum.value = next
  void load()
}

function onPageSize(next: number): void {
  pageSize.value = next
  pageNum.value = 1
  void load()
}

function userTypeText(type: number | null): string {
  if (type === 2) return '学生'
  return '教师'
}


function collegeName(id: number | null): string {
  if (id === null) return '—'
  return collegeOptions.value.find((item) => item.id === id)?.collegeName ?? `#${id}`
}

// --- 新增 / 编辑 -------------------------------------------------------------
const dialogRef = ref<HTMLDialogElement | null>(null)
const formOpen = ref(false)
const editingId = ref<number | null>(null)
const formError = ref('')
const { pending: saving, guard } = useSubmitGuard()

const form = reactive<{
  username: string
  password: string
  realName: string
  userType: number
  userNo: string
  collegeId: number | null
  classId: number | null
  phone: string
  email: string
  status: number
  roleIds: number[]
}>({
  username: '',
  password: '',
  realName: '',
  userType: 1,
  userNo: '',
  collegeId: null,
  classId: null,
  phone: '',
  email: '',
  status: 0,
  roleIds: [],
})

function openCreate(): void {
  editingId.value = null
  form.username = ''
  form.password = ''
  form.realName = ''
  form.userType = 1
  form.userNo = ''
  form.collegeId = null
  form.classId = null
  form.phone = ''
  form.email = ''
  form.status = 0
  form.roleIds = []
  formError.value = ''
  formOpen.value = true
  void nextTick(() => dialogRef.value?.showModal())
}

function onUserTypeChange(): void {
  formError.value = ''
  if (form.userType !== 2) form.classId = null
}

function openEdit(row: SysUserVO): void {
  editingId.value = row.id
  form.username = row.username
  form.password = ''
  form.realName = row.realName ?? ''
  form.userType = row.userType ?? 1
  form.userNo = row.userNo ?? ''
  form.collegeId = row.collegeId
  form.classId = null
  form.phone = row.phone ?? ''
  form.email = row.email ?? ''
  form.status = row.status ?? 0
  form.roleIds = []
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
    const username = form.username.trim()
    if (!username) {
      formError.value = '请填写登录账号'
      return
    }
    if (editingId.value === null) {
      if (form.password.length < 6) {
        formError.value = '初始密码至少 6 位'
        return
      }
      if (form.userType === 2) {
        if (!form.realName.trim()) {
          formError.value = '请填写学生姓名'
          return
        }
        if (!form.userNo.trim()) {
          formError.value = '请填写学生学号'
          return
        }
      }
      formError.value = ''
      try {
        await createUser({
          username,
          password: form.password,
          realName: form.realName.trim() || null,
          userType: form.userType,
          userNo: form.userNo.trim() || null,
          collegeId: form.userType === 2 ? null : form.collegeId,
          classId: form.userType === 2 ? form.classId : null,
          phone: form.phone.trim() || null,
          email: form.email.trim() || null,
          status: form.status,
          roleIds: form.roleIds.length ? form.roleIds : null,
        }, { silent: true })
      } catch (caught) {
        formError.value = caught instanceof Error ? caught.message : '新增用户失败'
        return
      }
      toast.success(form.userType === 2 ? '学生账号与档案已创建，可在学生管理中查看' : '用户已新增')
    } else {
      formError.value = ''
      try {
        await updateUser(editingId.value, {
          username,
          realName: form.realName.trim() || null,
          userType: form.userType,
          userNo: form.userNo.trim() || null,
          collegeId: form.collegeId,
          phone: form.phone.trim() || null,
          email: form.email.trim() || null,
          status: form.status,
        }, { silent: true })
      } catch (caught) {
        formError.value = caught instanceof Error ? caught.message : '保存用户失败'
        return
      }
      toast.success('用户已保存')
    }
    closeForm()
    await load()
  })
}

// --- 角色分配 ---------------------------------------------------------------
const roleDialogRef = ref<HTMLDialogElement | null>(null)
const roleDialogOpen = ref(false)
const roleTarget = ref<SysUserVO | null>(null)
const roleSelection = ref<number[]>([])
const { pending: assigning, guard: guardAssign } = useSubmitGuard()

function openAssign(row: SysUserVO): void {
  roleTarget.value = row
  const codes = new Set(row.roles ?? [])
  roleSelection.value = roles.value.filter((role) => codes.has(role.roleCode)).map((role) => role.id)
  roleDialogOpen.value = true
  void nextTick(() => roleDialogRef.value?.showModal())
}

function closeAssign(): void {
  roleDialogOpen.value = false
  roleDialogRef.value?.close()
}

/** 分配角色弹窗：改 roleSelection */
function toggleRole(id: number, checked: boolean): void {
  if (checked) {
    if (!roleSelection.value.includes(id)) roleSelection.value = [...roleSelection.value, id]
  } else {
    roleSelection.value = roleSelection.value.filter((item) => item !== id)
  }
}

/** 新增用户弹窗：改 form.roleIds（初始角色） */
function toggleFormRole(id: number, checked: boolean): void {
  if (checked) {
    if (!form.roleIds.includes(id)) form.roleIds = [...form.roleIds, id]
  } else {
    form.roleIds = form.roleIds.filter((item) => item !== id)
  }
}

async function saveAssign(): Promise<void> {
  await guardAssign(async () => {
    if (!roleTarget.value) return
    if (roleSelection.value.length === 0) {
      toast.warning('至少选择一个角色')
      return
    }
    await assignUserRoles(roleTarget.value.id, roleSelection.value)
    toast.success('角色已更新')
    closeAssign()
    await load()
  })
}

// --- 修改密码 ---------------------------------------------------------------
const passwordDialogRef = ref<HTMLDialogElement | null>(null)
const passwordOpen = ref(false)
const passwordTarget = ref<SysUserVO | null>(null)
const passwordError = ref('')
const passwordForm = reactive({ password: '', confirm: '' })
const { pending: resettingPassword, guard: guardPassword } = useSubmitGuard()

function openPassword(row: SysUserVO): void {
  passwordTarget.value = row
  passwordForm.password = ''
  passwordForm.confirm = ''
  passwordError.value = ''
  passwordOpen.value = true
  void nextTick(() => passwordDialogRef.value?.showModal())
}

function closePassword(): void {
  passwordOpen.value = false
  passwordDialogRef.value?.close()
}

async function savePassword(): Promise<void> {
  await guardPassword(async () => {
    if (!passwordTarget.value) return
    if (passwordForm.password.length < 6 || passwordForm.password.length > 100) {
      passwordError.value = '密码长度需为 6~100 位'
      return
    }
    if (passwordForm.password !== passwordForm.confirm) {
      passwordError.value = '两次输入的密码不一致'
      return
    }
    passwordError.value = ''
    await updateUser(passwordTarget.value.id, { password: passwordForm.password })
    toast.success(`已重置「${passwordTarget.value.realName ?? passwordTarget.value.username}」的密码`)
    closePassword()
  })
}

// --- 删除 -------------------------------------------------------------------
async function remove(row: SysUserVO): Promise<void> {
  const ok = await confirm.ask({
    title: '删除用户',
    message: `确定删除「${row.realName ?? row.username}」吗？删除后进入回收站，可恢复。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  await removeUser(row.id)
  toast.success('用户已删除')
  if (rows.value.length === 1 && pageNum.value > 1) pageNum.value -= 1
  await load()
}

async function removeHard(row: SysUserVO): Promise<void> {
  const ok = await confirm.ask({
    title: '彻底删除用户',
    message: `确定彻底删除「${row.realName ?? row.username}」吗？将同时清理该用户的角色关联，操作不可恢复。`,
    confirmText: '彻底删除',
    tone: 'danger',
  })
  if (!ok) return
  await removeUserHard(row.id)
  toast.success('用户已彻底删除')
  if (rows.value.length === 1 && pageNum.value > 1) pageNum.value -= 1
  await load()
}

onMounted(() => {
  void loadOptions()
  void load()
})
</script>

<template>
  <div class="crud-page">
    <AdminWorkspaceHeader title="用户管理"
      description="维护登录账号、身份与归属学院，并为用户分配角色；身份（师生）与角色（权限）是两件事。">
      <template #actions>
        <AppButton v-if="canAdd" variant="primary" icon="plus" @click="openCreate">新增用户</AppButton>
      </template>
    </AdminWorkspaceHeader>

    <AppCard divided>
      <template #title>用户列表</template>
      <template #description>{{ loading ? '正在加载…' : `共 ${total} 个用户` }}</template>

      <form class="crud-toolbar" role="search" @submit.prevent="search">
        <AppInput v-model="keyword" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="登录账号或姓名" />
        <label class="crud-field crud-toolbar__field">
          <span>身份</span>
          <select v-model.number="userTypeFilter" @change="search">
            <option :value="null">全部身份</option>
            <option :value="1">教师 / 管理岗</option>
            <option :value="2">学生</option>
          </select>
        </label>
        <label class="crud-field crud-toolbar__field">
          <span>状态</span>
          <select v-model.number="statusFilter" @change="search">
            <option :value="null">全部状态</option>
            <option :value="0">正常</option>
            <option :value="1">停用</option>
          </select>
        </label>
        <div class="crud-toolbar__actions">
          <AppButton type="submit">查询</AppButton>
          <AppButton variant="ghost" @click="resetSearch">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="loading && !rows.length" :lines="5" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="用户列表加载失败" @retry="load" />
      <AppEmptyState v-else-if="!rows.length" compact icon="user" title="暂无用户"
        description="点击右上角「新增用户」开始维护。" />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th scope="col">账号 / 姓名</th>
              <th scope="col">身份</th>
              <th scope="col">学号 / 工号</th>
              <th scope="col">归属学院</th>
              <th scope="col">状态</th>
              <th scope="col">角色</th>
              <th scope="col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>
                <strong>{{ row.realName ?? '未填写姓名' }}</strong>
                <small>{{ row.username }}</small>
              </td>
              <td>{{ userTypeText(row.userType) }}</td>
              <td>{{ row.userNo ?? '—' }}</td>
              <td>{{ collegeName(row.collegeId) }}</td>
              <td>{{ enabledStatusText(row.status) }}</td>
              <td>{{ roleLabel(row.roles) }}</td>
              <td>
                <div class="crud-row-actions">
                  <AppButton v-if="canUpdate" size="s" @click="openEdit(row)">编辑</AppButton>
                  <AppButton v-if="canUpdate" size="s" @click="openPassword(row)">修改密码</AppButton>
                  <AppButton v-if="canAssign" size="s" @click="openAssign(row)">分配角色</AppButton>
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

      <AppPagination v-if="total" :page-num="pageNum" :page-size="pageSize" :total="total"
        :disabled="loading" @update:page-num="onPage" @update:page-size="onPageSize" />
    </AppCard>

    <!-- 新增 / 编辑 -->
    <dialog ref="dialogRef" class="crud-dialog" @close="formOpen = false">
      <form v-if="formOpen" class="crud-dialog__body" novalidate @submit.prevent="saveForm">
        <header class="crud-dialog__header">
          <div>
            <h2 class="crud-dialog__title">{{ editingId === null ? '新增用户' : '编辑用户' }}</h2>
            <p class="crud-dialog__desc">
              {{ editingId === null
                ? (form.userType === 2
                  ? '学生账号会同时创建学生档案并分配「学生」角色；可选择班级，重复的学号/账号会给出提示。'
                  : '账号与初始密码创建后由本人首次登录时修改；可同时指定初始角色。')
                : '登录账号可修改（全局唯一，修改后本人需用新账号重新登录）；密码请使用「修改密码」。' }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeForm">×</button>
        </header>

        <div class="crud-form">
          <AppInput v-model="form.username" label="登录账号" required :maxlength="50"
            hint="3~50 位，唯一；修改后本人需用新账号重新登录" />
          <AppInput v-if="editingId === null" v-model="form.password" label="初始密码" type="password"
            required revealable :maxlength="100" hint="至少 6 位；本人首次登录会强制改密" />
          <AppInput v-model="form.realName" label="真实姓名" :maxlength="50" :required="form.userType === 2" />
          <label class="crud-field">
            <span>身份</span>
            <select v-model.number="form.userType" @change="onUserTypeChange">
              <option :value="1">教师 / 管理岗</option>
              <option :value="2">学生</option>
            </select>
          </label>
          <AppInput v-model="form.userNo" :label="form.userType === 2 ? '学号' : '学号 / 工号'"
            :required="form.userType === 2" :maxlength="50"
            :hint="form.userType === 2 ? '学生必填，作为学号用于学生档案与登录识别' : '教师填工号'" />
          <label v-if="editingId === null && form.userType === 2" class="crud-field">
            <span>班级</span>
            <select v-model.number="form.classId">
              <option :value="null">未分班</option>
              <option v-for="item in classOptions" :key="item.id" :value="item.id">
                {{ item.className }}{{ item.collegeName ? ` · ${item.collegeName}` : '' }}
              </option>
            </select>
          </label>
          <label v-if="form.userType !== 2" class="crud-field">
            <span>归属学院</span>
            <select v-model.number="form.collegeId">
              <option :value="null">不指定</option>
              <option v-for="item in collegeOptions" :key="item.id" :value="item.id">
                {{ item.collegeName }}
              </option>
            </select>
          </label>
          <AppInput v-model="form.phone" label="手机号" type="tel" :maxlength="20" />
          <AppInput v-model="form.email" label="邮箱" type="email" :maxlength="100" />
          <label class="crud-field">
            <span>状态</span>
            <select v-model.number="form.status">
              <option :value="0">正常</option>
              <option :value="1">停用</option>
            </select>
          </label>
          <fieldset v-if="editingId === null && canAssign" class="crud-field">
            <legend>初始角色（可多选，可不选）{{ form.userType === 2 ? '；学生角色会自动分配' : '' }}</legend>
            <label v-for="role in roles" :key="role.id" class="crud-check">
              <input type="checkbox" :checked="form.roleIds.includes(role.id)"
                @change="toggleFormRole(role.id, ($event.target as HTMLInputElement).checked)" />
              <span>{{ role.roleName }}（{{ role.roleCode }}）</span>
            </label>
          </fieldset>
        </div>

        <p v-if="formError" class="crud-form-error" role="alert">{{ formError }} <AppButton v-if="formError.includes('回收站')" size="s" variant="secondary" @click="router.push({ name: 'recycle', query: { tab: 'user', keyword: form.username.trim() || form.userNo.trim() || undefined } })">前往回收站搜索并恢复</AppButton></p>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeForm">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="saving">
            {{ editingId === null ? '新增' : '保存' }}
          </AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 修改密码 -->
    <dialog ref="passwordDialogRef" class="crud-dialog" @close="passwordOpen = false">
      <form v-if="passwordOpen" class="crud-dialog__body" novalidate @submit.prevent="savePassword">
        <header class="crud-dialog__header">
          <div>
            <h2 class="crud-dialog__title">修改密码</h2>
            <p class="crud-dialog__desc">
              {{ passwordTarget?.realName ?? passwordTarget?.username }}（{{ passwordTarget?.username }}）
              · 教师与学生账号的登录密码统一在此重置
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closePassword">×</button>
        </header>

        <div class="crud-form">
          <AppInput v-model="passwordForm.password" label="新密码" type="password" required revealable
            :maxlength="100" hint="6~100 位" />
          <AppInput v-model="passwordForm.confirm" label="确认新密码" type="password" required revealable
            :maxlength="100" />
        </div>

        <p v-if="passwordError" class="crud-form-error" role="alert">{{ passwordError }}</p>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closePassword">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="resettingPassword">确定修改</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 分配角色 -->
    <dialog ref="roleDialogRef" class="crud-dialog" @close="roleDialogOpen = false">
      <form v-if="roleDialogOpen" class="crud-dialog__body" @submit.prevent="saveAssign">
        <header class="crud-dialog__header">
          <div>
            <h2 class="crud-dialog__title">分配角色</h2>
            <p class="crud-dialog__desc">
              {{ roleTarget?.realName ?? roleTarget?.username }} · 覆盖式写入，至少保留一个角色
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeAssign">×</button>
        </header>

        <div class="crud-form">
          <fieldset class="crud-field">
            <legend>角色</legend>
            <label v-for="role in roles" :key="role.id" class="crud-check">
              <input type="checkbox" :checked="roleSelection.includes(role.id)"
                @change="toggleRole(role.id, ($event.target as HTMLInputElement).checked)" />
              <span>{{ role.roleName }}（{{ role.roleCode }}）</span>
            </label>
          </fieldset>
        </div>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeAssign">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="assigning">保存</AppButton>
        </footer>
      </form>
    </dialog>
  </div>
</template>
