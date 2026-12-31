<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, reactive, ref, watch } from 'vue'

import AiChatComposer from '@/components/ai/AiChatComposer.vue'
import AiChatIcon from '@/components/ai/AiChatIcon.vue'
import AiChatMessage from '@/components/ai/AiChatMessage.vue'
import AiChatSidebar from '@/components/ai/AiChatSidebar.vue'
import AiMark from '@/components/ai/AiMark.vue'
import FilePreviewDialog from '@/components/FilePreviewDialog.vue'
import AiImageLightbox from '@/components/ai/AiImageLightbox.vue'
import AiReasoningPanel from '@/components/ai/AiReasoningPanel.vue'
import AiToolCallCard from '@/components/ai/AiToolCallCard.vue'
import { useUserStore } from '@/stores/user'
import { AI_ASSISTANT_EVENT } from '@/composables/useAiAssistant'
import { AbortError, BizError } from '@/api/http'
import { useToast } from '@/composables/useToast'
import { useAiVoice } from '@/composables/useAiVoice'
import { isNearChatBottom } from '@/utils/chatScroll'
import '@/styles/ai-chat-reference.css'
import {
  listAiHistory,
  getAiHistory,
  renameAiHistory,
  saveAiHistoryDisplay,
  listProviderOptions,
  streamChat,
  deleteChatConversation,
  createChatConversation,
  uploadChatAttachment,
  deleteChatAttachment,
  type AiBusinessResult,
  type AiChatPayload,
  type AiChatSource,
  type AiProviderOption,
  type AiThinkingCode,
  type AiHistorySummary,
  type AiVoice,
  type AiWebSearchSource,
} from '@/api/endpoints/ai'

interface ChatStep {
  /** retrieve / tool:{调用标识} */
  key: string
  label: string
  status: 'running' | 'done' | 'error' | 'stopped'
  detail?: string
  sources?: AiChatSource[]
  name?: string
  startedAt?: number
  durationMs?: number
  result?: unknown
}

interface ChatMessage {
  id: number
  role: 'user' | 'assistant'
  content: string
  reasoning?: string
  reasoningStatus?: 'running' | 'done' | 'error' | 'stopped'
  reasoningDurationMs?: number
  steps?: ChatStep[]
  error?: string
  status: 'streaming' | 'done' | 'error' | 'stopped'
  durationMs?: number
  replyId?: string
  request?: AiChatPayload
  notices?: string[]
  results?: AiBusinessResult[]
  attachments?: ChatAttachment[]
  archivedFiles?: string[]
}

const toast = useToast()
const userStore = useUserStore()
const voice = useAiVoice()
const { microphone, reading } = voice
const conversationId = ref<string | null>(null)
const history = ref<AiHistorySummary[]>([])
const historyWrites = new Map<string, Promise<void>>()
const title = ref('')
const historyOpen = ref(false)
const settings = ref(false)
const settingsTab = ref<'general' | 'data'>('general')
const chatTheme = ref<'system' | 'light' | 'dark'>('system')
const darkPreference = ref(false)
let themeMedia: MediaQueryList | undefined
const renderedTheme = computed(() => chatTheme.value === 'system'
  ? (darkPreference.value ? 'dark' : 'light') : chatTheme.value)
const selectedVoice = ref<AiVoice>('stella')
const search = ref(false)
const preferredThinking = ref<Exclude<AiThinkingCode, 'none'>>('high')
let generation = 0

const open = ref(false)
const options = ref<AiProviderOption[]>([])
const providerId = ref<number | null>(null)
const thinking = ref<AiThinkingCode>('none')
const deepThinking = computed({
  get: () => thinking.value !== 'none',
  set: (enabled) => { thinking.value = enabled ? preferredThinking.value : 'none' },
})
const messages = ref<ChatMessage[]>([])
const input = ref('')
const streaming = ref(false)
const optionsLoading = ref(false)

interface ChatAttachment {
  key: number
  name: string
  size: number
  file: File
  preview?: string
  status: 'uploading' | 'ready' | 'error' | 'removing'
  id?: string
  error?: string
  used?: boolean
  abort: AbortController
}
const chatAttachments = ref<ChatAttachment[]>([])
const draftAttachments = computed(() => chatAttachments.value.filter((item) => !item.used))
const fileEl = ref<HTMLInputElement | null>(null)
const attachmentDialog = ref<InstanceType<typeof FilePreviewDialog> | null>(null)
const imageLightbox = ref<InstanceType<typeof AiImageLightbox> | null>(null)
let attachmentSeq = 0
const attachmentSupported = computed(() => options.value.some((item) => item.id === providerId.value))
const fileDragActive = ref(false)
let fileDragDepth = 0
const ATTACHMENT_EXTENSIONS = new Set(['xlsx', 'xls', 'csv', 'doc', 'docx', 'md', 'markdown', 'txt', 'json', 'pdf', 'jpg', 'jpeg', 'png', 'gif', 'webp', 'bmp', 'tif', 'tiff'])

function openChatAttachment(item: ChatAttachment): void {
  if (['jpg', 'jpeg', 'png', 'gif', 'webp', 'bmp', 'tif', 'tiff'].includes(item.name.split('.').pop()?.toLowerCase() ?? '')) {
    void imageLightbox.value?.openLocal(item.file)
  } else {
    void attachmentDialog.value?.openLocal(item.file)
  }
}

function attachmentType(name: string): string {
  return name.split('.').pop()?.toUpperCase().slice(0, 8) || '文件'
}
function attachmentSize(size: number): string {
  if (size < 1024) return `${size} B`
  return size < 1024 * 1024 ? `${(size / 1024).toFixed(1)} KB` : `${(size / (1024 * 1024)).toFixed(1)} MB`
}
function releasePreview(item: ChatAttachment): void {
  if (item.preview) URL.revokeObjectURL(item.preview)
  item.preview = undefined
}
function resetFileDrag(): void {
  fileDragDepth = 0
  fileDragActive.value = false
}
function onFileDragEnter(event: DragEvent): void {
  if (!event.dataTransfer?.types.includes('Files')) return
  event.preventDefault()
  fileDragDepth++
  fileDragActive.value = !streaming.value
}
function onFileDragOver(event: DragEvent): void {
  if (!event.dataTransfer?.types.includes('Files')) return
  event.preventDefault()
  event.dataTransfer.dropEffect = streaming.value ? 'none' : 'copy'
}
function onFileDragLeave(event: DragEvent): void {
  if (!event.dataTransfer?.types.includes('Files')) return
  fileDragDepth = Math.max(0, fileDragDepth - 1)
  if (!fileDragDepth) fileDragActive.value = false
}
function onFileDrop(event: DragEvent): void {
  if (!event.dataTransfer?.types.includes('Files')) return
  event.preventDefault()
  resetFileDrag()
  addAttachments(Array.from(event.dataTransfer.files))
}

async function discardAttachment(item: ChatAttachment): Promise<void> {
  if (item.status === 'removing' || streaming.value) return
  item.abort.abort()
  if (item.id) {
    item.status = 'removing'
    try {
      await deleteChatAttachment(item.id)
    } catch (error) {
      item.status = 'ready'
      toast.error(error instanceof Error ? error.message : '附件移除失败，请重试')
      return
    }
  }
  chatAttachments.value = chatAttachments.value.filter((entry) => entry.key !== item.key)
  releasePreview(item)
}

async function uploadAttachment(item: ChatAttachment, file: File, modelId: number): Promise<void> {
  try {
    const uploaded = await uploadChatAttachment(file, modelId, item.abort.signal)
    if (!chatAttachments.value.some((entry) => entry.key === item.key)) {
      void deleteChatAttachment(uploaded.id).catch(() => { /* 取消与上传完成并发时仍清理引用。 */ })
      return
    }
    item.id = uploaded.id
    item.status = 'ready'
  } catch (error) {
    if (item.abort.signal.aborted) return
    item.status = 'error'
    item.error = error instanceof Error ? error.message : '附件上传失败，请移除后重试'
  }
}

function selectAttachments(event: Event): void {
  const element = event.target as HTMLInputElement
  const files = Array.from(element.files ?? [])
  element.value = ''
  addAttachments(files)
}

/** 文件选择和拖拽共用同一上传流程。 */
function addAttachments(files: File[]): void {
  if (streaming.value) { toast.info('请先停止或等待当前回答完成，再添加附件'); return }
  if (!attachmentSupported.value || providerId.value == null) { toast.info('当前没有可用的聊天模型'); return }
  for (const file of files) {
    if (chatAttachments.value.length >= 5) { toast.info('每个会话最多上传 5 个附件'); break }
    const extension = file.name.split('.').pop()?.toLowerCase() ?? ''
    if (!ATTACHMENT_EXTENSIONS.has(extension)) { toast.info('支持 Excel、Word、Markdown、PDF、文本和常见图片格式'); continue }
    if (!file.size || file.size > 10 * 1024 * 1024) { toast.info('附件不能为空，单个附件不超过 10MB'); continue }
    const item = reactive<ChatAttachment>({
      key: ++attachmentSeq, name: file.name, size: file.size, file, status: 'uploading', abort: new AbortController(),
      preview: ['png', 'jpg', 'jpeg', 'gif', 'webp', 'bmp'].includes(extension) ? URL.createObjectURL(file) : undefined,
    })
    chatAttachments.value.push(item)
    void uploadAttachment(item, file, providerId.value)
  }
}

function clearAttachments(keepBound = false): void {
  attachmentDialog.value?.close()
  imageLightbox.value?.close()
  resetFileDrag()
  const items = chatAttachments.value
  chatAttachments.value = []
  for (const item of items) {
    releasePreview(item)
    item.abort.abort()
    if (item.id && !(keepBound && item.used)) {
      void deleteChatAttachment(item.id).catch(() => { /* 会话清理和文件有效期兜底。 */ })
    }
  }
}

const composerEl = ref<InstanceType<typeof AiChatComposer> | null>(null)
const listEl = ref<HTMLElement | null>(null)

/** 会话仅在内存显示，不持久化到浏览器；清理旧版本缓存。 */
try { window.sessionStorage.removeItem('stu-manager:ai-chat') } catch { /* 浏览器拒绝访问时跳过清理。 */ }

const panelEl = ref<HTMLElement | null>(null)
/** 用户拖拽后的窗口尺寸（px）；null = 使用 CSS 默认尺寸 */
const size = ref<{ width: number | null; height: number | null }>({ width: null, height: null })
const resizing = ref(false)

let controller: AbortController | null = null
let seq = 0

type DragMode = 'w' | 'h' | 'wh'

interface DragState {
  mode: DragMode
  startX: number
  startY: number
  startWidth: number
  startHeight: number
}

let drag: DragState | null = null

const panelStyle = computed(() => {
  const style: Record<string, string> = {}
  if (size.value.width) style.width = `${size.value.width}px`
  if (size.value.height) style.height = `${size.value.height}px`
  return style
})

/** 尺寸夹取：不超出视口，也不小于可用下限 */
function clampSize(width: number, height: number): { width: number; height: number } {
  const rootFont = parseFloat(getComputedStyle(document.documentElement).fontSize) || 16
  const minWidth = 20 * rootFont
  const minHeight = 18 * rootFont
  const maxWidth = Math.min(60 * rootFont, window.innerWidth - 2 * rootFont)
  const maxHeight = window.innerHeight - 6 * rootFont
  return {
    width: Math.min(maxWidth, Math.max(minWidth, width)),
    height: Math.min(maxHeight, Math.max(minHeight, height)),
  }
}

function startResize(mode: DragMode, event: PointerEvent): void {
  if (window.innerWidth <= 767) return
  const el = panelEl.value
  if (!el) return
  const rect = el.getBoundingClientRect()
  drag = {
    mode,
    startX: event.clientX,
    startY: event.clientY,
    startWidth: rect.width,
    startHeight: rect.height,
  }
  resizing.value = true
  event.preventDefault()
  window.addEventListener('pointermove', onResizeMove)
  window.addEventListener('pointerup', endResize)
  window.addEventListener('pointercancel', endResize)
}

/** 面板贴右下角：向左拖加宽、向上拖加高 */
function onResizeMove(event: PointerEvent): void {
  if (!drag) return
  const dx = event.clientX - drag.startX
  const dy = event.clientY - drag.startY
  let width = drag.startWidth
  let height = drag.startHeight
  if (drag.mode === 'w' || drag.mode === 'wh') width = drag.startWidth - dx
  if (drag.mode === 'h' || drag.mode === 'wh') height = drag.startHeight - dy
  const next = clampSize(width, height)
  size.value = { width: next.width, height: next.height }
}

function endResize(): void {
  drag = null
  resizing.value = false
  window.removeEventListener('pointermove', onResizeMove)
  window.removeEventListener('pointerup', endResize)
  window.removeEventListener('pointercancel', endResize)
}

/** 双击头部恢复默认尺寸 */
function resetSize(): void {
  size.value = { width: null, height: null }
}

const canSend = computed(() => (input.value.trim().length > 0 || draftAttachments.value.length > 0)
  && !streaming.value && chatAttachments.value.every((item) => item.status === 'ready'))

const followingOutput = ref(true)

function onMessagesScroll(): void {
  if (listEl.value) followingOutput.value = isNearChatBottom(listEl.value)
}
function scrollToLatest(): void {
  followingOutput.value = true
  void nextTick(() => {
    const list = listEl.value
    if (list) {
      const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
      list.scrollTo({ top: list.scrollHeight, behavior: reducedMotion ? 'auto' : 'smooth' })
    }
  })
}
function bump(): void {
  void nextTick(() => {
    const el = listEl.value
    if (el && followingOutput.value) el.scrollTop = el.scrollHeight
  })
}

/** 切换会话后，旧请求的回调不再写入当前窗口。 */
function resetConversation(): void {
  voice.stopReading()
  voice.cancelRecording()
  const previous = conversationId.value
  const saved = messages.value.some((message) => message.replyId)
  clearAttachments(saved)
  generation++
  controller?.abort()
  controller = null
  streaming.value = false
  conversationId.value = null
  messages.value = []
  title.value = ''
  input.value = ''
  previewSource.value = null
  searchPreview.value = null
  followingOutput.value = true
  if (previous && !saved) void deleteChatConversation(previous).catch(() => { /* 临时会话由服务端清理。 */ })
}
function clearChat(): void {
  if (streaming.value) { toast.info('请先停止或等待当前对话完成'); return }
  resetConversation()
  historyOpen.value = false
  composerEl.value?.focus()
}

function onThemePreference(): void {
  darkPreference.value = themeMedia?.matches ?? false
}

function loadChatTheme(): void {
  if (themeMedia) return
  themeMedia = window.matchMedia('(prefers-color-scheme: dark)')
  themeMedia.addEventListener('change', onThemePreference)
  onThemePreference()
  const saved = window.localStorage.getItem('stu-manager:chat-theme')
  if (saved === 'light' || saved === 'dark') chatTheme.value = saved
}

watch(chatTheme, (value) => { window.localStorage.setItem('stu-manager:chat-theme', value) })

async function refreshHistory(): Promise<void> {
  const userId = userStore.user?.id
  try {
    const items = await listAiHistory()
    if (userStore.user?.id === userId) history.value = items
  } catch (error) {
    toast.error(error instanceof Error ? error.message : '对话历史加载失败')
  }
}

async function selectHistory(id: string): Promise<void> {
  if (streaming.value) { toast.info('请先停止或等待当前对话完成'); return }
  if (id === conversationId.value) { historyOpen.value = false; return }
  const transaction = ++generation
  try {
    await historyWrites.get(id)
    const detail = await getAiHistory(id)
    if (transaction !== generation || streaming.value) return
    resetConversation()
    conversationId.value = id
    title.value = detail.summary.title
    historyOpen.value = false
    const display = Array.isArray(detail.display) ? detail.display as ChatMessage[] : []
    messages.value = display.length ? display.map((message) => ({ ...message, id: ++seq }))
      : detail.turns.map((turn) => ({ ...turn, id: ++seq, status: 'done' }))
    const last = messages.value.at(-1)
    const question = messages.value.at(-2)?.content
    if (last?.role === 'assistant' && detail.latestReply && question) {
      last.replyId = detail.latestReply.id
      last.request = {
        question, providerId: detail.latestReply.providerId, thinkingLevel: detail.latestReply.thinking,
        webSearch: detail.latestReply.webSearch, saveHistory: true,
      }
    }
    scrollToLatest()
  } catch (error) {
    if (transaction === generation) toast.error(error instanceof Error ? error.message : '会话加载失败')
  }
}

async function renameHistory(id: string, name: string): Promise<void> {
  try {
    await renameAiHistory(id, name)
    if (id === conversationId.value) title.value = name
    await refreshHistory()
  } catch (error) {
    toast.error(error instanceof Error ? error.message : '重命名失败')
  }
}

async function removeHistory(id: string): Promise<void> {
  if (streaming.value || !window.confirm('删除这条对话？')) return
  try {
    await deleteChatConversation(id)
    if (id === conversationId.value) resetConversation()
    await refreshHistory()
  } catch (error) {
    toast.error(error instanceof Error ? error.message : '删除对话失败')
  }
}

async function exportHistory(): Promise<void> {
  try {
    const archive = await Promise.all(history.value.map((session) => getAiHistory(session.id)))
    const url = URL.createObjectURL(new Blob([JSON.stringify(archive, null, 2)], { type: 'application/json' }))
    const link = document.createElement('a')
    link.href = url
    link.download = 'chat-history.json'
    link.click()
    window.setTimeout(() => URL.revokeObjectURL(url), 1000)
  } catch (error) {
    toast.error(error instanceof Error ? error.message : '导出历史失败')
  }
}

async function toggle(): Promise<void> {
  if (open.value) {
    closeAssistant()
    return
  }
  open.value = true
  loadChatTheme()
  void refreshHistory()
  await nextTick()
  composerEl.value?.focus()
  if (!options.value.length) {
    await loadOptions()
  }
}

function closeAssistant(): void {
  open.value = false
  settings.value = false
  historyOpen.value = false
  previewSource.value = null
  searchPreview.value = null
  voice.cancelRecording()
  voice.stopReading()
  endResize()
}
async function loadOptions(): Promise<void> {
  if (optionsLoading.value) return
  optionsLoading.value = true
  try {
    const list = await listProviderOptions()
    options.value = list ?? []
    if (providerId.value == null || !options.value.some((item) => item.id === providerId.value)) {
      const preferred = options.value.find((item) => item.isDefault === 1) ?? options.value[0]
      providerId.value = preferred?.id ?? null
    }
  } catch {
    // 下拉加载失败不打断面板：发送时会给明确业务提示
  } finally {
    optionsLoading.value = false
  }
}

/** 检索步骤：拿到来源即收尾；命中 0 条时明确告知"未命中" */
function finishRetrieve(reply: ChatMessage, items: AiChatSource[]): void {
  const step = reply.steps?.find((item) => item.key === 'retrieve')
  if (!step) return
  step.status = 'done'
  step.sources = items
  step.detail = items.length ? `${items.length} 条` : '未命中'
}

/**
 * 结束本轮：未完成的步骤必须明确收尾。
 * 失败时保留错误态而不是落成"完成"，否则会出现"已完成但仍显示检索中"的假进度。
 */
function settleSteps(reply: ChatMessage, status: 'done' | 'error' | 'stopped'): void {
  for (const step of reply.steps ?? []) {
    if (step.status === 'running') {
      step.status = status
      step.detail = status === 'error' ? '已中止' : status === 'stopped' ? '已停止' : '已完成'
    }
  }
  if (reply.reasoningStatus === 'running') reply.reasoningStatus = status
}

function retrievalOf(message: ChatMessage): ChatStep | undefined {
  const step = message.steps?.find((item) => item.key === 'retrieve')
  return step?.status === 'running' || step?.sources?.length ? step : undefined
}
function resultForStep(message: ChatMessage, step: ChatStep): AiBusinessResult | undefined {
  return message.results?.find((result) => `tool:${result.id}` === step.key)
}

/** 某条回答的引用文档列表（编号 [1] 对应数组下标 0） */
function sourcesOf(message: ChatMessage): AiChatSource[] {
  return message.steps?.find((step) => step.key === 'retrieve')?.sources ?? []
}

function reasoningStatusOf(message: ChatMessage): ChatMessage['reasoningStatus'] | 'waiting' {
  if (message.reasoningStatus) return message.reasoningStatus
  const level = message.request?.thinkingLevel
  if (level && level !== 'none' && message.status === 'streaming' && !message.content) return 'waiting'
}

const previewSource = ref<AiChatSource | null>(null)
const searchPreview = ref<{ messageId: number; stepKey: string; sources: AiWebSearchSource[] } | null>(null)
const citeTip = ref<{ text: string; left: number; top: number } | null>(null)

/** 从点击/悬浮目标反查：哪条消息、第几个引用 */
function citeAnchor(target: EventTarget | null): { message: ChatMessage; index: number } | null {
  const element = (target as HTMLElement | null)?.closest?.('.md-cite') as HTMLElement | null
  if (!element) return null
  const host = element.closest('.message') as HTMLElement | null
  const messageId = Number(host?.dataset.messageId)
  const index = Number(element.dataset.cite)
  if (!messageId || !index) return null
  const message = messages.value.find((item) => item.id === messageId)
  if (!message) return null
  return sourcesOf(message)[index - 1] ? { message, index } : null
}

function onCiteOver(event: MouseEvent): void {
  const anchor = citeAnchor(event.target)
  if (!anchor) return
  const source = sourcesOf(anchor.message)[anchor.index - 1]
  citeTip.value = {
    text: `《${source.docName}》 · 点击预览`,
    left: event.clientX + 12,
    top: event.clientY + 16,
  }
}

function onCiteMove(event: MouseEvent): void {
  if (!citeTip.value) return
  citeTip.value = { ...citeTip.value, left: event.clientX + 12, top: event.clientY + 16 }
}

/** 移出引用圆圈时立即收起提示；mouseout 会冒泡，用事件委托覆盖动态生成的 v-html 内容 */
function onCiteOut(event: MouseEvent): void {
  const element = (event.target as HTMLElement | null)?.closest?.('.md-cite')
  if (!element) return
  const related = event.relatedTarget
  if (related instanceof Node && element.contains(related)) return
  citeTip.value = null
}

function onMessagesClick(event: MouseEvent): void {
  const anchor = citeAnchor(event.target)
  if (anchor) openSource(anchor.message, anchor.index)
}

/** 底部"引用文档"列表点击预览 */
function openSource(message: ChatMessage, index: number): void {
  searchPreview.value = null
  previewSource.value = sourcesOf(message)[index] ?? null
}

function searchPreviewOpen(messageId: number, stepKey: string): boolean {
  return searchPreview.value?.messageId === messageId && searchPreview.value.stepKey === stepKey
}

function toggleSearchPreview(messageId: number, stepKey: string, sources: AiWebSearchSource[]): void {
  previewSource.value = null
  searchPreview.value = searchPreviewOpen(messageId, stepKey) ? null : { messageId, stepKey, sources }
}

function canRegenerate(message: ChatMessage): boolean {
  return !streaming.value && messages.value.at(-1)?.id === message.id
    && !!message.request && (message.replyId
      ? !!conversationId.value
      : message.status === 'error' || message.status === 'stopped')
}

async function regenerate(message: ChatMessage): Promise<void> {
  if (!canRegenerate(message) || !message.request) return
  await runReply(message.request, message)
}

async function editQuestion(question: ChatMessage, content: string): Promise<void> {
  const reply = messages.value.at(-1)
  if (messages.value.at(-2)?.id !== question.id || !reply?.replyId || !reply.request || !canRegenerate(reply)) return
  await runReply({ ...reply.request, question: content, replaceLatestQuestion: true }, reply, question)
}

async function send(preset?: string): Promise<void> {
  const files = [...chatAttachments.value]
  const question = (preset ?? input.value).trim() || (draftAttachments.value.length ? '请阅读并分析这些附件。' : '')
  if (!question || streaming.value || files.some((item) => item.status !== 'ready')) return
  const attachmentIds = files.map((item) => item.id!)

  input.value = ''
  voice.stopReading()
  if (!title.value) title.value = Array.from(question).slice(0, 48).join('')
  messages.value.push({
    id: ++seq, role: 'user', content: question, status: 'done', attachments: files.filter((item) => !item.used),
  })
  files.forEach((item) => { item.used = true })
  await runReply({
    providerId: providerId.value, question, attachmentIds, thinkingLevel: thinking.value,
    useKnowledge: true, webSearch: search.value, saveHistory: true,
  })
}

async function runReply(request: AiChatPayload, previous?: ChatMessage, editedQuestion?: ChatMessage): Promise<void> {
  const startedAt = performance.now()
  // 流式回调用同一个响应式对象增量更新。
  const reply = reactive<ChatMessage>({
    id: previous?.id ?? ++seq,
    role: 'assistant',
    content: '',
    steps: [{ key: 'retrieve', label: '检索知识库', status: 'running', detail: '检索中' }],
    status: 'streaming',
    request: { ...request, replaceLatestQuestion: undefined },
  })
  if (previous) messages.value.splice(-1, 1, reply)
  else messages.value.push(reply)
  followingOutput.value = true
  streaming.value = true
  bump()

  const currentGeneration = generation
  const requestController = new AbortController()
  controller = requestController
  try {
    if (request.attachmentIds?.length && !conversationId.value && !previous?.replyId) {
      const id = await createChatConversation(requestController.signal)
      if (currentGeneration !== generation || requestController.signal.aborted) {
        void deleteChatConversation(id).catch(() => { /* 未使用的临时会话由服务端过期清理。 */ })
        throw new AbortError()
      }
      conversationId.value = id
    }
    await streamChat(
      {
        ...request,
        conversationId: conversationId.value,
        regenerateReplyId: previous?.replyId,
      },
      {
        onSession: (info) => {
          if (currentGeneration === generation) {
            conversationId.value = info.conversationId
          }
        },
        onNotice: (message) => { (reply.notices ??= []).push(message) },
        onBusinessResult: (result) => { (reply.results ??= []).push(result); bump() },
        onSources: (items) => {
          finishRetrieve(reply, items)
          bump()
        },
        onReasoning: (text) => {
          if (!request.thinkingLevel || request.thinkingLevel === 'none') return
          reply.reasoning = `${reply.reasoning ?? ''}${text}`
          reply.reasoningStatus = 'running'
          bump()
        },
        onReasoningStatus: ({ status, durationMs }) => {
          if (!request.thinkingLevel || request.thinkingLevel === 'none') return
          reply.reasoningStatus = status
          reply.reasoningDurationMs = (reply.reasoningDurationMs ?? 0) + (durationMs ?? 0)
          bump()
        },
        onContent: (text) => {
          if (reply.reasoningStatus === 'running') reply.reasoningStatus = 'done'
          reply.content += text
          bump()
        },
        onTool: (info) => {
          reply.steps = reply.steps ?? []
          const key = `tool:${info.id || info.name}`
          let step = reply.steps.find((item) => item.key === key)
          if (!step) {
            step = { key, name: info.name || info.label, label: info.label, status: 'running', startedAt: performance.now() }
            reply.steps.push(step)
          }
          step.status = info.status
          step.detail = info.summary
          step.result = info.result ?? step.result
          if (info.status !== 'running') {
            step.durationMs = info.durationMs ?? Math.round(performance.now() - (step.startedAt ?? performance.now()))
          }
          bump()
        },
        onDone: ({ replyId }) => {
          reply.replyId = replyId
          reply.status = 'done'
          settleSteps(reply, 'done')
        },
        onError: (message) => {
          if (currentGeneration !== generation) return
          if (message.includes('会话') && /过期|无法解密|取消/.test(message)) {
            conversationId.value = null
            clearAttachments()
          }
          reply.error = message
          settleSteps(reply, 'error')
          bump()
        },
      },
      requestController.signal,
    )
  } catch (error) {
    if (error instanceof AbortError) {
      if (reply.status !== 'done') reply.status = 'stopped'
      if (!reply.content) reply.content = '（已停止生成）'
    } else if (error instanceof BizError) {
      if (error.message.includes('会话已过期')) conversationId.value = null
      reply.error = error.message
    } else {
      reply.error = error instanceof Error ? error.message : '对话失败，请稍后重试'
    }
  } finally {
    if (currentGeneration !== generation) return
    if (reply.error) reply.status = 'error'
    else if (reply.status === 'streaming') reply.status = 'done'
    settleSteps(reply, reply.status)
    reply.durationMs = Math.round(performance.now() - startedAt)
    if (reply.error && (previous?.replyId || !open.value)) toast.error(reply.error)
    if (previous?.replyId && reply.status !== 'done') messages.value.splice(-1, 1, previous)
    if (editedQuestion && reply.status === 'done') editedQuestion.content = request.question
    streaming.value = false
    controller = null
    bump()
    if (reply.replyId && conversationId.value && reply.status === 'done') {
      const id = conversationId.value
      const display = messages.value.map(({ attachments, request: _request, ...message }) => ({
        ...message, archivedFiles: attachments?.map((attachment) => attachment.name) ?? message.archivedFiles,
      }))
      const write = saveAiHistoryDisplay(id, reply.replyId, display)
        .then(refreshHistory)
        .catch((error: unknown) => { toast.error(error instanceof Error ? error.message : '保存会话详情失败') })
        .finally(() => { if (historyWrites.get(id) === write) historyWrites.delete(id) })
      historyWrites.set(id, write)
    }
  }
}

function stop(): void {
  controller?.abort()
}

function onDocumentKeydown(event: KeyboardEvent): void {
  if (event.key !== 'Escape') return
  if (previewSource.value) {
    previewSource.value = null
    return
  }
  if (searchPreview.value) {
    searchPreview.value = null
    return
  }
  if (settings.value || historyOpen.value) {
    settings.value = false
    historyOpen.value = false
    return
  }
  if (open.value) {
    closeAssistant()
  }
}

watch(open, (value) => {
  if (value) {
    document.addEventListener('keydown', onDocumentKeydown)
  } else {
    document.removeEventListener('keydown', onDocumentKeydown)
  }
})

onBeforeUnmount(() => {
  endResize()
  themeMedia?.removeEventListener('change', onThemePreference)
  voice.stopReading()
  voice.cancelRecording()
  clearAttachments()
  document.removeEventListener('keydown', onDocumentKeydown)
  controller?.abort()
  window.removeEventListener(AI_ASSISTANT_EVENT, onAssistantRequest)
})

async function onAssistantRequest(event: Event): Promise<void> {
  const detail = (event as CustomEvent<{ question?: string }>).detail
  if (!detail?.question || detail.question.length > 5000) return
  if (streaming.value) { toast.info('请先停止或等待当前查询完成'); return }
  resetConversation()
  open.value = true
  loadChatTheme()
  void refreshHistory()
  if (!options.value.length) await loadOptions()
  await send(detail.question)
}
window.addEventListener(AI_ASSISTANT_EVENT, onAssistantRequest)
watch(() => JSON.stringify([userStore.user?.id, userStore.roles, userStore.perms]), () => {
  resetConversation()
  history.value = []
  if (open.value && userStore.user) void refreshHistory()
})
</script>

<template>
  <Transition name="ai-panel">
    <section
      v-if="open"
      class="assistant ai-chat-workspace"
      :data-chat-theme="renderedTheme"
      ref="panelEl"
      :style="panelStyle"
      :class="{ 'assistant--resizing': resizing }"
      role="complementary"
      aria-label="智能助手对话"
      @dragenter="onFileDragEnter"
      @dragover="onFileDragOver"
      @dragleave="onFileDragLeave"
      @drop="onFileDrop"
      @dragend="resetFileDrag"
    >
      <div v-if="fileDragActive" class="assistant__drop" role="status" aria-live="polite">
        <svg viewBox="0 0 48 48" width="48" height="48" fill="none" aria-hidden="true">
          <path d="M14 7h14l8 8v26H14V7Z M28 7v9h8 M19 24h12 M19 30h8" stroke="currentColor" stroke-width="2" stroke-linejoin="round" />
        </svg>
        <strong>松开即可上传文件和图片</strong>
        <span>最多 5 个，每个 10MB · 会话内可连续追问</span>
      </div>

      <span class="assistant__grip assistant__grip--corner" aria-hidden="true" @pointerdown="startResize('wh', $event)"></span>
      <span class="assistant__grip assistant__grip--w" aria-hidden="true" @pointerdown="startResize('w', $event)"></span>
      <span class="assistant__grip assistant__grip--h" aria-hidden="true" @pointerdown="startResize('h', $event)"></span>
      <main class="assistant__main" :class="{ 'assistant__main--welcome': !messages.length }">
        <header class="assistant__head" title="双击恢复窗口大小" @dblclick="resetSize">
          <AiMark :size="18" />
          <strong class="assistant__title">智枢</strong>
          <button type="button" class="reference-icon-button" aria-label="开启新对话" title="开启新对话" @click="clearChat">
            <AiChatIcon name="newChat" />
          </button>
          <button type="button" class="reference-icon-button" aria-label="聊天记录" title="聊天记录" @click="historyOpen = true; refreshHistory()">
            <AiChatIcon name="panel" />
          </button>
          <button type="button" class="reference-icon-button" aria-label="设置" title="设置" @click="settings = true">
            <AiChatIcon name="settings" />
          </button>
          <button type="button" class="reference-icon-button" aria-label="收起助手" title="收起助手" @click="closeAssistant">
            <AiChatIcon name="close" />
          </button>
        </header>
      <div
        v-if="messages.length"
        ref="listEl"
        class="assistant__messages"
        aria-live="polite"
        @scroll="onMessagesScroll"
        @click="onMessagesClick"
        @mouseover="onCiteOver"
        @mousemove="onCiteMove"
        @mouseout="onCiteOut"
      >
        <div
          v-for="message in messages"
          :key="message.id"
          class="message"
          :class="`message--${message.role}`"
          :data-message-id="message.id"
        >
          <AiChatMessage
            :key="message.status === 'streaming' ? 'streaming' : message.replyId ?? message.status"
            class="message__body"
            :role="message.role"
            :content="message.content"
            :citation-count="sourcesOf(message).length"
            :streaming="message.status === 'streaming'"
            :latest="messages.at(message.role === 'user' ? -2 : -1)?.id === message.id"
            :editable="message.role === 'user' && messages.at(-2)?.id === message.id && !!messages.at(-1)?.replyId && !streaming"
            :reading="reading === message.id"
            @read="voice.toggleReading(message.id, message.content, providerId, selectedVoice)"
            @edit="text => editQuestion(message, text)"
            :retry-available="canRegenerate(message)"
            @retry="regenerate(message)"
          >
            <div v-if="message.attachments?.length" class="message__attachments" aria-label="本条消息的附件">
              <button v-for="item in message.attachments" :key="item.key" type="button" class="message__attachment" :aria-label="`预览 ${item.name}`" @click="openChatAttachment(item)">
                <img v-if="item.preview" :src="item.preview" alt="" class="message__thumbnail" @error="releasePreview(item)" />
                <span>↳ {{ item.name }}</span>
              </button>
            </div>
            <div v-if="message.archivedFiles?.length" class="message__attachments">
              <span v-for="file in message.archivedFiles" :key="file">{{ file }}</span>
            </div>
            <AiReasoningPanel
              v-if="reasoningStatusOf(message) || retrievalOf(message) || message.steps?.some(step => step.name)"
              :text="message.reasoning ?? ''"
              :status="reasoningStatusOf(message)"
              :duration-ms="message.reasoningDurationMs ?? 0"
              :has-steps="Boolean(retrievalOf(message) || message.steps?.some(step => step.name))"
            >
              <div v-if="retrievalOf(message) || message.steps?.some(step => step.name)" class="steps" aria-label="查询过程">
                <details v-if="retrievalOf(message)" class="step">
                  <summary class="step__summary">
                    <svg class="step__icon" :class="{ 'step__icon--running': retrievalOf(message)?.status === 'running' }" viewBox="0 0 20 20" fill="none" aria-hidden="true">
                      <circle cx="8.5" cy="8.5" r="5" stroke="currentColor" stroke-width="1.3" />
                      <path d="m12.2 12.2 4 4" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" />
                    </svg>
                    <span class="step__label">{{ sourcesOf(message).length ? '已检索知识库' : '正在检索知识库' }}</span>
                    <span v-if="sourcesOf(message).length" class="step__detail">{{ sourcesOf(message).length }} 份资料</span>
                    <AiChatIcon name="chevron" class="reference-disclosure-chevron step__chevron" />
                  </summary>
                  <div class="step__body">
                    <ul v-if="sourcesOf(message).length" class="step__list">
                      <li v-for="(source, index) in sourcesOf(message)" :key="source.docName + index">
                        <button type="button" class="step__source" @click="openSource(message, index)">{{ source.docName }}</button>
                        <p class="step__snippet">{{ source.snippet }}</p>
                      </li>
                    </ul>
                  </div>
                </details>
                <AiToolCallCard
                  v-for="step in message.steps?.filter(item => item.name) ?? []"
                  :key="step.key"
                  :name="step.name!"
                  :label="step.label"
                  :status="step.status"
                  :summary="step.detail"
                  :duration-ms="step.durationMs"
                  :result="step.result"
                  :business="resultForStep(message, step)"
                  :sources-open="searchPreviewOpen(message.id, step.key)"
                  @sources="toggleSearchPreview(message.id, step.key, $event)"
                />
              </div>
            </AiReasoningPanel>

            <p v-for="notice in message.notices" :key="notice" class="message__notice" role="status">{{ notice }}</p>

            <template #after>
            <p v-if="!message.content && message.status === 'streaming' && message.reasoningStatus !== 'running'" class="message__typing" aria-label="正在生成">
              <i /><i /><i />
            </p>

            <div v-if="message.error" class="message__error" role="status">
              <AiChatIcon name="failure" />
              <div>
                <strong>回答未完成</strong>
                <p>{{ message.error }}</p>
              </div>
            </div>

            <!-- 引用文档：底部编号列表，点击预览（正文里的圈数字也指向这里） -->
            <div v-if="message.role === 'assistant' && sourcesOf(message).length" class="cites">
              <span class="cites__label">引用文档</span>
              <button
                v-for="(source, index) in sourcesOf(message)"
                :key="`${source.docId}-${index}`"
                type="button"
                class="cites__item"
                :title="`预览《${source.docName}》`"
                @click="openSource(message, index)"
              >
                <span class="cites__num">{{ index + 1 }}</span>
                <span class="cites__doc">{{ source.docName }}</span>
              </button>
            </div>
            </template>
          </AiChatMessage>
        </div>
      </div>

      <button v-if="!followingOutput && messages.length" type="button"
        class="assistant__latest" aria-label="回到底部，跟随最新回答" @click="scrollToLatest">
        ↓ 回到底部
      </button>
      <div class="assistant__composer">
        <h2 v-if="!messages.length" class="assistant__greeting">今天有什么可以帮到你？</h2>
        <AiChatComposer
          ref="composerEl"
          v-model="input"
          v-model:thinking="deepThinking"
          v-model:search="search"
          :microphone="microphone"
          @voice="voice.toggleMicrophone(providerId, text => input += (input ? ' ' : '') + text)"
          :can-attach="!streaming && attachmentSupported && chatAttachments.length < 5"
          :can-send="canSend"
          :streaming="streaming"
          @attach="fileEl?.click()"
          @send="send()"
          @stop="stop"
        >
        <input ref="fileEl" type="file" hidden multiple accept=".xlsx,.xls,.csv,.doc,.docx,.md,.markdown,.txt,.json,.pdf,.jpg,.jpeg,.png,.gif,.webp,.bmp,.tif,.tiff" @change="selectAttachments" />
        <div v-if="draftAttachments.length" class="assistant__attachments" aria-live="polite" aria-label="会话附件">
          <div v-for="item in draftAttachments" :key="item.key" class="attachment" :class="{ 'attachment--error': item.status === 'error' }" :title="`${item.name} · 会话内可连续追问`">
            <button type="button" class="attachment__open" :aria-label="`预览 ${item.name}`" @click="openChatAttachment(item)">
              <img v-if="item.preview" :src="item.preview" alt="" class="attachment__preview" @error="releasePreview(item)" />
              <svg v-else class="attachment__icon" viewBox="0 0 32 36" width="29" height="33" fill="none" aria-hidden="true">
                <path d="M5 1h15l8 8v23a3 3 0 0 1-3 3H5a3 3 0 0 1-3-3V4a3 3 0 0 1 3-3Z" fill="currentColor" opacity=".16" />
                <path d="M20 1v9h8 M8 17h14 M8 23h14 M8 29h9" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" />
              </svg>
              <div class="attachment__info">
                <span class="attachment__name">{{ item.name }}</span>
                <small>{{ item.status === 'uploading' ? '上传并解析中…' : item.status === 'ready' ? `${attachmentType(item.name)} · ${attachmentSize(item.size)}` : item.status === 'removing' ? '正在移除…' : item.error }}</small>
              </div>
            </button>
            <button type="button" class="attachment__remove" :aria-label="`移除附件 ${item.name}`" :disabled="streaming || item.status === 'removing'" @click="discardAttachment(item)">×</button>
          </div>
        </div>
        </AiChatComposer>
      </div>

        <p class="assistant__caveat" v-if="messages.length">内容由 AI 生成，请仔细甄别</p>
      </main>
      <aside v-if="searchPreview || previewSource" class="assistant__source-pane" aria-label="资料详情">
        <header>
          <strong>{{ previewSource?.docName ?? '搜索结果' }}</strong>
          <button type="button" class="reference-icon-button" aria-label="关闭预览" @click="previewSource = null; searchPreview = null">
            <AiChatIcon name="close" />
          </button>
        </header>
        <div class="assistant__source-content">
          <article v-if="previewSource" class="assistant__source-record">
            <p>{{ previewSource.content || previewSource.snippet }}</p>
          </article>
          <a
            v-for="item in searchPreview?.sources" :key="item.url" class="assistant__source-record"
            :href="item.url" target="_blank" rel="noopener noreferrer"
          >
            <strong>{{ item.title }}</strong>
            <p>{{ item.snippet }}</p>
          </a>
        </div>
      </aside>
      <div v-if="historyOpen" class="assistant__modal-mask" @click.self="historyOpen = false">
        <div class="assistant__history" role="dialog" aria-modal="true" aria-label="聊天记录">
          <AiChatSidebar
            :sessions="history"
            :active-id="conversationId"
            @toggle="historyOpen = false"
            @new-chat="clearChat"
            @select="selectHistory"
            @rename="renameHistory"
            @remove="removeHistory"
            @settings="historyOpen = false; settings = true; settingsTab = 'data'"
          />
        </div>
      </div>
      <div v-if="settings" class="assistant__modal-mask" @click.self="settings = false">
        <section class="assistant__settings" role="dialog" aria-modal="true" aria-label="设置">
          <header>
            <strong>设置</strong>
            <button type="button" class="reference-icon-button" aria-label="关闭设置" @click="settings = false"><AiChatIcon name="close" /></button>
          </header>
          <div class="assistant__settings-body">
            <nav aria-label="设置分类">
              <button type="button" :aria-pressed="settingsTab === 'general'" @click="settingsTab = 'general'">通用设置</button>
              <button type="button" :aria-pressed="settingsTab === 'data'" @click="settingsTab = 'data'">数据管理</button>
            </nav>
            <div v-if="settingsTab === 'general'" class="assistant__settings-fields">
              <label>主题
                <select v-model="chatTheme">
                  <option value="system">跟随系统</option><option value="light">浅色</option><option value="dark">深色</option>
                </select>
              </label>
              <label>朗读音色
                <select v-model="selectedVoice"><option value="stella">海星</option><option value="tide">潮汐</option></select>
              </label>
              <label>模型
                <select v-model="providerId" :disabled="optionsLoading || !!chatAttachments.length || streaming">
                  <option v-if="!options.length" :value="null">未配置模型</option>
                  <option v-for="option in options" :key="option.id" :value="option.id">{{ option.providerName }}</option>
                </select>
              </label>
              <label>思考强度
                <select v-model="preferredThinking" @change="thinking = deepThinking ? preferredThinking : 'none'">
                  <option value="low">低</option><option value="high">高</option><option value="max">极</option>
                </select>
              </label>
            </div>
            <div v-else class="assistant__settings-fields">
              <div><span>导出对话</span><button type="button" :disabled="!history.length" @click="exportHistory">导出</button></div>
              <div><span>学工管理系统</span><button type="button" @click="closeAssistant">返回工作台</button></div>
            </div>
          </div>
        </section>
      </div>
      <FilePreviewDialog ref="attachmentDialog" />
      <AiImageLightbox ref="imageLightbox" />
      <Teleport to="body">
        <div
          v-if="citeTip"
          class="cite-tip"
          :style="{ left: `${citeTip.left}px`, top: `${citeTip.top}px` }"
        >
          {{ citeTip.text }}
        </div>

      </Teleport>
    </section>
  </Transition>

  <button
    type="button"
    class="fab"
    :class="{ 'fab--open': open, 'fab--thinking': streaming }"
    :aria-expanded="open"
    aria-label="打开智能助手"
    @click="toggle"
  >
    <span class="fab__mark">
      <AiMark :size="25" />
    </span>
    <span v-if="!open" class="fab__tip" aria-hidden="true">智枢</span>
  </button>
</template>

<style scoped>
/* ============================= 悬浮入口 ============================= */
.fab {
  position: fixed;
  right: var(--space-5);
  bottom: var(--space-5);
  z-index: var(--z-ai);
  width: 3.5rem;
  height: 3.5rem;
  display: grid;
  place-items: center;
  border: 1px solid transparent;
  border-radius: var(--radius-pill);
  color: var(--color-text-inverse);
  background: #4d6bfe;
  box-shadow: var(--elevation-3);
  cursor: pointer;
  transition:
    transform var(--duration-move) var(--curve-standard),
    box-shadow var(--duration-move) var(--curve-standard);
  -webkit-tap-highlight-color: transparent;
}

.fab__mark {
  position: relative;
  z-index: 2;
  display: grid;
  place-items: center;
  transition: transform var(--duration-complex) var(--curve-standard);
}

@media (hover: hover) {
  .fab:hover {
    transform: translateY(-2px);
    box-shadow: var(--elevation-3);
  }

  .fab:hover .fab__tip {
    opacity: 1;
    transform: translateX(0);
  }
}

.fab:active {
  transform: scale(var(--scale-press));
}

.fab:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
}

.fab__tip {
  position: absolute;
  right: calc(100% + var(--space-3));
  padding: var(--space-1) var(--space-3);
  font-size: var(--font-size-s);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-pill);
  box-shadow: var(--elevation-1);
  opacity: 0;
  transform: translateX(var(--distance-m));
  transition:
    opacity var(--duration-local) var(--curve-standard),
    transform var(--duration-local) var(--curve-standard);
  white-space: nowrap;
  pointer-events: none;
}

.fab--open {
  transform: scale(0.86);
}

/* 聊天内容沿用 chat-demo 的版式，外层为智枢的可拉伸浮窗。 */
.assistant {
  --message-list-max-width: 840px;
  --message-list-padding-horizontal: 44px;
  --chat-accent: var(--dsw-alias-brand-primary);
  --chat-accent-ink: var(--dsw-alias-brand-text);
  --chat-surface: var(--dsw-alias-bg-base);
  --chat-soft: var(--dsw-specific-sidebar-fill);
  --chat-page: var(--dsw-alias-bg-base);
  --chat-line: var(--dsw-alias-border-l2);
  --chat-ink: var(--dsw-alias-label-primary);
  --chat-muted: var(--dsw-alias-label-secondary);
  --chat-blue-soft: var(--dsw-specific-bubble);
  --chat-focus: var(--dsw-alias-brand-text);
  --chat-code-keyword: #cf222e;
  --chat-code-string: #22863a;
  position: fixed;
  right: var(--space-5);
  bottom: calc(var(--space-5) + 4.2rem);
  width: min(32rem, calc(100vw - 2rem));
  height: min(78dvh, 44rem);
  max-width: calc(100vw - 2rem);
  max-height: calc(100dvh - 6rem);
  z-index: var(--z-ai);
  display: flex;
  background: var(--dsw-alias-bg-base);
  color: var(--dsw-alias-label-primary);
  font: 14px/1.5 var(--dsw-font-family);
  border: 1px solid var(--dsw-alias-border-l2);
  border-radius: 20px;
  box-shadow: var(--elevation-3);
  overflow: hidden;
}
.assistant--resizing { user-select: none; }
.assistant__grip { position: absolute; z-index: 15; touch-action: none; }
.assistant__grip--w { left: 0; top: 16px; bottom: 0; width: 8px; cursor: ew-resize; }
.assistant__grip--h { top: 0; left: 16px; right: 0; height: 8px; cursor: ns-resize; }
.assistant__grip--corner { top: 4px; left: 4px; width: 18px; height: 18px; cursor: nwse-resize; }
.assistant__grip--corner::after { content: ''; position: absolute; top: 6px; left: 6px; width: 8px; height: 8px; border-left: 1px solid var(--chat-muted); border-top: 1px solid var(--chat-muted); border-radius: 4px 0 0; opacity: 0; }
.assistant__grip--corner:hover::after, .assistant--resizing .assistant__grip--corner::after { opacity: .65; }
.assistant__main { position: relative; display: flex; flex: 1; flex-direction: column; min-width: 0; }
.assistant__source-pane { position: absolute; z-index: 11; inset: 49px 0 0 auto; display: flex; flex-direction: column; width: min(100%, 390px); border-left: 1px solid var(--dsw-alias-border-l2); background: var(--dsw-alias-bg-base); }
.assistant__source-pane header { display: flex; align-items: center; justify-content: space-between; min-height: 60px; padding: 0 14px 0 20px; border-bottom: 1px solid var(--dsw-alias-border-l2); }
.assistant__source-content { flex: 1; min-height: 0; overflow-y: auto; padding: 8px; }
.assistant__source-record { display: block; padding: 12px; margin-bottom: 6px; border-radius: 12px; color: var(--dsw-alias-label-primary); white-space: pre-wrap; text-decoration: none; }
a.assistant__source-record:hover { background: var(--dsw-alias-interactive-bg-hover); }
.assistant__source-record p { margin: 0; color: var(--dsw-alias-label-secondary); }
.assistant__head {
  display: flex;
  align-items: center;
  flex-shrink: 0;
  gap: 6px;
  height: 49px;
  padding: 0 12px 0 16px;
  border-bottom: 1px solid var(--dsw-alias-border-l1);
}
.assistant__title { flex: 1; min-width: 0; font: var(--dsw-font-s-strong-14); }
.assistant__greeting { margin: 0 0 21px; text-align: center; font-size: 24px; line-height: 32px; font-weight: 600; }
.assistant__main--welcome .assistant__composer {
  position: absolute;
  left: 50%;
  top: calc(50% - 32px);
  transform: translate(-50%, -50%);
}
.assistant__caveat { flex-shrink: 0; margin: 0; padding: 6px 0; font-size: 11px; line-height: 16px; text-align: center; color: var(--dsw-alias-label-tertiary); }
.assistant__modal-mask { position: absolute; z-index: 12; inset: 0; display: grid; place-items: center; background: #0004; }
.assistant__history { width: min(360px, 100% - 24px); height: min(480px, 100% - 30px); overflow: hidden; border-radius: 16px; box-shadow: 0 12px 40px #0003; }
.assistant__history :deep(.reference-sider) { width: 100%; max-width: none; border: 0; }
.assistant__settings { width: min(650px, 100% - 24px); border-radius: 16px; background: var(--dsw-alias-bg-base); box-shadow: 0 12px 54px #0003; }
.assistant__settings > header { display: flex; align-items: center; justify-content: space-between; padding: 14px 18px; font-size: 16px; }
.assistant__settings-body { display: flex; gap: 18px; min-height: 240px; padding: 0 18px 18px; }
.assistant__settings nav { display: flex; flex-direction: column; align-items: stretch; gap: 4px; width: 112px; flex-shrink: 0; }
.assistant__settings nav button { padding: 8px; border: 0; border-radius: 8px; background: transparent; text-align: left; }
.assistant__settings nav button[aria-pressed='true'] { background: var(--dsw-alias-interactive-bg-hover); }
.assistant__settings-fields { flex: 1; min-width: 0; }
.assistant__settings-fields > :is(label, div) { display: flex; gap: 8px; justify-content: space-between; align-items: center; min-height: 54px; border-bottom: 1px solid var(--dsw-alias-border-l1); }
.assistant__settings-fields :is(select, button) { max-width: 200px; min-height: 32px; padding: 4px 9px; border: 1px solid var(--dsw-alias-border-l2); border-radius: 8px; background: var(--dsw-alias-bg-base); color: inherit; }
.assistant__messages {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior: contain;
  scrollbar-gutter: stable both-edges;
  scrollbar-color: #00000014 transparent;
  display: flex;
  flex-direction: column;
  padding-bottom: 24px;
}
.message {
  display: flex;
  flex-shrink: 0;
  width: calc(var(--message-list-max-width) - 2 * var(--message-list-padding-horizontal));
  max-width: calc(100% - 40px);
  align-self: center;
}
.message:first-child { padding-top: 34px; }
.message--user { justify-content: flex-end; padding-bottom: 16px; }
.message--assistant { padding: 6px 0 15px; }
.message__body { min-width: 0; max-width: calc(100% - 88px); font: var(--dsw-font-markdown-base); overflow-wrap: anywhere; }
.message--user .message__body { font: 16px/24px var(--dsw-font-family); }
.message--assistant .message__body { width: 100%; max-width: 100%; }
.assistant__composer {
  flex-shrink: 0;
  align-self: center;
  width: calc(var(--message-list-max-width) - 64px);
  max-width: calc(100% - 32px);
}

.message__error {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-block-start: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--dsw-alias-interactive-bg-hover-danger);
  color: var(--dsw-alias-state-error-primary);
  font: var(--dsw-font-markdown-small);
}
.message__error p { margin: 0; color: var(--dsw-alias-label-primary); overflow-wrap: anywhere; }

.message__typing {
  display: inline-flex;
  gap: 0.25rem;
  margin: 0;
}

.message__typing i {
  width: 0.3rem;
  height: 0.3rem;
  background: var(--color-text-tertiary);
  border-radius: var(--radius-pill);
  animation: typing 1.1s ease-in-out infinite;
}

.message__typing i:nth-child(2) {
  animation-delay: 0.15s;
}

.message__typing i:nth-child(3) {
  animation-delay: 0.3s;
}

@keyframes typing {
  0%,
  100% {
    opacity: 0.35;
    transform: translateY(0);
  }
  50% {
    opacity: 1;
    transform: translateY(-0.12rem);
  }
}

/* 工具区和正文之间的分隔线。 */
.steps { display: grid; gap: 4px; padding-bottom: 6px; }
.step + .step { border-top: 1px solid var(--color-border-subtle); }
.step__summary {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  min-height: 2.25rem;
  padding: var(--space-2) 0;
  font-size: var(--font-size-xs);
  line-height: var(--line-height-normal);
  color: var(--color-text-tertiary);
  cursor: pointer;
  list-style: none;
}
.step__summary::-webkit-details-marker { display: none; }
.step__icon { width: 1rem; height: 1rem; flex: none; }
.step__icon--running { animation: activity-pulse 1.5s ease-in-out infinite; }
@keyframes activity-pulse { 50% { opacity: .4; } }
.step__label { min-width: 0; }
.step__detail { margin-left: auto; white-space: nowrap; }
.step__chevron { margin-left: auto; }
.step__detail + .step__chevron { margin-left: 0; }
.step__body { padding: var(--space-1) 0 var(--space-3); color: var(--color-text-secondary); font-size: var(--font-size-s); }
.step__list { display: grid; gap: var(--space-4); margin: 0; padding: 0; list-style: none; }
.step__source { padding: 0; border: 0; background: transparent; color: var(--color-text-secondary); font: inherit; cursor: pointer; text-align: left; }
.step__snippet { margin: var(--space-1) 0 0; color: var(--color-text-tertiary); line-height: var(--line-height-relaxed); }

.cites {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px var(--space-2);
  margin-top: var(--space-2);
  padding-top: var(--space-2);
  border-top: 1px solid var(--color-border-subtle);
}

.cites__label {
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
}

.cites__item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 100%;
  padding: 2px 6px;
  border: 0;
  border-radius: var(--radius-xs);
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  cursor: pointer;
  transition: background-color var(--duration-instant) var(--curve-standard);
}

.cites__item:hover {
  background: var(--color-bg-hover);
  color: var(--color-brand);
}

.cites__num {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 1.2em;
  height: 1.2em;
  border-radius: var(--radius-pill);
  background: var(--color-bg-sunken);
  color: var(--color-text-secondary);
  font-weight: var(--font-weight-semibold);
}

.cites__doc {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 悬浮提示：跟随鼠标，显示被引文档名 */
.cite-tip {
  position: fixed;
  z-index: calc(var(--z-ai) + 1);
  max-width: 20rem;
  padding: 5px 8px;
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-xs);
  background: var(--color-bg-sunken);
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
  box-shadow: var(--elevation-2);
  pointer-events: none;
}

/* --- 输入区 --- */
.assistant__latest {
  flex-shrink: 0;
  align-self: center;
  margin: 0 0 var(--space-2);
  padding: var(--space-1) var(--space-3);
  font: inherit;
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
  border: 0;
  border-radius: var(--radius-pill);
  cursor: pointer;
}
.assistant__latest:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
}

.assistant__drop {
  position: absolute;
  inset: 0;
  z-index: 5;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--space-4);
  padding: var(--space-5);
  text-align: center;
  background: color-mix(in srgb, var(--color-bg-surface) 92%, transparent);
  backdrop-filter: blur(4px);
  color: var(--color-text-primary);
  pointer-events: none;
}
.assistant__drop svg { color: var(--color-brand); }
.assistant__drop strong { font-size: var(--font-size-l); font-weight: 500; }
.assistant__drop span { color: var(--color-text-secondary); font-size: var(--font-size-s); }
.assistant__attachments {
  display: flex;
  gap: var(--space-2);
  overflow-x: auto;
  padding: var(--space-1);
  flex-shrink: 0;
}
.attachment {
  position: relative;
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex: 0 0 auto;
  width: 14rem;
  max-width: 90%;
  min-height: 3.75rem;
  box-sizing: border-box;
  padding: var(--space-2) var(--space-5) var(--space-2) var(--space-3);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
  font-size: var(--font-size-s);
}
.attachment__open { display: flex; align-items: center; gap: var(--space-2); flex: 1; min-width: 0; padding: 0; border: 0; background: transparent; font: inherit; text-align: left; cursor: pointer; }
.message__thumbnail { display: block; max-width: 12rem; max-height: 10rem; object-fit: contain; border-radius: var(--radius-s); margin-bottom: var(--space-2); }
.message__attachment { padding: 0; border: 0; background: transparent; color: inherit; text-align: left; font: inherit; cursor: pointer; overflow-wrap: anywhere; }
.message__attachment:hover { text-decoration: underline; }
.attachment__info { min-width: 0; flex: 1; }
.attachment__name { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--color-text-primary); }
.attachment small { display: block; margin-top: var(--space-1); color: var(--color-text-secondary); overflow-wrap: anywhere; }
.attachment__icon { color: var(--color-brand); flex: none; }
.attachment__preview { width: 2.5rem; height: 2.5rem; object-fit: cover; border-radius: var(--radius-s); flex: none; }
.attachment__remove {
  flex: none;
  display: grid;
  place-items: center;
  width: 2.25rem;
  height: 2.25rem;
  padding: 0;
  border: 0;
  border-radius: var(--radius-s);
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
}
.attachment__remove { position: absolute; top: 0; right: 0; width: 1.5rem; height: 1.5rem; }
.attachment__remove:disabled { color: var(--color-text-disabled); cursor: not-allowed; }
.attachment--error { border-color: var(--color-danger-border); }
.attachment--error small { color: var(--color-danger-text); }
.attachment__open:focus-visible, .attachment__remove:focus-visible, .message__attachment:focus-visible { outline: var(--focus-ring-width) solid var(--color-border-focus); }
.message__attachments { display: flex; flex-direction: column; gap: var(--space-1); margin-bottom: var(--space-2); font-size: var(--font-size-s); color: var(--color-text-secondary); overflow-wrap: anywhere; }
/* --- 面板转场 --- */
.ai-panel-enter-active,
.ai-panel-leave-active {
  transition: opacity .2s ease;
}

.ai-panel-enter-from,
.ai-panel-leave-to {
  opacity: 0;
}

.fab--open { visibility: hidden; }

@media (max-width: 1023px) {
  .assistant { --message-list-max-width: 712px; --message-list-padding-horizontal: 36px; }
}
@media (max-width: 767px) {
  .assistant { left: 12px; right: 12px; width: auto; height: min(70dvh, 36rem); bottom: calc(var(--bottom-nav-height) + 4.8rem); }
  .assistant__grip { display: none; }
  .fab { right: var(--space-4); bottom: calc(var(--bottom-nav-height) + var(--space-4)); }
  .assistant__messages { scrollbar-gutter: auto; }
  .assistant__greeting { font-size: 20px; line-height: 28px; font-weight: 500; }
  .assistant__caveat { padding-bottom: max(6px, env(safe-area-inset-bottom)); }
  .assistant__settings { align-self: end; width: 100%; border-radius: 16px 16px 0 0; }
  .assistant__settings-body { flex-direction: column; }
  .assistant__settings nav { width: auto; flex-direction: row; }
}
@media (max-width: 439px) {
  .message__body { max-width: calc(100% - 68px); }
}
@media (prefers-reduced-motion: reduce) {
  .fab,
  .fab__mark {
    transition: none;
  }

  .fab:hover,
  .fab:active,
  .fab--open {
    transform: none;
  }

  .step__icon--running,
  .message__typing i {
    animation: none;
  }

}

.message__notice { margin: var(--space-2) 0 var(--space-3); padding: 0; color: var(--chat-muted); font-size: var(--font-size-xs); line-height: var(--line-height-relaxed); }
.step__summary:focus-visible, .step__source:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus); outline-offset: var(--focus-ring-offset); border-radius: var(--radius-xs);
}
@media (hover: hover) { .step__summary:hover, .step__source:hover { color: var(--color-text-primary); } }
</style>
