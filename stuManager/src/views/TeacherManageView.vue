<script setup lang="ts">
/** 教师管理：管理岗维护范围内教师；普通教师只查看和编辑自己的联系方式。 */
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppActionMenu from '@/components/AppActionMenu.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import PeopleHeader from '@/components/people/PeopleHeader.vue'
import '@/styles/people.css'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  createTeacher,
  deleteTeacher,
  downloadTeacherTemplate,
  exportTeachers,
  fetchCollegeOptions,
  fetchTeacher,
  fetchTeachers,
  importTeachers,
  updateTeacher,
  type CollegeOption,
  type TeacherForm,
  type TeacherImportResult,
  type TeacherVO,
} from '@/api/endpoints/teacher'
import type { InitialCredential } from '@/api/types'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { formatDateTime } from '@/utils/format'
import { saveCredentialCsv } from '@/utils/credentials'

const userStore = useUserStore()
const router = useRouter()
const toast = useToast()
const confirm = useConfirm()
const isManager = computed(() => ['admin', 'dean', 'secretary'].some((role) => userStore.hasRole(role)))

const loading = ref(false)
const error = ref<Error | null>(null)
const rows = ref<TeacherVO[]>([])
const personalAvatarUrl = computed(() => userStore.user?.avatarUrl || rows.value[0]?.avatarUrl || null)
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const roleCode = ref('')
const collegeId = ref('')
const status = ref('')
const colleges = ref<CollegeOption[]>([])
const importReport = ref<TeacherImportResult | null>(null)
const fileInput = ref<HTMLInputElement | null>(null)

const dialog = ref<HTMLDialogElement | null>(null)
const detailDialog = ref<HTMLDialogElement | null>(null)
const credentialDialog = ref<HTMLDialogElement | null>(null)
const credential = ref<InitialCredential | null>(null)
const detailRow = ref<TeacherVO | null>(null)
const editingId = ref<number | null>(null)
const saving = ref(false)
const formError = ref('')
const form = reactive({
  userNo: '',
  username: '',
  realName: '',
  roleCode: 'counselor',
  collegeId: '',
  phone: '',
  email: '',
  gender: '0',
  birthDate: '',
  idCard: '',
  department: '',
  jobTitle: '',
  hireDate: '',
  education: '',
  specialty: '',
  officeLocation: '',
  address: '',
  emergencyContact: '',
  emergencyPhone: '',
  status: '0',
})

function queryParams() {
  return {
    pageNum: pageNum.value,
    pageSize: pageSize.value,
    keyword: keyword.value.trim() || undefined,
    roleCode: roleCode.value || undefined,
    filterCollegeId: collegeId.value ? Number(collegeId.value) : undefined,
    status: status.value === '' ? undefined : Number(status.value),
  }
}

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const result = await fetchTeachers(queryParams())
    rows.value = result.records ?? []
    total.value = result.total ?? 0
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('教师列表加载失败')
  } finally {
    loading.value = false
  }
}

function search(): void {
  pageNum.value = 1
  void load()
}

function resetFilters(): void {
  keyword.value = ''
  roleCode.value = ''
  collegeId.value = ''
  status.value = ''
  search()
}

function resetForm(): void {
  Object.assign(form, {
    userNo: '', username: '', realName: '', roleCode: 'counselor', collegeId: '', phone: '', email: '', gender: '0', birthDate: '', idCard: '', department: '', jobTitle: '', hireDate: '', education: '', specialty: '', officeLocation: '', address: '', emergencyContact: '', emergencyPhone: '', status: '0',
  })
  formError.value = ''
}

function openCreate(): void {
  editingId.value = null
  resetForm()
  dialog.value?.showModal()
}

async function openEdit(row: TeacherVO): Promise<void> {
  formError.value = ''
  try {
    const detail = await fetchTeacher(row.id)
    editingId.value = detail.id
    Object.assign(form, {
      userNo: detail.userNo ?? '',
      username: detail.username ?? '',
      realName: detail.realName ?? '',
      roleCode: detail.roleCodes?.split(',')[0] || 'counselor',
      collegeId: detail.collegeId == null ? '' : String(detail.collegeId),
      phone: detail.phone ?? '',
      email: detail.email ?? '',
      gender: String(detail.gender ?? 0),
      birthDate: detail.birthDate ?? '',
      idCard: detail.idCard ?? '',
      department: detail.department ?? '',
      jobTitle: detail.jobTitle ?? '',
      hireDate: detail.hireDate ?? '',
      education: detail.education ?? '',
      specialty: detail.specialty ?? '',
      officeLocation: detail.officeLocation ?? '',
      address: detail.address ?? '',
      emergencyContact: detail.emergencyContact ?? '',
      emergencyPhone: detail.emergencyPhone ?? '',
      status: String(detail.status ?? 0),
    })
    dialog.value?.showModal()
  } catch {
    // 统一请求层已展示后端错误。
  }
}

async function openDetail(row: TeacherVO): Promise<void> {
  try {
    detailRow.value = await fetchTeacher(row.id)
    detailDialog.value?.showModal()
  } catch {
    // 统一请求层已展示后端错误。
  }
}

function buildFormPayload(): TeacherForm | null {
  const email = form.email.trim()
  if (isManager.value && !form.realName.trim()) {
    formError.value = '请输入教师姓名'
    return null
  }
  if (!editingId.value && !form.userNo.trim()) {
    formError.value = '请输入教师工号'
    return null
  }
  if (email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    formError.value = '邮箱格式不正确'
    return null
  }
  formError.value = ''
  if (!isManager.value) return { phone: form.phone.trim(), email }
  return {
    userNo: form.userNo.trim(),
    username: form.username.trim(),
    realName: form.realName.trim(),
    roleCode: form.roleCode,
    collegeId: form.collegeId ? Number(form.collegeId) : null,
    phone: form.phone.trim(),
    email,
    gender: Number(form.gender),
    birthDate: form.birthDate || null,
    idCard: form.idCard.trim(),
    department: form.department.trim(),
    jobTitle: form.jobTitle.trim(),
    hireDate: form.hireDate || null,
    education: form.education.trim(),
    specialty: form.specialty.trim(),
    officeLocation: form.officeLocation.trim(),
    address: form.address.trim(),
    emergencyContact: form.emergencyContact.trim(),
    emergencyPhone: form.emergencyPhone.trim(),
    status: Number(form.status),
  }
}

function genderText(value: number | null): string {
  return value === 1 ? '男' : value === 2 ? '女' : '未知'
}

function teacherDetails(row: TeacherVO): Array<{ label: string; value: string }> {
  return [
    { label: '登录账号', value: row.username || '—' }, { label: '工号', value: row.userNo || '—' },
    { label: '教师角色', value: row.roleText || '—' }, { label: '归属学院', value: row.collegeName || '未分配' },
    { label: '所教班级', value: row.classNames || '未分配' },
    { label: '性别', value: genderText(row.gender) }, { label: '出生日期', value: row.birthDate || '—' },
    { label: '身份证号', value: row.idCard || '—' }, { label: '系部 / 教研室', value: row.department || '—' },
    { label: '职称', value: row.jobTitle || '—' }, { label: '入职日期', value: row.hireDate || '—' },
    { label: '最高学历', value: row.education || '—' }, { label: '专业方向', value: row.specialty || '—' },
    { label: '联系电话', value: row.phone || '—' }, { label: '邮箱', value: row.email || '—' },
    { label: '办公地点', value: row.officeLocation || '—' }, { label: '通讯地址', value: row.address || '—' },
    { label: '紧急联系人', value: row.emergencyContact || '—' }, { label: '紧急联系电话', value: row.emergencyPhone || '—' },
    { label: '账号状态', value: row.statusText }, { label: '创建时间', value: formatDateTime(row.createTime) },
  ]
}

async function save(): Promise<void> {
  const payload = buildFormPayload()
  if (!payload || saving.value) return
  saving.value = true
  try {
    if (editingId.value) {
      await updateTeacher(editingId.value, payload)
      toast.success('教师信息已更新')
      dialog.value?.close()
    } else {
      // 初始密码统一 123456：当场展示给管理员，不能只用一句 Toast 带过
      credential.value = await createTeacher(payload)
      dialog.value?.close()
      credentialDialog.value?.showModal()
    }
    await load()
  } catch (caught) {
    formError.value = caught instanceof Error ? caught.message : '保存失败'
  } finally {
    saving.value = false
  }
}

async function copyInitialCredential(): Promise<void> {
  if (!credential.value) return
  const text = `登录账号：${credential.value.account}\n初始密码：${credential.value.initialPassword}`
  try {
    await navigator.clipboard.writeText(text)
    toast.success('账号与初始密码已复制')
  } catch {
    toast.warning('复制失败，请手动选择复制')
  }
}

function downloadInitialCredentials(): void {
  const list = importReport.value?.initialCredentials ?? []
  if (!list.length) return
  saveCredentialCsv(
    '教师初始密码清单.csv',
    ['工号', '姓名', '初始密码'],
    list.map((item) => [item.userNo, item.realName ?? '', item.initialPassword]),
  )
}

async function remove(row: TeacherVO): Promise<void> {
  const accepted = await confirm.ask({
    title: '删除教师',
    message: `确定删除“${row.realName}（${row.userNo}）”吗？删除后可由管理员在回收站恢复。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!accepted) return
  try {
    await deleteTeacher(row.id)
    toast.success('教师已删除')
    if (rows.value.length === 1 && pageNum.value > 1) pageNum.value -= 1
    await load()
  } catch {
    // 统一请求层已展示后端错误。
  }
}

function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  URL.revokeObjectURL(url)
}

async function downloadTemplate(): Promise<void> {
  try { saveBlob(await downloadTeacherTemplate(), '教师导入模板.xlsx') }
  catch (caught) { toast.error(caught instanceof Error ? caught.message : '模板下载失败') }
}

async function exportList(): Promise<void> {
  try {
    saveBlob(await exportTeachers(queryParams()), '教师花名册.xlsx')
    toast.success('教师花名册已导出')
  } catch (caught) { toast.error(caught instanceof Error ? caught.message : '导出失败') }
}

async function onFileSelected(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  if (!/\.xlsx?$/i.test(file.name)) {
    toast.warning('请选择 .xlsx 或 .xls 文件')
    return
  }
  try {
    importReport.value = await importTeachers(file)
    const message = `导入完成：成功 ${importReport.value.success} 条，失败 ${importReport.value.fail} 条`
    if (importReport.value.fail) toast.warning(message)
    else toast.success(message)
    await load()
  } catch (caught) { toast.error(caught instanceof Error ? caught.message : '导入失败') }
}

onMounted(async () => {
  const [, options] = await Promise.allSettled([load(), fetchCollegeOptions()])
  if (options.status === 'fulfilled') colleges.value = options.value.filter((item) => item.status === 0)
})
</script>

<template>
  <div class="teacher-page people-page">
    <PeopleHeader current="teacher" :count="isManager ? total : undefined" count-label="位教师" :loading="loading"
      :title="isManager ? '教师管理' : '我的教师档案'"
      :description="isManager ? '维护权限范围内的教师账号、人事归属与联系方式。' : '你只能查看本人档案，并可维护手机号和邮箱。'"
    >
      <template v-if="isManager" #actions>
        <AppActionMenu v-if="userStore.hasPerm('system:teacher:import') || userStore.hasPerm('system:teacher:export')">
          <AppButton v-if="userStore.hasPerm('system:teacher:import')" variant="ghost" @click="downloadTemplate">下载教师模板</AppButton>
          <AppButton v-if="userStore.hasPerm('system:teacher:import')" variant="ghost" @click="fileInput?.click()">导入教师</AppButton>
          <AppButton v-if="userStore.hasPerm('system:teacher:export')" variant="ghost" @click="exportList">导出教师</AppButton>
        </AppActionMenu>
        <AppButton v-if="userStore.hasPerm('system:teacher:add')" variant="primary" icon="plus" @click="openCreate">新增教师</AppButton>
        <input ref="fileInput" class="visually-hidden" type="file" accept=".xlsx,.xls" @change="onFileSelected">
      </template>
    </PeopleHeader>

    <aside v-if="isManager" class="people-guidance"><strong>教师账号</strong><span>新建与导入后请妥善转交初始凭据；只可管理权限范围内的教师信息。</span></aside>
    <aside v-else class="people-guidance"><strong>本人档案</strong><span>可查看个人与任教信息；联系方式以实际授权可修改字段为准。</span></aside>

    <AppCard v-if="isManager" class="filters" compact>
      <form class="filters__grid filter-bar" role="search" @submit.prevent="search">
        <AppInput v-model="keyword" label="关键词" label-hidden type="search" placeholder="姓名 / 工号 / 账号" icon="search" />
        <label class="select-field"><span>角色</span><select v-model="roleCode"><option value="">全部角色</option><option value="dean">院长</option><option value="secretary">学工书记</option><option value="counselor">辅导员</option></select></label>
        <label class="select-field"><span>学院</span><select v-model="collegeId"><option value="">全部学院</option><option v-for="item in colleges" :key="item.id" :value="String(item.id)">{{ item.collegeName }}</option></select></label>
        <label class="select-field"><span>状态</span><select v-model="status"><option value="">全部状态</option><option value="0">正常</option><option value="1">停用</option></select></label>
        <div class="filters__actions"><AppButton type="submit" variant="primary">查询</AppButton><AppButton @click="resetFilters">重置</AppButton></div>
      </form>
    </AppCard>

    <section v-if="importReport" class="import-report" aria-live="polite">
      <div><strong>{{ importReport.fail ? '导入部分完成' : '最近一次导入' }}</strong><span>共 {{ importReport.total }} 条，成功 {{ importReport.success }} 条，失败 {{ importReport.fail }} 条</span></div>
      <button type="button" aria-label="关闭导入结果" @click="importReport = null">×</button>
      <ul v-if="importReport.errors.length"><li v-for="item in importReport.errors.slice(0, 8)" :key="`${item.rowNum}-${item.userNo}`">第 {{ item.rowNum }} 行 · {{ item.userNo || '无工号' }}：{{ item.reason }}</li></ul>
      <div v-if="importReport.initialCredentials?.length" class="import-credentials">
        <p><strong>初始密码（统一 123456）</strong><span>请转交本人；首次登录会强制改密。</span>
          <AppButton size="s" @click="downloadInitialCredentials">下载初始密码清单</AppButton>
        </p>
        <ul class="import-credentials__list">
          <li v-for="item in importReport.initialCredentials" :key="item.userNo">
            <span>{{ item.userNo }} · {{ item.realName || '—' }}</span><code>{{ item.initialPassword }}</code>
          </li>
        </ul>
      </div>
    </section>

    <AppCard v-if="isManager" class="teacher-list" divided>
      <template #title>{{ isManager ? '教师列表' : '本人档案' }}</template>
      <template #description>{{ loading ? '正在更新数据…' : `共 ${total} 位教师` }}</template>
      <AppSkeleton v-if="loading && !rows.length" :lines="5" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="教师数据加载失败" @retry="load" />
      <AppEmptyState v-else-if="!rows.length" compact icon="inbox" title="暂无教师数据" description="当前筛选条件下没有可查看的教师。" />
      <div v-else class="table-wrap">
        <table>
          <thead><tr><th>教师</th><th>角色</th><th>归属学院</th><th>所教班级</th><th>联系方式</th><th>状态</th><th>创建时间</th><th class="table__actions">操作</th></tr></thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td><strong>{{ row.realName }}</strong><small>{{ row.userNo }}</small></td>
              <td>{{ row.roleText || '—' }}</td><td>{{ row.collegeName || '未分配' }}</td>
              <td>{{ row.classNames || '未分配' }}</td>
              <td><span>{{ row.phone || '—' }}</span><small>{{ row.email || '—' }}</small></td>
              <td><span class="status" :class="row.status === 0 ? 'status--ok' : 'status--off'">{{ row.statusText }}</span></td>
              <td>{{ formatDateTime(row.createTime) }}</td>
              <td class="table__actions"><AppButton size="s" @click="openDetail(row)">查看详情</AppButton><AppButton v-if="userStore.hasPerm('system:teacher:update')" size="s" @click="openEdit(row)">编辑</AppButton><AppButton v-if="userStore.hasPerm('system:teacher:delete')" size="s" variant="danger" @click="remove(row)">删除</AppButton></td>
            </tr>
          </tbody>
        </table>
      </div>
      <AppPagination v-if="isManager && total > 0" v-model:page-num="pageNum" v-model:page-size="pageSize" :total="total" :disabled="loading" @update:page-num="load" @update:page-size="load" />
    </AppCard>

    <AppCard v-else-if="rows[0]" class="teacher-personal" divided>
      <template #title>我的教师档案</template>
      <template #description>查看完整个人信息，头像可在右上角个人资料中上传。</template>
      <template v-if="userStore.hasPerm('system:teacher:update')" #actions><AppButton @click="openEdit(rows[0])">编辑联系方式</AppButton></template>
      <div class="teacher-detail__hero teacher-detail__hero--personal"><div class="teacher-detail__photo teacher-detail__photo--personal"><img v-if="personalAvatarUrl" :src="personalAvatarUrl" alt="个人照" /><AppIcon v-else name="account" :size="42" /></div><div><h3>{{ rows[0].realName }}</h3><p>{{ rows[0].userNo }} · {{ rows[0].roleText || '—' }}</p></div></div>
      <dl class="teacher-detail__grid"><div v-for="item in teacherDetails(rows[0])" :key="item.label"><dt>{{ item.label }}</dt><dd>{{ item.value }}</dd></div></dl>
    </AppCard>

    <dialog ref="dialog" class="teacher-dialog" @close="formError = ''">
      <form method="dialog" class="teacher-dialog__shell" @submit.prevent="save">
        <header><div><h2>{{ editingId ? '编辑教师' : '新增教师' }}</h2><p>{{ isManager ? '工号创建后不可修改。' : '人事信息由管理岗维护，你可更新联系方式。' }}</p></div><button type="button" aria-label="关闭" @click="dialog?.close()">×</button></header>
        <div class="teacher-dialog__body">
          <p v-if="formError" class="form-error" role="alert">{{ formError }} <AppButton v-if="formError.includes('回收站')" size="s" variant="secondary" @click="router.push({ name: 'recycle', query: { tab: 'user', keyword: form.userNo.trim() } })">前往回收站搜索并恢复</AppButton></p>
          <div class="form-grid">
            <AppInput v-if="isManager" v-model="form.userNo" label="工号" required :maxlength="50" />
            <AppInput v-if="isManager" v-model="form.username" label="登录账号" required :maxlength="50" />
            <AppInput v-if="isManager" v-model="form.realName" label="姓名" required :maxlength="50" />
            <label v-if="isManager" class="select-field"><span>教师角色 *</span><select v-model="form.roleCode" required><option value="dean">院长</option><option value="secretary">学工书记</option><option value="counselor">辅导员</option></select></label>
            <label v-if="isManager" class="select-field"><span>归属学院</span><select v-model="form.collegeId"><option value="">未分配</option><option v-for="item in colleges" :key="item.id" :value="String(item.id)">{{ item.collegeName }}</option></select></label>
            <AppInput v-model="form.phone" label="联系电话" type="tel" :maxlength="20" hint="已脱敏的号码保持不变；输入新号码可更新" />
            <AppInput v-model="form.email" label="邮箱" type="email" :maxlength="100" />
            <label v-if="isManager" class="select-field"><span>性别</span><select v-model="form.gender"><option value="0">未知</option><option value="1">男</option><option value="2">女</option></select></label>
            <AppInput v-if="isManager" v-model="form.birthDate" label="出生日期" placeholder="yyyy-MM-dd" />
            <AppInput v-if="isManager" v-model="form.idCard" label="身份证号" :maxlength="18" />
            <AppInput v-if="isManager" v-model="form.department" label="系部 / 教研室" :maxlength="100" />
            <AppInput v-if="isManager" v-model="form.jobTitle" label="职称" :maxlength="50" />
            <AppInput v-if="isManager" v-model="form.hireDate" label="入职日期" placeholder="yyyy-MM-dd" />
            <AppInput v-if="isManager" v-model="form.education" label="最高学历" :maxlength="50" />
            <AppInput v-if="isManager" v-model="form.specialty" label="专业方向" :maxlength="100" />
            <AppInput v-if="isManager" v-model="form.officeLocation" label="办公地点" :maxlength="100" />
            <AppInput v-if="isManager" v-model="form.address" label="通讯地址" :maxlength="200" />
            <AppInput v-if="isManager" v-model="form.emergencyContact" label="紧急联系人" :maxlength="50" />
            <AppInput v-if="isManager" v-model="form.emergencyPhone" label="紧急联系电话" :maxlength="20" />
            <label v-if="isManager" class="select-field"><span>账号状态</span><select v-model="form.status"><option value="0">正常</option><option value="1">停用</option></select></label>
          </div>
        </div>
        <footer><AppButton type="button" @click="dialog?.close()">取消</AppButton><AppButton type="submit" variant="primary" :loading="saving">保存</AppButton></footer>
      </form>
    </dialog>

    <dialog ref="detailDialog" class="teacher-dialog" @close="detailRow = null">
      <template v-if="detailRow"><header><div><h2>教师完整档案</h2><p>查看基础、人事、工作与联系方式，不展示密码等敏感凭据。</p></div><button type="button" aria-label="关闭" @click="detailDialog?.close()">×</button></header><div class="teacher-dialog__body"><div class="teacher-detail__hero"><div class="teacher-detail__photo"><img v-if="detailRow.avatarUrl" :src="detailRow.avatarUrl" alt="个人照" /><AppIcon v-else name="account" :size="30" /></div><div><h3>{{ detailRow.realName }}</h3><p>{{ detailRow.userNo }} · {{ detailRow.roleText || '—' }}</p></div></div><dl class="teacher-detail__grid"><div v-for="item in teacherDetails(detailRow)" :key="item.label"><dt>{{ item.label }}</dt><dd>{{ item.value }}</dd></div></dl></div><footer><AppButton variant="primary" @click="detailDialog?.close()">关闭</AppButton></footer></template>
    </dialog>

    <dialog ref="credentialDialog" class="teacher-dialog" @close="credential = null">
      <template v-if="credential">
        <header><div><h2>教师已新增</h2><p>初始密码统一为 123456，本人首次登录会强制改密。</p></div><button type="button" aria-label="关闭" @click="credentialDialog?.close()">×</button></header>
        <div class="teacher-dialog__body">
          <dl class="credential-grid">
            <div><dt>登录账号</dt><dd>{{ credential.account }}</dd></div>
            <div><dt>姓名</dt><dd>{{ credential.realName || '—' }}</dd></div>
            <div><dt>初始密码</dt><dd><code>{{ credential.initialPassword }}</code></dd></div>
          </dl>
          <p class="credential-hint">请立即转交本人。首次登录必须先修改密码，修改成功后需重新登录。</p>
        </div>
        <footer><AppButton @click="copyInitialCredential">复制账号与密码</AppButton><AppButton variant="primary" @click="credentialDialog?.close()">我已记录</AppButton></footer>
      </template>
    </dialog>
  </div>
</template>

<style scoped>
.teacher-page { max-width: 1500px; }
.filters { margin-bottom: var(--space-5); }
.filters__grid { display: grid; grid-template-columns: minmax(12rem, 2fr) repeat(3, minmax(9rem, 1fr)) auto; gap: var(--space-3); align-items: end; }
.filters__actions, .table__actions { display: flex; gap: var(--space-2); white-space: nowrap; }
.select-field { display: flex; flex-direction: column; gap: var(--space-2); min-width: 0; color: var(--color-text-secondary); font-size: var(--font-size-s); font-weight: var(--font-weight-medium); }
.select-field select { min-height: 40px; padding: var(--space-2) var(--space-3); color: var(--color-text-primary); background: var(--color-bg-surface); border: 1px solid var(--color-border-control); border-radius: var(--radius-s); }
.import-report { margin-bottom: var(--space-5); padding: var(--space-3) var(--space-4); color: var(--color-success-text); background: var(--color-success-weak); border: 1px solid var(--color-success-border); border-radius: var(--radius-m); }
.import-report > div { display: flex; gap: var(--space-3); flex-wrap: wrap; }
.import-report > button { float: right; margin-top: -1.5rem; color: inherit; background: transparent; border: 0; font-size: var(--font-size-xl); }
.import-report > ul { margin: var(--space-2) 0 0; padding-left: var(--space-5); color: var(--color-danger-text); font-size: var(--font-size-s); }
.import-report > .import-credentials { display: block; margin-top: var(--space-3); padding-top: var(--space-3); border-top: 1px solid var(--color-success-border); }
.import-credentials > p { display: flex; align-items: center; gap: var(--space-3); flex-wrap: wrap; margin: 0 0 var(--space-2); font-size: var(--font-size-s); }
.import-report .import-credentials__list { display: flex; flex-direction: column; gap: var(--space-1); margin: 0; padding: 0; list-style: none; font-size: var(--font-size-s); color: var(--color-text-primary); }
.import-credentials__list li { display: flex; align-items: center; gap: var(--space-3); }
.import-credentials__list code, .credential-grid code { padding: 1px var(--space-2); font-family: var(--font-family-mono, monospace); background: var(--color-bg-sunken); border-radius: var(--radius-xs); user-select: all; }
.credential-grid { display: grid; gap: var(--space-3); margin: 0; }
.credential-grid div { padding: var(--space-3); background: var(--color-bg-canvas); border-radius: var(--radius-s); }
.credential-grid dt { color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.credential-grid dd { margin: var(--space-1) 0 0; font-weight: var(--font-weight-medium); overflow-wrap: anywhere; }
.credential-hint { margin: var(--space-4) 0 0; color: var(--color-text-secondary); font-size: var(--font-size-s); line-height: var(--line-height-normal); }
.table-wrap { overflow-x: auto; }
table { width: 100%; table-layout: fixed; border-collapse: collapse; min-width: 64rem; }
th, td { box-sizing: border-box; height: 76px; padding: var(--space-3); text-align: left; vertical-align: middle; border-bottom: 1px solid var(--color-border-subtle); }
th:nth-child(1), td:nth-child(1) { width: 15%; }
th:nth-child(2), td:nth-child(2) { width: 13%; }
th:nth-child(3), td:nth-child(3) { width: 15%; }
th:nth-child(4), td:nth-child(4) { width: 20%; }
th:nth-child(5), td:nth-child(5) { width: 10%; }
th:nth-child(6), td:nth-child(6) { width: 15%; }
th:nth-child(7), td:nth-child(7) { width: 12%; }
th { color: var(--color-text-secondary); font-size: var(--font-size-s); font-weight: var(--font-weight-medium); background: var(--color-bg-sunken); }
td strong, td small, td span { display: block; }
td small { margin-top: var(--space-1); color: var(--color-text-tertiary); }
.status { display: inline-flex; width: fit-content; padding: 2px var(--space-2); border-radius: var(--radius-pill); font-size: var(--font-size-xs); }
.status--ok { color: var(--color-success-text); background: var(--color-success-weak); }
.status--off { color: var(--color-text-tertiary); background: var(--color-bg-sunken); }
.teacher-dialog { width: min(44rem, calc(100vw - var(--space-6))); max-height: calc(100dvh - var(--space-6)); padding: 0; color: var(--color-text-primary); background: var(--color-bg-surface); border: 1px solid var(--color-border-subtle); border-radius: var(--radius-l); box-shadow: var(--elevation-3); }
.teacher-dialog::backdrop { background: var(--color-bg-overlay); }
.teacher-dialog__shell { display: flex; flex-direction: column; max-height: inherit; }
.teacher-dialog header, .teacher-dialog footer { display: flex; align-items: center; justify-content: space-between; gap: var(--space-4); padding: var(--space-4) var(--space-5); border-bottom: 1px solid var(--color-border-subtle); }
.teacher-dialog header h2, .teacher-dialog header p { margin: 0; }
.teacher-dialog header p { margin-top: var(--space-1); color: var(--color-text-tertiary); font-size: var(--font-size-s); }
.teacher-dialog header > button { color: var(--color-text-secondary); background: transparent; border: 0; font-size: var(--font-size-2xl); }
.teacher-dialog__body { overflow-y: auto; padding: var(--space-5); }
.teacher-dialog footer { justify-content: flex-end; border-top: 1px solid var(--color-border-subtle); border-bottom: 0; }
.form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: var(--space-4); }
.form-error { margin: 0 0 var(--space-4); padding: var(--space-3); color: var(--color-danger-text); background: var(--color-danger-weak); border-radius: var(--radius-s); }
.teacher-detail__hero { display: flex; align-items: center; gap: var(--space-3); margin-bottom: var(--space-5); }
.teacher-detail__photo { display: flex; align-items: center; justify-content: center; width: 72px; height: 96px; flex: none; color: var(--color-brand); background: var(--color-brand-weak); border: 1px solid var(--color-border-subtle); border-radius: var(--radius-s); overflow: hidden; }
.teacher-detail__photo img { width: 100%; height: 100%; object-fit: cover; }
.teacher-detail__hero--personal { gap: var(--space-6); margin-bottom: var(--space-6); padding-bottom: var(--space-6); border-bottom: 1px solid var(--color-border-subtle); }
.teacher-detail__photo--personal { width: 120px; height: 160px; border-radius: var(--radius-m); box-shadow: var(--elevation-1); }
.teacher-detail__hero h3, .teacher-detail__hero p { margin: 0; }
.teacher-detail__hero p { margin-top: var(--space-1); color: var(--color-text-tertiary); font-size: var(--font-size-s); }
.teacher-detail__grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: var(--space-3); margin: 0; }
.teacher-detail__grid div { padding: var(--space-3); background: var(--color-bg-canvas); border-radius: var(--radius-s); }
.teacher-detail__grid dt { color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.teacher-detail__grid dd { margin: var(--space-1) 0 0; font-weight: var(--font-weight-medium); overflow-wrap: anywhere; }
@media (max-width: 1100px) { .filters__grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 640px) { .filters__grid, .form-grid, .teacher-detail__grid { grid-template-columns: 1fr; } .filters__actions { grid-column: 1; } .teacher-detail__hero--personal { align-items: flex-start; gap: var(--space-4); } .teacher-detail__photo--personal { width: 108px; height: 144px; } }
</style>
