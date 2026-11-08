<script setup lang="ts">
/**
 * 活动管理（M11）。
 *
 * 管理端负责"建活动 → 发布 → 看名单 → 现场签到 → 确认发放 PU"；
 * 学生端「我的活动」是另一个页面，不在本页伪造。
 *
 * 数据范围由后端按学院/组织推导：非 admin 只看本院，club_leader 只能改自己负责组织的活动。
 * 因此本页的按钮显隐只是体验层，真正的越权拦截在 Service。
 */
import { computed, onMounted, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import CampusHeader from '@/components/campus/CampusHeader.vue'
import '@/styles/campus.css'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  cancelActivity,
  deleteActivity,
  pageActivities,
  publishActivity,
  type ActivityVO,
} from '@/api/endpoints/activity'
import { fetchCollegeOptions, type CollegeOption } from '@/api/endpoints/edu'
import { fetchMyOrgs, type MyOrgVO } from '@/api/endpoints/org'
import { BizError } from '@/api/http'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { academicYearOptions } from '@/utils/academicYear'
import { formatDateTime, toCount } from '@/utils/format'
import ActivityDetailDialog from './ActivityDetailDialog.vue'
import ActivityFormDialog from './ActivityFormDialog.vue'
import {
  canCancel,
  canDelete,
  canEdit,
  canPublish,
  capacityText,
  CATEGORY_OPTIONS,
  STATUS_OPTIONS,
  statusTone,
} from './utils'

const toast = useToast()
const confirm = useConfirm()
const userStore = useUserStore()

const canManage = computed(() => userStore.hasPerm('activity:manage'))
const canViewSignups = computed(() => userStore.hasPerm('activity:signup:list'))
const isAdmin = computed(() => userStore.hasRole('admin'))
const isClubLeader = computed(() => userStore.hasRole('club_leader'))

// ---------------------------------------------------------------------------
// 列表
// ---------------------------------------------------------------------------

const rows = ref<ActivityVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const appliedKeyword = ref('')
const category = ref<number | null>(null)
const status = ref<number | null>(null)
const academicYear = ref<string | null>(null)
const yearOptions = academicYearOptions()
const loading = ref(false)
const error = ref<Error | null>(null)
const busyId = ref<number | null>(null)

/** 请求序号：快速切换筛选时只认最后一次响应，避免旧响应覆盖新列表。 */
let loadSeq = 0

async function load(): Promise<void> {
  const seq = ++loadSeq
  loading.value = true
  error.value = null
  try {
    const result = await pageActivities({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: appliedKeyword.value || undefined,
      category: category.value ?? undefined,
      status: status.value ?? undefined,
      academicYear: academicYear.value ?? undefined,
    })
    if (seq !== loadSeq) return
    rows.value = result.records ?? []
    total.value = toCount(result.total)
    // 当前页被删空时回退一页（仍为空则交给 onMounted 的初始加载）
    if (!rows.value.length && total.value > 0 && pageNum.value > 1) {
      pageNum.value -= 1
      void load()
    }
  } catch (caught) {
    if (seq !== loadSeq) return
    error.value = caught instanceof Error ? caught : new Error('活动列表加载失败')
  } finally {
    if (seq === loadSeq) loading.value = false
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
  category.value = null
  status.value = null
  academicYear.value = null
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

// ---------------------------------------------------------------------------
// 下拉选项
// ---------------------------------------------------------------------------

const collegeOptions = ref<CollegeOption[]>([])
const orgOptions = ref<MyOrgVO[]>([])

async function loadOptions(): Promise<void> {
  if (isAdmin.value) {
    try {
      collegeOptions.value = await fetchCollegeOptions()
    } catch {
      collegeOptions.value = []
    }
  }
  if (isClubLeader.value) {
    try {
      // 只有正职/副职/团委副书记能发活动（与后端 isMyManagedUnit 同口径）
      orgOptions.value = (await fetchMyOrgs()).filter(
        (org) => org.myRole === 1 || org.myRole === 2 || org.myRole === 3,
      )
    } catch {
      orgOptions.value = []
    }
  }
}

// ---------------------------------------------------------------------------
// 新增 / 编辑
// ---------------------------------------------------------------------------

const formOpen = ref(false)
const editing = ref<ActivityVO | null>(null)

function openCreate(): void {
  editing.value = null
  formOpen.value = true
}

function openEdit(activity: ActivityVO): void {
  editing.value = activity
  formOpen.value = true
}

function closeForm(): void {
  formOpen.value = false
}

async function onSaved(): Promise<void> {
  formOpen.value = false
  await load()
}

// ---------------------------------------------------------------------------
// 详情
// ---------------------------------------------------------------------------

const detailOpen = ref(false)
const selected = ref<ActivityVO | null>(null)

function openDetail(activity: ActivityVO): void {
  selected.value = activity
  detailOpen.value = true
}

function closeDetail(): void {
  detailOpen.value = false
}

function onDetailEdit(activity: ActivityVO): void {
  detailOpen.value = false
  openEdit(activity)
}

async function onDetailChanged(): Promise<void> {
  await load()
}

// ---------------------------------------------------------------------------
// 行内状态动作
// ---------------------------------------------------------------------------

/** 业务错误已由请求层弹 Toast；网络/未知错误在这里补一条，避免"点了没反应"。 */
function describeWriteError(caught: unknown): void {
  if (!(caught instanceof BizError)) {
    toast.error(caught instanceof Error ? caught.message : '操作失败，请稍后重试')
  }
}

async function doPublish(row: ActivityVO): Promise<void> {
  if (busyId.value !== null) return
  const ok = await confirm.ask({
    title: '发布活动',
    message: `发布「${row.title}」后，本院学生即可在报名截止前报名。确定发布吗？`,
    confirmText: '发布',
  })
  if (!ok) return
  busyId.value = row.id
  try {
    await publishActivity(row.id)
    toast.success('活动已发布')
    await load()
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    busyId.value = null
  }
}

async function doCancel(row: ActivityVO): Promise<void> {
  if (busyId.value !== null) return
  const ok = await confirm.ask({
    title: '取消活动',
    message: `取消「${row.title}」后不可恢复，并会通知已报名学生。确定取消吗？`,
    confirmText: '取消活动',
    tone: 'danger',
  })
  if (!ok) return
  busyId.value = row.id
  try {
    await cancelActivity(row.id)
    toast.success('活动已取消')
    await load()
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    busyId.value = null
  }
}

async function doDelete(row: ActivityVO): Promise<void> {
  if (busyId.value !== null) return
  const ok = await confirm.ask({
    title: '删除活动',
    message: `确定删除${row.status === 5 ? '已取消活动' : '草稿'}「${row.title}」吗？删除后进入回收站，可恢复。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  busyId.value = row.id
  try {
    await deleteActivity(row.id)
    toast.success('活动已删除')
    await load()
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    busyId.value = null
  }
}

onMounted(() => {
  void loadOptions()
  void load()
})
</script>

<template>
  <div class="crud-page activity-page campus-page">
    <CampusHeader current="activity" :count="total" :loading="loading"
      title="活动管理"
      description="创建、发布活动并管理报名、签到与 PU 发放。非管理员只能查看本院已发布的活动。"
    >
      <template #actions>
        <AppRefreshButton label="刷新活动列表" :loading="loading" @click="load" />
        <AppButton v-if="canManage" variant="primary" icon="plus" @click="openCreate">新增活动</AppButton>
      </template>
    </CampusHeader>
    <aside class="campus-guidance"><strong>参与与积分</strong><span>发布活动后按当前规则处理报名、签到与 PU 发放；已到账、待发放与已撤销流水分别展示，不混算。</span></aside>

    <AppCard divided>
      <template #title>活动列表</template>
      <template #description>{{ loading ? '正在加载…' : `共 ${total} 个活动` }}</template>

      <form class="crud-toolbar" role="search" @submit.prevent="search">
        <AppInput v-model="keyword" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="活动标题" />
        <label class="crud-field crud-toolbar__field">
          <span>所属学年</span>
          <select v-model="academicYear" @change="search">
            <option :value="null">全部学年</option>
            <option v-for="year in yearOptions" :key="year" :value="year">{{ year }}</option>
          </select>
        </label>
        <label class="crud-field crud-toolbar__field">
          <span>活动类别</span>
          <select v-model.number="category" @change="search">
            <option :value="null">全部类别</option>
            <option v-for="item in CATEGORY_OPTIONS" :key="item.value" :value="item.value">
              {{ item.label }}
            </option>
          </select>
        </label>
        <label class="crud-field crud-toolbar__field">
          <span>活动状态</span>
          <select v-model.number="status" @change="search">
            <option :value="null">全部状态</option>
            <option v-for="item in STATUS_OPTIONS" :key="item.value" :value="item.value">
              {{ item.label }}
            </option>
          </select>
        </label>
        <div class="crud-toolbar__actions">
          <AppButton type="submit">查询</AppButton>
          <AppButton variant="ghost" @click="resetSearch">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="loading && !rows.length" :lines="6" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="活动列表加载失败" @retry="load" />
      <AppEmptyState
        v-else-if="!rows.length"
        compact
        icon="activity"
        title="暂无活动"
        :description="canManage ? '点击右上角「新增活动」创建草稿，发布后学生即可报名。' : '当前筛选下没有可查看的活动。'"
      />
      <div v-else class="crud-table-wrap">
        <table class="crud-table activity-table">
          <thead>
            <tr>
              <th scope="col">活动</th>
              <th scope="col">学年</th>
              <th scope="col">类别</th>
              <th scope="col">时间</th>
              <th scope="col">地点</th>
              <th scope="col">报名</th>
              <th scope="col">状态</th>
              <th scope="col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>
                <button type="button" class="activity-table__title" @click="openDetail(row)">
                  {{ row.title }}
                </button>
                <small>{{ row.publisherName || row.collegeName || '—' }}</small>
              </td>
              <td>{{ row.academicYear || '—' }}</td>
              <td>{{ row.categoryText }}</td>
              <td>
                {{ formatDateTime(row.startTime) }}
                <small>报名截止：{{ formatDateTime(row.signupDeadline) }}</small>
              </td>
              <td>{{ row.location || '—' }}</td>
              <td>{{ capacityText(row) }}</td>
              <td>
                <span class="activity-status" :class="`is-${statusTone(row.status)}`">{{ row.statusText }}</span>
              </td>
              <td>
                <div class="crud-row-actions">
                  <AppButton size="s" @click="openDetail(row)">详情</AppButton>
                  <AppButton v-if="canManage && canEdit(row)" size="s" @click="openEdit(row)">编辑</AppButton>
                  <AppButton
                    v-if="canManage && canPublish(row)"
                    size="s"
                    variant="primary"
                    :loading="busyId === row.id"
                    @click="doPublish(row)"
                  >
                    发布
                  </AppButton>
                  <AppButton
                    v-if="canManage && canCancel(row)"
                    size="s"
                    variant="danger"
                    :loading="busyId === row.id"
                    @click="doCancel(row)"
                  >
                    取消
                  </AppButton>
                  <AppButton
                    v-if="canManage && canDelete(row)"
                    size="s"
                    variant="danger"
                    :loading="busyId === row.id"
                    @click="doDelete(row)"
                  >
                    删除
                  </AppButton>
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
        @update:page-num="onPage"
        @update:page-size="onPageSize"
      />
    </AppCard>

    <ActivityFormDialog
      :open="formOpen"
      :activity="editing"
      :college-options="collegeOptions"
      :org-options="orgOptions"
      :is-admin="isAdmin"
      :requires-org="isClubLeader && !isAdmin"
      @close="closeForm"
      @saved="onSaved"
    />

    <ActivityDetailDialog
      :open="detailOpen"
      :activity="selected"
      :can-manage="canManage"
      :can-view-signups="canViewSignups"
      @close="closeDetail"
      @edit="onDetailEdit"
      @changed="onDetailChanged"
    />
  </div>
</template>

<style scoped>
.activity-page {
  max-width: 1320px;
}

.activity-table__title {
  display: block;
  max-width: 22rem;
  padding: 0;
  color: var(--color-brand);
  font-size: var(--font-size-m);
  font-weight: var(--font-weight-medium);
  text-align: left;
  overflow-wrap: anywhere;
}

.activity-table__title:hover {
  text-decoration: underline;
}

.activity-table__title:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
  border-radius: var(--radius-xs);
}

.activity-status {
  display: inline-block;
  padding: 1px var(--space-2);
  font-size: var(--font-size-xs);
  border-radius: var(--radius-pill);
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
  white-space: nowrap;
}

.activity-status.is-brand {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.activity-status.is-info {
  color: var(--color-info-text);
  background: var(--color-info-weak);
}

.activity-status.is-danger {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}
</style>
