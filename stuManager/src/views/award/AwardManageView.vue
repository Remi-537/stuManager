<script setup lang="ts">
/**
 * 评奖评优（教师端 /award）。
 *
 * 入口只在综测页头，不占侧边栏。
 * Tab 按权限显隐：奖项配置（award:item:manage）、报名审核（level1/level2 任一）。
 * 审核层级由后端按申请当前状态推导：0 待一审（辅导员）、1 待二审（权限点可配置）。
 */
import { computed, onMounted, reactive, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  cancelAwardItem,
  createAwardItem,
  deleteAwardItem,
  fetchApprovedCount,
  finishAwardItem,
  pageAwardApplications,
  pageAwardItems,
  publishAwardItem,
  reviewAward,
  startAwardReview,
  updateAwardItem,
  type AwardApplicationVO,
  type AwardItemForm,
  type AwardItemVO,
} from '@/api/endpoints/award'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { fetchCollegeOptions, type CollegeOption } from '@/api/endpoints/edu'
import { academicYearOptions, currentAcademicYear } from '@/utils/academicYear'
import { formatDateTime, toCount } from '@/utils/format'
import { CATEGORY_OPTIONS, fromLocalInput, toLocalInput } from '@/views/activity/utils'

type TabKey = 'config' | 'review'

const toast = useToast()
const confirm = useConfirm()
const userStore = useUserStore()

const canManage = computed(() => userStore.hasPerm('award:item:manage'))
const isAdmin = computed(() => userStore.hasRole('admin'))
const colleges = ref<CollegeOption[]>([])
const canLevel1 = computed(() => userStore.hasPerm('award:review:level1'))
const canLevel2 = computed(() => userStore.hasPerm('award:review:level2'))
const canReview = computed(() => canLevel1.value || canLevel2.value)
const tabs = computed(() => {
  const list: Array<{ key: TabKey; label: string }> = [
    { key: 'config', label: canManage.value ? '奖项配置' : '奖项列表' },
  ]
  if (canReview.value) list.push({ key: 'review', label: '报名审核' })
  return list
})
const tab = ref<TabKey>('config')

const yearOptions = academicYearOptions()
const keyword = ref('')
const year = ref<string>('')
const status = ref<number | null>(null)
const items = ref<AwardItemVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const error = ref<Error | null>(null)

const applications = ref<AwardApplicationVO[]>([])
const appTotal = ref(0)
const appPage = ref(1)
const appPageSize = ref(10)
const appLoading = ref(false)
const appError = ref<Error | null>(null)
const reviewItemId = ref<number | null>(null)
const reviewStatus = ref<number | null>(canLevel2.value && !canLevel1.value ? 1 : 0)
const approvedCount = ref<number | null>(null)

const reviewableItems = computed(() =>
  items.value.filter((item) => item.status === 2 || item.status === 1 || item.status === 3),
)

async function loadItems(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const result = await pageAwardItems({
      keyword: keyword.value.trim() || undefined,
      academicYear: year.value || undefined,
      status: status.value ?? undefined,
      pageNum: pageNum.value,
      pageSize: pageSize.value,
    })
    items.value = result.records ?? []
    total.value = toCount(result.total)
    if (reviewItemId.value === null && items.value.length) {
      const first = items.value.find((item) => item.status === 2)
      if (first) reviewItemId.value = first.id
    }
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('奖项加载失败')
  } finally {
    loading.value = false
  }
}

async function loadApplications(): Promise<void> {
  appLoading.value = true
  appError.value = null
  try {
    const result = await pageAwardApplications({
      itemId: reviewItemId.value ?? undefined,
      status: reviewStatus.value ?? undefined,
      keyword: keyword.value.trim() || undefined,
      pageNum: appPage.value,
      pageSize: appPageSize.value,
    })
    applications.value = result.records ?? []
    appTotal.value = toCount(result.total)
    if (reviewItemId.value) {
      approvedCount.value = await fetchApprovedCount(reviewItemId.value).catch(() => null)
    }
  } catch (caught) {
    appError.value = caught instanceof Error ? caught : new Error('报名列表加载失败')
  } finally {
    appLoading.value = false
  }
}

function changeTab(next: TabKey): void {
  if (tab.value === next) return
  tab.value = next
  if (next === 'review') {
    void loadItems().then(() => loadApplications())
  } else {
    void loadItems()
  }
}

function searchItems(): void {
  pageNum.value = 1
  void loadItems()
}

function resetItems(): void {
  keyword.value = ''
  year.value = ''
  status.value = null
  pageNum.value = 1
  void loadItems()
}

function selectReviewItem(): void {
  appPage.value = 1
  void loadApplications()
}

function searchApplications(): void {
  appPage.value = 1
  void loadApplications()
}

// ---------------------------------------------------------------------------
// 奖项表单
// ---------------------------------------------------------------------------
const itemDialog = ref<HTMLDialogElement | null>(null)
const editing = ref<AwardItemVO | null>(null)
const formError = ref('')
const saving = ref(false)
const form = reactive({
  itemName: '',
  itemType: 1,
  academicYear: currentAcademicYear(),
  quota: '0',
  amount: '',
  applyStart: '',
  applyEnd: '',
  minPu: '',
  requireActivityCategory: '',
  requireActivityCount: '',
  requireOrgRole: '',
  requireAssessRankType: '',
  requireAssessRank: '',
  requireDifficultyLevel: '',
  requireNoDiscipline: false,
  remark: '',
  collegeId: null as number | null,
})

function defaultWindow(): { start: string; end: string } {
  const now = new Date()
  const end = new Date(now.getTime() + 7 * 24 * 3600 * 1000)
  const fmt = (date: Date) =>
    `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}T${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
  return { start: fmt(now), end: fmt(end) }
}

function openCreate(): void {
  editing.value = null
  const window = defaultWindow()
  form.itemName = ''
  form.itemType = 1
  form.academicYear = currentAcademicYear()
  form.quota = '0'
  form.amount = ''
  form.applyStart = window.start
  form.applyEnd = window.end
  form.minPu = ''
  form.requireActivityCategory = ''
  form.requireActivityCount = ''
  form.requireOrgRole = ''
  form.requireAssessRankType = ''
  form.requireAssessRank = ''
  form.requireDifficultyLevel = ''
  form.requireNoDiscipline = false
  form.remark = ''
  form.collegeId = null
  formError.value = ''
  itemDialog.value?.showModal()
}

function openEdit(item: AwardItemVO): void {
  editing.value = item
  form.itemName = item.itemName
  form.itemType = item.itemType
  form.academicYear = item.academicYear
  form.quota = String(item.quota ?? 0)
  form.amount = item.amount === null || item.amount === undefined ? '' : String(item.amount)
  form.applyStart = toLocalInput(item.applyStart)
  form.applyEnd = toLocalInput(item.applyEnd)
  form.minPu = item.minPu === null || item.minPu === undefined ? '' : String(item.minPu)
  form.requireActivityCategory = item.requireActivityCategory === null ? '' : String(item.requireActivityCategory)
  form.requireActivityCount = item.requireActivityCount === null ? '' : String(item.requireActivityCount)
  form.requireOrgRole = item.requireOrgRole === null ? '' : String(item.requireOrgRole)
  form.requireAssessRankType = item.requireAssessRankType === null ? '' : String(item.requireAssessRankType)
  form.requireAssessRank = item.requireAssessRank === null ? '' : String(item.requireAssessRank)
  form.requireDifficultyLevel = item.requireDifficultyLevel ?? ''
  form.requireNoDiscipline = item.requireNoDiscipline === 1
  form.remark = item.remark ?? ''
  form.collegeId = item.collegeId
  formError.value = ''
  itemDialog.value?.showModal()
}

function closeItemDialog(): void {
  itemDialog.value?.close()
}

function toNumberOrNull(value: string): number | null {
  if (!value.trim()) return null
  const number = Number(value)
  return Number.isFinite(number) ? number : null
}

async function submitItem(): Promise<void> {
  formError.value = ''
  if (!form.itemName.trim()) {
    formError.value = '请填写奖项名称'
    return
  }
  if (!form.applyStart || !form.applyEnd || form.applyEnd <= form.applyStart) {
    formError.value = '申报截止时间必须晚于开始时间'
    return
  }
  if (isAdmin.value && !editing.value && form.collegeId === null) {
    formError.value = '管理员创建奖项必须选择主办学院'
    return
  }
  const payload: AwardItemForm = {
    itemName: form.itemName.trim(),
    itemType: form.itemType,
    academicYear: form.academicYear,
    quota: toNumberOrNull(form.quota) ?? 0,
    amount: toNumberOrNull(form.amount),
    applyStart: fromLocalInput(form.applyStart),
    applyEnd: fromLocalInput(form.applyEnd),
    minPu: toNumberOrNull(form.minPu),
    requireActivityCategory: toNumberOrNull(form.requireActivityCategory),
    requireActivityCount: toNumberOrNull(form.requireActivityCount),
    requireOrgRole: toNumberOrNull(form.requireOrgRole),
    requireAssessRankType: toNumberOrNull(form.requireAssessRankType),
    requireAssessRank: toNumberOrNull(form.requireAssessRank),
    requireDifficultyLevel: form.requireDifficultyLevel.trim() || null,
    requireNoDiscipline: form.requireNoDiscipline ? 1 : 0,
    remark: form.remark.trim() || null,
  }
  if (isAdmin.value && !editing.value) {
    payload.collegeId = form.collegeId
  }
  if (payload.requireAssessRankType && !payload.requireAssessRank) {
    formError.value = '填写综测排名口径时必须填写名次上限'
    return
  }
  saving.value = true
  try {
    if (editing.value) {
      await updateAwardItem(editing.value.id, payload)
      toast.success('奖项已保存')
    } else {
      await createAwardItem(payload)
      toast.success('奖项已创建（草稿）')
    }
    closeItemDialog()
    void loadItems()
  } catch (caught) {
    formError.value = caught instanceof Error ? caught.message : '保存失败'
  } finally {
    saving.value = false
  }
}

async function act(item: AwardItemVO, action: 'publish' | 'start' | 'finish' | 'cancel' | 'delete'): Promise<void> {
  const labels: Record<string, string> = {
    publish: '发布奖项',
    start: '开始审核',
    finish: '结束奖项',
    cancel: '取消奖项',
    delete: '删除奖项',
  }
  const ok = await confirm.ask({
    title: labels[action],
    message: `确定对「${item.itemName}」执行${labels[action]}吗？`,
    confirmText: labels[action],
    tone: action === 'delete' || action === 'cancel' ? 'danger' : 'default',
  })
  if (!ok) return
  try {
    if (action === 'publish') await publishAwardItem(item.id)
    if (action === 'start') await startAwardReview(item.id)
    if (action === 'finish') await finishAwardItem(item.id)
    if (action === 'cancel') await cancelAwardItem(item.id)
    if (action === 'delete') await deleteAwardItem(item.id)
    toast.success(`${labels[action]}成功`)
    void loadItems()
  } catch {
    // 全局拦截器已提示
  }
}

// ---------------------------------------------------------------------------
// 审核
// ---------------------------------------------------------------------------
const reviewDialog = ref<HTMLDialogElement | null>(null)
const reviewTarget = ref<AwardApplicationVO | null>(null)
const reviewResult = ref(1)
const reviewOpinion = ref('')
const reviewError = ref('')

function canReviewRow(row: AwardApplicationVO): boolean {
  return (row.status === 0 && canLevel1.value) || (row.status === 1 && canLevel2.value)
}

function openReview(row: AwardApplicationVO, result: number): void {
  reviewTarget.value = row
  reviewResult.value = result
  reviewOpinion.value = ''
  reviewError.value = ''
  reviewDialog.value?.showModal()
}

async function submitReview(): Promise<void> {
  if (!reviewTarget.value) return
  if (reviewResult.value === 0 && !reviewOpinion.value.trim()) {
    reviewError.value = '驳回时必须填写审核意见'
    return
  }
  try {
    await reviewAward({
      applicationId: reviewTarget.value.id,
      result: reviewResult.value,
      opinion: reviewOpinion.value.trim() || null,
    })
    toast.success('审核已提交')
    reviewDialog.value?.close()
    void loadApplications()
    void loadItems()
  } catch (caught) {
    reviewError.value = caught instanceof Error ? caught.message : '审核失败'
  }
}

function statusTone(status: number): string {
  if (status === 2) return 'is-done'
  if (status === 3 || status === 4) return 'is-reject'
  return 'is-pending'
}

onMounted(() => {
  if (isAdmin.value) {
    void fetchCollegeOptions().then((list) => {
      colleges.value = list
    }).catch(() => {})
  }
  void loadItems().then(() => {
    if (tab.value === 'review') void loadApplications()
  })
})
</script>

<template>
  <div class="crud-page">
    <AppPageHeader
      title="评奖评优"
      description="院级奖项：发布配置 → 学生报名 → 辅导员一审 → 二级审核；入口在综合素质测评页头。"
    >
      <template #actions>
        <AppButton v-if="canManage && tab === 'config'" variant="primary" @click="openCreate">
          新建奖项
        </AppButton>
      </template>
    </AppPageHeader>

    <nav v-if="tabs.length > 1" class="award-tabs" aria-label="评奖评优视图">
      <button
        v-for="item in tabs"
        :key="item.key"
        type="button"
        class="award-tabs__btn"
        :class="{ 'is-active': tab === item.key }"
        :aria-current="tab === item.key ? 'page' : undefined"
        @click="changeTab(item.key)"
      >
        {{ item.label }}
      </button>
    </nav>

    <!-- 奖项配置 -->
    <template v-if="tab === 'config'">
      <AppCard class="section" divided>
        <form class="crud-toolbar" role="search" @submit.prevent="searchItems">
          <AppInput v-model="keyword" class="crud-toolbar__field" label="搜索" type="search"
            placeholder="奖项名称" />
          <label class="crud-field crud-toolbar__field">
            <span>学年</span>
            <select v-model="year" @change="searchItems">
              <option value="">全部学年</option>
              <option v-for="item in yearOptions" :key="item" :value="item">{{ item }}</option>
            </select>
          </label>
          <label class="crud-field crud-toolbar__field">
            <span>状态</span>
            <select v-model.number="status" @change="searchItems">
              <option :value="null">全部状态</option>
              <option :value="0">草稿</option>
              <option :value="1">申报中</option>
              <option :value="2">审核中</option>
              <option :value="3">已结束</option>
              <option :value="9">已取消</option>
            </select>
          </label>
          <div class="crud-toolbar__actions">
            <AppButton type="submit">查询</AppButton>
            <AppButton variant="ghost" @click="resetItems">重置</AppButton>
          </div>
        </form>

        <AppSkeleton v-if="loading && !items.length" :lines="6" height="3rem" />
        <AppErrorState v-else-if="error" :error="error" title="奖项加载失败" @retry="loadItems" />
        <AppEmptyState
          v-else-if="!items.length"
          compact
          icon="assess"
          title="暂无奖项"
          description="点击右上角「新建奖项」创建草稿，配置资格线后发布。"
        />
        <div v-else class="crud-table-wrap">
          <table class="crud-table">
            <thead>
              <tr>
                <th>奖项</th>
                <th>学年</th>
                <th>名额</th>
                <th>申报窗口</th>
                <th>资格线</th>
                <th>状态</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in items" :key="item.id">
                <td>
                  <strong>{{ item.itemName }}</strong>
                  <small>{{ item.itemTypeText || '—' }}</small>
                </td>
                <td>{{ item.academicYear }}</td>
                <td>{{ item.quota === 0 ? '不限' : item.quota }}</td>
                <td>
                  {{ formatDateTime(item.applyStart) }}
                  <small>截止 {{ formatDateTime(item.applyEnd) }}</small>
                </td>
                <td class="award-criteria">
                  <span v-if="item.minPu !== null">PU≥{{ item.minPu }}</span>
                  <span v-if="item.requireActivityCount !== null">
                    活动≥{{ item.requireActivityCount }}次
                    <template v-if="item.requireActivityCategoryText">（{{ item.requireActivityCategoryText }}）</template>
                  </span>
                  <span v-if="item.requireOrgRole !== null">职务≥{{ item.requireOrgRoleText }}</span>
                  <span v-if="item.requireAssessRank !== null">
                    {{ item.requireAssessRankType === 1 ? '班排' : '院排' }}≤{{ item.requireAssessRank }}</span>
                  <span v-if="item.requireDifficultyLevel">困难{{ item.requireDifficultyLevel }}</span>
                  <span v-if="item.requireNoDiscipline === 1">无未解除处分</span>
                  <span v-if="!item.minPu && !item.requireActivityCount && !item.requireOrgRole && !item.requireAssessRank && !item.requireDifficultyLevel && !item.requireNoDiscipline">不限</span>
                </td>
                <td>
                  <span class="award-status" :class="`is-${item.status}`">{{ item.statusText }}</span>
                </td>
                <td>
                  <div class="crud-row-actions">
                    <AppButton v-if="canManage && item.status === 0" size="s" @click="openEdit(item)">编辑</AppButton>
                    <AppButton v-if="canManage && item.status === 0" size="s" variant="primary"
                      @click="act(item, 'publish')">发布</AppButton>
                    <AppButton v-if="canManage && item.status === 1" size="s" variant="primary"
                      @click="act(item, 'start')">开始审核</AppButton>
                    <AppButton v-if="canManage && item.status === 2" size="s" variant="primary"
                      @click="act(item, 'finish')">结束</AppButton>
                    <AppButton v-if="canManage && item.status === 0" size="s" variant="danger"
                      @click="act(item, 'delete')">删除</AppButton>
                    <AppButton v-if="canManage && item.status !== 3 && item.status !== 9" size="s" variant="ghost"
                      @click="act(item, 'cancel')">取消</AppButton>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <AppPagination
          v-if="total"
          :page-num="pageNum"
          :page-size="pageSize"
          :total="total"
          :disabled="loading"
          @update:page-num="(next: number) => { pageNum = next; loadItems() }"
          @update:page-size="(next: number) => { pageSize = next; pageNum = 1; loadItems() }"
        />
      </AppCard>
    </template>

    <!-- 报名审核 -->
    <template v-else>
      <AppCard class="section" divided>
        <form class="crud-toolbar" role="search" @submit.prevent="searchApplications">
          <label class="crud-field crud-toolbar__field">
            <span>奖项</span>
            <select v-model.number="reviewItemId" @change="selectReviewItem">
              <option :value="null">全部奖项</option>
              <option v-for="item in reviewableItems" :key="item.id" :value="item.id">
                {{ item.itemName }}（{{ item.academicYear }}）
              </option>
            </select>
          </label>
          <label class="crud-field crud-toolbar__field">
            <span>状态</span>
            <select v-model.number="reviewStatus" @change="searchApplications">
              <option :value="null">全部状态</option>
              <option :value="0">待一审</option>
              <option :value="1">待二审</option>
              <option :value="2">已通过</option>
              <option :value="3">一审驳回</option>
              <option :value="4">二审驳回</option>
            </select>
          </label>
          <AppInput v-model="keyword" class="crud-toolbar__field" label="搜索" type="search"
            placeholder="姓名 / 学号" />
          <div class="crud-toolbar__actions">
            <AppButton type="submit">查询</AppButton>
            <span v-if="approvedCount !== null" class="award-quota">
              已通过 {{ approvedCount }} / 名额
              {{ items.find((item) => item.id === reviewItemId)?.quota === 0 ? '不限' : items.find((item) => item.id === reviewItemId)?.quota }}
            </span>
          </div>
        </form>

        <AppSkeleton v-if="appLoading && !applications.length" :lines="6" height="3rem" />
        <AppErrorState v-else-if="appError" :error="appError" title="报名列表加载失败" @retry="loadApplications" />
        <AppEmptyState
          v-else-if="!applications.length"
          compact
          icon="assess"
          title="暂无报名"
          description="当前筛选下没有报名记录；学生报名后出现在这里。"
        />
        <div v-else class="crud-table-wrap">
          <table class="crud-table">
            <thead>
              <tr>
                <th>学生</th>
                <th>奖项</th>
                <th>PU</th>
                <th>活动</th>
                <th>任职</th>
                <th>综测</th>
                <th>处分</th>
                <th>状态</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in applications" :key="row.id">
                <td>
                  <strong>{{ row.studentName || '—' }}</strong>
                  <small>{{ row.studentNo || '—' }} · {{ row.className || '—' }}</small>
                </td>
                <td>{{ row.itemName }}</td>
                <td>{{ Number(row.puSnapshot ?? 0).toFixed(1) }}</td>
                <td>{{ row.activityCountSnapshot }} 次</td>
                <td>{{ row.orgRoleText || '—' }}</td>
                <td>
                  班 {{ row.assessClassRankSnapshot ?? '—' }} / 院 {{ row.assessCollegeRankSnapshot ?? '—' }}
                </td>
                <td>
                  <span v-if="row.disciplineSnapshot === 1" class="award-warn" title="存在未解除处分">⚠</span>
                  <span v-else>—</span>
                </td>
                <td>
                  <span class="award-status" :class="statusTone(row.status)">{{ row.statusText }}</span>
                </td>
                <td>
                  <div class="crud-row-actions">
                    <AppButton v-if="canReviewRow(row)" size="s" variant="primary"
                      @click="openReview(row, 1)">通过</AppButton>
                    <AppButton v-if="canReviewRow(row)" size="s" variant="danger"
                      @click="openReview(row, 0)">驳回</AppButton>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <AppPagination
          v-if="appTotal"
          :page-num="appPage"
          :page-size="appPageSize"
          :total="appTotal"
          :disabled="appLoading"
          @update:page-num="(next: number) => { appPage = next; loadApplications() }"
          @update:page-size="(next: number) => { appPageSize = next; appPage = 1; loadApplications() }"
        />
      </AppCard>
    </template>

    <!-- 奖项表单 -->
    <dialog ref="itemDialog" class="crud-dialog" aria-labelledby="award-form-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitItem">
        <header class="crud-dialog__header">
          <div>
            <h2 id="award-form-title" class="crud-dialog__title">{{ editing ? '编辑奖项' : '新建奖项' }}</h2>
            <p class="crud-dialog__desc">资格线留空表示不限；处分提醒恒定显示，勾选硬门槛才会阻断报名。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeItemDialog">×</button>
        </header>

        <div class="crud-form">
          <AppInput v-model="form.itemName" label="奖项名称" required :maxlength="100" />
          <div class="award-form-grid">
            <label v-if="isAdmin && !editing" class="crud-field">
              <span>主办学院 <b aria-hidden="true">*</b></span>
              <select v-model.number="form.collegeId">
                <option :value="null">请选择学院</option>
                <option v-for="item in colleges" :key="item.id" :value="item.id">
                  {{ item.collegeName }}
                </option>
              </select>
            </label>
            <label class="crud-field">
              <span>奖项类型</span>
              <select v-model.number="form.itemType">
                <option :value="1">奖学金</option>
                <option :value="2">荣誉称号</option>
                <option :value="3">其他</option>
              </select>
            </label>
            <label class="crud-field">
              <span>所属学年</span>
              <select v-model="form.academicYear">
                <option v-for="item in yearOptions" :key="item" :value="item">{{ item }}</option>
              </select>
            </label>
            <AppInput v-model="form.quota" label="名额" inputmode="numeric" hint="0 = 不限" />
            <AppInput v-model="form.amount" label="金额" inputmode="decimal" hint="荣誉称号可留空" />
          </div>
          <div class="award-form-grid">
            <label class="crud-field">
              <span>申报开始</span>
              <input v-model="form.applyStart" type="datetime-local" required>
            </label>
            <label class="crud-field">
              <span>申报截止</span>
              <input v-model="form.applyEnd" type="datetime-local" required>
            </label>
          </div>

          <h3 class="award-form-title">资格线</h3>
          <div class="award-form-grid">
            <AppInput v-model="form.minPu" label="最低 PU" inputmode="decimal" hint="留空 = 不限" />
            <label class="crud-field">
              <span>活动类别</span>
              <select v-model="form.requireActivityCategory">
                <option value="">不限</option>
                <option v-for="item in CATEGORY_OPTIONS" :key="item.value" :value="String(item.value)">
                  {{ item.label }}
                </option>
              </select>
            </label>
            <AppInput v-model="form.requireActivityCount" label="活动次数下限" inputmode="numeric"
              hint="签到/签退口径；留空 = 不限" />
            <label class="crud-field">
              <span>组织职务要求</span>
              <select v-model="form.requireOrgRole">
                <option value="">不限</option>
                <option value="1">负责人</option>
                <option value="2">副职</option>
                <option value="3">团委副书记</option>
                <option value="4">干事</option>
                <option value="5">成员</option>
              </select>
            </label>
            <label class="crud-field">
              <span>综测排名口径</span>
              <select v-model="form.requireAssessRankType">
                <option value="">不限</option>
                <option value="1">班排</option>
                <option value="2">院排</option>
              </select>
            </label>
            <AppInput v-model="form.requireAssessRank" label="名次上限" inputmode="numeric" hint="如 10" />
            <AppInput v-model="form.requireDifficultyLevel" label="困难认定等级" :maxlength="10"
              hint="如 A/B/C；留空 = 不限" />
            <label class="crud-check">
              <input v-model="form.requireNoDiscipline" type="checkbox">
              <span>将“无未解除处分”设为硬门槛</span>
            </label>
          </div>
          <AppInput v-model="form.remark" label="备注" :maxlength="255" />
          <p v-if="formError" class="crud-form-error" role="alert">{{ formError }}</p>
        </div>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeItemDialog">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="saving">保存草稿</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 审核 -->
    <dialog ref="reviewDialog" class="crud-dialog" aria-labelledby="award-review-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitReview">
        <header class="crud-dialog__header">
          <div>
            <h2 id="award-review-title" class="crud-dialog__title">
              {{ reviewResult === 1 ? '通过报名' : '驳回报名' }}
            </h2>
            <p class="crud-dialog__desc">
              {{ reviewTarget?.studentName }} · {{ reviewTarget?.itemName }}；当前状态
              {{ reviewTarget?.statusText }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="reviewDialog?.close()">×</button>
        </header>
        <div class="crud-form">
          <label class="crud-field">
            <span>审核意见{{ reviewResult === 0 ? '（驳回必填）' : '' }}</span>
            <textarea v-model="reviewOpinion" rows="4" maxlength="500" />
          </label>
          <p v-if="reviewError" class="crud-form-error" role="alert">{{ reviewError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="reviewDialog?.close()">取消</AppButton>
          <AppButton type="submit" :variant="reviewResult === 1 ? 'primary' : 'danger'">
            确认{{ reviewResult === 1 ? '通过' : '驳回' }}
          </AppButton>
        </footer>
      </form>
    </dialog>
  </div>
</template>

<style scoped>
.section {
  margin-top: var(--space-4);
}

.award-tabs {
  display: flex;
  gap: var(--space-2);
  flex-wrap: wrap;
  margin-bottom: var(--space-4);
}

.award-tabs__btn {
  min-height: 2.25rem;
  padding: 0 var(--space-4);
  color: var(--color-text-secondary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-pill);
}

.award-tabs__btn.is-active {
  color: var(--color-brand);
  background: var(--color-bg-selected);
  border-color: var(--color-brand);
}

.award-criteria {
  max-width: 20rem;
}

.award-criteria span {
  display: inline-block;
  margin: 0 var(--space-2) var(--space-1) 0;
  padding: 1px var(--space-2);
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-pill);
  font-size: var(--font-size-xs);
}

.award-status {
  display: inline-block;
  padding: 2px var(--space-2);
  border-radius: var(--radius-pill);
  font-size: var(--font-size-xs);
}

.award-status.is-0,
.award-status.is-pending {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.award-status.is-1,
.award-status.is-done {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.award-status.is-reject {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.award-warn {
  color: var(--color-warning-text);
}

.award-quota {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.award-form-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
  gap: var(--space-3);
}

.award-form-title {
  margin: var(--space-2) 0 0;
  font-size: var(--font-size-m);
}

textarea {
  min-height: 6rem;
  padding: var(--space-2) var(--space-3);
  color: inherit;
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
  resize: vertical;
}
</style>
