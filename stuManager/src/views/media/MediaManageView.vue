<script setup lang="ts">
/**
 * 媒体宣传（学院宣传统计，后端 + 本页前端）。
 *
 * 【只动前端】接口全部复用后端已交付的 /media/*，不改后端任何代码。
 * 【三个页签】作品台账（登记/编辑/删除 + 多条件筛选）、平台字典（增删改停用、引用保护）、
 *   统计分析（按平台 + 按级别两表，与作品台账同数据范围口径）。
 * 【数据范围】admin 全量；书记/院长/辅导员=本院，由后端强制，前端不做范围处理。
 * 【删除口径】作品/平台均为软删（进回收站）；平台被作品引用时后端 400（msg 自动弹 Toast）。
 */
import { computed, nextTick, onMounted, reactive, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import StudentAffairsHeader from '@/components/affairs/StudentAffairsHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  articleStatistics,
  createArticle,
  createPlatform,
  deleteArticle,
  deletePlatform,
  listPlatforms,
  pageArticles,
  pagePlatforms,
  updateArticle,
  updatePlatform,
  type MediaArticleUpdate,
  type MediaArticleVO,
  type MediaPlatformVO,
  type MediaStatsVO,
} from '@/api/endpoints/media'
import { useConfirm } from '@/composables/useConfirm'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'

const toast = useToast()
const confirm = useConfirm()
const userStore = useUserStore()

const canAdd = computed(() => userStore.hasPerm('media:article:add'))
const canEdit = computed(() => userStore.hasPerm('media:article:edit'))
const canDelete = computed(() => userStore.hasPerm('media:article:delete'))
const canPlatformList = computed(() => userStore.hasPerm('media:platform:list'))
const canPlatformAdd = computed(() => userStore.hasPerm('media:platform:add'))
const canPlatformEdit = computed(() => userStore.hasPerm('media:platform:edit'))
const canPlatformDelete = computed(() => userStore.hasPerm('media:platform:delete'))

// --- 页签 -------------------------------------------------------------------
type TabKey = 'article' | 'platform' | 'stats'
const TABS: { key: TabKey; label: string }[] = [
  { key: 'article', label: '作品台账' },
  { key: 'platform', label: '平台字典' },
  { key: 'stats', label: '统计分析' },
]
const tab = ref<TabKey>('article')
const statsLoaded = ref(false)

function changeTab(next: TabKey): void {
  if (tab.value === next) return
  tab.value = next
  if (next === 'article') void loadArticles()
  else if (next === 'platform') void loadPlatformPage()
  else if (next === 'stats' && !statsLoaded.value) void loadStats()
}

// --- 平台下拉（作品登记数据源，仅需登录） -------------------------------------
const enabledPlatforms = ref<MediaPlatformVO[]>([])

async function loadEnabledPlatforms(): Promise<void> {
  try {
    enabledPlatforms.value = (await listPlatforms()) ?? []
  } catch {
    enabledPlatforms.value = []
  }
}

// --- 作品台账 ----------------------------------------------------------------
const articleRows = ref<MediaArticleVO[]>([])
const articleTotal = ref(0)
const articlePageNum = ref(1)
const articlePageSize = ref(10)
const articleLoading = ref(false)
const articleError = ref<Error | null>(null)

const articleFilter = reactive({
  platformId: '',
  level: '',
  keyword: '',
  startDate: '',
  endDate: '',
})
/** 已生效的筛选：输入不立刻请求，点查询/回车才生效 */
const appliedFilter = reactive({
  platformId: '',
  level: '',
  keyword: '',
  startDate: '',
  endDate: '',
})

async function loadArticles(): Promise<void> {
  articleLoading.value = true
  articleError.value = null
  try {
    const result = await pageArticles({
      platformId: appliedFilter.platformId === '' ? undefined : Number(appliedFilter.platformId),
      level: appliedFilter.level || undefined,
      keyword: appliedFilter.keyword || undefined,
      startDate: appliedFilter.startDate || undefined,
      endDate: appliedFilter.endDate || undefined,
      pageNum: articlePageNum.value,
      pageSize: articlePageSize.value,
    })
    articleRows.value = result.records ?? []
    articleTotal.value = result.total ?? 0
  } catch (caught) {
    articleError.value = caught instanceof Error ? caught : new Error('作品列表加载失败')
  } finally {
    articleLoading.value = false
  }
}

function searchArticles(): void {
  appliedFilter.platformId = articleFilter.platformId
  appliedFilter.level = articleFilter.level.trim()
  appliedFilter.keyword = articleFilter.keyword.trim()
  appliedFilter.startDate = articleFilter.startDate
  appliedFilter.endDate = articleFilter.endDate
  articlePageNum.value = 1
  void loadArticles()
}

function resetArticleFilter(): void {
  articleFilter.platformId = ''
  articleFilter.level = ''
  articleFilter.keyword = ''
  articleFilter.startDate = ''
  articleFilter.endDate = ''
  void searchArticles()
}

function onArticlePage(next: number): void {
  articlePageNum.value = next
  void loadArticles()
}

function onArticlePageSize(next: number): void {
  articlePageSize.value = next
  articlePageNum.value = 1
  void loadArticles()
}

function fmtScore(score: number | null): string {
  return score === null || score === undefined ? '—' : String(score)
}

// --- 作品新增 / 编辑 -----------------------------------------------------------
const articleDialogRef = ref<HTMLDialogElement | null>(null)
const articleFormOpen = ref(false)
const editingArticleId = ref<number | null>(null)
const articleFormError = ref('')
const { pending: savingArticle, guard: guardArticle } = useSubmitGuard()

const articleForm = reactive({
  platformId: '',
  title: '',
  level: '',
  publishTime: '',
  url: '',
  author: '',
  content: '',
  coverImage: '',
  readCount: '',
  likeCount: '',
  watchCount: '',
  commentCount: '',
  score: '',
  remark: '',
})

function openArticleCreate(): void {
  if (!enabledPlatforms.value.length) void loadEnabledPlatforms()
  editingArticleId.value = null
  articleForm.platformId = ''
  articleForm.title = ''
  articleForm.level = ''
  articleForm.publishTime = ''
  articleForm.url = ''
  articleForm.author = ''
  articleForm.content = ''
  articleForm.coverImage = ''
  articleForm.readCount = ''
  articleForm.likeCount = ''
  articleForm.watchCount = ''
  articleForm.commentCount = ''
  articleForm.score = ''
  articleForm.remark = ''
  articleFormError.value = ''
  articleFormOpen.value = true
  void nextTick(() => articleDialogRef.value?.showModal())
}

function openArticleEdit(row: MediaArticleVO): void {
  if (!enabledPlatforms.value.length) void loadEnabledPlatforms()
  editingArticleId.value = row.id
  articleForm.platformId = String(row.platformId ?? '')
  articleForm.title = row.title ?? ''
  articleForm.level = row.level ?? ''
  articleForm.publishTime = row.publishTime ?? ''
  articleForm.url = row.url ?? ''
  articleForm.author = row.author ?? ''
  articleForm.content = row.content ?? ''
  articleForm.coverImage = row.coverImage ?? ''
  articleForm.readCount = row.readCount === null ? '' : String(row.readCount)
  articleForm.likeCount = row.likeCount === null ? '' : String(row.likeCount)
  articleForm.watchCount = row.watchCount === null ? '' : String(row.watchCount)
  articleForm.commentCount = row.commentCount === null ? '' : String(row.commentCount)
  articleForm.score = row.score === null || row.score === undefined ? '' : String(row.score)
  articleForm.remark = row.remark ?? ''
  articleFormError.value = ''
  articleFormOpen.value = true
  void nextTick(() => articleDialogRef.value?.showModal())
}

function closeArticleForm(): void {
  articleFormOpen.value = false
  articleDialogRef.value?.close()
}

/** 数字输入：留空 → null（编辑时=不修改），非法 → 返回 undefined 并写 formError */
function parseCount(raw: string, label: string, errors: string[]): number | null | undefined {
  const v = raw.trim()
  if (v === '') return null
  const n = Number(v)
  if (!Number.isInteger(n) || n < 0) {
    errors.push(`${label}必须是不小于 0 的整数`)
    return undefined
  }
  return n
}

async function saveArticle(): Promise<void> {
  await guardArticle(async () => {
    const errors: string[] = []
    const platformId = Number(articleForm.platformId)
    if (!articleForm.platformId) errors.push('请选择平台')
    const title = articleForm.title.trim()
    if (!title) errors.push('请填写标题')
    const publishTime = articleForm.publishTime
    if (!publishTime) errors.push('请填写发布时间')

    const readCount = parseCount(articleForm.readCount, '阅读量', errors)
    const likeCount = parseCount(articleForm.likeCount, '点赞数', errors)
    const watchCount = parseCount(articleForm.watchCount, '在看数', errors)
    const commentCount = parseCount(articleForm.commentCount, '评论数', errors)

    let score: number | null = null
    const scoreRaw = articleForm.score.trim()
    if (scoreRaw !== '') {
      const n = Number(scoreRaw)
      if (Number.isNaN(n) || n < 0 || n > 999.99) errors.push('考核分值须在 0~999.99 之间')
      else score = n
    }

    if (errors.length) {
      articleFormError.value = errors[0]
      return
    }
    if (readCount === undefined || likeCount === undefined
      || watchCount === undefined || commentCount === undefined) return

    const payload = {
      platformId,
      title,
      level: articleForm.level.trim() || null,
      publishTime,
      url: articleForm.url.trim() || null,
      author: articleForm.author.trim() || null,
      content: articleForm.content.trim() || null,
      coverImage: articleForm.coverImage.trim() || null,
      readCount,
      likeCount,
      watchCount,
      commentCount,
      score,
      remark: articleForm.remark.trim() || null,
    }
    if (editingArticleId.value === null) {
      await createArticle(payload)
      toast.success('作品已登记')
    } else {
      const update: MediaArticleUpdate = { ...payload }
      await updateArticle(editingArticleId.value, update)
      toast.success('作品已保存')
    }
    closeArticleForm()
    await loadArticles()
    statsLoaded.value = false
  })
}

async function removeArticle(row: MediaArticleVO): Promise<void> {
  const ok = await confirm.ask({
    title: '删除作品',
    message: `确定删除「${row.title}」吗？删除后可在回收站恢复。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  await deleteArticle(row.id)
  toast.success('作品已删除')
  if (articleRows.value.length === 1 && articlePageNum.value > 1) articlePageNum.value -= 1
  await loadArticles()
  statsLoaded.value = false
}

// --- 平台字典 ----------------------------------------------------------------
const platformRows = ref<MediaPlatformVO[]>([])
const platformTotal = ref(0)
const platformPageNum = ref(1)
const platformPageSize = ref(10)
const platformLoading = ref(false)
const platformError = ref<Error | null>(null)
const platformNameFilter = ref('')
const platformNameApplied = ref('')
const platformStatusFilter = ref('')

async function loadPlatformPage(): Promise<void> {
  if (!canPlatformList.value) return
  platformLoading.value = true
  platformError.value = null
  try {
    const result = await pagePlatforms({
      name: platformNameApplied.value || undefined,
      status: platformStatusFilter.value === '' ? undefined : Number(platformStatusFilter.value),
      pageNum: platformPageNum.value,
      pageSize: platformPageSize.value,
    })
    platformRows.value = result.records ?? []
    platformTotal.value = result.total ?? 0
  } catch (caught) {
    platformError.value = caught instanceof Error ? caught : new Error('平台列表加载失败')
  } finally {
    platformLoading.value = false
  }
}

function searchPlatforms(): void {
  platformNameApplied.value = platformNameFilter.value.trim()
  platformPageNum.value = 1
  void loadPlatformPage()
}

function resetPlatformFilter(): void {
  platformNameFilter.value = ''
  platformNameApplied.value = ''
  platformStatusFilter.value = ''
  void searchPlatforms()
}

function onPlatformPage(next: number): void {
  platformPageNum.value = next
  void loadPlatformPage()
}

function onPlatformPageSize(next: number): void {
  platformPageSize.value = next
  platformPageNum.value = 1
  void loadPlatformPage()
}

// --- 平台新增 / 编辑 -----------------------------------------------------------
const platformDialogRef = ref<HTMLDialogElement | null>(null)
const platformFormOpen = ref(false)
const editingPlatformId = ref<number | null>(null)
const platformFormError = ref('')
const { pending: savingPlatform, guard: guardPlatform } = useSubmitGuard()

const platformForm = reactive({ name: '', sortOrder: '', status: 1 })

function openPlatformCreate(): void {
  editingPlatformId.value = null
  platformForm.name = ''
  platformForm.sortOrder = ''
  platformForm.status = 1
  platformFormError.value = ''
  platformFormOpen.value = true
  void nextTick(() => platformDialogRef.value?.showModal())
}

function openPlatformEdit(row: MediaPlatformVO): void {
  editingPlatformId.value = row.id
  platformForm.name = row.name
  platformForm.sortOrder = row.sortOrder === null ? '' : String(row.sortOrder)
  platformForm.status = row.status ?? 1
  platformFormError.value = ''
  platformFormOpen.value = true
  void nextTick(() => platformDialogRef.value?.showModal())
}

function closePlatformForm(): void {
  platformFormOpen.value = false
  platformDialogRef.value?.close()
}

async function savePlatform(): Promise<void> {
  await guardPlatform(async () => {
    const name = platformForm.name.trim()
    if (!name) {
      platformFormError.value = '请填写平台名称'
      return
    }
    platformFormError.value = ''
    const sortRaw = platformForm.sortOrder.trim()
    let sortOrder: number | null = null
    if (sortRaw !== '') {
      const n = Number(sortRaw)
      if (!Number.isInteger(n) || n < 0) {
        platformFormError.value = '排序必须是不小于 0 的整数'
        return
      }
      sortOrder = n
    }
    if (editingPlatformId.value === null) {
      await createPlatform({ name, sortOrder })
      toast.success('平台已新增')
    } else {
      await updatePlatform(editingPlatformId.value, { name, sortOrder, status: platformForm.status })
      toast.success('平台已保存')
    }
    closePlatformForm()
    await loadPlatformPage()
    await loadEnabledPlatforms()
    statsLoaded.value = false
  })
}

async function removePlatform(row: MediaPlatformVO): Promise<void> {
  const ok = await confirm.ask({
    title: '删除平台',
    message: `确定删除平台「${row.name}」吗？平台下仍有作品时无法删除，请改用停用。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  await deletePlatform(row.id)
  toast.success('平台已删除')
  if (platformRows.value.length === 1 && platformPageNum.value > 1) platformPageNum.value -= 1
  await loadPlatformPage()
  await loadEnabledPlatforms()
}

// --- 统计分析 ----------------------------------------------------------------
const stats = ref<MediaStatsVO | null>(null)
const statsLoading = ref(false)
const statsError = ref<Error | null>(null)

async function loadStats(): Promise<void> {
  statsLoading.value = true
  statsError.value = null
  try {
    stats.value = await articleStatistics()
    statsLoaded.value = true
  } catch (caught) {
    statsError.value = caught instanceof Error ? caught : new Error('统计加载失败')
  } finally {
    statsLoading.value = false
  }
}

onMounted(() => {
  void loadEnabledPlatforms()
  void loadArticles()
})
</script>

<template>
  <div class="crud-page media-page">
    <StudentAffairsHeader current="media"
      title="媒体宣传"
      description="登记学院对外发布的文章/视频，维护平台字典，按平台与级别统计；数据范围为管理员全量、教师本院。"
    >
      <template #actions>
        <AppButton v-if="canAdd && tab === 'article'" variant="primary" icon="plus" @click="openArticleCreate">
          登记作品
        </AppButton>
        <AppButton v-if="canPlatformAdd && tab === 'platform'" variant="primary" icon="plus" @click="openPlatformCreate">
          新增平台
        </AppButton>
      </template>
    </StudentAffairsHeader>

    <nav class="media-tabs" aria-label="媒体宣传页签">
      <button
        v-for="item in TABS"
        :key="item.key"
        type="button"
        :class="{ 'is-active': tab === item.key }"
        :aria-current="tab === item.key ? 'true' : undefined"
        @click="changeTab(item.key)"
      >
        {{ item.label }}
      </button>
    </nav>

    <!-- ================= 作品台账 ================= -->
    <AppCard v-show="tab === 'article'" divided>
      <template #title>作品台账</template>
      <template #description>{{ articleLoading ? '正在加载…' : `共 ${articleTotal} 条作品` }}</template>

      <form class="crud-toolbar" role="search" @submit.prevent="searchArticles">
        <label class="crud-field media-toolbar-select">
          <span>平台</span>
          <select v-model="articleFilter.platformId">
            <option value="">全部</option>
            <option v-for="p in enabledPlatforms" :key="p.id" :value="String(p.id)">{{ p.name }}</option>
          </select>
        </label>
        <AppInput v-model="articleFilter.level" class="crud-toolbar__field" label="级别"
          placeholder="如 国家级 / 校级" />
        <AppInput v-model="articleFilter.keyword" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="标题或作者" />
        <label class="crud-field media-toolbar-select">
          <span>发布自</span>
          <input v-model="articleFilter.startDate" type="date">
        </label>
        <label class="crud-field media-toolbar-select">
          <span>发布至</span>
          <input v-model="articleFilter.endDate" type="date">
        </label>
        <div class="crud-toolbar__actions">
          <AppButton type="submit">查询</AppButton>
          <AppButton variant="ghost" @click="resetArticleFilter">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="articleLoading && !articleRows.length" :lines="5" height="3rem" />
      <AppErrorState v-else-if="articleError" :error="articleError" title="作品列表加载失败" @retry="loadArticles" />
      <AppEmptyState v-else-if="!articleRows.length" compact icon="media" title="暂无作品"
        description="点击「登记作品」录入学院对外发布的第一篇文章或视频。" />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th scope="col">发布日</th>
              <th scope="col">标题</th>
              <th scope="col">平台</th>
              <th scope="col">级别</th>
              <th scope="col">作者</th>
              <th scope="col">阅读/点赞/评论</th>
              <th scope="col">考核分值</th>
              <th scope="col">登记人</th>
              <th scope="col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in articleRows" :key="row.id">
              <td>{{ row.publishTime ?? '—' }}</td>
              <td>
                <a v-if="row.url" :href="row.url" target="_blank" rel="noopener noreferrer">
                  <strong>{{ row.title }}</strong>
                </a>
                <strong v-else>{{ row.title }}</strong>
              </td>
              <td>{{ row.platformName ?? '—' }}</td>
              <td>{{ row.level || '—' }}</td>
              <td>{{ row.author || '—' }}</td>
              <td class="media-counts">
                {{ row.readCount ?? 0 }} / {{ row.likeCount ?? 0 }} / {{ row.commentCount ?? 0 }}
              </td>
              <td>{{ fmtScore(row.score) }}</td>
              <td>{{ row.creatorName ?? '—' }}</td>
              <td>
                <div class="crud-row-actions">
                  <AppButton v-if="canEdit" size="s" @click="openArticleEdit(row)">编辑</AppButton>
                  <AppButton v-if="canDelete" size="s" variant="danger" @click="removeArticle(row)">删除</AppButton>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <AppPagination v-if="articleTotal" :page-num="articlePageNum" :page-size="articlePageSize"
        :total="articleTotal" :disabled="articleLoading" @update:page-num="onArticlePage"
        @update:page-size="onArticlePageSize" />
    </AppCard>

    <!-- ================= 平台字典 ================= -->
    <AppCard v-show="tab === 'platform'" divided>
      <template #title>平台字典</template>
      <template #description>
        {{ platformLoading ? '正在加载…' : `共 ${platformTotal} 个平台` }}；被作品引用的平台不可删除，可停用。
      </template>

      <form v-if="canPlatformList" class="crud-toolbar" role="search" @submit.prevent="searchPlatforms">
        <AppInput v-model="platformNameFilter" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="平台名称" />
        <label class="crud-field media-toolbar-select">
          <span>状态</span>
          <select v-model="platformStatusFilter">
            <option value="">全部</option>
            <option value="1">启用</option>
            <option value="0">停用</option>
          </select>
        </label>
        <div class="crud-toolbar__actions">
          <AppButton type="submit">查询</AppButton>
          <AppButton variant="ghost" @click="resetPlatformFilter">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="platformLoading && !platformRows.length" :lines="5" height="3rem" />
      <AppErrorState v-else-if="platformError" :error="platformError" title="平台列表加载失败" @retry="loadPlatformPage" />
      <AppEmptyState v-else-if="!canPlatformList" icon="forbidden" title="无平台查看权限"
        description="平台字典查看需要 media:platform:list 权限；登记作品时仍可从下拉中选择启用平台。" />
      <AppEmptyState v-else-if="!platformRows.length" compact icon="media" title="暂无平台"
        description="点击「新增平台」添加发布渠道（如 外媒、学校网站、微信原创）。" />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th scope="col">平台名称</th>
              <th scope="col">排序</th>
              <th scope="col">状态</th>
              <th scope="col">更新时间</th>
              <th scope="col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in platformRows" :key="row.id">
              <td><strong>{{ row.name }}</strong></td>
              <td>{{ row.sortOrder ?? 0 }}</td>
              <td>
                <span :class="row.status === 1 ? 'media-status is-on' : 'media-status is-off'">
                  {{ row.status === 1 ? '启用' : '停用' }}
                </span>
              </td>
              <td>{{ row.updateTime ?? row.createTime ?? '—' }}</td>
              <td>
                <div class="crud-row-actions">
                  <AppButton v-if="canPlatformEdit" size="s" @click="openPlatformEdit(row)">编辑</AppButton>
                  <AppButton v-if="canPlatformDelete" size="s" variant="danger" @click="removePlatform(row)">删除</AppButton>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <AppPagination v-if="platformTotal" :page-num="platformPageNum" :page-size="platformPageSize"
        :total="platformTotal" :disabled="platformLoading" @update:page-num="onPlatformPage"
        @update:page-size="onPlatformPageSize" />
    </AppCard>

    <!-- ================= 统计分析 ================= -->
    <div v-show="tab === 'stats'" class="media-stats">
      <AppCard divided>
        <template #title>按平台统计</template>
        <template #description>与作品台账同数据范围口径。</template>

        <AppSkeleton v-if="statsLoading" :lines="4" height="2.5rem" />
        <AppErrorState v-else-if="statsError" :error="statsError" title="统计加载失败" @retry="loadStats" />
        <AppEmptyState v-else-if="!stats?.byPlatform?.length" compact icon="media" title="暂无数据" />
        <div v-else class="crud-table-wrap">
          <table class="crud-table">
            <thead>
              <tr>
                <th scope="col">平台</th>
                <th scope="col">作品数</th>
                <th scope="col">阅读合计</th>
                <th scope="col">点赞合计</th>
                <th scope="col">分值合计</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in stats.byPlatform" :key="row.platformId">
                <td><strong>{{ row.platformName }}</strong></td>
                <td>{{ row.articleCount }}</td>
                <td>{{ row.readTotal }}</td>
                <td>{{ row.likeTotal }}</td>
                <td>{{ fmtScore(row.scoreTotal) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </AppCard>

      <AppCard divided>
        <template #title>按级别统计</template>
        <template #description>级别为登记时填写的自由文本（国家级/省级/市级/校级等）。</template>

        <AppSkeleton v-if="statsLoading" :lines="4" height="2.5rem" />
        <AppErrorState v-else-if="statsError" :error="statsError" title="统计加载失败" @retry="loadStats" />
        <AppEmptyState v-else-if="!stats?.byLevel?.length" compact icon="media" title="暂无数据" />
        <div v-else class="crud-table-wrap">
          <table class="crud-table">
            <thead>
              <tr>
                <th scope="col">级别</th>
                <th scope="col">作品数</th>
                <th scope="col">阅读合计</th>
                <th scope="col">分值合计</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in stats.byLevel" :key="row.level">
                <td><strong>{{ row.level || '未填级别' }}</strong></td>
                <td>{{ row.articleCount }}</td>
                <td>{{ row.readTotal }}</td>
                <td>{{ fmtScore(row.scoreTotal) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </AppCard>

      <div class="media-toolbar-actions">
        <AppRefreshButton label="刷新媒体统计" :loading="statsLoading" @click="loadStats" />
      </div>
    </div>

    <!-- ================= 作品弹窗 ================= -->
    <dialog ref="articleDialogRef" class="crud-dialog" @close="articleFormOpen = false">
      <form v-if="articleFormOpen" class="crud-dialog__body" novalidate @submit.prevent="saveArticle">
        <header class="crud-dialog__header">
          <div>
            <h2 class="crud-dialog__title">{{ editingArticleId === null ? '登记作品' : '编辑作品' }}</h2>
            <p class="crud-dialog__desc">平台与发布时间必填；计数留空表示不修改（编辑时）。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeArticleForm">×</button>
        </header>

        <div class="crud-form">
          <label class="crud-field">
            <span>平台 <i aria-hidden="true">*</i></span>
            <select v-model="articleForm.platformId" required>
              <option value="" disabled>请选择平台</option>
              <option v-for="p in enabledPlatforms" :key="p.id" :value="String(p.id)">{{ p.name }}</option>
            </select>
          </label>
          <AppInput v-model="articleForm.title" label="标题" required :maxlength="200"
            hint="最长 200 字符" />
          <AppInput v-model="articleForm.level" label="级别" :maxlength="20"
            placeholder="国家级 / 省级 / 市级 / 校级" />
          <label class="crud-field">
            <span>发布时间 <i aria-hidden="true">*</i></span>
            <input v-model="articleForm.publishTime" type="date" required>
          </label>
          <AppInput v-model="articleForm.url" label="作品链接" :maxlength="500"
            placeholder="https://…" />
          <AppInput v-model="articleForm.author" label="作者" :maxlength="200" />
          <AppInput v-model="articleForm.coverImage" label="佐证图片地址" :maxlength="500" />

          <div class="media-count-grid">
            <AppInput v-model="articleForm.readCount" label="阅读量" inputmode="numeric" />
            <AppInput v-model="articleForm.likeCount" label="点赞数" inputmode="numeric" />
            <AppInput v-model="articleForm.watchCount" label="在看数" inputmode="numeric" />
            <AppInput v-model="articleForm.commentCount" label="评论数" inputmode="numeric" />
          </div>

          <AppInput v-model="articleForm.score" label="考核分值" inputmode="decimal"
            hint="0~999.99，留空默认 0" />

          <label class="crud-field">
            <span>内容简介</span>
            <textarea v-model="articleForm.content" class="media-textarea" rows="3" maxlength="500" />
          </label>
          <label class="crud-field">
            <span>备注</span>
            <textarea v-model="articleForm.remark" class="media-textarea" rows="2" maxlength="500" />
          </label>
        </div>

        <p v-if="articleFormError" class="crud-form-error" role="alert">{{ articleFormError }}</p>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeArticleForm">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="savingArticle">
            {{ editingArticleId === null ? '登记' : '保存' }}
          </AppButton>
        </footer>
      </form>
    </dialog>

    <!-- ================= 平台弹窗 ================= -->
    <dialog ref="platformDialogRef" class="crud-dialog" @close="platformFormOpen = false">
      <form v-if="platformFormOpen" class="crud-dialog__body" novalidate @submit.prevent="savePlatform">
        <header class="crud-dialog__header">
          <div>
            <h2 class="crud-dialog__title">{{ editingPlatformId === null ? '新增平台' : '编辑平台' }}</h2>
            <p class="crud-dialog__desc">平台名称全局唯一；排序号越小越靠前。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closePlatformForm">×</button>
        </header>

        <div class="crud-form">
          <AppInput v-model="platformForm.name" label="平台名称" required :maxlength="50" />
          <AppInput v-model="platformForm.sortOrder" label="排序" inputmode="numeric" hint="留空默认 0" />
          <label v-if="editingPlatformId !== null" class="crud-field">
            <span>状态</span>
            <select v-model.number="platformForm.status">
              <option :value="1">启用</option>
              <option :value="0">停用</option>
            </select>
          </label>
        </div>

        <p v-if="platformFormError" class="crud-form-error" role="alert">{{ platformFormError }}</p>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closePlatformForm">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="savingPlatform">
            {{ editingPlatformId === null ? '新增' : '保存' }}
          </AppButton>
        </footer>
      </form>
    </dialog>
  </div>
</template>

<style scoped>
.media-tabs {
  display: flex;
  gap: var(--space-1);
  margin-bottom: var(--space-3);
  overflow-x: auto;
}

.media-tabs button {
  min-height: 2.5rem;
  padding: var(--space-1) var(--space-3);
  color: var(--color-text-secondary);
  white-space: nowrap;
  border-radius: var(--radius-s);
}

.media-tabs button.is-active {
  color: var(--color-brand);
  font-weight: var(--font-weight-semibold);
  background: var(--color-bg-selected);
}

.media-toolbar-select {
  min-width: 9rem;
}

.media-toolbar-actions {
  display: flex;
  justify-content: flex-end;
  margin-bottom: var(--space-2);
}

.media-counts {
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.media-count-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(9rem, 1fr));
  gap: var(--space-2);
}

.media-status {
  display: inline-block;
  padding: 0 var(--space-2);
  border-radius: var(--radius-s);
  font-size: var(--font-size-s);
}

.media-status.is-on {
  color: var(--color-success, #1a7f37);
  background: rgba(26, 127, 55, 0.1);
}

.media-status.is-off {
  color: var(--color-text-secondary);
  background: var(--color-bg-muted, rgba(127, 127, 127, 0.12));
}

.media-textarea {
  width: 100%;
  padding: var(--space-2);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-s);
  font: inherit;
  resize: vertical;
}

.media-stats {
  display: grid;
  gap: var(--space-3);
}
</style>
