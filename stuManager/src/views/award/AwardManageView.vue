<script setup lang="ts">
/**
 * 评奖评优（教师端 /award）。
 *
 * 入口在侧边栏「评奖评优」。
 * Tab 按权限显隐：奖项配置（award:item:manage）、报名审核（level1/level2 任一）。
 * 审核层级由后端按申请当前状态推导：0 待一审（辅导员）、1 待二审（权限点可配置）。
 */
import { requestAiApplicationCheck } from '@/composables/useAiAssistant'
import { computed, onMounted, reactive, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import AchievementHeader from '@/components/achievement/AchievementHeader.vue'
import '@/styles/achievement.css'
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
import { fetchScorePage, type AssessScore } from '@/api/endpoints/assess'
import { academicYearOptions, currentAcademicYear } from '@/utils/academicYear'
import { formatDateTime, toCount, toNullableNumber } from '@/utils/format'
import { fromLocalInput, toLocalInput } from '@/utils/dateTimeInput'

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
  form.remark = item.remark ?? ''
  form.collegeId = item.collegeId
  formError.value = ''
  itemDialog.value?.showModal()
}

function closeItemDialog(): void {
  itemDialog.value?.close()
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
    quota: toNullableNumber(form.quota) ?? 0,
    amount: toNullableNumber(form.amount),
    applyStart: fromLocalInput(form.applyStart),
    applyEnd: fromLocalInput(form.applyEnd),
    remark: form.remark.trim() || null,
  }
  if (isAdmin.value && !editing.value) {
    payload.collegeId = form.collegeId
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

// ---------------------------------------------------------------------------
// 查看综测（评奖不绑定综测，仅供老师人工评定时参考）
// ---------------------------------------------------------------------------
const scoreDialog = ref<HTMLDialogElement | null>(null)
const scoreTarget = ref<AwardApplicationVO | null>(null)
const scoreData = ref<AssessScore | null>(null)
const scoreLoading = ref(false)
const scoreError = ref('')

async function openScore(row: AwardApplicationVO): Promise<void> {
  scoreTarget.value = row
  scoreData.value = null
  scoreError.value = ''
  scoreLoading.value = true
  scoreDialog.value?.showModal()
  try {
    const result = await fetchScorePage({
      keyword: row.studentNo ?? row.studentName ?? undefined,
      academicYear: row.academicYear,
      pageSize: 20,
    })
    scoreData.value = result.records.find((record) =>
      (row.studentNo && record.studentNo === row.studentNo)
      || (!row.studentNo && record.studentName === row.studentName),
    ) ?? null
    if (!scoreData.value) scoreError.value = '未查询到该生本学年综测成绩'
  } catch (caught) {
    scoreError.value = caught instanceof Error ? caught.message : '综测成绩加载失败'
  } finally {
    scoreLoading.value = false
  }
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
  <div class="crud-page achievement-page">
    <AchievementHeader current="award" title="评奖评优">
      <template #actions>
        <AppButton v-if="canManage && tab === 'config'" variant="primary" @click="openCreate">
          新建奖项
        </AppButton>
      </template>
    </AchievementHeader>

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
          description="点击右上角「新建奖项」创建草稿并发布。"
        />
        <div v-else class="crud-table-wrap">
          <table class="crud-table">
            <thead>
              <tr>
                <th>奖项</th>
                <th>学年</th>
                <th>名额</th>
                <th>金额</th>
                <th>申报窗口</th>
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
                <td>{{ item.amount ?? '—' }}</td>
                <td>
                  {{ formatDateTime(item.applyStart) }}
                  <small>截止 {{ formatDateTime(item.applyEnd) }}</small>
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
                <th>申请理由</th>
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
                <td class="award-reason">{{ row.applyReason || '—' }}</td>
                <td>
                  <span class="award-status" :class="statusTone(row.status)">{{ row.statusText }}</span>
                </td>
                <td>
                  <div class="crud-row-actions">
                    <AppButton size="s" variant="ghost" @click="openScore(row)">查看综测</AppButton>
                    <AppButton v-if="canReviewRow(row)" size="s" variant="ghost" @click="requestAiApplicationCheck('award', row.id)">AI辅助核查</AppButton>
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
            <p class="crud-dialog__desc">填写奖项信息与申报窗口；报名资格由审核老师人工判定。</p>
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

    <!-- 查看综测 -->
    <dialog ref="scoreDialog" class="crud-dialog" aria-labelledby="award-score-title">
      <div class="crud-dialog__body">
        <header class="crud-dialog__header">
          <div>
            <h2 id="award-score-title" class="crud-dialog__title">综测参考</h2>
            <p class="crud-dialog__desc">
              {{ scoreTarget?.studentName }} · {{ scoreTarget?.studentNo }}
              · {{ scoreTarget?.academicYear }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭"
            @click="scoreDialog?.close()">×</button>
        </header>

        <AppSkeleton v-if="scoreLoading" :lines="5" height="2rem" />
        <p v-else-if="scoreError" class="award-score-error" role="alert">{{ scoreError }}</p>
        <template v-else-if="scoreData">
          <div class="award-score-summary">
            <span>总分 <strong>{{ scoreData.totalScore.toFixed(2) }}</strong></span>
            <span>PU 合计 {{ scoreData.puTotal.toFixed(1) }}</span>
            <span>班排 {{ scoreData.classRank ?? '—' }}</span>
            <span>院排 {{ scoreData.collegeRank ?? '—' }}</span>
          </div>
          <ul class="award-score-dims">
            <li v-for="dim in scoreData.dimensions" :key="dim.dimensionCode">
              <strong>{{ dim.letter }} {{ dim.dimensionName }}</strong>
              <span>得分 {{ dim.score }} × {{ dim.weight }}% = {{ dim.weightedScore }}</span>
            </li>
          </ul>
          <p class="award-score-note">
            综测仅作人工评定参考，不参与报名资格校验，也不会自动影响审核结果。
          </p>
        </template>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="scoreDialog?.close()">关闭</AppButton>
        </footer>
      </div>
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

.award-reason {
  max-width: 18rem;
  white-space: pre-wrap;
  word-break: break-word;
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

.award-score-summary {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-3);
  padding: var(--space-3);
  margin-bottom: var(--space-3);
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
  font-size: var(--font-size-s);
}

.award-score-summary strong {
  color: var(--color-brand);
  font-size: var(--font-size-l);
}

.award-score-dims {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.award-score-dims li {
  display: flex;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-2) var(--space-3);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s);
  font-size: var(--font-size-s);
}

.award-score-note,
.award-score-error {
  margin: var(--space-3) 0 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.award-score-error {
  color: var(--color-danger-text);
}

.award-form-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
  gap: var(--space-3);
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
