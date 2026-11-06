<script setup lang="ts">
/**
 * 学院管理（系统管理 → 学院，M3）。
 *
 * 【只动前端】接口全部复用后端已交付的 /edu/college/*，不改后端任何代码。
 * 【删除口径】逻辑删除（进回收站可恢复）；学院下仍存在专业时后端返回 400，
 *   msg 已含专业名称，由 http 层非 silent 请求自动弹全局 Toast，因此这里不重复造文案。
 * 【状态文案】EduCollegeVO 目前没有 statusText 字段，这里用本地文案兜底；
 *   后端补 statusText 后应改为直接取字段（已在该行标注 TODO）。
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
  createCollege,
  fetchCollegePage,
  removeCollege,
  updateCollege,
  type EduCollegeVO,
} from '@/api/endpoints/edu'
import { useConfirm } from '@/composables/useConfirm'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'

const toast = useToast()
const confirm = useConfirm()
const userStore = useUserStore()
const router = useRouter()

const canAdd = computed(() => userStore.hasPerm('system:college:add'))
const canUpdate = computed(() => userStore.hasPerm('system:college:update'))
const canDelete = computed(() => userStore.hasPerm('system:college:delete'))

// --- 列表状态 ---------------------------------------------------------------
const rows = ref<EduCollegeVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
/** 已生效的搜索词：输入框改动不立刻请求，点"查询"或回车才生效 */
const appliedKeyword = ref('')
const loading = ref(false)
const error = ref<Error | null>(null)

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const result = await fetchCollegePage({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: appliedKeyword.value,
    })
    rows.value = result.records ?? []
    total.value = result.total ?? 0
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('学院列表加载失败')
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

const form = reactive<{ collegeCode: string; collegeName: string; sort: string; status: number }>({
  collegeCode: '',
  collegeName: '',
  sort: '',
  status: 0,
})

function openCreate(): void {
  editingId.value = null
  form.collegeCode = ''
  form.collegeName = ''
  form.sort = ''
  form.status = 0
  formError.value = ''
  formOpen.value = true
  void nextTick(() => dialogRef.value?.showModal())
}

function openEdit(row: EduCollegeVO): void {
  editingId.value = row.id
  form.collegeCode = row.collegeCode
  form.collegeName = row.collegeName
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
    const code = form.collegeCode.trim()
    const name = form.collegeName.trim()
    if (!code) {
      formError.value = '请填写学院编码'
      return
    }
    if (!name) {
      formError.value = '请填写学院名称'
      return
    }
    formError.value = ''
    const sort = form.sort.trim() === '' ? null : Number(form.sort)
    if (sort !== null && Number.isNaN(sort)) {
      formError.value = '排序必须是数字'
      return
    }
    const payload = { collegeCode: code, collegeName: name, sort, status: form.status }
    if (editingId.value === null) {
      await createCollege(payload)
      toast.success('学院已新增')
    } else {
      await updateCollege(editingId.value, payload)
      toast.success('学院已保存')
    }
    closeForm()
    await load()
  })
}

async function remove(row: EduCollegeVO): Promise<void> {
  const ok = await confirm.ask({
    title: '删除学院',
    message: `确定删除「${row.collegeName}」吗？该学院下若仍有专业将无法删除；删除后可在回收站恢复。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  await removeCollege(row.id)
  toast.success('学院已删除')
  // 当前页被删空时回退一页，避免停在空白页
  if (rows.value.length === 1 && pageNum.value > 1) pageNum.value -= 1
  await load()
}

onMounted(load)
</script>

<template>
  <div class="crud-page education-page">
    <EducationHeader current="college" :total="total" :visible-count="rows.length" :loading="loading" title="学院管理" description="维护学院编码、名称、排序与状态；学院下存在专业时不可删除。">
      <template #actions>
        <AppButton v-if="canAdd" icon="inbox" @click="router.push('/org-import')">架构导入</AppButton>
        <AppButton v-if="canAdd" variant="primary" icon="plus" @click="openCreate">新增学院</AppButton>
      </template>
    </EducationHeader>

    <aside class="edu-guidance"><strong>维护顺序</strong><span>先建立学院，再维护专业与班级。删除学院前，需要先处理所属专业。</span></aside>

    <AppCard divided>
      <template #title>学院列表</template>
      <template #description>{{ loading ? '正在加载…' : `共 ${total} 个学院` }}</template>

      <form class="crud-toolbar" role="search" @submit.prevent="search">
        <AppInput v-model="keyword" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="学院编码或名称" />
        <div class="crud-toolbar__actions">
          <AppButton type="submit" icon="search" :loading="loading">查询</AppButton>
          <AppButton variant="ghost" @click="resetSearch">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="loading && !rows.length" :lines="5" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="学院列表加载失败" @retry="load" />
      <AppEmptyState v-else-if="!rows.length" compact icon="college" :title="appliedKeyword ? '未找到匹配学院' : '暂无学院'"
        :description="appliedKeyword ? '请调整筛选条件，或重置后查看。' : canAdd ? '点击右上角新增学院开始维护。' : '当前没有可显示的数据，请联系管理员。'" />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th scope="col">编码</th>
              <th scope="col">学院名称</th>
              <th scope="col">排序</th>
              <th scope="col">状态</th>
              <th scope="col">创建时间</th>
              <th scope="col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>{{ row.collegeCode }}</td>
              <td><strong>{{ row.collegeName }}</strong></td>
              <td>{{ row.sort ?? '—' }}</td>
              <td><EducationStatus :status="row.status" /></td>
              <td>{{ row.createTime ?? '—' }}</td>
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

    <dialog ref="dialogRef" class="crud-dialog" aria-labelledby="college-form-title" @close="formOpen = false">
      <form v-if="formOpen" class="crud-dialog__body" novalidate @submit.prevent="saveForm">
        <header class="crud-dialog__header">
          <div>
            <h2 id="college-form-title" class="crud-dialog__title">{{ editingId === null ? '新增学院' : '编辑学院' }}</h2>
            <p class="crud-dialog__desc">编码在未删除记录内唯一；修改时编码不可变更。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeForm">×</button>
        </header>

        <div class="crud-form education-form">
          <AppInput v-model="form.collegeCode" label="学院编码" required :maxlength="20"
            hint="2~20 位，如 CS" :disabled="editingId !== null" />
          <AppInput v-model="form.collegeName" label="学院名称" required :maxlength="50" />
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
