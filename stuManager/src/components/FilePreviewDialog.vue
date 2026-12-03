<script setup lang="ts">
/**
 * 附件在线预览弹窗，兼容远程附件和浏览器内存中的本地 File。
 * 本地预览不重复上传；纯文本直接展示，图片支持缩放，关闭时释放临时地址。
 *
 * 浏览器原生只能内联渲染图片与 PDF：图片直接展示，PDF 用 iframe（后端 inline=1）。
 * Word/Excel 由前端库解析后渲染（docx-preview / exceljs，按需动态加载，不进首屏包）；
 * 旧版 .doc/.xls 与压缩包浏览器无法解析，引导下载查看。
 */
import { nextTick, onBeforeUnmount, ref, shallowRef } from 'vue'

import AppButton from '@/components/AppButton.vue'
import { API_BASE } from '@/api/http'
import type { NoticeFileLike } from '@/utils/noticeFile'
import { downloadUrl, previewUrl } from '@/utils/noticeFile'

type PreviewState = 'loading' | 'ready' | 'error' | 'unsupported'
type PreviewKind = 'image' | 'pdf' | 'docx' | 'xlsx' | 'text' | 'unsupported'

const dialogRef = ref<HTMLDialogElement | null>(null)
const file = ref<NoticeFileLike | null>(null)
const kind = ref<PreviewKind>('unsupported')
const state = ref<PreviewState>('loading')
const errorMessage = ref('')
const textContent = ref('')
const textTruncated = ref(false)
const imageZoom = ref(1)
let localUrl: string | null = null

const docxContainer = ref<HTMLElement | null>(null)
const sheetContainer = ref<HTMLElement | null>(null)
const sheetTabs = shallowRef<Array<{ id: number; name: string }>>([])
const activeSheetId = ref(0)
const sheetTruncated = ref(false)
let workbookRef: import('exceljs').Workbook | null = null
let requestToken = 0

const MAX_TEXT_BYTES = 256 * 1024
const MAX_PREVIEW_ROWS = 500
const MAX_PREVIEW_COLS = 50

function fileExt(name: string): string {
  const dot = name.lastIndexOf('.')
  return dot > 0 ? name.slice(dot + 1).toLowerCase() : ''
}

function detectKind(name: string): PreviewKind {
  const ext = fileExt(name)
  if (['jpg', 'jpeg', 'png', 'gif', 'webp', 'bmp'].includes(ext)) return 'image'
  if (ext === 'pdf') return 'pdf'
  if (ext === 'docx') return 'docx'
  if (ext === 'xlsx') return 'xlsx'
  if (['md', 'markdown', 'txt', 'csv', 'json', 'log'].includes(ext)) return 'text'
  return 'unsupported'
}

/** 本地文件走 API 前缀；上传返回的地址可能已含 context-path，避免重复拼接；OSS 绝对地址原样请求。 */
async function fetchBlob(url: string): Promise<Blob> {
  const target = /^https?:\/\//i.test(url)
    ? url
    : url === API_BASE || url.startsWith(`${API_BASE}/`)
      ? url
      : `${API_BASE}${url}`
  const response = await fetch(target, { credentials: 'include' })
  if (!response.ok) throw new Error(`文件加载失败（HTTP ${response.status}）`)
  return response.blob()
}

async function open(target: NoticeFileLike, source?: Blob): Promise<void> {
  const token = ++requestToken
  releaseLocalUrl()
  if (source) localUrl = URL.createObjectURL(source)
  file.value = { ...target, url: localUrl ?? target.url }
  kind.value = detectKind(target.name || target.url)
  state.value = kind.value === 'unsupported' ? 'unsupported' : 'loading'
  errorMessage.value = ''
  textContent.value = ''
  textTruncated.value = false
  imageZoom.value = 1
  sheetTabs.value = []
  activeSheetId.value = 0
  sheetTruncated.value = false
  workbookRef = null
  void nextTick(() => {
    if (token !== requestToken || !file.value) return
    if (!dialogRef.value?.open) dialogRef.value?.showModal()
  })
  if (kind.value === 'image' || kind.value === 'pdf' || kind.value === 'unsupported') {
    state.value = kind.value === 'unsupported' ? 'unsupported' : 'ready'
    return
  }
  try {
    const blob = source ?? await fetchBlob(target.url)
    if (token !== requestToken) return
    if (kind.value === 'docx') await renderDocx(blob, token)
    else if (kind.value === 'xlsx') await renderXlsx(blob, token)
    else {
      const content = await blob.slice(0, MAX_TEXT_BYTES).text()
      if (token !== requestToken) return
      textContent.value = content
      textTruncated.value = blob.size > MAX_TEXT_BYTES
    }
    if (token === requestToken) state.value = 'ready'
  } catch (caught) {
    if (token !== requestToken) return
    errorMessage.value = caught instanceof Error ? caught.message : '文件加载失败，请稍后重试'
    state.value = 'error'
  }
}

/** 聊天附件只使用浏览器内存中的原文件，不重复上传，也不写入持久化存储。 */
function openLocal(source: File): Promise<void> {
  const blob = fileExt(source.name) === 'pdf' && source.type !== 'application/pdf'
    ? new Blob([source], { type: 'application/pdf' }) : source
  return open({ name: source.name, url: '' }, blob)
}

function releaseLocalUrl(): void {
  if (localUrl) URL.revokeObjectURL(localUrl)
  localUrl = null
}

function zoomImage(delta: number): void {
  imageZoom.value = Math.max(0.25, Math.min(4, imageZoom.value + delta))
}

async function renderDocx(blob: Blob, token: number): Promise<void> {
  const { renderAsync } = await import('docx-preview')
  if (token !== requestToken) return
  const container = document.createElement('div')
  await renderAsync(blob, container, undefined, {
    className: 'docx',
    inWrapper: true,
    breakPages: true,
    ignoreWidth: false,
    ignoreHeight: false,
    useBase64URL: true,
  })
  await nextTick()
  if (token === requestToken && docxContainer.value) docxContainer.value.replaceChildren(...container.childNodes)
}

async function renderXlsx(blob: Blob, token: number): Promise<void> {
  const excelModule = await import('exceljs')
  if (token !== requestToken) return
  const ExcelJS = ((excelModule as unknown as { default?: typeof excelModule }).default ??
    excelModule) as typeof excelModule
  const workbook = new ExcelJS.Workbook()
  await workbook.xlsx.load(await blob.arrayBuffer())
  if (token !== requestToken) return
  workbookRef = workbook
  sheetTabs.value = workbook.worksheets.map((sheet) => ({ id: sheet.id, name: sheet.name }))
  activeSheetId.value = workbook.worksheets[0]?.id ?? 0
  await nextTick()
  if (token === requestToken) renderSheet(activeSheetId.value)
}

function pad(value: number): string {
  return String(value).padStart(2, '0')
}

/** ExcelJS 对未套用日期格式的单元格会退回 Date.toString()，这里统一成 YYYY-MM-DD[ HH:mm]。 */
function cellText(cell: import('exceljs').Cell): string {
  const value = cell.value
  if (value instanceof Date) {
    const date = `${value.getFullYear()}-${pad(value.getMonth() + 1)}-${pad(value.getDate())}`
    const hasTime = value.getHours() || value.getMinutes() || value.getSeconds()
    return hasTime ? `${date} ${pad(value.getHours())}:${pad(value.getMinutes())}` : date
  }
  return cell.text
}

function renderSheet(sheetId: number): void {
  const workbook = workbookRef
  if (!workbook || !sheetContainer.value) return
  activeSheetId.value = sheetId
  const sheet = workbook.getWorksheet(sheetId)
  const host = sheetContainer.value
  host.innerHTML = ''
  if (!sheet) return

  const rowCount = Math.min(sheet.rowCount, MAX_PREVIEW_ROWS)
  const colCount = Math.min(sheet.columnCount, MAX_PREVIEW_COLS)
  sheetTruncated.value = sheet.rowCount > MAX_PREVIEW_ROWS || sheet.columnCount > MAX_PREVIEW_COLS
  if (rowCount === 0 || colCount === 0) {
    host.textContent = '该工作表为空'
    return
  }

  // 单元格一律用 textContent 写入，避免表格内容被当作 HTML 执行
  const table = document.createElement('table')
  table.className = 'sheet-table'
  if (rowCount > 1) {
    const thead = document.createElement('thead')
    const headRow = document.createElement('tr')
    for (let col = 1; col <= colCount; col += 1) {
      const th = document.createElement('th')
      th.textContent = cellText(sheet.getCell(1, col))
      headRow.appendChild(th)
    }
    thead.appendChild(headRow)
    table.appendChild(thead)
  }
  const tbody = document.createElement('tbody')
  const startRow = rowCount > 1 ? 2 : 1
  for (let row = startRow; row <= rowCount; row += 1) {
    const tr = document.createElement('tr')
    for (let col = 1; col <= colCount; col += 1) {
      const td = document.createElement('td')
      td.textContent = cellText(sheet.getCell(row, col))
      tr.appendChild(td)
    }
    tbody.appendChild(tr)
  }
  table.appendChild(tbody)
  host.appendChild(table)
}

function close(): void {
  dialogRef.value?.close()
}

function onClosed(): void {
  requestToken += 1
  releaseLocalUrl()
  textContent.value = ''
  imageZoom.value = 1
  if (docxContainer.value) docxContainer.value.innerHTML = ''
  if (sheetContainer.value) sheetContainer.value.innerHTML = ''
  file.value = null
  workbookRef = null
  sheetTabs.value = []
}

onBeforeUnmount(onClosed)

defineExpose({ open, openLocal, close })
</script>

<template>
  <dialog ref="dialogRef" class="crud-dialog preview-dialog" :aria-label="file ? `预览 ${file.name}` : '附件预览'"
    @close="onClosed" @keydown.esc.stop>
    <article v-if="file" class="crud-dialog__body">
      <header class="crud-dialog__header">
        <div class="preview-dialog__heading">
          <h2 class="crud-dialog__title preview-dialog__title">{{ file.name }}</h2>
          <p class="crud-dialog__desc">在线预览</p>
        </div>
        <button type="button" class="crud-dialog__close" aria-label="关闭" @click="close">×</button>
      </header>

      <div class="preview-dialog__stage">
        <div v-if="state === 'loading'" class="preview-dialog__state">正在加载文件…</div>

        <div v-else-if="state === 'error'" class="preview-dialog__state" role="alert">
          <p>文件预览失败：{{ errorMessage }}</p>
          <p class="preview-dialog__hint">可尝试下载后查看。</p>
        </div>

        <div v-else-if="state === 'unsupported'" class="preview-dialog__state">
          <p>该格式暂不支持在线预览（浏览器无法直接渲染）。</p>
          <p class="preview-dialog__hint">支持常见图片、PDF、Word（.docx）、Excel（.xlsx）和文本；旧版 .doc/.xls 请下载后查看。</p>
        </div>

        <div v-if="state === 'ready' && kind === 'image'" class="preview-image__tools" aria-label="图片缩放">
          <button type="button" aria-label="缩小图片" :disabled="imageZoom <= 0.25" @click="zoomImage(-0.25)">−</button>
          <button type="button" aria-label="重置图片缩放" @click="imageZoom = 1">{{ Math.round(imageZoom * 100) }}%</button>
          <button type="button" aria-label="放大图片" :disabled="imageZoom >= 4" @click="zoomImage(0.25)">＋</button>
        </div>
        <div v-if="state === 'ready' && kind === 'image'" class="preview-image__viewport"
          @wheel.prevent="zoomImage($event.deltaY < 0 ? 0.25 : -0.25)">
          <img class="preview-image" :src="file.url" :alt="file.name" :style="{ transform: `scale(${imageZoom})` }"
            @error="state = 'error'; errorMessage = '图片格式不受浏览器支持或文件已损坏'" />
        </div>
        <div v-if="state === 'ready' && kind === 'text'" class="preview-text">
          <p v-if="textTruncated" class="preview-dialog__hint">文件较大，仅预览前 256KB，可下载原文件查看完整内容。</p>
          <pre>{{ textContent }}</pre>
        </div>

        <iframe v-if="state === 'ready' && kind === 'pdf'" class="preview-frame" :src="file.url.startsWith('blob:') ? file.url : previewUrl(file)"
          :title="file.name" />

        <!-- 容器必须始终挂载：docx/xlsx 在加载阶段就开始往这里渲染 -->
        <div v-show="kind === 'docx' && state === 'ready'" ref="docxContainer" class="preview-docx" />

        <div v-show="kind === 'xlsx' && state === 'ready'" class="preview-sheet">
          <div v-if="sheetTabs.length > 1" class="preview-sheet__tabs" role="tablist" aria-label="工作表">
            <button v-for="tab in sheetTabs" :key="tab.id" type="button" role="tab"
              class="preview-sheet__tab" :class="{ 'preview-sheet__tab--active': tab.id === activeSheetId }"
              :aria-selected="tab.id === activeSheetId" @click="renderSheet(tab.id)">
              {{ tab.name }}
            </button>
          </div>
          <p v-if="sheetTruncated" class="preview-dialog__hint">
            表格较大，仅展示前 {{ MAX_PREVIEW_ROWS }} 行、{{ MAX_PREVIEW_COLS }} 列。
          </p>
          <div ref="sheetContainer" class="preview-sheet__body" />
        </div>
      </div>

      <footer class="crud-dialog__footer">
        <a class="preview-dialog__download" :href="file.url.startsWith('blob:') ? file.url : downloadUrl(file)" :download="file.name">下载原文件</a>
        <AppButton @click="close">关闭</AppButton>
      </footer>
    </article>
  </dialog>
</template>

<style scoped>
.preview-dialog {
  width: min(64rem, calc(100vw - 2rem));
}

.preview-dialog__heading {
  min-width: 0;
}

.preview-dialog__title {
  overflow-wrap: anywhere;
}

.preview-dialog__stage {
  display: flex;
  flex-direction: column;
  min-height: 12rem;
  max-height: 68vh;
  overflow: auto;
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.preview-dialog__state {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  align-items: flex-start;
  justify-content: center;
  flex: 1;
  padding: var(--space-6);
  color: var(--color-text-secondary);
}

.preview-dialog__state p {
  margin: 0;
}

.preview-dialog__hint {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
}

.preview-image {
  display: block;
  max-width: 100%;
  margin: 0 auto;
  object-fit: contain;
  transform-origin: top left;
}

.preview-image__tools { display: flex; justify-content: center; gap: var(--space-2); padding: var(--space-2); background: var(--color-bg-surface); }
.preview-image__tools button { min-width: 2.5rem; min-height: 2.5rem; border: 1px solid var(--color-border-subtle); border-radius: var(--radius-s); background: transparent; color: var(--color-text-primary); cursor: pointer; }
.preview-image__tools button:disabled { color: var(--color-text-disabled); cursor: not-allowed; }
.preview-image__viewport { min-height: 0; overflow: auto; padding: var(--space-3); }
.preview-text { padding: var(--space-4); }
.preview-text pre { margin: 0; white-space: pre-wrap; overflow-wrap: anywhere; font: inherit; line-height: 1.8; color: var(--color-text-primary); }

.preview-frame {
  flex: 1;
  width: 100%;
  min-height: 60vh;
  background: var(--color-bg-surface);
  border: 0;
}

.preview-docx {
  padding: var(--space-2);
}

.preview-docx :deep(.docx-wrapper) {
  padding: var(--space-2);
  background: transparent;
}

.preview-docx :deep(.docx-wrapper > section.docx) {
  margin: 0 auto var(--space-3);
  box-shadow: none;
}

.preview-sheet {
  display: flex;
  flex-direction: column;
  min-height: 0;
  flex: 1;
}

.preview-sheet__tabs {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-1);
  padding: var(--space-2);
  background: var(--color-bg-surface);
  border-bottom: 1px solid var(--color-border-subtle);
}

.preview-sheet__tab {
  padding: var(--space-1) var(--space-3);
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  background: transparent;
  border: 1px solid transparent;
  border-radius: var(--radius-xs);
  cursor: pointer;
}

.preview-sheet__tab--active {
  color: var(--color-brand);
  background: var(--color-bg-selected);
  border-color: var(--color-border-subtle);
}

.preview-sheet__body {
  flex: 1;
  overflow: auto;
  padding: var(--space-2);
}

.preview-sheet__body :deep(.sheet-table) {
  border-collapse: collapse;
  font-size: var(--font-size-xs);
  background: var(--color-bg-surface);
}

.preview-sheet__body :deep(.sheet-table th),
.preview-sheet__body :deep(.sheet-table td) {
  max-width: 18rem;
  padding: var(--space-1) var(--space-2);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  border: 1px solid var(--color-border-subtle);
}

.preview-sheet__body :deep(.sheet-table th) {
  position: sticky;
  top: 0;
  font-weight: var(--font-weight-semibold);
  background: var(--color-bg-sunken);
}

.preview-dialog__download {
  display: inline-flex;
  align-items: center;
  margin-right: auto;
  min-height: 40px;
  color: var(--color-brand);
  font-size: var(--font-size-s);
  text-decoration: none;
}

.preview-dialog__download:hover {
  text-decoration: underline;
}
</style>
