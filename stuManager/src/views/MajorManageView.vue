<script setup lang="ts">
/**
 * 专业管理（系统管理 → 专业，M3）。
 *
 * 【只动前端】复用 /edu/major/* 与 /edu/college/options。
 * 【删除口径】逻辑删除；专业下仍有班级时后端 400（msg 含班级名），由全局 Toast 展示。
 * 【状态文案】EduMajorVO 暂无 statusText，这里本地兜底（后端补齐后替换）。
 */
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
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
  createMajor,
  fetchCollegeOptions,
  fetchMajorPage,
  removeMajor,
  updateMajor,
  type CollegeOption,
  type EduMajorVO,
} from '@/api/endpoints/edu'
import { useConfirm } from '@/composables/useConfirm'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'

const toast = useToast()
const confirm = useConfirm()
const userStore = useUserStore()
const router = useRouter()

const canAdd = computed(() => userStore.hasPerm('system:major:add'))
const canImportOrg = computed(() => userStore.hasPerm('system:college:add'))
const canUpdate = computed(() => userStore.hasPerm('system:major:update'))
const canDelete = computed(() => userStore.hasPerm('system:major:delete'))

// --- 列表 -------------------------------------------------------------------
const rows = ref<EduMajorVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const appliedKeyword = ref('')
/** 学院筛选（null = 全部） */
const collegeFilter = ref<number | null>(null)
const loading = ref(false)
const error = ref<Error | null>(null)
const collegeOptions = ref<CollegeOption[]>([])

async function loadColleges(): Promise<void> {
  try {
    collegeOptions.value = await fetchCollegeOptions()
  } catch {
    // 下拉加载失败不阻断列表：学院筛选降级为"全部"
    collegeOptions.value = []
  }
}

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const result = await fetchMajorPage({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: appliedKeyword.value,
      collegeId: collegeFilter.value ?? undefined,
    })
    rows.value = result.records ?? []
    total.value = result.total ?? 0
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('专业列表加载失败')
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


// --- 新增 / 编辑 -------------------------------------------------------------
const dialogRef = ref<HTMLDialogElement | null>(null)
const formOpen = ref(false)
const editingId = ref<number | null>(null)
const formError = ref('')
const { pending: saving, guard } = useSubmitGuard()

const form = reactive<{ majorCode: string; majorName: string; collegeId: number | null; sort: string; status: number }>({
  majorCode: '',
  majorName: '',
  collegeId: null,
  sort: '',
  status: 0,
})

function openCreate(): void {
  editingId.value = null
  form.majorCode = ''
  form.majorName = ''
  form.collegeId = collegeFilter.value
  form.sort = ''
  form.status = 0
  formError.value = ''
  formOpen.value = true
  void nextTick(() => dialogRef.value?.showModal())
}

function openEdit(row: EduMajorVO): void {
  editingId.value = row.id
  form.majorCode = row.majorCode
  form.majorName = row.majorName
  form.collegeId = row.collegeId
  form.sort = row.sort === null ? '' : String(row.sort)
  form.status = row.status ?? 0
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
    const code = form.majorCode.trim()
    const name = form.majorName.trim()
    if (!code) {
      formError.value = '请填写专业编码'
      return
    }
    if (!name) {
      formError.value = '请填写专业名称'
      return
    }
    if (form.collegeId === null) {
      formError.value = '请选择所属学院'
      return
    }
    const sort = form.sort.trim() === '' ? null : Number(form.sort)
    if (sort !== null && Number.isNaN(sort)) {
      formError.value = '排序必须是数字'
      return
    }
    formError.value = ''
    const payload = {
      majorCode: code,
      majorName: name,
      collegeId: form.collegeId,
      sort,
      status: form.status,
    }
    if (editingId.value === null) {
      await createMajor(payload)
      toast.success('专业已新增')
    } else {
      await updateMajor(editingId.value, payload)
      toast.success('专业已保存')
    }
    closeForm()
    await load()
  })
}

async function remove(row: EduMajorVO): Promise<void> {
  const ok = await confirm.ask({
    title: '删除专业',
    message: `确定删除「${row.majorName}」吗？该专业下若仍有班级将无法删除；删除后可在回收站恢复。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  await removeMajor(row.id)
  toast.success('专业已删除')
  if (rows.value.length === 1 && pageNum.value > 1) pageNum.value -= 1
  await load()
}

onMounted(() => {
  void loadColleges()
  void load()
})
</script>

<template>
  <div class="crud-page education-page">
    <EducationHeader current="major" :total="total" :visible-count="rows.length" :loading="loading" title="专业管理" description="维护专业编码、名称与所属学院；专业下存在班级时不可删除。">
      <template #actions>
        <AppButton v-if="canImportOrg" icon="inbox" @click="router.push('/org-import')">架构导入</AppButton>
        <AppButton v-if="canAdd" variant="primary" icon="plus" @click="openCreate">新增专业</AppButton>
      </template>
    </EducationHeader>

    <aside class="edu-guidance"><strong>归属关系</strong><span>专业必须归属一个学院。调整专业所属学院前，请核对其下班级及业务影响。</span></aside>

    <AppCard divided>
      <template #title>专业列表</template>
      <template #description>{{ loading ? '正在加载…' : `共 ${total} 个专业` }}</template>

      <form class="crud-toolbar" role="search" @submit.prevent="search">
        <AppInput v-model="keyword" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="专业编码或名称" />
        <label class="crud-field crud-toolbar__field">
          <span>所属学院</span>
          <select v-model.number="collegeFilter" @change="search">
            <option :value="null">全部学院</option>
            <option v-for="item in collegeOptions" :key="item.id" :value="item.id">
              {{ item.collegeName }}
            </option>
          </select>
        </label>
        <div class="crud-toolbar__actions">
          <AppButton type="submit" icon="search" :loading="loading">查询</AppButton>
          <AppButton variant="ghost" @click="resetSearch">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="loading && !rows.length" :lines="5" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="专业列表加载失败" @retry="load" />
      <AppEmptyState v-else-if="!rows.length" compact icon="major" :title="appliedKeyword || collegeFilter !== null ? '未找到匹配专业' : '暂无专业'"
        :description="appliedKeyword || collegeFilter !== null ? '请调整筛选条件，或重置后查看。' : canAdd ? '点击右上角新增专业开始维护。' : '当前没有可显示的数据，请联系管理员。'" />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th scope="col">编码</th>
              <th scope="col">专业名称</th>
              <th scope="col">所属学院</th>
              <th scope="col">排序</th>
              <th scope="col">状态</th>
              <th scope="col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>{{ row.majorCode }}</td>
              <td><strong>{{ row.majorName }}</strong></td>
              <td>{{ row.collegeName ?? '—' }}</td>
              <td>{{ row.sort ?? '—' }}</td>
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

    <dialog ref="dialogRef" class="crud-dialog" aria-labelledby="major-form-title" @close="formOpen = false">
      <form v-if="formOpen" class="crud-dialog__body" novalidate @submit.prevent="saveForm">
        <header class="crud-dialog__header">
          <div>
            <h2 id="major-form-title" class="crud-dialog__title">{{ editingId === null ? '新增专业' : '编辑专业' }}</h2>
            <p class="crud-dialog__desc">编码在未删除记录内唯一；修改时可调整所属学院。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeForm">×</button>
        </header>

        <div class="crud-form education-form">
          <AppInput v-model="form.majorCode" label="专业编码" required :maxlength="20"
            hint="2~20 位，如 SE" :disabled="editingId !== null" />
          <AppInput v-model="form.majorName" label="专业名称" required :maxlength="50" />
          <label class="crud-field">
            <span>所属学院</span>
            <select v-model.number="form.collegeId">
              <option :value="null">请选择学院</option>
              <option v-for="item in collegeOptions" :key="item.id" :value="item.id">
                {{ item.collegeName }}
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
