<script setup lang="ts">
/**
 * 我的活动（学生端 / 学生管理员）。
 *
 * 两个视角：
 *   - 活动广场：本院已发布的活动，可直接报名；
 *   - 我的报名：只返回本人报名记录，可取消未开始的报名。
 *
 * 报名时若活动开放了 PU 档位，必须先选身份；身份与分值由后端返回，
 * 前端只负责展示和提交，不自行计算得分。
 */
import { computed, onMounted, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import CampusHeader from '@/components/campus/CampusHeader.vue'
import '@/styles/campus.css'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  cancelSignup,
  fetchActivityPuRoles,
  fetchMyPu,
  fetchMySignups,
  getActivity,
  pageActivities,
  signupActivity,
  type ActivityPuRoleVO,
  type ActivityVO,
  type PuMyVO,
} from '@/api/endpoints/activity'
import { BizError } from '@/api/http'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { currentAcademicYear } from '@/utils/academicYear'
import { formatDateTime, toCount, truncate } from '@/utils/format'
import {
  capacityText,
  CATEGORY_OPTIONS,
  formatPu,
  statusTone,
} from '@/views/activity/utils'

type TabKey = 'plaza' | 'mine' | 'pu'

const toast = useToast()
const confirm = useConfirm()

const tab = ref<TabKey>('plaza')
const rows = ref<ActivityVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(9)
const keyword = ref('')
const appliedKeyword = ref('')
const category = ref<number | null>(null)
const loading = ref(false)
const error = ref<Error | null>(null)
const busyId = ref<number | null>(null)
let loadSeq = 0

const pu = ref<PuMyVO | null>(null)
const puYear = ref<string>(currentAcademicYear())
const puLoading = ref(false)
const puError = ref<Error | null>(null)
let puLoadSeq = 0

async function loadPu(): Promise<void> {
  const seq = ++puLoadSeq
  puLoading.value = true
  puError.value = null
  try {
    const data = await fetchMyPu(puYear.value === 'all' ? 'all' : puYear.value)
    if (seq !== puLoadSeq) return
    pu.value = data
  } catch (caught) {
    if (seq !== puLoadSeq) return
    puError.value = caught instanceof Error ? caught : new Error('PU 明细加载失败')
  } finally {
    if (seq === puLoadSeq) puLoading.value = false
  }
}

function changePuYear(): void {
  void loadPu()
}

async function load(): Promise<void> {
  const seq = ++loadSeq
  loading.value = true
  error.value = null
  try {
    const query = {
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: appliedKeyword.value || undefined,
      category: category.value ?? undefined,
    }
    let records: ActivityVO[] = []
    let count = 0
    if (tab.value === 'plaza') {
      // 活动列表接口不回填"我的报名状态"（只有详情/我的报名接口才带），
      // 这里并行取一次我的报名，把状态合并进广场卡片，避免报名后仍显示"未报名"。
      const [page, mine] = await Promise.all([
        pageActivities(query),
        fetchMySignups({ pageNum: 1, pageSize: 100 }).catch(() => ({ total: 0, records: [] as ActivityVO[] })),
      ])
      const mineMap = new Map((mine.records ?? []).map((item) => [item.id, item]))
      records = (page.records ?? []).map((item) => ({
        ...item,
        mySignupStatus: mineMap.get(item.id)?.mySignupStatus ?? null,
      }))
      count = toCount(page.total)
    } else {
      const page = await fetchMySignups(query)
      records = page.records ?? []
      count = toCount(page.total)
    }
    if (seq !== loadSeq) return
    rows.value = records
    total.value = count
  } catch (caught) {
    if (seq !== loadSeq) return
    error.value = caught instanceof Error ? caught : new Error('活动加载失败')
  } finally {
    if (seq === loadSeq) loading.value = false
  }
}

function changeTab(next: TabKey): void {
  if (tab.value === next) return
  tab.value = next
  if (next === 'pu') {
    void loadPu()
    return
  }
  pageNum.value = 1
  rows.value = []
  void load()
}

/** 顶部「刷新」按当前页签刷新，避免在 PU 页签重复拉活动列表。 */
function refresh(): void {
  if (tab.value === 'pu') {
    void loadPu()
    return
  }
  void load()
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

/** ActivityVO 只有 mySignupStatus 编码，没有文案字段；这是唯一需要前端翻译的展示值。 */
function myStatusText(status: number | null | undefined): string {
  if (status === 1) return '已报名'
  if (status === 2) return '已取消'
  if (status === 3) return '已签到'
  if (status === 4) return '已签退'
  return '未报名'
}

/** 流水分值带符号展示：撤销冲正为负数。 */
function signedPu(value: number | string | null | undefined): string {
  const number = Number(value ?? 0)
  if (!Number.isFinite(number)) return String(value)
  return `${number > 0 ? '+' : ''}${formatPu(number)}`
}

function puStatusTone(status: number): 'pending' | 'issued' | 'revoked' {
  if (status === 1) return 'issued'
  if (status === 2) return 'revoked'
  return 'pending'
}

/** 可报名：已发布、未参加、且当前不在我的报名页签。 */
function canSignup(row: ActivityVO): boolean {
  return row.status === 1 && (row.mySignupStatus === null || row.mySignupStatus === undefined || row.mySignupStatus === 2)
}

/** 可取消：已报名/已签到，且活动还没开始（后端最终会再校验）。 */
function canCancelSignup(row: ActivityVO): boolean {
  return (row.mySignupStatus === 1 || row.mySignupStatus === 3) && (row.status === 1 || row.status === 2)
}

function describeWriteError(caught: unknown): void {
  if (!(caught instanceof BizError)) {
    toast.error(caught instanceof Error ? caught.message : '操作失败，请稍后重试')
  }
}

// ---------------------------------------------------------------------------
// 详情 / 报名
// ---------------------------------------------------------------------------

const detailOpen = ref(false)
const detailRef = ref<HTMLDialogElement | null>(null)
const detail = ref<ActivityVO | null>(null)
const detailLoading = ref(false)
const detailError = ref<Error | null>(null)
const puRoles = ref<ActivityPuRoleVO[]>([])
const selectedRoleId = ref<number | null>(null)
const signupBusy = ref(false)

async function openDetail(row: ActivityVO): Promise<void> {
  detailOpen.value = true
  detail.value = row
  detailError.value = null
  puRoles.value = []
  selectedRoleId.value = null
  if (!detailRef.value?.open) detailRef.value?.showModal()
  detailLoading.value = true
  try {
    const [fresh, roles] = await Promise.all([
      getActivity(row.id),
      fetchActivityPuRoles(row.id).catch(() => [] as ActivityPuRoleVO[]),
    ])
    detail.value = fresh
    puRoles.value = roles
    selectedRoleId.value = roles.length === 1 ? roles[0].puRoleId : null
  } catch (caught) {
    detailError.value = caught instanceof Error ? caught : new Error('活动详情加载失败')
  } finally {
    detailLoading.value = false
  }
}

function closeDetail(): void {
  detailRef.value?.close()
  detailOpen.value = false
}

function onDialogClose(): void {
  detailOpen.value = false
}

async function doSignup(row: ActivityVO): Promise<void> {
  if (busyId.value !== null) return
  if (row.status !== 1) {
    toast.warning('当前活动不在报名中')
    return
  }
  // 先取详情与档位：活动开放了档位就必须让用户选身份
  let roles: ActivityPuRoleVO[] = []
  try {
    roles = await fetchActivityPuRoles(row.id)
  } catch {
    roles = []
  }
  if (roles.length > 0) {
    await openDetail(row)
    toast.info('该活动需要选择参加身份，请选择后报名')
    return
  }
  const ok = await confirm.ask({
    title: '活动报名',
    message: `确定报名「${row.title}」吗？报名后请按时参加。`,
    confirmText: '报名',
  })
  if (!ok) return
  busyId.value = row.id
  try {
    await signupActivity(row.id, null)
    toast.success('报名成功')
    await load()
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    busyId.value = null
  }
}

async function signupInDetail(): Promise<void> {
  if (!detail.value || signupBusy.value) return
  if (puRoles.value.length > 0 && selectedRoleId.value === null) {
    toast.warning('请选择参加身份')
    return
  }
  signupBusy.value = true
  try {
    await signupActivity(detail.value.id, selectedRoleId.value)
    toast.success('报名成功')
    closeDetail()
    await load()
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    signupBusy.value = false
  }
}

async function doCancelSignup(row: ActivityVO): Promise<void> {
  if (busyId.value !== null) return
  const ok = await confirm.ask({
    title: '取消报名',
    message: `确定取消「${row.title}」的报名吗？名额会立即释放给其他同学。`,
    confirmText: '取消报名',
    tone: 'danger',
  })
  if (!ok) return
  busyId.value = row.id
  try {
    await cancelSignup(row.id)
    toast.success('已取消报名')
    await load()
  } catch (caught) {
    describeWriteError(caught)
  } finally {
    busyId.value = null
  }
}

const detailCanSignup = computed(() => {
  const row = detail.value
  return row !== null && canSignup(row)
})

onMounted(load)
</script>

<template>
  <div class="crud-page my-activity campus-page">
    <CampusHeader current="mine"
      title="我的活动"
      :description="
        tab === 'pu'
          ? '查看本学年 PU 到账、待发放与撤销流水；待发放需主办方确认后才到账。'
          : '浏览本院活动并报名；开放 PU 档位的活动需要先选择参加身份。'
      "
    >
      <template #actions>
        <AppButton
          variant="ghost"
          icon-only
          aria-label="刷新我的活动与积分"
          icon="refresh"
          :loading="tab === 'pu' ? puLoading : loading"
          @click="refresh"
        />
      </template>
    </CampusHeader>
    <aside class="campus-guidance"><strong>参与与积分</strong><span>报名与签到状态以服务端为准；待发放 PU 需主办方确认后才到账，不将待发放分数计为已到账。</span></aside>

    <AppCard divided>
      <template #title>
        <nav class="my-activity__tabs" aria-label="活动视图">
          <button
            type="button"
            :class="{ 'is-active': tab === 'plaza' }"
            :aria-current="tab === 'plaza' ? 'true' : undefined"
            @click="changeTab('plaza')"
          >
            活动广场
          </button>
          <button
            type="button"
            :class="{ 'is-active': tab === 'mine' }"
            :aria-current="tab === 'mine' ? 'true' : undefined"
            @click="changeTab('mine')"
          >
            我的报名
          </button>
          <button
            type="button"
            :class="{ 'is-active': tab === 'pu' }"
            :aria-current="tab === 'pu' ? 'true' : undefined"
            @click="changeTab('pu')"
          >
            我的 PU
          </button>
        </nav>
      </template>
      <template #description>
        <template v-if="tab === 'pu'">
          {{ puLoading ? '正在加载…' : pu ? pu.scopeLabel : '学年 PU 汇总' }}
        </template>
        <template v-else>{{ loading ? '正在加载…' : `共 ${total} 个活动` }}</template>
      </template>

      <template v-if="tab !== 'pu'">
        <form class="crud-toolbar" role="search" @submit.prevent="search">
          <AppInput v-model="keyword" class="crud-toolbar__field" label="搜索" type="search" placeholder="活动标题" />
          <label class="crud-field crud-toolbar__field">
            <span>活动类别</span>
            <select v-model.number="category" @change="search">
              <option :value="null">全部类别</option>
              <option v-for="item in CATEGORY_OPTIONS" :key="item.value" :value="item.value">
                {{ item.label }}
              </option>
            </select>
          </label>
          <div class="crud-toolbar__actions">
            <AppButton type="submit">查询</AppButton>
            <AppButton variant="ghost" @click="resetSearch">重置</AppButton>
          </div>
        </form>

        <AppSkeleton v-if="loading && !rows.length" :lines="6" height="5rem" />
        <AppErrorState v-else-if="error" :error="error" title="活动加载失败" @retry="load" />
        <AppEmptyState
          v-else-if="!rows.length"
          compact
          icon="myActivity"
          :title="tab === 'mine' ? '还没有报名记录' : '暂无活动'"
          :description="tab === 'mine' ? '去「活动广场」看看有哪些活动可以报名。' : '当前筛选下没有可报名的活动。'"
        />

        <ul v-else class="activity-cards">
          <li v-for="row in rows" :key="row.id" class="activity-card">
            <div class="activity-card__head">
              <button type="button" class="activity-card__title" @click="openDetail(row)">{{ row.title }}</button>
              <span class="activity-status" :class="`is-${statusTone(row.status)}`">{{ row.statusText }}</span>
            </div>
            <p class="activity-card__meta">
              {{ row.categoryText }} · {{ formatDateTime(row.startTime) }}
            </p>
            <p class="activity-card__meta">{{ row.location || '地点待定' }} · 报名 {{ capacityText(row) }}</p>
            <p class="activity-card__desc">{{ truncate(row.content, 70) || '暂无活动详情' }}</p>
            <div class="activity-card__foot">
              <span class="activity-card__mine">
                我的状态：<strong>{{ myStatusText(row.mySignupStatus) }}</strong>
              </span>
              <div class="activity-card__actions">
                <AppButton size="s" @click="openDetail(row)">详情</AppButton>
                <AppButton
                  v-if="canSignup(row)"
                  size="s"
                  variant="primary"
                  :loading="busyId === row.id"
                  @click="doSignup(row)"
                >
                  报名
                </AppButton>
                <AppButton
                  v-if="tab === 'mine' && canCancelSignup(row)"
                  size="s"
                  variant="danger"
                  :loading="busyId === row.id"
                  @click="doCancelSignup(row)"
                >
                  取消报名
                </AppButton>
              </div>
            </div>
          </li>
        </ul>

        <AppPagination
          v-if="total"
          :page-num="pageNum"
          :page-size="pageSize"
          :total="total"
          :disabled="loading"
          :page-size-options="[9, 18, 36]"
          @update:page-num="onPage"
          @update:page-size="onPageSize"
        />
      </template>

      <template v-else>
        <AppSkeleton v-if="puLoading && !pu" :lines="5" height="4.5rem" />
        <AppErrorState
          v-else-if="puError && !pu"
          :error="puError"
          title="PU 明细加载失败"
          @retry="loadPu"
        />

        <template v-else-if="pu">
          <div class="crud-toolbar">
            <label class="crud-field crud-toolbar__field">
              <span>查看学年</span>
              <select v-model="puYear" @change="changePuYear">
                <option value="all">全部学年</option>
                <option v-for="year in pu.availableYears" :key="year" :value="year">{{ year }}</option>
              </select>
            </label>
          </div>

          <dl class="pu-summary">
            <div class="pu-summary__item is-primary">
              <dt>{{ pu.scopeLabel === '全部学年' ? '累计已到账' : '本学年已到账' }}</dt>
              <dd>{{ formatPu(pu.totalPu) }}<span>PU</span></dd>
            </div>
            <div class="pu-summary__item">
              <dt>待发放</dt>
              <dd>{{ formatPu(pu.pendingPu) }}<span>PU</span></dd>
            </div>
            <div class="pu-summary__item">
              <dt>已到账流水</dt>
              <dd>{{ pu.issuedCount }}<span>笔</span></dd>
            </div>
            <div class="pu-summary__item">
              <dt>待发放流水</dt>
              <dd>{{ pu.pendingCount }}<span>笔</span></dd>
            </div>
          </dl>

          <p class="pu-hint">
            「待发放」由主办方确认后才会到账，不计入已到账 PU；撤销记录以负值冲正留痕。
          </p>

          <AppEmptyState
            v-if="!(pu.items ?? []).length"
            compact
            icon="activity"
            title="暂无 PU 记录"
            :description="`${pu.scopeLabel}暂无 PU 记录；参加活动并完成签到后，PU 由主办方发放。`"
          />

          <div v-else class="pu-table-wrap">
            <table class="crud-table pu-table">
              <thead>
                <tr>
                  <th>学年</th>
                  <th>日期</th>
                  <th>来源</th>
                  <th>参加身份</th>
                  <th>分值</th>
                  <th>状态</th>
                  <th>说明</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="item in pu.items" :key="item.id">
                  <td>{{ item.academicYear || '—' }}</td>
                  <td class="pu-table__date">{{ item.occurDate || '—' }}</td>
                  <td>
                    <span class="pu-table__name">{{ item.sourceName || '—' }}</span>
                    <span class="pu-table__sub">{{ item.sourceTypeText || '—' }}</span>
                  </td>
                  <td>{{ item.roleName || '—' }}</td>
                  <td class="pu-table__score" :class="{ 'is-neg': Number(item.puScore) < 0 }">
                    {{ signedPu(item.puScore) }}
                  </td>
                  <td>
                    <span class="pu-status" :class="`is-${puStatusTone(item.status)}`">
                      {{ item.statusText || '—' }}
                    </span>
                  </td>
                  <td class="pu-table__note">
                    {{ item.status === 0 ? item.pendingNote || '待主办方发放' : item.remark || '—' }}
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </template>

        <AppEmptyState
          v-else
          compact
          icon="activity"
          title="暂无 PU 数据"
          description="稍后刷新再试，或联系辅导员确认 PU 发放情况。"
        />
      </template>
    </AppCard>

    <dialog ref="detailRef" class="activity-modal" aria-labelledby="my-activity-detail-title" @close="onDialogClose">
      <div v-if="detail" class="activity-modal__body">
        <header class="activity-modal__header">
          <div>
            <h2 id="my-activity-detail-title" class="activity-modal__title">{{ detail.title }}</h2>
            <p class="activity-modal__meta">
              {{ detail.categoryText }} · {{ formatDateTime(detail.startTime) }} 至 {{ formatDateTime(detail.endTime) }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeDetail">×</button>
        </header>

        <AppSkeleton v-if="detailLoading" :lines="4" height="1.5rem" />
        <AppErrorState v-else-if="detailError" :error="detailError" compact @retry="openDetail(detail)" />

        <template v-else>
          <dl class="activity-modal__facts">
            <div><dt>活动地点</dt><dd>{{ detail.location || '待定' }}</dd></div>
            <div><dt>报名截止</dt><dd>{{ formatDateTime(detail.signupDeadline) }}</dd></div>
            <div><dt>报名人数</dt><dd>{{ capacityText(detail) }}</dd></div>
            <div><dt>我的状态</dt><dd>{{ myStatusText(detail.mySignupStatus) }}</dd></div>
            <div><dt>签到要求</dt><dd>{{ detail.needCheckout === 1 ? '需要签退（签退成功才计分）' : '不需要签退' }}</dd></div>
            <div><dt>PU 分值</dt><dd>{{ formatPu(detail.puScore) }} 分（未开放档位时）</dd></div>
          </dl>

          <section class="activity-modal__section">
            <h3>活动详情</h3>
            <p v-if="detail.content">{{ detail.content }}</p>
            <p v-else class="activity-modal__muted">暂无活动详情。</p>
          </section>

          <section v-if="detailCanSignup" class="activity-modal__section">
            <h3>选择参加身份</h3>
            <p v-if="!puRoles.length" class="activity-modal__muted">
              本活动未开放身份档位，报名后按活动兜底 {{ formatPu(detail.puScore) }} 分计分。
            </p>
            <div v-else class="activity-modal__roles">
              <label v-for="role in puRoles" :key="role.puRoleId" class="activity-modal__role">
                <input v-model="selectedRoleId" type="radio" :value="role.puRoleId">
                <span>{{ role.roleName }}</span>
                <strong>{{ formatPu(role.puScore) }} 分</strong>
              </label>
            </div>
          </section>

          <div class="activity-modal__actions">
            <AppButton variant="ghost" @click="closeDetail">关闭</AppButton>
            <AppButton
              v-if="detailCanSignup"
              variant="primary"
              :loading="signupBusy"
              @click="signupInDetail"
            >
              确认报名
            </AppButton>
            <AppButton
              v-else-if="canCancelSignup(detail)"
              variant="danger"
              :loading="busyId === detail.id"
              @click="doCancelSignup(detail)"
            >
              取消报名
            </AppButton>
          </div>
        </template>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.my-activity {
  max-width: 1320px;
}

.my-activity__tabs {
  display: flex;
  gap: var(--space-1);
  overflow-x: auto;
}

.my-activity__tabs button {
  min-height: 2.5rem;
  padding: var(--space-1) var(--space-3);
  color: var(--color-text-secondary);
  white-space: nowrap;
  border-radius: var(--radius-s);
}

.my-activity__tabs button.is-active {
  color: var(--color-brand);
  font-weight: var(--font-weight-semibold);
  background: var(--color-bg-selected);
}

.activity-cards {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 20rem), 1fr));
  gap: var(--space-4);
  margin: 0;
  padding: 0;
  list-style: none;
}

.activity-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  min-width: 0;
  padding: var(--space-4);
  background: var(--color-bg-canvas);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
}

.activity-card__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-2);
}

.activity-card__title {
  padding: 0;
  color: var(--color-text-primary);
  font-size: var(--font-size-l);
  font-weight: var(--font-weight-semibold);
  text-align: left;
  overflow-wrap: anywhere;
}

.activity-card__title:hover {
  color: var(--color-brand);
  text-decoration: underline;
}

.activity-card__title:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
  border-radius: var(--radius-xs);
}

.activity-card__meta {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.activity-card__desc {
  flex: 1 1 auto;
  margin: 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
  overflow-wrap: anywhere;
}

.activity-card__foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
  padding-top: var(--space-2);
  border-top: 1px solid var(--color-border-subtle);
}

.activity-card__mine {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.activity-card__mine strong {
  color: var(--color-brand);
}

.activity-card__actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-1);
}

.activity-status {
  display: inline-block;
  flex: none;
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

.pu-summary {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 11rem), 1fr));
  gap: var(--space-3);
  margin: 0;
}

.pu-summary__item {
  padding: var(--space-4);
  background: var(--color-bg-canvas);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
}

.pu-summary__item dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.pu-summary__item dd {
  display: flex;
  align-items: baseline;
  gap: var(--space-1);
  margin: var(--space-2) 0 0;
  color: var(--color-text-primary);
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-semibold);
  font-variant-numeric: tabular-nums;
}

.pu-summary__item dd span {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-regular);
}

.pu-summary__item.is-primary {
  background: var(--color-brand-weak);
  border-color: transparent;
}

.pu-summary__item.is-primary dt,
.pu-summary__item.is-primary dd {
  color: var(--color-brand);
}

.pu-hint {
  margin: var(--space-3) 0 var(--space-4);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: var(--line-height-normal);
}

.pu-table-wrap {
  overflow-x: auto;
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
}

.pu-table {
  min-width: 40rem;
}

.pu-table__name {
  display: block;
  color: var(--color-text-primary);
  font-weight: var(--font-weight-medium);
}

.pu-table__sub {
  display: block;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.pu-table__score {
  color: var(--color-success-text);
  font-weight: var(--font-weight-semibold);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.pu-table__score.is-neg {
  color: var(--color-danger-text);
}

.pu-table__date {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  white-space: nowrap;
}

.pu-table__note {
  max-width: 16rem;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  overflow-wrap: anywhere;
}

.pu-status {
  display: inline-block;
  padding: 1px var(--space-2);
  font-size: var(--font-size-xs);
  border-radius: var(--radius-pill);
  white-space: nowrap;
}

.pu-status.is-issued {
  color: var(--color-success-text);
  background: var(--color-success-weak);
}

.pu-status.is-pending {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.pu-status.is-revoked {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.activity-modal {
  width: min(42rem, calc(100vw - 2rem));
  max-height: calc(100dvh - 2rem);
  padding: 0;
  overflow: auto;
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
}

.activity-modal::backdrop {
  background: var(--color-bg-overlay);
}

.activity-modal__body {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  padding: var(--space-5);
}

.activity-modal__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
}

.activity-modal__title {
  margin: 0;
  font-size: var(--font-size-xl);
}

.activity-modal__meta {
  margin: var(--space-1) 0 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.activity-modal__facts {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 14rem), 1fr));
  gap: var(--space-3);
  margin: 0;
}

.activity-modal__facts > div {
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.activity-modal__facts dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.activity-modal__facts dd {
  margin: var(--space-1) 0 0;
  font-size: var(--font-size-s);
}

.activity-modal__section h3 {
  margin: 0 0 var(--space-2);
  font-size: var(--font-size-m);
}

.activity-modal__section p {
  margin: 0;
  color: var(--color-text-secondary);
  line-height: var(--line-height-relaxed);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.activity-modal__muted {
  color: var(--color-text-tertiary) !important;
}

.activity-modal__roles {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.activity-modal__role {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  min-height: 2.75rem;
  padding: var(--space-2) var(--space-3);
  background: var(--color-bg-canvas);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s);
}

.activity-modal__role strong {
  margin-left: auto;
  color: var(--color-brand);
}

.activity-modal__actions {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-2);
}
</style>
