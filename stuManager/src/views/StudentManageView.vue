<script setup lang="ts">
/** 学生管理与学生端“我的信息”：列表支持详情按钮，学生本人也复用同一资料视图。 */
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppInput from '@/components/AppInput.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { deleteStudent, fetchMyProfileChange, fetchPendingProfileChanges, fetchProfileEditConfig, fetchStudent, fetchStudents, reviewProfileChange, setProfileEditConfig, submitProfileChange, updateStudent, type ProfileChange, type StudentVO } from '@/api/endpoints/student'
import { useUserStore } from '@/stores/user'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'

const userStore = useUserStore()
const confirm = useConfirm()
const toast = useToast()
const canUpdate = computed(() => userStore.hasPerm('system:student:update'))
const canDelete = computed(() => userStore.hasPerm('system:student:delete'))
const isStudent = computed(() => userStore.isStudent)
const isAdmin = computed(() => userStore.hasRole('admin'))
const isCounselor = computed(() => userStore.hasRole('counselor'))
const rows = ref<StudentVO[]>([])
const personalAvatarUrl = computed(() => userStore.user?.avatarUrl || rows.value[0]?.avatarUrl || null)
const total = ref(0)
const loading = ref(false)
const error = ref<Error | null>(null)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const status = ref('')
const detail = ref<StudentVO | null>(null)
const detailOpen = ref(false)
const detailDialogRef = ref<HTMLDialogElement | null>(null)
const editOpen = ref(false)
const editDialogRef = ref<HTMLDialogElement | null>(null)
const editRow = ref<StudentVO | null>(null)
const editName = ref('')
const editStatus = ref(0)
const editAccount = ref('')
const editPassword = ref('')
const editGender = ref(0)
const editBirthDate = ref('')
const editPhone = ref('')
const editNativePlace = ref('')
const editEnrollYear = ref('')
const editDormBuilding = ref('')
const editDormRoom = ref('')
const profileEditEnabled = ref(false)
const latestChange = ref<ProfileChange | null>(null)
const personalEditing = ref(false)
const personalTab = ref<'basic' | 'academic' | 'contact' | 'other'>('basic')
const pendingChanges = ref<ProfileChange[]>([])
const personalForm = reactive<any>({})

watch(detailOpen, async (open) => {
  await nextTick()
  const dialog = detailDialogRef.value
  if (!dialog) return
  if (open && !dialog.open) dialog.showModal()
  if (!open && dialog.open) dialog.close()
})

watch(editOpen, async (open) => {
  await nextTick()
  const dialog = editDialogRef.value
  if (!dialog) return
  if (open && !dialog.open) dialog.showModal()
  if (!open && dialog.open) dialog.close()
})

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const result = await fetchStudents({
      keyword: keyword.value.trim() || undefined,
      status: status.value === '' ? undefined : Number(status.value),
      pageNum: pageNum.value,
      pageSize: pageSize.value,
    })
    rows.value = result.records ?? []
    total.value = result.total ?? 0
    if (isStudent.value && rows.value[0]) {
      Object.assign(personalForm, rows.value[0])
      const [config, change] = await Promise.all([fetchProfileEditConfig(), fetchMyProfileChange()])
      profileEditEnabled.value = config.enabled
      latestChange.value = change
    }
    if (isAdmin.value) profileEditEnabled.value = (await fetchProfileEditConfig()).enabled
    if (isCounselor.value) pendingChanges.value = await fetchPendingProfileChanges()
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('学生数据加载失败')
  } finally {
    loading.value = false
  }
}

async function toggleProfileEdit(): Promise<void> {
  await setProfileEditConfig(!profileEditEnabled.value)
  profileEditEnabled.value = !profileEditEnabled.value
  toast.success(profileEditEnabled.value ? '已开放学生个人信息编辑' : '已关闭学生个人信息编辑')
}

async function submitPersonal(): Promise<void> {
  const allowed = ['name','gender','birthDate','idCard','phone','email','nativePlace','formerName','englishName','nationality','politicalStatus','politicalJoinDate','householdAddress','bloodType','studentCategory','enrollmentDate','educationLevel','studyLength','enrollmentType','contactAddress','homePhone','postalCode','qq','maritalStatus','heightCm','weightKg','healthStatus','religion','sourceProvince','highSchool','candidateNo']
  const payload = Object.fromEntries(allowed.map((key) => [key, personalForm[key] === '' ? null : personalForm[key]]))
  await submitProfileChange(payload)
  latestChange.value = await fetchMyProfileChange()
  personalEditing.value = false
  toast.success('个人信息已提交，等待辅导员审核')
}

async function reviewChange(change: ProfileChange, decision: 1 | 2): Promise<void> {
  let remark: string | undefined
  if (decision === 2) {
    remark = window.prompt('请输入驳回原因') ?? undefined
    if (!remark) return
  }
  await reviewProfileChange(change.id, decision, remark)
  toast.success(decision === 1 ? '申请已通过' : '申请已驳回')
  pendingChanges.value = await fetchPendingProfileChanges()
}

async function openDetail(row: StudentVO): Promise<void> {
  try {
    detail.value = await fetchStudent(row.id)
    detailOpen.value = true
  } catch {
    // 统一请求层已展示后端错误。
  }
}

function openEdit(row: StudentVO): void {
  editRow.value = row
  editName.value = row.name
  editStatus.value = row.status
  editAccount.value = row.userNo || row.username || ''
  editPassword.value = ''
  editGender.value = row.gender
  editBirthDate.value = row.birthDate || ''
  editPhone.value = ''
  editNativePlace.value = row.nativePlace || ''
  editEnrollYear.value = row.enrollYear || ''
  editDormBuilding.value = row.dormBuilding || ''
  editDormRoom.value = row.dormRoom || ''
  editOpen.value = true
}

async function saveEdit(): Promise<void> {
  if (!editRow.value || !editName.value.trim()) return
  await updateStudent(editRow.value.id, { studentNo: editAccount.value.trim(), password: editPassword.value || undefined, name: editName.value.trim(), gender: editGender.value, birthDate: editBirthDate.value || undefined, phone: editPhone.value || undefined, nativePlace: editNativePlace.value || undefined, enrollYear: editEnrollYear.value || undefined, dormBuilding: editDormBuilding.value || undefined, dormRoom: editDormRoom.value || undefined, status: editStatus.value })
  editOpen.value = false
  toast.success('学生信息已更新')
  await load()
}

async function remove(row: StudentVO): Promise<void> {
  if (!await confirm.ask({ title: '删除学生档案', message: `确定软删除“${row.name}（${row.userNo}）”吗？管理员可在回收站恢复。`, confirmText: '删除', tone: 'danger' })) return
  await deleteStudent(row.id)
  toast.success('学生档案已移入回收站')
  await load()
}

function search(): void {
  pageNum.value = 1
  void load()
}

function genderText(value: number): string {
  return value === 1 ? '男' : value === 2 ? '女' : '未知'
}

function statusText(value: number): string {
  return ['在读', '休学', '退学', '毕业', '入伍保留学籍'][value] ?? '未知'
}

onMounted(load)
</script>

<template>
  <div class="student-page">
    <AppPageHeader :title="isStudent ? '我的信息' : '学生管理'" :description="isStudent ? '查看基本、学籍、联系方式和其他信息；开放编辑后提交内容需辅导员审核。' : '按权限范围查看学生档案与个人信息变更申请。'">
      <template v-if="isAdmin" #actions><AppButton :variant="profileEditEnabled ? 'danger' : 'primary'" @click="toggleProfileEdit">{{ profileEditEnabled ? '关闭学生自助编辑' : '开放学生自助编辑' }}</AppButton></template>
    </AppPageHeader>

    <section v-if="isCounselor && pendingChanges.length" class="review-section">
      <h2>个人信息待审核 <span>{{ pendingChanges.length }}</span></h2>
      <AppCard v-for="change in pendingChanges" :key="change.id" compact class="review-card"><div><strong>{{ change.studentName }} · {{ change.studentNo }}</strong><small>{{ change.className || '未分班' }} · {{ change.submitTime }}</small></div><div class="review-card__actions"><AppButton size="s" variant="primary" @click="reviewChange(change, 1)">通过</AppButton><AppButton size="s" variant="danger" @click="reviewChange(change, 2)">驳回</AppButton></div></AppCard>
    </section>

    <AppCard v-if="!isStudent" class="student-filters" compact>
      <form @submit.prevent="search">
        <AppInput v-model="keyword" label="关键词" label-hidden type="search" icon="search" placeholder="姓名 / 学号 / 账号" />
        <label><span>学籍状态</span><select v-model="status"><option value="">全部状态</option><option value="0">在读</option><option value="1">休学</option><option value="2">退学</option><option value="3">毕业</option><option value="4">入伍保留学籍</option></select></label>
        <AppButton type="submit" variant="primary">查询</AppButton>
      </form>
    </AppCard>

    <AppCard v-if="isStudent && rows[0]" class="personal-card" divided>
      <template #title>我的个人信息</template>
      <template #description>个人照可在右上角资料中更新；权威学籍字段仅供查看。</template>
      <div class="personal-hero"><div class="personal-photo"><img v-if="personalAvatarUrl" :src="personalAvatarUrl" alt="个人照" /><AppIcon v-else name="account" :size="42" /></div><div><h2>{{ rows[0].name }}</h2><p>{{ rows[0].userNo || '—' }} · {{ statusText(rows[0].status) }}</p><span v-if="latestChange?.status === 0" class="pending-badge">信息待审核</span><span v-else-if="latestChange?.status === 2" class="rejected-badge">上次申请已驳回：{{ latestChange.reviewRemark }}</span></div><AppButton v-if="profileEditEnabled && latestChange?.status !== 0" class="personal-edit" @click="personalEditing = !personalEditing">{{ personalEditing ? '取消编辑' : '编辑个人信息' }}</AppButton></div>
      <nav class="profile-tabs" aria-label="个人信息分组"><button v-for="item in [{key:'basic',label:'基本信息'},{key:'academic',label:'学籍信息'},{key:'contact',label:'联系方式'},{key:'other',label:'其他信息'}]" :key="item.key" type="button" :class="{ 'is-active': personalTab === item.key }" @click="personalTab = item.key as typeof personalTab">{{ item.label }}</button></nav>

      <form v-if="personalEditing" class="personal-form" @submit.prevent="submitPersonal">
        <template v-if="personalTab === 'basic'"><AppInput v-model="personalForm.name as string" label="姓名" /><AppInput v-model="personalForm.formerName as string" label="曾用名" /><AppInput v-model="personalForm.englishName as string" label="英文姓名" /><label><span>性别</span><select v-model="personalForm.gender"><option :value="0">未知</option><option :value="1">男</option><option :value="2">女</option></select></label><AppInput v-model="personalForm.birthDate as string" label="出生日期" placeholder="yyyy-MM-dd" /><AppInput v-model="personalForm.idCard as string" label="身份证号" hint="不修改时可留空" /><AppInput v-model="personalForm.nationality as string" label="民族" /><AppInput v-model="personalForm.politicalStatus as string" label="政治面貌" /><AppInput v-model="personalForm.politicalJoinDate as string" label="政治面貌加入时间" placeholder="yyyy-MM-dd" /><AppInput v-model="personalForm.householdAddress as string" label="户口所在地" /><AppInput v-model="personalForm.bloodType as string" label="血型" /><AppInput v-model="personalForm.studentCategory as string" label="学生类别" /></template>
        <template v-else-if="personalTab === 'academic'"><div class="readonly-field"><span>学号</span><strong>{{ rows[0].userNo || '—' }}</strong></div><div class="readonly-field"><span>学院</span><strong>{{ rows[0].collegeName || '—' }}</strong></div><div class="readonly-field"><span>专业</span><strong>{{ rows[0].majorName || '—' }}</strong></div><div class="readonly-field"><span>班级</span><strong>{{ rows[0].className || '未分班' }}</strong></div><AppInput v-model="personalForm.enrollmentDate as string" label="入学日期" placeholder="yyyy-MM-dd" /><AppInput v-model="personalForm.educationLevel as string" label="学历层次" /><AppInput v-model="personalForm.studyLength as string" label="学制" /><AppInput v-model="personalForm.enrollmentType as string" label="入学方式" /><div class="readonly-field"><span>学籍状态</span><strong>{{ statusText(rows[0].status) }}</strong></div></template>
        <template v-else-if="personalTab === 'contact'"><AppInput v-model="personalForm.phone as string" label="手机号码" /><AppInput v-model="personalForm.email as string" label="电子邮箱" type="email" /><AppInput v-model="personalForm.contactAddress as string" label="通讯地址" /><AppInput v-model="personalForm.homePhone as string" label="家庭电话" /><AppInput v-model="personalForm.postalCode as string" label="邮政编码" /><AppInput v-model="personalForm.qq as string" label="QQ号码" /></template>
        <template v-else><AppInput v-model="personalForm.nativePlace as string" label="籍贯" /><AppInput v-model="personalForm.maritalStatus as string" label="婚姻状况" /><AppInput v-model="personalForm.heightCm as string" label="身高（cm）" /><AppInput v-model="personalForm.weightKg as string" label="体重（kg）" /><AppInput v-model="personalForm.healthStatus as string" label="健康状况" /><AppInput v-model="personalForm.religion as string" label="宗教信仰" /><AppInput v-model="personalForm.sourceProvince as string" label="生源省份" /><AppInput v-model="personalForm.highSchool as string" label="毕业中学" /><AppInput v-model="personalForm.candidateNo as string" label="考生号" /></template>
        <div class="personal-form__actions"><AppButton type="submit" variant="primary">提交辅导员审核</AppButton></div>
      </form>

      <dl v-else class="personal-grid">
        <template v-if="personalTab === 'basic'"><div><dt>姓名</dt><dd>{{ rows[0].name }}</dd></div><div><dt>曾用名</dt><dd>{{ rows[0].formerName || '—' }}</dd></div><div><dt>英文姓名</dt><dd>{{ rows[0].englishName || '—' }}</dd></div><div><dt>性别</dt><dd>{{ genderText(rows[0].gender) }}</dd></div><div><dt>出生日期</dt><dd>{{ rows[0].birthDate || '—' }}</dd></div><div><dt>民族</dt><dd>{{ rows[0].nationality || '—' }}</dd></div><div><dt>政治面貌</dt><dd>{{ rows[0].politicalStatus || '—' }}</dd></div><div><dt>户口所在地</dt><dd>{{ rows[0].householdAddress || '—' }}</dd></div><div><dt>血型</dt><dd>{{ rows[0].bloodType || '—' }}</dd></div></template>
        <template v-else-if="personalTab === 'academic'"><div><dt>学号</dt><dd>{{ rows[0].userNo || '—' }}</dd></div><div><dt>学院</dt><dd>{{ rows[0].collegeName || '—' }}</dd></div><div><dt>专业</dt><dd>{{ rows[0].majorName || '—' }}</dd></div><div><dt>班级</dt><dd>{{ rows[0].className || '未分班' }}</dd></div><div><dt>入学日期</dt><dd>{{ rows[0].enrollmentDate || '—' }}</dd></div><div><dt>学历层次</dt><dd>{{ rows[0].educationLevel || '—' }}</dd></div><div><dt>学制</dt><dd>{{ rows[0].studyLength || '—' }}</dd></div><div><dt>学籍状态</dt><dd>{{ statusText(rows[0].status) }}</dd></div><div><dt>住宿</dt><dd>{{ rows[0].dormBuilding ? `${rows[0].dormBuilding} · ${rows[0].dormRoom || '未分配'}` : '未安排' }}</dd></div></template>
        <template v-else-if="personalTab === 'contact'"><div><dt>手机号码</dt><dd>{{ rows[0].phone || '—' }}</dd></div><div><dt>电子邮箱</dt><dd>{{ rows[0].email || '—' }}</dd></div><div><dt>通讯地址</dt><dd>{{ rows[0].contactAddress || '—' }}</dd></div><div><dt>家庭电话</dt><dd>{{ rows[0].homePhone || '—' }}</dd></div><div><dt>邮政编码</dt><dd>{{ rows[0].postalCode || '—' }}</dd></div><div><dt>QQ号码</dt><dd>{{ rows[0].qq || '—' }}</dd></div></template>
        <template v-else><div><dt>籍贯</dt><dd>{{ rows[0].nativePlace || '—' }}</dd></div><div><dt>婚姻状况</dt><dd>{{ rows[0].maritalStatus || '—' }}</dd></div><div><dt>身高 / 体重</dt><dd>{{ rows[0].heightCm || '—' }} cm / {{ rows[0].weightKg || '—' }} kg</dd></div><div><dt>健康状况</dt><dd>{{ rows[0].healthStatus || '—' }}</dd></div><div><dt>宗教信仰</dt><dd>{{ rows[0].religion || '—' }}</dd></div><div><dt>生源省份</dt><dd>{{ rows[0].sourceProvince || '—' }}</dd></div><div><dt>毕业中学</dt><dd>{{ rows[0].highSchool || '—' }}</dd></div><div><dt>考生号</dt><dd>{{ rows[0].candidateNo || '—' }}</dd></div></template>
      </dl>
    </AppCard>

    <AppCard v-else class="student-list" divided>
      <template #title>{{ isStudent ? '我的学生档案' : '学生列表' }}</template>
      <template #description>{{ loading ? '正在加载…' : `共 ${total} 条记录` }}</template>
      <AppSkeleton v-if="loading && !rows.length" :lines="5" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="学生数据加载失败" @retry="load" />
      <AppEmptyState v-else-if="!rows.length" compact icon="student" title="暂无学生档案" description="当前权限范围内没有学生数据。" />
      <div v-else class="table-wrap">
        <table>
          <thead><tr><th>学生</th><th>性别</th><th>学院 / 专业</th><th>班级</th><th>学籍状态</th><th>住宿</th><th>操作</th></tr></thead>
          <tbody><tr v-for="row in rows" :key="row.id"><td><div class="student-cell"><span><strong>{{ row.name }}</strong><small>{{ row.userNo || row.username || '—' }}</small></span></div></td><td>{{ genderText(row.gender) }}</td><td>{{ row.collegeName || '—' }}<small>{{ row.majorName || '—' }}</small></td><td>{{ row.className || '未分班' }}</td><td><span class="status-chip">{{ statusText(row.status) }}</span></td><td>{{ row.dormBuilding ? `${row.dormBuilding} · ${row.dormRoom || '未分配'}` : '未安排' }}</td><td class="student-actions"><AppButton size="s" @click="openDetail(row)">查看详情</AppButton><AppButton v-if="canUpdate" size="s" @click="openEdit(row)">编辑</AppButton><AppButton v-if="canDelete" size="s" variant="danger" @click="remove(row)">删除</AppButton></td></tr></tbody>
        </table>
      </div>
      <AppPagination v-if="!isStudent && total" v-model:page-num="pageNum" v-model:page-size="pageSize" :total="total" :disabled="loading" @update:page-num="load" @update:page-size="load" />
    </AppCard>

    <dialog ref="detailDialogRef" class="student-detail" @close="detailOpen = false">
      <template v-if="detail"><header><div class="detail-identity"><span class="detail-avatar"><img v-if="detail.avatarUrl" :src="detail.avatarUrl" alt="" /><AppIcon v-else name="account" :size="26" /></span><div><h2>{{ detail.name }}</h2><p>{{ detail.userNo || '—' }} · {{ statusText(detail.status) }}</p></div></div><button type="button" aria-label="关闭" @click="detailOpen = false">×</button></header><div class="detail-body"><dl><div><dt>性别</dt><dd>{{ genderText(detail.gender) }}</dd></div><div><dt>出生日期</dt><dd>{{ detail.birthDate || '—' }}</dd></div><div><dt>学院</dt><dd>{{ detail.collegeName || '—' }}</dd></div><div><dt>专业</dt><dd>{{ detail.majorName || '—' }}</dd></div><div><dt>班级</dt><dd>{{ detail.className || '未分班' }}</dd></div><div><dt>入学年份</dt><dd>{{ detail.enrollYear || '—' }}</dd></div><div><dt>联系电话</dt><dd>{{ detail.phone || '—' }}</dd></div><div><dt>籍贯</dt><dd>{{ detail.nativePlace || '—' }}</dd></div><div><dt>住宿</dt><dd>{{ detail.dormBuilding ? `${detail.dormBuilding} · ${detail.dormRoom || '未分配'}` : '未安排' }}</dd></div></dl></div><footer><AppButton variant="primary" @click="detailOpen = false">关闭</AppButton></footer></template>
    </dialog>

    <dialog ref="editDialogRef" class="student-detail" @close="editOpen = false"><form class="edit-form" @submit.prevent="saveEdit"><header><h2>编辑学生全部信息</h2><button type="button" aria-label="关闭" @click="editOpen = false">×</button></header><div class="detail-body"><div class="edit-grid"><AppInput v-model="editAccount" label="登录账号 / 学号" required /><AppInput v-model="editPassword" label="新密码" type="password" hint="留空表示不修改" /><AppInput v-model="editName" label="姓名" required /><label><span>性别</span><select v-model="editGender"><option :value="0">未知</option><option :value="1">男</option><option :value="2">女</option></select></label><AppInput v-model="editBirthDate" label="出生日期" type="text" placeholder="yyyy-MM-dd" /><AppInput v-model="editPhone" label="联系电话" /><AppInput v-model="editNativePlace" label="籍贯" /><AppInput v-model="editEnrollYear" label="入学年份" /><AppInput v-model="editDormBuilding" label="宿舍楼" /><AppInput v-model="editDormRoom" label="宿舍号" /><label><span>学籍状态</span><select v-model="editStatus"><option :value="0">在读</option><option :value="1">休学</option><option :value="2">退学</option><option :value="3">毕业</option><option :value="4">入伍保留学籍</option></select></label></div></div><footer><AppButton type="button" @click="editOpen = false">取消</AppButton><AppButton type="submit" variant="primary">保存</AppButton></footer></form></dialog>
  </div>
</template>

<style scoped>
.student-page { max-width: 1500px; }
.personal-hero { display: flex; align-items: center; gap: var(--space-6); margin-bottom: var(--space-6); padding-bottom: var(--space-6); border-bottom: 1px solid var(--color-border-subtle); }
.personal-photo { display: flex; align-items: center; justify-content: center; width: 120px; height: 160px; flex: none; color: var(--color-brand); background: var(--color-brand-weak); border: 1px solid var(--color-border-subtle); border-radius: var(--radius-m); box-shadow: var(--elevation-1); overflow: hidden; }
.personal-photo img { width: 100%; height: 100%; object-fit: cover; }
.personal-hero h2, .personal-hero p { margin: 0; }
.personal-hero p { margin-top: var(--space-1); color: var(--color-text-tertiary); font-size: var(--font-size-s); }
.personal-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: var(--space-3); margin: 0; }
.personal-grid div { padding: var(--space-3); background: var(--color-bg-canvas); border-radius: var(--radius-s); }
.personal-grid dt { color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.personal-grid dd { margin: var(--space-1) 0 0; font-weight: var(--font-weight-medium); }
.personal-edit { margin-left: auto; }
.pending-badge, .rejected-badge { display: inline-flex; margin-top: var(--space-2); padding: var(--space-1) var(--space-3); font-size: var(--font-size-xs); border-radius: var(--radius-pill); }
.pending-badge { color: var(--color-warning-text); background: var(--color-warning-weak); }
.rejected-badge { color: var(--color-danger-text); background: var(--color-danger-weak); }
.profile-tabs { display: flex; gap: var(--space-1); margin-bottom: var(--space-4); overflow-x: auto; border-bottom: 1px solid var(--color-border-subtle); }
.profile-tabs button { min-height: 40px; padding: var(--space-2) var(--space-4); color: var(--color-text-secondary); white-space: nowrap; border-bottom: 2px solid transparent; }
.profile-tabs button.is-active { color: var(--color-brand); font-weight: var(--font-weight-semibold); border-bottom-color: var(--color-brand); }
.personal-form { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: var(--space-4); }
.personal-form label { display: flex; flex-direction: column; gap: var(--space-2); color: var(--color-text-secondary); font-size: var(--font-size-s); font-weight: var(--font-weight-medium); }
.personal-form select { min-height: 40px; padding: var(--space-2) var(--space-3); border: 1px solid var(--color-border-control); border-radius: var(--radius-s); }
.readonly-field { padding: var(--space-3); background: var(--color-bg-sunken); border-radius: var(--radius-s); }
.readonly-field span, .readonly-field strong { display: block; }
.readonly-field span { color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.readonly-field strong { margin-top: var(--space-1); }
.personal-form__actions { grid-column: 1 / -1; display: flex; justify-content: flex-end; }
.review-section { margin-bottom: var(--space-5); }
.review-section h2 { display: flex; align-items: center; gap: var(--space-2); font-size: var(--font-size-l); }
.review-section h2 span { padding: 1px var(--space-2); color: var(--color-text-inverse); font-size: var(--font-size-xs); background: var(--color-danger); border-radius: var(--radius-pill); }
.review-card { margin-top: var(--space-2); }
.review-card :deep(.card__body) { display: flex; align-items: center; justify-content: space-between; gap: var(--space-3); }
.review-card strong, .review-card small { display: block; }
.review-card small { margin-top: var(--space-1); color: var(--color-text-tertiary); }
.review-card__actions { display: flex; gap: var(--space-2); }
.student-filters { margin-bottom: var(--space-5); }
.student-filters form { display: grid; grid-template-columns: minmax(16rem, 2fr) minmax(10rem, 1fr) auto; gap: var(--space-3); align-items: end; }
.student-filters label { display: flex; flex-direction: column; gap: var(--space-2); color: var(--color-text-secondary); font-size: var(--font-size-s); font-weight: var(--font-weight-medium); }
.student-filters select { min-height: 40px; padding: var(--space-2) var(--space-3); color: var(--color-text-primary); background: var(--color-bg-surface); border: 1px solid var(--color-border-control); border-radius: var(--radius-s); }
.table-wrap { overflow-x: auto; }
table { width: 100%; min-width: 70rem; table-layout: fixed; border-collapse: collapse; }
th, td { box-sizing: border-box; height: 76px; padding: var(--space-3); text-align: left; vertical-align: middle; border-bottom: 1px solid var(--color-border-subtle); }
th:nth-child(1), td:nth-child(1) { width: 15%; }
th:nth-child(2), td:nth-child(2) { width: 8%; }
th:nth-child(3), td:nth-child(3) { width: 15%; }
th:nth-child(4), td:nth-child(4) { width: 20%; }
th:nth-child(5), td:nth-child(5) { width: 12%; }
th:nth-child(6), td:nth-child(6) { width: 14%; }
th:nth-child(7), td:nth-child(7) { width: 16%; }
th { color: var(--color-text-secondary); font-size: var(--font-size-s); font-weight: var(--font-weight-medium); background: var(--color-bg-sunken); }
td small { display: block; margin-top: 2px; color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.student-cell { display: flex; align-items: center; gap: var(--space-2); }
.student-avatar, .detail-avatar { display: inline-flex; align-items: center; justify-content: center; flex: none; color: var(--color-brand); background: var(--color-brand-weak); border-radius: var(--radius-pill); overflow: hidden; }
.student-avatar { width: 34px; height: 34px; }
.student-avatar img, .detail-avatar img { width: 100%; height: 100%; object-fit: cover; }
.status-chip { display: inline-flex; padding: 2px var(--space-2); color: var(--color-success-text); background: var(--color-success-weak); border-radius: var(--radius-pill); font-size: var(--font-size-xs); }
.student-actions { display: flex; gap: var(--space-1); white-space: nowrap; }
.edit-form header { display: flex; align-items: center; justify-content: space-between; padding: var(--space-4) var(--space-5); border-bottom: 1px solid var(--color-border-subtle); }
.edit-form header h2 { margin: 0; font-size: var(--font-size-l); }
.edit-form header button { color: var(--color-text-secondary); background: transparent; border: 0; font-size: var(--font-size-2xl); }
.edit-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: var(--space-4); }
.edit-form label { display: flex; flex-direction: column; gap: var(--space-2); margin-top: var(--space-4); color: var(--color-text-secondary); font-size: var(--font-size-s); }
.edit-form select { min-height: 40px; padding: var(--space-2) var(--space-3); border: 1px solid var(--color-border-control); border-radius: var(--radius-s); }
.student-detail { width: min(92vw, 38rem); padding: 0; color: var(--color-text-primary); background: var(--color-bg-surface); border: 1px solid var(--color-border-subtle); border-radius: var(--radius-l); box-shadow: var(--elevation-3); }
.student-detail::backdrop { background: var(--color-bg-overlay); }
.student-detail header, .student-detail footer { display: flex; align-items: center; justify-content: space-between; gap: var(--space-3); padding: var(--space-4) var(--space-5); border-bottom: 1px solid var(--color-border-subtle); }
.student-detail header > button { color: var(--color-text-secondary); background: transparent; border: 0; font-size: var(--font-size-2xl); }
.detail-identity { display: flex; align-items: center; gap: var(--space-3); }
.detail-avatar { width: 72px; height: 96px; border-radius: var(--radius-s); }
.detail-identity h2, .detail-identity p { margin: 0; }
.detail-identity p { margin-top: var(--space-1); color: var(--color-text-tertiary); font-size: var(--font-size-s); }
.detail-body { padding: var(--space-5); }
.detail-body dl { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: var(--space-3); margin: 0; }
.detail-body dl div { padding: var(--space-3); background: var(--color-bg-canvas); border-radius: var(--radius-s); }
.detail-body dt { color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.detail-body dd { margin: var(--space-1) 0 0; font-weight: var(--font-weight-medium); }
.student-detail footer { justify-content: flex-end; border-top: 1px solid var(--color-border-subtle); border-bottom: 0; }
@media (max-width: 900px) { .personal-form { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 767px) { .student-filters form, .detail-body dl, .personal-grid, .edit-grid, .personal-form { grid-template-columns: 1fr; } .personal-hero { align-items: flex-start; flex-wrap: wrap; gap: var(--space-4); } .personal-photo { width: 108px; height: 144px; } .personal-edit { width: 100%; margin-left: 0; } .review-card :deep(.card__body) { align-items: stretch; flex-direction: column; } }
</style>
