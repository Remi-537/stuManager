<script setup lang="ts">
/** 学生管理与学生端“我的信息”：列表支持详情按钮，学生本人也复用同一资料视图。 */
import { computed, nextTick, onMounted, ref, watch } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppInput from '@/components/AppInput.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { deleteStudent, fetchStudent, fetchStudents, updateStudent, type StudentVO } from '@/api/endpoints/student'
import { useUserStore } from '@/stores/user'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'

const userStore = useUserStore()
const confirm = useConfirm()
const toast = useToast()
const canUpdate = computed(() => userStore.hasPerm('system:student:update'))
const canDelete = computed(() => userStore.hasPerm('system:student:delete'))
const isStudent = computed(() => userStore.isStudent)
const rows = ref<StudentVO[]>([])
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
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('学生数据加载失败')
  } finally {
    loading.value = false
  }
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
    <AppPageHeader :title="isStudent ? '我的信息' : '学生管理'" :description="isStudent ? '查看本人的学籍、班级与住宿信息。头像可在右上角个人资料中更新。' : '按权限范围查看学生档案，点击详情查看完整信息。'" />

    <AppCard v-if="!isStudent" class="student-filters" compact>
      <form @submit.prevent="search">
        <AppInput v-model="keyword" label="关键词" label-hidden type="search" icon="search" placeholder="姓名 / 学号 / 账号" />
        <label><span>学籍状态</span><select v-model="status"><option value="">全部状态</option><option value="0">在读</option><option value="1">休学</option><option value="2">退学</option><option value="3">毕业</option><option value="4">入伍保留学籍</option></select></label>
        <AppButton type="submit" variant="primary">查询</AppButton>
      </form>
    </AppCard>

    <AppCard v-if="isStudent && rows[0]" class="personal-card" divided>
      <template #title>我的个人信息</template>
      <template #description>个人照可在右上角“查看资料”中上传或更新。</template>
      <div class="personal-hero"><div class="personal-photo"><img v-if="rows[0].avatarUrl" :src="rows[0].avatarUrl" alt="个人照" /><AppIcon v-else name="account" :size="30" /></div><div><h2>{{ rows[0].name }}</h2><p>{{ rows[0].userNo || '—' }} · {{ statusText(rows[0].status) }}</p></div></div>
      <dl class="personal-grid"><div><dt>性别</dt><dd>{{ genderText(rows[0].gender) }}</dd></div><div><dt>学院</dt><dd>{{ rows[0].collegeName || '—' }}</dd></div><div><dt>专业</dt><dd>{{ rows[0].majorName || '—' }}</dd></div><div><dt>班级</dt><dd>{{ rows[0].className || '未分班' }}</dd></div><div><dt>入学年份</dt><dd>{{ rows[0].enrollYear || '—' }}</dd></div><div><dt>联系电话</dt><dd>{{ rows[0].phone || '—' }}</dd></div><div><dt>籍贯</dt><dd>{{ rows[0].nativePlace || '—' }}</dd></div><div><dt>住宿</dt><dd>{{ rows[0].dormBuilding ? `${rows[0].dormBuilding} · ${rows[0].dormRoom || '未分配'}` : '未安排' }}</dd></div></dl>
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
.personal-hero { display: flex; align-items: center; gap: var(--space-3); margin-bottom: var(--space-5); }
.personal-photo { display: flex; align-items: center; justify-content: center; width: 72px; height: 96px; flex: none; color: var(--color-brand); background: var(--color-brand-weak); border: 1px solid var(--color-border-subtle); border-radius: var(--radius-s); overflow: hidden; }
.personal-photo img { width: 100%; height: 100%; object-fit: cover; }
.personal-hero h2, .personal-hero p { margin: 0; }
.personal-hero p { margin-top: var(--space-1); color: var(--color-text-tertiary); font-size: var(--font-size-s); }
.personal-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: var(--space-3); margin: 0; }
.personal-grid div { padding: var(--space-3); background: var(--color-bg-canvas); border-radius: var(--radius-s); }
.personal-grid dt { color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.personal-grid dd { margin: var(--space-1) 0 0; font-weight: var(--font-weight-medium); }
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
@media (max-width: 767px) { .student-filters form, .detail-body dl, .personal-grid, .edit-grid { grid-template-columns: 1fr; } }
</style>
