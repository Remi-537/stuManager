<script setup lang="ts">
/**
 * 我的综测（学生端）。
 *
 * A/C/D/E 由 PU 自动计分，B 使用授权人员录入的最终成绩：可按学年查看本人实时总分、
 * 班级/学院排名与五维 PU 构成；“全部学年”按学年分列展示，不跨年求和。
 */
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AchievementHeader from '@/components/achievement/AchievementHeader.vue'
import '@/styles/achievement.css'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { useToast } from '@/composables/useToast'
import { currentAcademicYear } from '@/utils/academicYear'
import { formatDateTime } from '@/utils/format'
import { formatFileSize } from '@/utils/noticeFile'
import {
  fetchMyHistory,
  fetchMyScore,
  type AssessScore,
  type AssessScoreDimension,
} from '@/api/endpoints/assess'
import {
  fetchMyPuImports,
  fetchPuImportDetail,
  uploadPuImport,
  type PuImportVO,
} from '@/api/endpoints/pu'

const loading = ref(false)
const error = ref<Error | null>(null)
const score = ref<AssessScore | null>(null)
const history = ref<AssessScore[]>([])
const selectedYear = ref(currentAcademicYear())
const isAll = computed(() => selectedYear.value === 'all')
const displayedYear = ref<string | null>(null)
let scoreRequest = 0
const yearOptions = computed(() => {
  const years = new Set(history.value.map((item) => item.academicYear))
  years.add(currentAcademicYear())
  return [...years].sort().reverse()
})

const dimensions = computed(() => score.value?.dimensions ?? [])
const formulaText = computed(
  () => '总分 = A×20% + B×40% + C×10% + D×10% + E×20%',
)

function scoreText(value: number | null | undefined): string {
  return value === null || value === undefined ? '—' : Number(value).toFixed(2)
}

function rankText(value: number | null | undefined): string {
  return value === null || value === undefined ? '—' : String(value)
}

function dimensionPuText(dimension: AssessScoreDimension): string {
  if (dimension.dimensionCode === 'CULTURE') return dimension.pending ? '学业成绩未录入' : '人工录入学业成绩'
  if (!dimension.puDetails?.length) return '暂无计入的 PU'
  return dimension.puDetails
    .map((item) => `${item.categoryName} ${scoreText(item.puScore)}`)
    .join('、')
}

async function loadHistory(): Promise<void> {
  try {
    history.value = await fetchMyHistory()
  } catch {
    history.value = []
  }
}

async function load(): Promise<void> {
  const request = ++scoreRequest
  const year = selectedYear.value
  loading.value = true
  error.value = null
  try {
    if (year === 'all') {
      await loadHistory()
      if (request === scoreRequest) score.value = null
    } else {
      const result = await fetchMyScore(year)
      if (request === scoreRequest) score.value = result
    }
    if (request === scoreRequest) displayedYear.value = year
  } catch (caught) {
    if (request === scoreRequest) error.value = caught instanceof Error ? caught : new Error('综测成绩加载失败')
  } finally {
    if (request === scoreRequest) loading.value = false
  }
}

function changeYear(): void {
  void load()
}

// ---------------------------------------------------------------------------
// PU 截图上传（AI 识别 → 教师审核 → 计入综测）
// ---------------------------------------------------------------------------
const toast = useToast()
const uploadDialog = ref<HTMLDialogElement | null>(null)
const uploadInput = ref<HTMLInputElement | null>(null)
const uploadYear = ref(currentAcademicYear())
const uploadFile = ref<File | null>(null)
const uploadError = ref('')
const uploading = ref(false)
const currentImport = ref<PuImportVO | null>(null)
const imports = ref<PuImportVO[]>([])
const importsLoading = ref(false)

const MAX_UPLOAD_BYTES = 10 * 1024 * 1024
let pollTimer: ReturnType<typeof setTimeout> | null = null
let pollToken = 0

function stopPolling(): void {
  if (pollTimer !== null) {
    clearTimeout(pollTimer)
    pollTimer = null
  }
  pollToken += 1
}

function statusTone(status: number): string {
  if (status === 3) return 'status-pill--ok'
  if (status === 2) return 'status-pill--warn'
  if (status === 4 || status === 5) return 'status-pill--error'
  if (status === 6) return 'status-pill--muted'
  return 'status-pill--running'
}

function importStateTone(record: PuImportVO): string {
  if (record.status === 3) return 'ok'
  if (record.status === 2) return 'warn'
  if (record.status === 4 || record.status === 5) return 'error'
  if (record.status === 6) return 'muted'
  return 'running'
}

function importStateText(record: PuImportVO): string {
  if (record.status === 0 || record.status === 1) {
    return '正在识别截图内容，通常 10~30 秒完成，可关闭弹窗稍后查看。'
  }
  if (record.status === 2) return '识别完成，等待老师审核；通过后自动计入综测。'
  if (record.status === 4) return record.reviewRemark ? `已驳回：${record.reviewRemark}` : '已驳回，请重新截图上传。'
  if (record.status === 5) return record.errorMessage ?? '识别失败，请重新截图上传。'
  if (record.status === 6) return '已被同一学年更新的截图替换，不再计入综测。'
  return ''
}

function replaceImport(next: PuImportVO): void {
  const index = imports.value.findIndex((item) => item.id === next.id)
  if (index >= 0) {
    imports.value.splice(index, 1, next)
  } else {
    imports.value.unshift(next)
  }
}

function startPolling(record: PuImportVO): void {
  stopPolling()
  if (record.status !== 0 && record.status !== 1) return
  const token = pollToken
  let attempts = 0
  const tick = async (): Promise<void> => {
    if (token !== pollToken) return
    attempts += 1
    try {
      const latest = await fetchPuImportDetail(record.id)
      if (token !== pollToken) return
      const previous = currentImport.value?.status
      currentImport.value = latest
      replaceImport(latest)
      if (latest.status === 0 || latest.status === 1) {
        if (attempts >= 40) {
          uploadError.value = '识别耗时较长，可稍后点击记录查看最新状态'
          return
        }
        pollTimer = setTimeout(tick, 2500)
        return
      }
      if (latest.status === 2 && previous !== 2) {
        toast.success('识别完成，等待老师审核')
      }
    } catch {
      if (token !== pollToken) return
      if (attempts >= 20) {
        uploadError.value = '识别状态获取失败，请稍后刷新重试'
        return
      }
      pollTimer = setTimeout(tick, 4000)
    }
  }
  pollTimer = setTimeout(tick, 1500)
}

function selectImport(record: PuImportVO): void {
  uploadError.value = ''
  currentImport.value = record
  startPolling(record)
}

async function loadImports(): Promise<void> {
  importsLoading.value = true
  try {
    imports.value = await fetchMyPuImports()
    if (currentImport.value) {
      const latest = imports.value.find((item) => item.id === currentImport.value?.id)
      if (latest) currentImport.value = latest
    }
  } catch {
    imports.value = []
  } finally {
    importsLoading.value = false
  }
}

function openUpload(): void {
  uploadError.value = ''
  uploadFile.value = null
  currentImport.value = null
  stopPolling()
  uploadYear.value = isAll.value ? currentAcademicYear() : selectedYear.value
  if (uploadInput.value) uploadInput.value.value = ''
  void loadImports()
  uploadDialog.value?.showModal()
}

function closeUpload(): void {
  uploadDialog.value?.close()
}

function onUploadClosed(): void {
  stopPolling()
  currentImport.value = null
  uploadFile.value = null
  uploadError.value = ''
}

function onFileChange(event: Event): void {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0] ?? null
  uploadError.value = ''
  uploadFile.value = null
  if (!file) return
  if (!/\.(jpe?g|png)$/i.test(file.name)) {
    uploadError.value = '仅支持 jpg / jpeg / png 格式的截图'
    input.value = ''
    return
  }
  if (file.size === 0) {
    uploadError.value = '截图文件为空，请重新选择'
    input.value = ''
    return
  }
  if (file.size > MAX_UPLOAD_BYTES) {
    uploadError.value = '截图不能超过 10MB'
    input.value = ''
    return
  }
  uploadFile.value = file
}

async function submitUpload(): Promise<void> {
  const file = uploadFile.value
  if (!file) {
    uploadError.value = '请先选择截图文件'
    return
  }
  uploading.value = true
  uploadError.value = ''
  try {
    const record = await uploadPuImport(file, uploadYear.value)
    toast.success('截图已上传，正在识别')
    replaceImport(record)
    currentImport.value = record
    uploadFile.value = null
    if (uploadInput.value) uploadInput.value.value = ''
    startPolling(record)
  } catch (caught) {
    uploadError.value = caught instanceof Error ? caught.message : '上传失败，请稍后重试'
  } finally {
    uploading.value = false
  }
}

onMounted(() => {
  void loadHistory()
  void load()
})

onBeforeUnmount(stopPolling)
</script>

<template>
  <div class="my-assess achievement-page">
    <AchievementHeader current="my-assess" title="我的综测">
      <template #actions>
        <AppButton icon="plus" @click="openUpload">上传 PU 截图</AppButton>
        <label class="year-select">
          <span class="visually-hidden">学年</span>
          <select v-model="selectedYear" @change="changeYear">
            <option value="all">全部学年</option>
            <option v-for="year in yearOptions" :key="year" :value="year">{{ year }}</option>
          </select>
        </label>
        <AppRefreshButton label="刷新我的综测" :loading="loading" @click="load" />
      </template>
    </AchievementHeader>

    <AppCard v-if="loading && displayedYear === null" class="section" compact>
      <div class="skeleton-list" aria-busy="true" aria-label="正在加载综测成绩">
        <AppSkeleton :lines="3" height="1.25rem" />
        <AppSkeleton height="7rem" variant="block" />
        <AppSkeleton height="12rem" variant="block" />
      </div>
    </AppCard>

    <AppErrorState
      v-else-if="error"
      :error="error"
      title="综测成绩加载失败"
      @retry="load"
    />

    <AppEmptyState
      v-else-if="!score && displayedYear !== 'all'"
      icon="assess"
      title="暂无综测成绩"
      description="未找到你的学生档案或该学年暂无可计分数据，请联系辅导员核对。"
    />

    <template v-else-if="displayedYear === 'all'">
      <AppEmptyState
        v-if="!history.length"
        icon="assess"
        title="暂无历年综测成绩"
        description="当前学年及历史学年尚无审核通过的 PU 截图，上传截图并通过老师审核后自动计分。"
      />
      <template v-else>
        <AppCard v-for="item in history" :key="item.academicYear" class="section" compact>
          <div class="score-hero">
            <div class="score-hero__total">
              <span>学年总分</span>
              <strong>{{ scoreText(item.totalScore) }}</strong>
              <small>{{ item.academicYear }} 学年</small>
            </div>
            <dl class="score-hero__meta">
              <div>
                <dt>班级排名</dt>
                <dd>{{ rankText(item.classRank) }}</dd>
              </div>
              <div>
                <dt>学院排名</dt>
                <dd>{{ rankText(item.collegeRank) }}</dd>
              </div>
              <div>
                <dt>计入 PU</dt>
                <dd>{{ scoreText(item.puTotal) }}</dd>
              </div>
              <div>
                <dt>学院 / 班级</dt>
                <dd>{{ item.collegeName ?? '—' }} · {{ item.className ?? '未分班' }}</dd>
              </div>
            </dl>
          </div>
        </AppCard>
        <p class="formula__note">历史名次按当前在册学生重算，仅供趋势参考。</p>
      </template>
    </template>

    <template v-else-if="score">
      <AppCard class="section" compact>
        <div class="score-hero">
          <div class="score-hero__total">
            <span>当前总分</span>
            <strong>{{ scoreText(score.totalScore) }}</strong>
            <small>{{ score.academicYear }} 学年</small>
          </div>
          <dl class="score-hero__meta">
            <div>
              <dt>班级排名</dt>
              <dd>{{ rankText(score.classRank) }}</dd>
            </div>
            <div>
              <dt>学院排名</dt>
              <dd>{{ rankText(score.collegeRank) }}</dd>
            </div>
            <div>
              <dt>计入 PU</dt>
              <dd>{{ scoreText(score.puTotal) }}</dd>
            </div>
            <div>
              <dt>学院 / 班级</dt>
              <dd>{{ score.collegeName ?? '—' }} · {{ score.className ?? '未分班' }}</dd>
            </div>
          </dl>
        </div>
      </AppCard>

      <p class="formula">{{ formulaText }}</p>

      <AppCard class="section" divided>
        <template #title>五维构成</template>
        <template #description>排名随审核通过的截图 PU 实时变化。</template>

        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>维度</th>
                <th>权重</th>
                <th>基础分</th>
                <th>原始分 / 学业成绩</th>
                <th>维度得分</th>
                <th>加权得分</th>
                <th>成绩来源 / PU 构成</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="dimension in dimensions" :key="dimension.dimensionCode">
                <td>
                  <span class="letter">{{ dimension.letter }}</span>
                  <strong>{{ dimension.dimensionCode === 'CULTURE' ? '学业成绩' : dimension.dimensionName }}</strong>
                  <small v-if="dimension.pending">学业成绩未录入，暂按 0 分计入</small>
                </td>
                <td>{{ dimension.weight }}%</td>
                <td>{{ scoreText(dimension.baseScore) }}</td>
                <td>{{ scoreText(dimension.rawValue) }}</td>
                <td><strong>{{ scoreText(dimension.score) }}</strong></td>
                <td>{{ scoreText(dimension.weightedScore) }}</td>
                <td>{{ dimensionPuText(dimension) }}</td>
              </tr>
            </tbody>
          </table>
        </div>

        <p class="table-note">
          A/C/D/E 只统计审核通过的 PU 截图；B 使用已录入的最终成绩。「其它」类别不计入五维；PU 分数不折算、不封顶。
        </p>
      </AppCard>
    </template>

    <dialog ref="uploadDialog" class="pu-dialog" @cancel.prevent="closeUpload" @close="onUploadClosed">
      <div class="pu-dialog__shell">
        <header class="pu-dialog__header">
          <h2>上传 PU 截图</h2>
        </header>

        <div class="pu-dialog__body">
          <section class="upload-panel">
            <label class="upload-field">
              <span>截图学年</span>
              <select v-model="uploadYear" :disabled="uploading">
                <option v-for="year in yearOptions" :key="year" :value="year">{{ year }}</option>
              </select>
            </label>
            <label class="upload-field upload-field--file">
              <span>PU 截图</span>
              <input
                ref="uploadInput"
                type="file"
                accept=".jpg,.jpeg,.png,image/jpeg,image/png"
                :disabled="uploading"
                @change="onFileChange"
              />
              <small>
                {{
                  uploadFile
                    ? `${uploadFile.name}（${formatFileSize(uploadFile.size)}）`
                    : '仅支持 jpg / jpeg / png，单张不超过 10MB'
                }}
              </small>
            </label>
            <AppButton :loading="uploading" :disabled="!uploadFile" @click="submitUpload">
              上传并识别
            </AppButton>
          </section>

          <p class="upload-note">
            请上传「我的 PU」中<strong>具体学年</strong>的完整长截图（含姓名、学号与 9 类分数）。
            「全部」累计截图无法归属到单一学年，请切换学年后重新截图。
          </p>
          <p v-if="uploadError" class="upload-error" role="alert">{{ uploadError }}</p>

          <section v-if="currentImport" class="record-panel">
            <header class="record-panel__head">
              <div>
                <h3>{{ currentImport.academicYear }} 学年识别结果</h3>
                <p>{{ formatDateTime(currentImport.createTime) }} 上传 · {{ currentImport.fileName ?? '截图' }}</p>
              </div>
              <span class="status-pill" :class="statusTone(currentImport.status)">
                {{ currentImport.statusText ?? '—' }}
              </span>
            </header>

            <p
              v-if="importStateText(currentImport)"
              class="record-panel__state"
              :class="`record-panel__state--${importStateTone(currentImport)}`"
              aria-live="polite"
            >
              {{ importStateText(currentImport) }}
            </p>

            <dl class="record-facts">
              <div><dt>识别学年</dt><dd>{{ currentImport.detectedYear ?? '—' }}</dd></div>
              <div><dt>识别姓名</dt><dd>{{ currentImport.detectedName ?? '—' }}</dd></div>
              <div><dt>识别学号</dt><dd>{{ currentImport.detectedNo ?? '—' }}</dd></div>
              <div><dt>PU 总分</dt><dd>{{ scoreText(currentImport.totalPu) }}</dd></div>
            </dl>
            <p v-if="currentImport.identityMessage" class="record-panel__identity">
              身份核对：{{ currentImport.identityMessage }}
            </p>

            <div v-if="currentImport.categories?.length" class="record-table-wrap">
              <table class="record-table">
                <thead>
                  <tr>
                    <th>类别</th>
                    <th>PU 分数</th>
                    <th>计入维度</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="item in currentImport.categories" :key="item.puCategory">
                    <td>{{ item.puCategory }}. {{ item.categoryName }}</td>
                    <td>{{ scoreText(item.puScore) }}</td>
                    <td>{{ item.dimensionName }}</td>
                  </tr>
                </tbody>
              </table>
            </div>

            <a class="record-panel__link" :href="currentImport.fileUrl" target="_blank" rel="noopener">
              查看原截图
            </a>
          </section>

          <section class="record-history">
            <header class="record-history__head">
              <h3>我的上传记录</h3>
              <AppButton size="s" variant="ghost" :loading="importsLoading" @click="loadImports">
                刷新
              </AppButton>
            </header>
            <p v-if="importsLoading" class="record-history__empty">正在加载…</p>
            <p v-else-if="!imports.length" class="record-history__empty">暂无上传记录。</p>
            <div v-else class="record-list">
              <button
                v-for="item in imports"
                :key="item.id"
                type="button"
                class="record-item"
                :class="{ 'record-item--active': currentImport?.id === item.id }"
                @click="selectImport(item)"
              >
                <span class="record-item__year">{{ item.academicYear }}</span>
                <span class="status-pill" :class="statusTone(item.status)">
                  {{ item.statusText ?? '—' }}
                </span>
                <span class="record-item__meta">
                  {{ formatDateTime(item.createTime) }} · 总分 {{ scoreText(item.totalPu) }}
                </span>
              </button>
            </div>
          </section>
        </div>

        <footer class="pu-dialog__footer">
          <p>同一学年再次通过审核会替换旧记录；驳回或识别失败后可重新上传。</p>
          <AppButton @click="closeUpload">关闭</AppButton>
        </footer>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.my-assess {
  width: 100%;
  max-width: none;
  min-width: 0;
}

.section {
  margin-bottom: var(--space-4);
}

.year-select select {
  min-height: 2.25rem;
  padding: 0 var(--space-3);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

.skeleton-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.score-hero {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-6);
  align-items: center;
}

.score-hero__total {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  align-items: flex-start;
  min-width: 12rem;
  padding: var(--space-4) var(--space-5);
  color: var(--color-brand);
  background: var(--color-brand-weak);
  border-radius: var(--radius-m);
}

.score-hero__total span {
  font-size: var(--font-size-s);
}

.score-hero__total strong {
  font-size: var(--font-size-3xl);
  line-height: 1;
}

.score-hero__total small {
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}

.score-hero__meta {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-5);
  margin: 0;
}

.score-hero__meta > div {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
}

.score-hero__meta dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.score-hero__meta dd {
  margin: 0;
  color: var(--color-text-primary);
  font-size: var(--font-size-m);
}

.formula {
  margin: 0 0 var(--space-2);
  padding: var(--space-3) var(--space-4);
  color: var(--color-brand);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-semibold);
  background: var(--color-brand-weak);
  border-radius: var(--radius-s);
}

.formula__note {
  margin: 0 0 var(--space-4);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.table-wrap {
  overflow-x: auto;
}

table {
  width: 100%;
  min-width: 52rem;
  border-collapse: collapse;
}

th,
td {
  padding: var(--space-3);
  text-align: left;
  vertical-align: middle;
  border-bottom: 1px solid var(--color-border-subtle);
}

th {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  white-space: nowrap;
}

td {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

td strong {
  color: var(--color-text-primary);
}

td small {
  display: block;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.letter {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 1.5rem;
  height: 1.5rem;
  margin-right: var(--space-2);
  color: var(--color-brand);
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-semibold);
  background: var(--color-brand-weak);
  border-radius: var(--radius-s);
}

.table-note {
  margin: var(--space-3) 0 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

/* ---------------------------------------------------------------------------
 * PU 截图上传弹窗
 * ------------------------------------------------------------------------- */
.pu-dialog {
  width: min(62rem, calc(100vw - var(--space-6)));
  max-height: calc(100dvh - var(--space-6));
  padding: 0;
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-3);
}

.pu-dialog::backdrop {
  background: var(--color-bg-overlay);
}

.pu-dialog__shell {
  display: flex;
  flex-direction: column;
  max-height: inherit;
}

.pu-dialog__header,
.pu-dialog__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-4) var(--space-5);
}

.pu-dialog__header {
  border-bottom: 1px solid var(--color-border-subtle);
}

.pu-dialog__header h2 {
  margin: 0;
  font-size: var(--font-size-l);
  font-weight: var(--font-weight-semibold);
}

.pu-dialog__body {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
  padding: var(--space-4) var(--space-5);
  overflow-y: auto;
}

.pu-dialog__footer {
  border-top: 1px solid var(--color-border-subtle);
}

.pu-dialog__footer p {
  margin: 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.upload-panel {
  display: flex;
  flex-wrap: wrap;
  align-items: end;
  gap: var(--space-3);
}

.upload-field {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  min-width: min(12rem, 100%);
  flex: 1 1 14rem;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
}

.upload-field select {
  min-height: 40px;
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

.upload-field input[type='file'] {
  min-height: 40px;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.upload-field small {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-regular);
}

.upload-note {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.upload-error {
  margin: 0;
  padding: var(--space-2) var(--space-3);
  color: var(--color-danger-text);
  font-size: var(--font-size-s);
  background: var(--color-danger-weak);
  border-radius: var(--radius-s);
}

.status-pill {
  display: inline-flex;
  align-items: center;
  padding: 2px var(--space-2);
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-medium);
  white-space: nowrap;
  border-radius: var(--radius-pill);
}

.status-pill--ok {
  color: var(--color-success-text);
  background: var(--color-success-weak);
}

.status-pill--warn {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.status-pill--error {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.status-pill--muted {
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
}

.status-pill--running {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.record-panel {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  padding: var(--space-4);
  background: var(--color-bg-canvas);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
}

.record-panel__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
}

.record-panel__head h3,
.record-history__head h3 {
  margin: 0;
  font-size: var(--font-size-m);
  font-weight: var(--font-weight-semibold);
}

.record-panel__head p {
  margin: var(--space-1) 0 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.record-panel__state {
  margin: 0;
  padding: var(--space-2) var(--space-3);
  font-size: var(--font-size-s);
  border-radius: var(--radius-s);
}

.record-panel__state--ok {
  color: var(--color-success-text);
  background: var(--color-success-weak);
}

.record-panel__state--warn {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.record-panel__state--error {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.record-panel__state--muted {
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
}

.record-panel__state--running {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.record-panel__identity {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}

.record-panel__link {
  align-self: flex-start;
  color: var(--color-brand);
  font-size: var(--font-size-s);
  text-decoration: none;
}

.record-panel__link:hover {
  text-decoration: underline;
}

.record-facts {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(8rem, 1fr));
  gap: var(--space-3);
  margin: 0;
}

.record-facts dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.record-facts dd {
  margin: var(--space-1) 0 0;
  color: var(--color-text-primary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
}

.record-table-wrap {
  overflow-x: auto;
}

.record-table {
  min-width: 100%;
}

.record-table th,
.record-table td {
  padding: var(--space-2) var(--space-3);
  font-size: var(--font-size-xs);
}

.record-history {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.record-history__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
}

.record-history__empty {
  margin: 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.record-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.record-item {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
  width: 100%;
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-secondary);
  text-align: left;
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s);
  cursor: pointer;
}

.record-item:hover {
  border-color: var(--color-border-control);
}

.record-item--active {
  background: var(--color-brand-weak);
  border-color: var(--color-brand);
}

.record-item__year {
  color: var(--color-text-primary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-semibold);
}

.record-item__meta {
  margin-left: auto;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

@media (max-width: 767px) {
  .score-hero,
  .score-hero__meta {
    flex-direction: column;
    align-items: flex-start;
    gap: var(--space-3);
  }

  .pu-dialog__header,
  .pu-dialog__footer,
  .record-panel__head {
    flex-direction: column;
    align-items: flex-start;
  }

  .record-item__meta {
    width: 100%;
    margin-left: 0;
  }
}
</style>
