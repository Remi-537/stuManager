<script setup lang="ts">
/**
 * 班级管理（系统管理 → 班级，M3）。
 *
 * 【只动前端】复用 /edu/class/*、/edu/college/options、/edu/major/page（按学院取专业）、
 *   /system/user/options?userType=1（选辅导员，只需登录且按数据范围收口）。
 * 【删除口径】逻辑删除；班级下仍有未删除学生时后端 400，msg 已含学生名单，由全局 Toast 展示。
 * 【依赖】选专业必须先选学院（学院 → 专业 是父子关系），切换学院会清空已选专业。
 */
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppActionMenu from '@/components/AppActionMenu.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import EducationHeader from '@/components/education/EducationHeader.vue'
import EducationStatus from '@/components/education/EducationStatus.vue'
import '@/styles/education.css'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  createClass,
  downloadClassTemplate,
  exportClasses,
  fetchClassPage,
  fetchCollegeOptions,
  fetchMajorPage,
  importClasses,
  removeClass,
  updateClass,
  type CollegeOption,
  type EduClassImportResult,
  type EduClassVO,
  type EduMajorVO,
} from '@/api/endpoints/edu'
import { fetchUserOptions, type UserOption } from '@/api/endpoints/user'
import { useConfirm } from '@/composables/useConfirm'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'

const toast = useToast()
const confirm = useConfirm()
const userStore = useUserStore()

const canAdd = computed(() => userStore.hasPerm('system:class:add'))
const canUpdate = computed(() => userStore.hasPerm('system:class:update'))
const canDelete = computed(() => userStore.hasPerm('system:class:delete'))
const canExport = computed(() => userStore.hasPerm('system:class:list'))

// --- 下拉数据 ---------------------------------------------------------------
const collegeOptions = ref<CollegeOption[]>([])
const teacherOptions = ref<UserOption[]>([])

async function loadOptions(): Promise<void> {
  try {
    collegeOptions.value = await fetchCollegeOptions()
  } catch {
    collegeOptions.value = []
  }
  try {
    teacherOptions.value = await fetchUserOptions(1)
  } catch {
    teacherOptions.value = []
  }
}

// --- 列表 -------------------------------------------------------------------
const rows = ref<EduClassVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const route = useRoute()
const keyword = ref(typeof route.query.keyword === 'string' ? route.query.keyword : '')
const appliedKeyword = ref(keyword.value)
const collegeFilter = ref<number | null>(null)
const gradeFilter = ref('')
const loading = ref(false)
const error = ref<Error | null>(null)

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const result = await fetchClassPage({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: appliedKeyword.value,
      collegeId: collegeFilter.value ?? undefined,
      grade: gradeFilter.value.trim() || undefined,
    })
    rows.value = result.records ?? []
    total.value = result.total ?? 0
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('班级列表加载失败')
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
  collegeFilter.value = null
  gradeFilter.value = ''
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


/** 年级下拉：以今年为基准生成近 6 届，避免自由输入造成 "20245" 这类脏值。 */
const currentYear = new Date().getFullYear()
const gradeOptions = Array.from({ length: 6 }, (_, index) => String(currentYear - index))

// --- 导入 / 导出 -------------------------------------------------------------
const importReport = ref<EduClassImportResult | null>(null)
const fileInput = ref<HTMLInputElement | null>(null)

function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  URL.revokeObjectURL(url)
}

async function downloadTemplate(): Promise<void> {
  try {
    saveBlob(await downloadClassTemplate(), '班级导入模板.xlsx')
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '模板下载失败')
  }
}

async function exportList(): Promise<void> {
  try {
    saveBlob(await exportClasses({
      keyword: appliedKeyword.value || undefined,
      collegeId: collegeFilter.value ?? undefined,
      grade: gradeFilter.value.trim() || undefined,
    }), '班级信息.xlsx')
    toast.success('班级信息已导出')
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '导出失败')
  }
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
    importReport.value = await importClasses(file)
    toast.success(`导入完成：成功 ${importReport.value.success} 条，失败 ${importReport.value.fail} 条`)
    await load()
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '导入失败')
  }
}

// --- 新增 / 编辑 -------------------------------------------------------------
const dialogRef = ref<HTMLDialogElement | null>(null)
const formOpen = ref(false)
const editingId = ref<number | null>(null)
const formError = ref('')
const { pending: saving, guard } = useSubmitGuard()
const majorOptions = ref<EduMajorVO[]>([])
const majorsLoading = ref(false)

const form = reactive<{
  classCode: string
  className: string
  grade: string
  collegeId: number | null
  majorId: number | null
  counselorId: number | null
  sort: string
  status: number
}>({
  classCode: '',
  className: '',
  grade: gradeOptions[0],
  collegeId: null,
  majorId: null,
  counselorId: null,
  sort: '',
  status: 0,
})

/** 按学院加载专业下拉（后端无 /edu/major/options，用分页接口取前 100 条）。 */
async function loadMajors(collegeId: number | null): Promise<void> {
  if (collegeId === null) {
    majorOptions.value = []
    return
  }
  majorsLoading.value = true
  try {
    const result = await fetchMajorPage({ pageSize: 100, collegeId })
    majorOptions.value = result.records ?? []
  } catch {
    majorOptions.value = []
  } finally {
    majorsLoading.value = false
  }
}

/** 切换学院：专业必须重选（否则会提交"专业不属于学院"的非法组合，后端也会 400）。 */
function onCollegeChange(): void {
  form.majorId = null
  void loadMajors(form.collegeId)
}

function openCreate(): void {
  editingId.value = null
  form.classCode = ''
  form.className = ''
  form.grade = gradeOptions[0]
  form.collegeId = collegeFilter.value
  form.majorId = null
  form.counselorId = null
  form.sort = ''
  form.status = 0
  formError.value = ''
  void loadMajors(form.collegeId)
  formOpen.value = true
  void nextTick(() => dialogRef.value?.showModal())
}

async function openEdit(row: EduClassVO): Promise<void> {
  editingId.value = row.id
  form.classCode = row.classCode
  form.className = row.className
  form.grade = row.grade
  form.collegeId = row.collegeId
  form.majorId = null
  form.counselorId = row.counselorId
  form.sort = row.sort === null ? '' : String(row.sort)
  form.status = row.status ?? 0
  formError.value = ''
  formOpen.value = true
  void nextTick(() => dialogRef.value?.showModal())
  await loadMajors(row.collegeId)
  form.majorId = row.majorId
}

function closeForm(): void {
  formOpen.value = false
  dialogRef.value?.close()
}

async function saveForm(): Promise<void> {
  await guard(async () => {
    const code = form.classCode.trim()
    const name = form.className.trim()
    if (!code) {
      formError.value = '请填写班级编码'
      return
    }
    if (!name) {
      formError.value = '请填写班级名称'
      return
    }
    if (!form.grade.trim()) {
      formError.value = '请选择年级'
      return
    }
    if (form.collegeId === null) {
      formError.value = '请选择所属学院'
      return
    }
    if (form.majorId === null) {
      formError.value = '请选择所属专业'
      return
    }
    const sort = form.sort.trim() === '' ? null : Number(form.sort)
    if (sort !== null && Number.isNaN(sort)) {
      formError.value = '排序必须是数字'
      return
    }
    formError.value = ''
    const payload = {
      classCode: code,
      className: name,
      grade: form.grade.trim(),
      collegeId: form.collegeId,
      majorId: form.majorId,
      counselorId: form.counselorId,
      sort,
      status: form.status,
    }
    if (editingId.value === null) {
      await createClass(payload)
      toast.success('班级已新增')
    } else {
      await updateClass(editingId.value, payload)
      toast.success('班级已保存')
    }
    closeForm()
    await load()
  })
}

async function remove(row: EduClassVO): Promise<void> {
  const ok = await confirm.ask({
    title: '删除班级',
    message: `确定删除「${row.className}」吗？该班级下若仍有学生将无法删除；删除后可在回收站恢复。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  await removeClass(row.id)
  toast.success('班级已删除')
  if (rows.value.length === 1 && pageNum.value > 1) pageNum.value -= 1
  await load()
}

onMounted(() => {
  void loadOptions()
  void load()
})
</script>

<template>
  <div class="crud-page education-page">
    <EducationHeader current="class" :total="total" :visible-count="rows.length" :loading="loading" title="班级管理" description="维护班级编码、名称、年级与归属；班级下存在学生时不可删除。">
      <template #actions>
        <AppActionMenu v-if="canAdd || canExport">
          <AppButton v-if="canAdd" variant="ghost" @click="downloadTemplate">下载模板</AppButton>
          <AppButton v-if="canAdd" variant="ghost" @click="fileInput?.click()">导入班级</AppButton>
          <AppButton v-if="canExport" variant="ghost" @click="exportList">导出班级</AppButton>
        </AppActionMenu>
        <AppButton v-if="canAdd" variant="primary" icon="plus" @click="openCreate">新增班级</AppButton>
        <input ref="fileInput" class="visually-hidden" type="file" accept=".xlsx,.xls" @change="onFileSelected">
      </template>
    </EducationHeader>

    <aside class="edu-guidance"><strong>班级与辅导员</strong><span>先选择学院再选择专业；辅导员可暂不绑定。班级存在学生时不能直接删除。</span></aside>

    <section v-if="importReport" class="import-report" aria-live="polite">
      <div><strong>最近一次导入</strong><span>共 {{ importReport.total }} 条，成功 {{ importReport.success }} 条，失败
          {{ importReport.fail }} 条</span></div>
      <button type="button" aria-label="关闭导入结果" @click="importReport = null">×</button>
      <ul v-if="importReport.errors.length">
        <li v-for="item in importReport.errors.slice(0, 8)" :key="`${item.rowNum}-${item.classCode}`">第 {{ item.rowNum }}
          行 · {{ item.classCode || '无编码' }}：{{ item.reason }}</li>
      </ul>
    </section>

    <AppCard divided>
      <template #title>班级列表</template>
      <template #description>{{ loading ? '正在加载…' : `共 ${total} 个班级` }}</template>

      <form class="crud-toolbar" role="search" @submit.prevent="search">
        <AppInput v-model="keyword" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="班级编码或名称" />
        <label class="crud-field crud-toolbar__field">
          <span>所属学院</span>
          <select v-model.number="collegeFilter" @change="search">
            <option :value="null">全部学院</option>
            <option v-for="item in collegeOptions" :key="item.id" :value="item.id">
              {{ item.collegeName }}
            </option>
          </select>
        </label>
        <AppInput v-model="gradeFilter" class="crud-toolbar__field" label="年级" inputmode="numeric"
          placeholder="如 2024" />
        <div class="crud-toolbar__actions">
          <AppButton type="submit" icon="search" :loading="loading">查询</AppButton>
          <AppButton variant="ghost" @click="resetSearch">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="loading && !rows.length" :lines="5" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="班级列表加载失败" @retry="load" />
      <AppEmptyState v-else-if="!rows.length" compact icon="class" :title="appliedKeyword || collegeFilter !== null || gradeFilter ? '未找到匹配班级' : '暂无班级'"
        :description="appliedKeyword || collegeFilter !== null || gradeFilter ? '请调整筛选条件，或重置后查看。' : canAdd ? '点击右上角新增班级开始维护。' : '当前没有可显示的数据，请联系管理员。'" />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th scope="col">编码</th>
              <th scope="col">班级名称</th>
              <th scope="col">年级</th>
              <th scope="col">学院 / 专业</th>
              <th scope="col">辅导员</th>
              <th scope="col">状态</th>
              <th scope="col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>{{ row.classCode }}</td>
              <td><strong>{{ row.className }}</strong></td>
              <td>{{ row.grade }}</td>
              <td>
                {{ row.collegeName ?? '—' }}
                <small>{{ row.majorName ?? '—' }}</small>
              </td>
              <td>{{ row.counselorName ?? '未绑定' }}</td>
              <td><EducationStatus :status="row.status" /></td>
              <td>
                <div class="crud-row-actions">
                  <AppButton v-if="canUpdate" size="s" @click="openEdit(row)">编辑</AppButton>
                  <AppButton v-if="canDelete" size="s" variant="danger" @click="remove(row)">删除</AppButton>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <AppPagination v-if="total" :page-num="pageNum" :page-size="pageSize" :total="total"
        :disabled="loading" @update:page-num="onPage" @update:page-size="onPageSize" />
    </AppCard>

    <dialog ref="dialogRef" class="crud-dialog" aria-labelledby="class-form-title" @close="formOpen = false">
      <form v-if="formOpen" class="crud-dialog__body" novalidate @submit.prevent="saveForm">
        <header class="crud-dialog__header">
          <div>
            <h2 id="class-form-title" class="crud-dialog__title">{{ editingId === null ? '新增班级' : '编辑班级' }}</h2>
            <p class="crud-dialog__desc">编码在未删除记录内唯一；专业必须属于所选学院。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeForm">×</button>
        </header>

        <div class="crud-form education-form">
          <AppInput v-model="form.classCode" label="班级编码" required :maxlength="20"
            hint="2~20 位，如 SE2401" :disabled="editingId !== null" />
          <AppInput v-model="form.className" label="班级名称" required :maxlength="50" />
          <label class="crud-field">
            <span>年级</span>
            <select v-model="form.grade">
              <option v-for="year in gradeOptions" :key="year" :value="year">{{ year }} 级</option>
            </select>
          </label>
          <label class="crud-field">
            <span>所属学院</span>
            <select v-model.number="form.collegeId" @change="onCollegeChange">
              <option :value="null">请选择学院</option>
              <option v-for="item in collegeOptions" :key="item.id" :value="item.id">
                {{ item.collegeName }}
              </option>
            </select>
          </label>
          <label class="crud-field">
            <span>所属专业</span>
            <select v-model.number="form.majorId" :disabled="form.collegeId === null || majorsLoading">
              <option :value="null">
                {{ form.collegeId === null ? '请先选择学院' : majorsLoading ? '正在加载专业…' : '请选择专业' }}
              </option>
              <option v-for="item in majorOptions" :key="item.id" :value="item.id">
                {{ item.majorName }}
              </option>
            </select>
          </label>
          <label class="crud-field">
            <span>辅导员</span>
            <select v-model.number="form.counselorId">
              <option :value="null">暂不绑定</option>
              <option v-for="item in teacherOptions" :key="item.id" :value="item.id">
                {{ item.realName ?? item.username }}
              </option>
            </select>
          </label>
          <AppInput v-model="form.sort" label="排序" inputmode="numeric" hint="留空表示不指定" />
          <label class="crud-field">
            <span>状态</span>
            <select v-model.number="form.status">
              <option :value="0">正常</option>
              <option :value="1">停用</option>
            </select>
          </label>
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

<style scoped>
.import-report {
  margin-bottom: var(--space-5);
  padding: var(--space-3) var(--space-4);
  color: var(--color-success-text);
  background: var(--color-success-weak);
  border: 1px solid var(--color-success-border);
  border-radius: var(--radius-m)
}

.import-report>div {
  display: flex;
  gap: var(--space-3);
  flex-wrap: wrap
}

.import-report>button {
  float: right;
  margin-top: -1.5rem;
  color: inherit;
  background: transparent;
  border: 0;
  font-size: var(--font-size-xl)
}

.import-report ul {
  margin: var(--space-2) 0 0;
  padding-left: var(--space-5);
  color: var(--color-danger-text);
  font-size: var(--font-size-s)
}
</style>
