<script setup lang="ts">
/**
 * 系统管理 → 知识库管理（紧凑版）。
 *
 * 【页面取舍】把"上传大容器"压成一个按钮，标题/说明/状态条全部移除：
 *  - 上传入口放在列表工具栏，点按钮选文件即传；
 *  - 上传进度与解析状态只在"有任务"时出现，占一行；
 *  - 主体只留文档列表，检索测试缩成一张小卡片。
 * 省下来的纵向空间交给列表，一屏能看到更多文档。
 */
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { AbortError } from '@/api/http'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import {
  deleteKnowledge,
  publishKnowledge,
  listKnowledge,
  searchKnowledge,
  uploadKnowledge,
  type AiChatSource,
  type AiKnowledgeDoc,
} from '@/api/endpoints/ai'

const ALLOWED_EXT = ['txt', 'md', 'markdown', 'csv', 'json', 'log', 'xlsx', 'xls', 'docx', 'doc', 'pdf']
const MAX_SIZE = 10 * 1024 * 1024

const toast = useToast()
const confirm = useConfirm()

const rows = ref<AiKnowledgeDoc[]>([])
const total = ref(0)
const loading = ref(false)
const settled = ref(false)
const keyword = ref('')
const status = ref<number | null>(null)
const pageNum = ref(1)
const pageSize = ref(10)

const publicationBusy = ref<number | null>(null)
const uploading = ref(false)
const uploadPct = ref(0)
const uploadName = ref('')
const activeDoc = ref<AiKnowledgeDoc | null>(null)
const fileInput = ref<HTMLInputElement | null>(null)
const uploadCtrl = ref<AbortController | null>(null)

const searchKeyword = ref('')
const searchResults = ref<AiChatSource[]>([])
const searching = ref(false)
const searchDialogRef = ref<HTMLDialogElement | null>(null)

let pollTimer: number | null = null
let listRequest = 0

const hasPending = computed(() => rows.value.some((row) => row.status === 0 || row.status === 1))

/** 0 接收 / 1 分块 / 2 入库 / 3 完成 */
const stageIndex = computed(() => {
  const doc = activeDoc.value
  if (!doc) return 0
  if (doc.status === 2) return 3
  if (doc.status === 3) return 2
  if (doc.status === 1) return 1
  return 0
})

async function reload(silent = false): Promise<void> {
  if (silent && loading.value) return
  const request = ++listRequest
  if (!silent) loading.value = true
  try {
    const page = await listKnowledge({
      keyword: keyword.value.trim(),
      status: status.value,
      pageNum: pageNum.value,
      pageSize: pageSize.value,
    })
    if (request !== listRequest) return
    rows.value = page?.records ?? []
    total.value = page?.total ?? 0
    settled.value = true
    if (activeDoc.value) {
      const fresh = rows.value.find((row) => row.id === activeDoc.value?.id)
      if (fresh) activeDoc.value = fresh
    }
    if (hasPending.value) {
      startPolling()
    } else {
      stopPolling()
    }
  } catch {
    // 全局 http 层已提示
  } finally {
    if (request === listRequest) loading.value = false
  }
}

function startPolling(): void {
  if (pollTimer != null) return
  pollTimer = window.setInterval(() => {
    void reload(true)
  }, 1500)
}

function stopPolling(): void {
  if (pollTimer != null) {
    window.clearInterval(pollTimer)
    pollTimer = null
  }
}

function pickFile(): void {
  fileInput.value?.click()
}

function onFileChange(event: Event): void {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (file) void upload(file)
}

function extOf(name: string): string {
  const index = name.lastIndexOf('.')
  return index < 0 ? '' : name.slice(index + 1).toLowerCase()
}

async function upload(file: File): Promise<void> {
  if (uploading.value) return
  const ext = extOf(file.name)
  if (!ALLOWED_EXT.includes(ext)) {
    toast.warning('支持 txt / md / csv / json / log / xlsx / xls / docx / doc / pdf；扫描件 PDF 暂不支持')
    return
  }
  if (file.size > MAX_SIZE) {
    toast.warning('文件超过 10MB，请拆分后上传')
    return
  }

  uploading.value = true
  uploadPct.value = 0
  uploadName.value = file.name
  activeDoc.value = null
  uploadCtrl.value = new AbortController()

  try {
    const docId = await uploadKnowledge(
      file,
      (percent) => {
        uploadPct.value = percent
      },
      uploadCtrl.value.signal,
    )
    toast.success('文件已接收，正在后台解析')
    await reload()
    const doc = rows.value.find((row) => row.id === docId)
    if (doc) activeDoc.value = doc
    startPolling()
  } catch (error) {
    if (error instanceof AbortError) {
      toast.info('已取消上传')
    } else {
      toast.error(error instanceof Error ? error.message : '上传失败')
    }
  } finally {
    uploading.value = false
    uploadCtrl.value = null
  }
}

function cancelUpload(): void {
  uploadCtrl.value?.abort()
}

async function setPublication(row: AiKnowledgeDoc): Promise<void> {
  if (publicationBusy.value !== null) return
  const publish = row.chatPublished !== 1
  if (publish && !await confirm.ask({
    title: '发布到公共问答',
    message: '请确认此文档仅含可供所有登录用户查看的制度、流程等公共资料，不含学生档案、个人业务记录、电话、账户、家庭地址或证明材料。发布后学生也能检索。',
    confirmText: '确认审核并发布',
  })) return
  publicationBusy.value = row.id
  try {
    await publishKnowledge(row.id, publish)
    toast.success(publish ? '已发布到公共问答' : '已撤回公共问答')
    await reload()
  } catch { /* unified API notifications */ }
  finally { publicationBusy.value = null }
}

async function remove(row: AiKnowledgeDoc): Promise<void> {
  const confirmed = await confirm.ask({
    title: '删除知识库文档',
    message: `确定删除「${row.docName}」吗？其分块与向量会一并清理，删除后无法恢复。`,
    tone: 'danger',
    confirmText: '删除',
  })
  if (!confirmed) return
  try {
    await deleteKnowledge(row.id)
    toast.success('已删除')
    if (activeDoc.value?.id === row.id) activeDoc.value = null
    await reload()
  } catch {
    // 全局提示
  }
}

async function doSearch(): Promise<void> {
  const value = searchKeyword.value.trim()
  if (!value || searching.value) return
  searching.value = true
  try {
    searchResults.value = (await searchKnowledge(value, 5)) ?? []
  } catch {
    searchResults.value = []
  } finally {
    searching.value = false
  }
}

function closeSearchDialog(): void {
  searchDialogRef.value?.close()
}

function openSearchDialog(): void {
  searchDialogRef.value?.showModal()
}

function formatSize(bytes: number): string {
  if (!bytes) return '0 B'
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(2)} MB`
}

function applyFilter(): void {
  pageNum.value = 1
  void reload()
}

function prevPage(): void {
  if (pageNum.value <= 1) return
  pageNum.value -= 1
  void reload()
}

function nextPage(): void {
  const last = Math.max(1, Math.ceil(total.value / pageSize.value))
  if (pageNum.value >= last) return
  pageNum.value += 1
  void reload()
}

onMounted(() => {
  void reload()
})

onBeforeUnmount(() => {
  stopPolling()
  uploadCtrl.value?.abort()
})
</script>

<template>
  <div class="crud-page">
    <!-- 主体：文档列表 + 上传按钮 -->
    <AppCard :divided="true" :aria-busy="loading">
      <template #title>文档列表</template>
      <template #actions>
        <AppButton size="s" variant="primary" icon="plus" @click="pickFile">上传文档</AppButton>
        <AppButton size="s" icon="compass" @click="openSearchDialog">检索测试</AppButton>
      </template>

      <form class="filter-bar filter-bar--wrap filter-bar--surface knowledge-filter" role="search" @submit.prevent="applyFilter">
        <label class="advanced-filter filter-bar__search">
          <span class="visually-hidden">文档名称</span>
          <input v-model="keyword" type="search" placeholder="按名称搜索" />
        </label>
        <label class="advanced-filter">
          <span class="visually-hidden">入库状态</span>
          <select v-model="status" class="field-select" @change="applyFilter">
            <option :value="null">全部状态</option>
            <option :value="0">排队中</option>
            <option :value="1">解析中</option>
            <option :value="2">已入库</option>
            <option :value="3">失败</option>
          </select>
        </label>
        <AppButton type="submit" variant="primary" icon="search">查询</AppButton>
      </form>

      <input
        ref="fileInput"
        class="hidden-file"
        type="file"
        accept=".txt,.md,.markdown,.csv,.json,.log,.xlsx,.xls,.docx,.doc,.pdf"
        @change="onFileChange"
      />

      <!-- 上传进度：仅传输中显示一行 -->
      <div v-if="uploading" class="progress" role="progressbar" :aria-valuenow="uploadPct" aria-valuemin="0" aria-valuemax="100">
        <span class="progress__name">{{ uploadName }}</span>
        <span class="progress__track"><i :style="{ width: `${uploadPct}%` }" /></span>
        <span class="progress__pct">{{ uploadPct }}%</span>
        <button type="button" class="link-btn" @click="cancelUpload">取消</button>
      </div>

      <!-- 解析状态：仅本次上传后显示一行 -->
      <div v-else-if="activeDoc" class="stage">
        <span class="dot" :class="`dot--${activeDoc.status}`" aria-hidden="true" />
        <span class="stage__name">{{ activeDoc.docName }}</span>
        <span class="stage__state">{{ activeDoc.statusLabel }}</span>
        <span class="stage__steps" aria-hidden="true">
          <i
            v-for="(label, index) in ['接收', '分块', '入库']"
            :key="label"
            :title="label"
            :class="{
              'stage__step--done': stageIndex > index,
              'stage__step--active': stageIndex === index && activeDoc.status !== 3,
            }"
          />
        </span>
        <span v-if="activeDoc.errorMsg" class="stage__warn">{{ activeDoc.errorMsg }}</span>
        <button type="button" class="link-btn" @click="activeDoc = null">知道了</button>
      </div>

      <AppSkeleton v-if="loading && !settled" :lines="5" height="2.5rem" />
      <div v-else-if="!rows.length" class="state-line">还没有文档，点右上角「上传文档」添加。</div>
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th>文档</th>
              <th>大小</th>
              <th>分块</th>
              <th>状态</th>
              <th>上传时间</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>
                <strong>{{ row.docName }}</strong>
                <small>{{ row.fileName }}</small>
              </td>
              <td>{{ formatSize(row.fileSize) }}</td>
              <td>{{ row.chunkCount }}</td>
              <td>
                <span class="status">
                  <span class="dot" :class="`dot--${row.status}`" aria-hidden="true" />
                  {{ row.statusLabel }}
                </span>
                <small>{{ row.chatPublished === 1 ? '已发布到公共问答' : '未发布，不参与对话' }}</small>
                <small v-if="row.errorMsg">{{ row.errorMsg }}</small>
              </td>
              <td>{{ row.createTime?.replace('T', ' ').slice(0, 16) ?? '-' }}</td>
              <td>
                <div class="crud-row-actions">
                  <AppButton v-if="row.status === 2" size="s" :disabled="loading || publicationBusy !== null" :loading="publicationBusy === row.id" @click="setPublication(row)">{{ row.chatPublished === 1 ? '撤回发布' : '审核发布' }}</AppButton>
                  <AppButton size="s" variant="danger" :disabled="loading" @click="remove(row)">删除</AppButton>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <footer v-if="total > pageSize" class="pager">
        <AppButton size="s" :disabled="loading || pageNum <= 1" @click="prevPage">上一页</AppButton>
        <span>第 {{ pageNum }} 页 / 共 {{ Math.ceil(total / pageSize) }} 页</span>
        <AppButton size="s" :disabled="loading || pageNum >= Math.ceil(total / pageSize)" @click="nextPage">下一页</AppButton>
      </footer>
    </AppCard>

    <!-- 检索测试：从工具栏按钮打开，不占列表空间 -->
    <dialog ref="searchDialogRef" class="crud-dialog search-dialog">
      <div class="crud-dialog__body">
        <header class="crud-dialog__header">
          <div>
            <h2 class="crud-dialog__title">检索测试</h2>
            <p class="crud-dialog__desc">与智能助手使用同一套检索逻辑，验证资料是否被正确命中。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeSearchDialog">×</button>
        </header>

        <div class="search-row">
          <input
            v-model="searchKeyword"
            class="field-input"
            placeholder="输入一句自然语言问题，如：困难补助怎么申请"
            @keydown.enter="doSearch"
          />
          <AppButton variant="primary" :loading="searching" @click="doSearch">检索</AppButton>
        </div>

        <div v-if="searchResults.length" class="hits">
          <article v-for="(hit, index) in searchResults" :key="hit.docName + index" class="hit">
            <header class="hit__head">
              <span class="hit__rank">{{ index + 1 }}</span>
              <strong>{{ hit.docName }}</strong>
              <span class="hit__score">{{ Math.round((hit.score ?? 0) * 100) }}%</span>
            </header>
            <p class="hit__text">{{ hit.snippet }}</p>
          </article>
        </div>
        <p v-else-if="searchKeyword && !searching" class="state-line">没有命中片段，试试更具体的关键词。</p>
        <p v-else-if="!searching" class="state-line">输入问题后点击「检索」。</p>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.knowledge-filter { margin-block-end: var(--space-4); }
.crud-page {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

/* 工具栏输入保持紧凑，把宽度留给表格 */
.field-input {
  width: 11rem;
  min-height: 2rem;
  padding: 0 var(--space-2);
  font: inherit;
  font-size: var(--font-size-s);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

.field-input:focus-visible,
.field-select:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
}

.field-select {
  min-height: 2rem;
  padding: 0 var(--space-2);
  font-size: var(--font-size-s);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

.hidden-file {
  display: none;
}

/* --- 上传进度：单行 --- */
.progress {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-bottom: var(--space-3);
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
}

.progress__name {
  max-width: 11rem;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.progress__track {
  position: relative;
  flex: 1 1 auto;
  height: 0.35rem;
  overflow: hidden;
  background: var(--color-bg-sunken);
  border-radius: var(--radius-pill);
}

.progress__track i {
  display: block;
  height: 100%;
  background: var(--color-brand);
  border-radius: inherit;
  transition: width var(--duration-local) var(--curve-decelerate);
  position: relative;
}

/* 扫光：传输中即使百分比暂缓也有"正在发生"的反馈 */
.progress__track i::after {
  content: '';
  position: absolute;
  inset: 0;
  background: linear-gradient(100deg, transparent 20%, var(--color-bg-surface) 50%, transparent 80%);
  opacity: 0.4;
  animation: sweep 1.25s linear infinite;
}

@keyframes sweep {
  from {
    transform: translateX(-100%);
  }
  to {
    transform: translateX(100%);
  }
}

.progress__pct {
  font-variant-numeric: tabular-nums;
  color: var(--color-brand);
}

/* --- 解析状态：单行 --- */
.stage {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-bottom: var(--space-3);
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
}

.stage__name {
  max-width: 12rem;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--color-text-primary);
}

.stage__state {
  color: var(--color-text-tertiary);
}

.stage__steps {
  display: inline-flex;
  gap: 4px;
}

.stage__steps i {
  width: 0.4rem;
  height: 0.4rem;
  border-radius: var(--radius-pill);
  background: var(--color-border-subtle);
}

.stage__step--done {
  background: var(--color-success);
}

.stage__step--active {
  background: var(--color-brand);
  animation: dot-pulse 1.2s ease-in-out infinite;
}

@keyframes dot-pulse {
  0%,
  100% {
    opacity: 1;
    box-shadow: 0 0 0 0 var(--color-brand-weak);
  }
  50% {
    opacity: 0.55;
    box-shadow: 0 0 0 0.25rem var(--color-brand-weak);
  }
}

.stage__warn {
  color: var(--color-warning-text);
}

.link-btn {
  margin-left: auto;
  padding: 0;
  color: var(--color-brand);
  background: transparent;
  border: 0;
  cursor: pointer;
  font-size: var(--font-size-xs);
}

/* --- 状态点 --- */
.status {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  white-space: nowrap;
}

.dot {
  width: 0.4rem;
  height: 0.4rem;
  flex: none;
  border-radius: var(--radius-pill);
  background: var(--color-text-tertiary);
}

.dot--1 {
  background: var(--color-brand);
  animation: dot-pulse 1.2s ease-in-out infinite;
}

.dot--2 {
  background: var(--color-success);
}

.dot--3 {
  background: var(--color-danger);
}

/* --- 检索测试（弹窗） --- */
.search-dialog {
  width: min(40rem, calc(100vw - 2rem));
}

.search-dialog .state-line {
  padding: var(--space-3) 0 0;
}

.search-row {
  display: flex;
  gap: var(--space-2);
  align-items: center;
}

.search-row .field-input {
  width: auto;
  flex: 1 1 auto;
}

.hits {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin-top: var(--space-3);
}

.hit {
  padding: var(--space-2) var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.hit__head {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  font-size: var(--font-size-s);
}

.hit__rank {
  display: grid;
  place-items: center;
  width: 1.1rem;
  height: 1.1rem;
  color: var(--color-text-inverse);
  background: var(--color-brand);
  border-radius: var(--radius-pill);
  font-size: var(--font-size-xs);
}

.hit__score {
  margin-left: auto;
  color: var(--color-text-secondary);
  font-variant-numeric: tabular-nums;
}

.hit__text {
  margin: var(--space-1) 0 0;
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
  color: var(--color-text-secondary);
}

.state-line {
  padding: var(--space-4) 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.pager {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: var(--space-3);
  margin-top: var(--space-4);
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
}

@media (prefers-reduced-motion: reduce) {
  .progress__track i::after,
  .dot--1,
  .stage__step--active {
    animation: none;
  }
}
</style>
