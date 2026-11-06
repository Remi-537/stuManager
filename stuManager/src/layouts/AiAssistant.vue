<script setup lang="ts">
/**
 * 右下角悬浮智能助手（精简版）。
 *
 * 【界面取舍】
 *  - 头部只保留标识 + 名称：模型名不再重复展示（切换模型看下拉即可）；
 *  - 消息不再显示"模型 · 版本"脚注，减少视觉噪音；
 *  - 检索知识库 / 思考过程做成**扁平可折叠行**：默认收起，点一下展开细节；
 *  - 正文走轻量 Markdown 渲染（标题/列表/粗体/代码/链接），不再显示 ** 与 1. 原文。
 *
 * 【流式】后端 reasoning/content 事件是纯文本增量，前端逐块拼接；思考过程独立通道，
 * 与正文分开展示，避免"边想边答"混在一起。
 */
import { computed, nextTick, onBeforeUnmount, reactive, ref, watch } from 'vue'

import AiMark from '@/components/ai/AiMark.vue'
import { AbortError, BizError } from '@/api/http'
import { useToast } from '@/composables/useToast'
import { renderMarkdown } from '@/utils/markdown'
import {
  listProviderOptions,
  streamChat,
  type AiChatHistoryItem,
  type AiChatSource,
  type AiProviderOption,
  type AiThinkingCode,
} from '@/api/endpoints/ai'

interface ChatStep {
  /** retrieve / think / tool:{调用id} */
  key: string
  label: string
  status: 'running' | 'done' | 'error' | 'stopped'
  detail?: string
  sources?: AiChatSource[]
  /** 是否展开：思考过程在生成中展开，结束后自动折叠 */
  open?: boolean
}

interface ChatMessage {
  id: number
  role: 'user' | 'assistant'
  content: string
  reasoning?: string
  steps?: ChatStep[]
  error?: string
  stopped?: boolean
  streaming?: boolean
}

const THINKING_OPTIONS: Array<{ code: AiThinkingCode; label: string; hint: string }> = [
  { code: 'none', label: '关', hint: '不输出思考过程，响应最快' },
  { code: 'low', label: '低', hint: '浅层推理' },
  { code: 'high', label: '高', hint: '默认强度' },
  { code: 'max', label: '极', hint: '最深度推理，耗时与消耗最高' },
]

const PROMPT_CHIPS = ['困难补助怎么申请？', '请假审批要走几级？']

const toast = useToast()

const open = ref(false)
const options = ref<AiProviderOption[]>([])
const providerId = ref<number | null>(null)
const thinking = ref<AiThinkingCode>('high')
const messages = ref<ChatMessage[]>([])
const input = ref('')
const streaming = ref(false)
const optionsLoading = ref(false)
const burst = ref(false)

const inputEl = ref<HTMLTextAreaElement | null>(null)
const listEl = ref<HTMLElement | null>(null)
const panelEl = ref<HTMLElement | null>(null)

/** 会话历史缓存键：用 sessionStorage（关闭标签页即清），不污染 localStorage 白名单 */
const SESSION_KEY = 'stu-manager:ai-chat'
let saveTimer: ReturnType<typeof setTimeout> | null = null

/** 用户拖拽后的窗口尺寸（px）；null = 使用 CSS 默认尺寸 */
const size = ref<{ width: number | null; height: number | null }>({ width: null, height: null })
const resizing = ref(false)

let controller: AbortController | null = null
let seq = 0
let burstTimer: ReturnType<typeof setTimeout> | null = null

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
  const maxWidth = Math.min(52 * rootFont, window.innerWidth - 2 * rootFont)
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

const canSend = computed(() => input.value.trim().length > 0 && !streaming.value)

function bump(): void {
  void nextTick(() => {
    const el = listEl.value
    if (el) el.scrollTop = el.scrollHeight
  })
  scheduleSave()
}

/** 会话持久化：只存最近 20 条，流式期间做 400ms 防抖，避免每个 token 都写一次 */
function scheduleSave(): void {
  if (saveTimer) clearTimeout(saveTimer)
  saveTimer = setTimeout(persist, 400)
}

function persist(): void {
  try {
    const plain = messages.value.slice(-20).map((message) => ({
      id: message.id,
      role: message.role,
      content: message.content,
      reasoning: message.reasoning ?? '',
      steps: message.steps ?? [],
    }))
    if (plain.length) {
      window.sessionStorage.setItem(SESSION_KEY, JSON.stringify(plain))
    } else {
      window.sessionStorage.removeItem(SESSION_KEY)
    }
  } catch {
    // 存储不可用（隐私模式等）时静默忽略：会话缓存是便利功能
  }
}

function restoreSession(): void {
  try {
    const raw = window.sessionStorage.getItem(SESSION_KEY)
    if (!raw) return
    const list = JSON.parse(raw) as Array<Partial<ChatMessage>>
    const restored: ChatMessage[] = []
    for (const item of list) {
      if (!item || item.role !== 'user' && item.role !== 'assistant') continue
      restored.push(reactive<ChatMessage>({
        id: Number(item.id) || ++seq,
        role: item.role,
        content: String(item.content ?? ''),
        reasoning: String(item.reasoning ?? ''),
        steps: (item.steps as ChatStep[]) ?? [],
        streaming: false,
      }))
    }
    messages.value = restored
    seq = Math.max(seq, ...restored.map((item) => item.id))
  } catch {
    messages.value = []
  }
}

/** 清空当前会话：正在生成时先停止，再清空列表与缓存 */
function clearChat(): void {
  controller?.abort()
  messages.value = []
  try {
    window.sessionStorage.removeItem(SESSION_KEY)
  } catch {
    // 忽略
  }
  toast.info('已清空当前会话')
}

async function toggle(): Promise<void> {
  if (open.value) {
    open.value = false
    return
  }
  open.value = true
  await nextTick()
  inputEl.value?.focus()
  if (!options.value.length) {
    await loadOptions()
  }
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
      thinking.value = preferred?.defaultThinking ?? 'high'
    }
  } catch {
    // 下拉加载失败不打断面板：发送时会给明确业务提示
  } finally {
    optionsLoading.value = false
  }
}

function onProviderSelect(event: Event): void {
  const value = Number((event.target as HTMLSelectElement).value)
  providerId.value = Number.isFinite(value) && value > 0 ? value : null
  const option = options.value.find((item) => item.id === providerId.value)
  if (option?.defaultThinking) thinking.value = option.defaultThinking
}

function fireBurst(): void {
  burst.value = true
  if (burstTimer) clearTimeout(burstTimer)
  burstTimer = setTimeout(() => {
    burst.value = false
  }, 520)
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
    if (step.key === 'think') step.open = false
  }
}

/** 某条回答的引用文档列表（编号 [1] 对应数组下标 0） */
function sourcesOf(message: ChatMessage): AiChatSource[] {
  return message.steps?.find((step) => step.key === 'retrieve')?.sources ?? []
}

const previewSource = ref<AiChatSource | null>(null)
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
  if (!anchor) return
  previewSource.value = sourcesOf(anchor.message)[anchor.index - 1] ?? null
}

/** 底部"引用文档"列表点击预览 */
function openSource(message: ChatMessage, index: number): void {
  previewSource.value = sourcesOf(message)[index] ?? null
}

function ensureThinkStep(reply: ChatMessage): ChatStep {
  reply.steps = reply.steps ?? []
  let step = reply.steps.find((item) => item.key === 'think')
  if (!step) {
    // 思考过程先展开，让用户看到"正在想什么"；生成结束后再自动折叠
    step = { key: 'think', label: '思考过程', status: 'running', detail: '推理中', open: true }
    reply.steps.push(step)
  }
  return step
}

async function send(preset?: string): Promise<void> {
  const question = (preset ?? input.value).trim()
  if (!question || streaming.value) return

  input.value = ''
  fireBurst()
  messages.value.push({ id: ++seq, role: 'user', content: question })

  // 【必须 reactive】messages 是 ref 数组，直接 push 普通对象后再用原引用改字段，
  // 修改会绕过 Vue 的响应式代理 → 不触发重渲染，表现为"最后一次性弹出"。
  const reply = reactive<ChatMessage>({
    id: ++seq,
    role: 'assistant',
    content: '',
    reasoning: '',
    steps: [{ key: 'retrieve', label: '检索知识库', status: 'running', detail: '检索中' }],
    streaming: true,
  })
  messages.value.push(reply)
  streaming.value = true
  bump()

  // 历史只带"已完成"的过往轮次：先去掉本轮提问与占位回复，再过滤失败/空消息
  const history: AiChatHistoryItem[] = messages.value
    .slice(0, -2)
    .filter((item) => !item.error && item.content.trim().length > 0)
    .slice(-10)
    .map((item) => ({ role: item.role, content: item.content }))

  controller = new AbortController()
  try {
    await streamChat(
      {
        providerId: providerId.value,
        question,
        thinkingLevel: thinking.value,
        useKnowledge: true,
        history,
      },
      {
        onSources: (items) => {
          finishRetrieve(reply, items)
          bump()
        },
        onReasoning: (text) => {
          reply.reasoning = `${reply.reasoning ?? ''}${text}`
          const step = ensureThinkStep(reply)
          step.status = 'running'
          bump()
        },
        onContent: (text) => {
          const think = reply.steps?.find((item) => item.key === 'think')
          if (think) {
            think.status = 'done'
            think.detail = '已完成'
          }
          reply.content += text
          bump()
        },
        onTool: (info) => {
          reply.steps = reply.steps ?? []
          const key = `tool:${info.id || info.name}`
          let step = reply.steps.find((item) => item.key === key)
          if (!step) {
            step = { key, label: info.label, status: 'running', detail: '查询中' }
            reply.steps.push(step)
          }
          step.status = info.status
          step.detail = info.status === 'done' ? info.summary || '完成' : '查询中'
          bump()
        },
        onDone: () => {
          settleSteps(reply, 'done')
        },
        onError: (message) => {
          reply.error = message
          settleSteps(reply, 'error')
          bump()
          toast.error(message)
        },
      },
      controller.signal,
    )
  } catch (error) {
    if (error instanceof AbortError) {
      reply.stopped = true
      if (!reply.content) reply.content = '（已停止生成）'
    } else if (error instanceof BizError) {
      reply.error = error.message
      toast.error(error.message)
    } else {
      reply.error = error instanceof Error ? error.message : '对话失败，请稍后重试'
      toast.error(reply.error)
    }
  } finally {
    settleSteps(reply, reply.error ? 'error' : reply.stopped ? 'stopped' : 'done')
    reply.streaming = false
    streaming.value = false
    controller = null
    bump()
  }
}

function stop(): void {
  controller?.abort()
}

function onKeydown(event: KeyboardEvent): void {
  if (event.key !== 'Enter' || event.shiftKey || event.isComposing) return
  event.preventDefault()
  if (canSend.value) void send()
}

function onDocumentKeydown(event: KeyboardEvent): void {
  if (event.key !== 'Escape') return
  if (previewSource.value) {
    previewSource.value = null
    return
  }
  if (open.value) {
    open.value = false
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
  document.removeEventListener('keydown', onDocumentKeydown)
  controller?.abort()
  if (burstTimer) clearTimeout(burstTimer)
  if (saveTimer) clearTimeout(saveTimer)
  persist()
})

// 组件初始化时恢复本次标签页的会话历史
restoreSession()
</script>

<template>
  <Transition name="ai-panel">
    <section
      v-if="open"
      ref="panelEl"
      class="assistant"
      :class="{ 'assistant--resizing': resizing }"
      :style="panelStyle"
      role="complementary"
      aria-label="智能助手对话"
    >
      <!-- 左上角/左边/上边 拖拽把手：面板贴右下角，所以从左上方向拉大 -->
      <span class="assistant__grip assistant__grip--corner" aria-hidden="true" @pointerdown="startResize('wh', $event)" />
      <span class="assistant__grip assistant__grip--w" aria-hidden="true" @pointerdown="startResize('w', $event)" />
      <span class="assistant__grip assistant__grip--h" aria-hidden="true" @pointerdown="startResize('h', $event)" />

      <header class="assistant__head" title="双击恢复默认窗口大小" @dblclick="resetSize">
        <span class="assistant__badge" :class="{ 'assistant__badge--live': streaming }">
          <AiMark :size="18" :thinking="streaming" />
        </span>
        <strong class="assistant__title">智枢</strong>
        <button
          v-if="messages.length"
          type="button"
          class="assistant__clear"
          aria-label="清空当前会话"
          title="清空当前会话"
          @click="clearChat"
        >
          清空
        </button>
        <button type="button" class="assistant__close" aria-label="收起助手" @click="open = false">×</button>
      </header>

      <div class="assistant__controls">
        <span class="assistant__label">强度</span>
        <div class="thinking" role="group" aria-label="思考强度">
          <button
            v-for="item in THINKING_OPTIONS"
            :key="item.code"
            type="button"
            class="thinking__item"
            :class="{ 'thinking__item--active': thinking === item.code }"
            :title="item.hint"
            :aria-pressed="thinking === item.code"
            @click="thinking = item.code"
          >
            {{ item.label }}
          </button>
        </div>
        <select
          class="assistant__select"
          :value="providerId ?? ''"
          :disabled="optionsLoading || !options.length"
          aria-label="选择模型"
          @change="onProviderSelect"
        >
          <option v-if="!options.length" value="">未配置模型</option>
          <option v-for="item in options" :key="item.id" :value="item.id">{{ item.providerName }}</option>
        </select>
      </div>

      <div
        ref="listEl"
        class="assistant__messages"
        aria-live="polite"
        @click="onMessagesClick"
        @mouseover="onCiteOver"
        @mousemove="onCiteMove"
        @mouseout="onCiteOut"
      >
        <div v-if="!messages.length" class="assistant__empty">
          <p class="assistant__empty-title">查制度、理流程、写说明</p>
          <div class="assistant__chips">
            <button v-for="chip in PROMPT_CHIPS" :key="chip" type="button" class="assistant__chip" @click="send(chip)">
              {{ chip }}
            </button>
          </div>
        </div>

        <div
          v-for="message in messages"
          :key="message.id"
          class="message"
          :class="`message--${message.role}`"
          :data-message-id="message.id"
        >
          <div class="message__body">
            <!-- 过程：扁平可折叠（检索 / 思考） -->
            <div v-if="message.steps && message.steps.length" class="steps">
              <details v-for="step in message.steps" :key="step.key" class="step" :open="step.open === true">
                <summary class="step__summary">
                  <span class="step__dot" :class="`step__dot--${step.status}`" aria-hidden="true" />
                  <span class="step__label">{{ step.label }}</span>
                  <span class="step__detail">{{ step.detail }}</span>
                  <span class="step__chevron" aria-hidden="true">›</span>
                </summary>
                <div class="step__body">
                  <template v-if="step.key === 'retrieve'">
                    <p v-if="!step.sources || !step.sources.length" class="step__empty">知识库未命中相关片段</p>
                    <ul v-else class="step__list">
                      <li v-for="(source, index) in step.sources" :key="source.docName + index">
                        <div class="step__row">
                          <span class="step__doc">《{{ source.docName }}》</span>
                          <span class="step__score">{{ Math.round((source.score ?? 0) * 100) }}%</span>
                        </div>
                        <p class="step__snippet">{{ source.snippet }}</p>
                      </li>
                    </ul>
                  </template>
                  <p v-else-if="step.key === 'think'" class="step__reasoning">{{ message.reasoning || '（无思考内容）' }}</p>
                  <p v-else class="step__tool">
                    工具执行完成，结果仅用于生成回答；涉及学生信息时已按数据范围过滤并剔除隐私字段。
                  </p>
                </div>
              </details>
            </div>

            <!-- 正文：Markdown -->
            <div v-if="message.content" class="md" v-html="renderMarkdown(message.content)" />

            <p v-else-if="message.streaming" class="message__typing" aria-label="正在生成">
              <i /><i /><i />
            </p>

            <p v-if="message.error" class="message__error">{{ message.error }}</p>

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
          </div>
        </div>
      </div>

      <div class="assistant__composer">
        <textarea
          ref="inputEl"
          v-model="input"
          class="assistant__input"
          rows="1"
          placeholder="输入问题，Enter 发送"
          aria-label="输入问题"
          @keydown="onKeydown"
        />
        <button
          v-if="!streaming"
          type="button"
          class="assistant__send"
          :disabled="!canSend"
          aria-label="发送"
          @click="send()"
        >
          <svg viewBox="0 0 24 24" width="16" height="16" fill="none" aria-hidden="true">
            <path d="M4 12 20 5l-4.6 15-5-6.1z" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
          </svg>
        </button>
        <button v-else type="button" class="assistant__stop" aria-label="停止生成" @click="stop()">
          <span aria-hidden="true" />
        </button>
      </div>

      <Teleport to="body">
        <div
          v-if="citeTip"
          class="cite-tip"
          :style="{ left: `${citeTip.left}px`, top: `${citeTip.top}px` }"
        >
          {{ citeTip.text }}
        </div>

        <div
          v-if="previewSource"
          class="cite-preview"
          role="dialog"
          aria-modal="true"
          aria-label="引用文档预览"
          @click.self="previewSource = null"
        >
          <article class="cite-preview__panel">
            <header class="cite-preview__head">
              <div>
                <p class="cite-preview__kicker">引用文档</p>
                <h3 class="cite-preview__title">《{{ previewSource.docName }}》</h3>
              </div>
              <button type="button" class="cite-preview__close" aria-label="关闭预览" @click="previewSource = null">
                ×
              </button>
            </header>
            <p v-if="previewSource.score" class="cite-preview__meta">
              相关度 {{ Math.round((previewSource.score ?? 0) * 100) }}%
            </p>
            <div class="cite-preview__body">{{ previewSource.content || previewSource.snippet }}</div>
          </article>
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
    <span class="fab__halo" aria-hidden="true" />
    <span v-if="burst" class="fab__burst" aria-hidden="true" />
    <span class="fab__mark">
      <AiMark :size="25" :thinking="streaming" />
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
  background: linear-gradient(150deg, var(--color-brand) 0%, var(--color-brand-pressed) 100%);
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

.fab__halo {
  position: absolute;
  inset: -0.3rem;
  border-radius: inherit;
  border: 1px dashed var(--color-brand);
  opacity: 0;
  transform: scale(0.86);
  transition:
    opacity var(--duration-move) var(--curve-standard),
    transform var(--duration-move) var(--curve-standard);
  pointer-events: none;
}

@media (hover: hover) {
  .fab:hover {
    transform: translateY(-2px);
    box-shadow:
      var(--elevation-3),
      0 0 0 0.35rem var(--color-brand-weak);
  }

  .fab:hover .fab__halo {
    opacity: 0.55;
    transform: scale(1.06);
  }

  .fab:hover .fab__mark {
    transform: rotate(120deg);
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

.fab__burst {
  position: absolute;
  inset: 0;
  border-radius: inherit;
  background: radial-gradient(circle, var(--color-text-inverse) 0%, transparent 62%);
  opacity: 0;
  animation: fab-burst 520ms var(--curve-decelerate) forwards;
  pointer-events: none;
}

@keyframes fab-burst {
  0% {
    opacity: 0.5;
    transform: scale(0.4);
  }
  100% {
    opacity: 0;
    transform: scale(2.1);
  }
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

/* ============================= 对话面板 ============================= */
.assistant {
  position: fixed;
  right: var(--space-5);
  bottom: calc(var(--space-5) + 4.2rem);
  z-index: var(--z-ai);
  /* 默认就给足可读空间：宽 30rem、高 76dvh（内容再少也不塌缩） */
  width: min(30rem, calc(100vw - 2rem));
  height: min(76dvh, 42rem);
  max-width: calc(100vw - 2rem);
  max-height: calc(100dvh - 6rem);
  display: flex;
  flex-direction: column;
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-3);
  overflow: hidden;
}

/* 拖拽中：禁掉内部文本选中，光标保持拉伸态 */
.assistant--resizing {
  user-select: none;
}

.assistant__grip {
  position: absolute;
  z-index: 3;
  touch-action: none;
}

.assistant__grip--w {
  left: 0;
  top: 14px;
  bottom: 14px;
  width: 8px;
  cursor: ew-resize;
}

.assistant__grip--h {
  top: 0;
  left: 14px;
  right: 14px;
  height: 8px;
  cursor: ns-resize;
}

.assistant__grip--corner {
  top: 0;
  left: 0;
  width: 18px;
  height: 18px;
  cursor: nwse-resize;
}

/* 左上角两道短线：给"可拖拽"一个可见暗示，不做多余装饰 */
.assistant__grip--corner::after {
  content: '';
  position: absolute;
  top: 5px;
  left: 5px;
  width: 8px;
  height: 8px;
  border-top: 2px solid var(--color-border-control);
  border-left: 2px solid var(--color-border-control);
  border-top-left-radius: 2px;
  opacity: 0.45;
  transition: opacity var(--duration-instant) var(--curve-standard);
}

.assistant__grip--corner:hover::after {
  opacity: 0.9;
}

.assistant__head {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  padding: var(--space-3) var(--space-3) var(--space-2);
}

.assistant__badge {
  display: grid;
  place-items: center;
  width: 1.75rem;
  height: 1.75rem;
  flex: none;
  color: var(--color-text-inverse);
  background: var(--color-brand);
  border-radius: var(--radius-s);
}

.assistant__badge--live {
  animation: badge-breathe 2.2s ease-in-out infinite;
}

@keyframes badge-breathe {
  0%,
  100% {
    box-shadow: 0 0 0 0 var(--color-brand-weak);
  }
  50% {
    box-shadow: 0 0 0 0.25rem var(--color-brand-weak);
  }
}

.assistant__title {
  font-size: var(--font-size-m);
  line-height: var(--line-height-tight);
}

.assistant__close {
  margin-left: auto;
  width: 1.75rem;
  height: 1.75rem;
  flex: none;
  color: var(--color-text-secondary);
  background: transparent;
  border: 0;
  border-radius: var(--radius-pill);
  cursor: pointer;
  font-size: var(--font-size-l);
}

.assistant__close:hover {
  background: var(--color-bg-hover);
}

.assistant__clear {
  margin-left: auto;
  padding: 2px var(--space-2);
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
  background: transparent;
  border: 0;
  border-radius: var(--radius-xs);
  cursor: pointer;
  transition:
    color var(--duration-instant) var(--curve-standard),
    background-color var(--duration-instant) var(--curve-standard);
}

.assistant__clear:hover {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

/* --- 控制条：一行放下，去掉多余标签 --- */
.assistant__controls {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  padding: 0 var(--space-3) var(--space-2);
  border-bottom: 1px solid var(--color-border-subtle);
}

.assistant__label {
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
}

.assistant__select {
  min-width: 0;
  max-width: 8.5rem;
  margin-left: auto;
  min-height: 1.6rem;
  padding: 0 var(--space-2);
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-xs);
}

.thinking {
  display: inline-flex;
  padding: 1px;
  background: var(--color-bg-sunken);
  border-radius: var(--radius-pill);
}

.thinking__item {
  min-width: 1.5rem;
  padding: 1px var(--space-2);
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  background: transparent;
  border: 0;
  border-radius: var(--radius-pill);
  cursor: pointer;
  transition:
    background-color var(--duration-instant) var(--curve-standard),
    color var(--duration-instant) var(--curve-standard);
}

.thinking__item--active {
  color: var(--color-text-inverse);
  background: var(--color-brand);
}

/* --- 消息区 --- */
.assistant__messages {
  flex: 1 1 auto;
  min-height: 7rem;
  padding: var(--space-3);
  overflow-y: auto;
  overscroll-behavior: contain;
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.assistant__empty {
  margin: auto 0;
}

.assistant__empty-title {
  margin: 0 0 var(--space-3);
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
}

.assistant__chips {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.assistant__chip {
  padding: var(--space-2) var(--space-3);
  font-size: var(--font-size-s);
  color: var(--color-text-primary);
  text-align: left;
  background: var(--color-bg-sunken);
  border: 1px solid transparent;
  border-radius: var(--radius-s);
  cursor: pointer;
  transition:
    background-color var(--duration-instant) var(--curve-standard),
    border-color var(--duration-instant) var(--curve-standard);
}

.assistant__chip:hover {
  border-color: var(--color-border-control);
}

.message {
  display: flex;
}

.message--user {
  justify-content: flex-end;
}

.message__body {
  min-width: 0;
  max-width: 92%;
  font-size: var(--font-size-s);
  line-height: var(--line-height-relaxed);
}

.message--user .message__body {
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-inverse);
  background: var(--color-brand);
  border-radius: var(--radius-m) var(--radius-m) var(--radius-xs) var(--radius-m);
}

.message--assistant .message__body {
  max-width: 100%;
}

.message__error {
  margin: var(--space-2) 0 0;
  font-size: var(--font-size-xs);
  color: var(--color-danger-text);
}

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

/* --- 扁平可折叠过程行 --- */
.steps {
  display: flex;
  flex-direction: column;
  margin-bottom: var(--space-2);
}

.step + .step {
  border-top: 1px solid var(--color-border-subtle);
}

.step__summary {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  padding: var(--space-1) 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
  cursor: pointer;
  list-style: none;
  user-select: none;
}

.step__summary::-webkit-details-marker {
  display: none;
}

.step__dot {
  width: 0.35rem;
  height: 0.35rem;
  flex: none;
  border-radius: var(--radius-pill);
  background: var(--color-border-control);
}

.step__dot--running {
  background: var(--color-brand);
  animation: dot-pulse 1.2s ease-in-out infinite;
}

.step__dot--done {
  background: var(--color-success);
}

.step__dot--error {
  background: var(--color-danger);
}

.step__dot--stopped {
  background: var(--color-border-control);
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

.step__label {
  color: var(--color-text-secondary);
}

.step__detail {
  margin-left: auto;
  color: var(--color-text-tertiary);
}

.step__chevron {
  flex: none;
  transition: transform var(--duration-instant) var(--curve-standard);
}

.step[open] .step__chevron {
  transform: rotate(90deg);
}

.step__body {
  margin: 0 0 var(--space-2) 0.6rem;
  padding-left: var(--space-2);
  border-left: 1px solid var(--color-border-subtle);
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}

.step__empty {
  margin: var(--space-1) 0;
  color: var(--color-text-tertiary);
}

.step__list {
  margin: var(--space-1) 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.step__row {
  display: flex;
  align-items: baseline;
  gap: var(--space-2);
}

.step__doc {
  color: var(--color-text-secondary);
}

.step__score {
  margin-left: auto;
  color: var(--color-text-tertiary);
  font-variant-numeric: tabular-nums;
}

.step__snippet {
  margin: 2px 0 0;
  color: var(--color-text-tertiary);
  line-height: var(--line-height-normal);
}

.step__reasoning {
  margin: var(--space-1) 0;
  /* 生成中不设高度上限：让外层的消息列表统一滚动，思考内容始终跟着最新一行 */
  white-space: pre-wrap;
  color: var(--color-text-tertiary);
}

.step__tool {
  margin: var(--space-1) 0;
  color: var(--color-text-tertiary);
}

/* --- Markdown 正文 --- */
.md :deep(p) {
  margin: 0 0 var(--space-2);
}

.md :deep(p:last-child) {
  margin-bottom: 0;
}

.md :deep(h1),
.md :deep(h2),
.md :deep(h3),
.md :deep(h4) {
  margin: var(--space-2) 0 var(--space-1);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

.md :deep(ul),
.md :deep(ol) {
  margin: 0 0 var(--space-2);
  padding-left: 1.15rem;
}

.md :deep(li) {
  margin-bottom: 2px;
}

.md :deep(strong) {
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-primary);
}

.md :deep(.md-inline) {
  padding: 0 3px;
  font-family: var(--font-family-mono);
  font-size: 0.92em;
  background: var(--color-bg-sunken);
  border-radius: 3px;
}

.md :deep(.md-pre) {
  margin: 0 0 var(--space-2);
  padding: var(--space-2);
  overflow-x: auto;
  font-family: var(--font-family-mono);
  font-size: var(--font-size-xs);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-xs);
}

.md :deep(.md-pre code) {
  font-family: inherit;
  white-space: pre;
}

.md :deep(a) {
  color: var(--color-brand);
  text-decoration: underline;
  text-underline-offset: 2px;
}

/* 正文引用编号：圈数字，悬浮高亮；点击由面板事件委托打开预览 */
.md :deep(.md-cite) {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 1.15em;
  height: 1.15em;
  margin: 0 1px;
  padding: 0 0.18em;
  border: 1px solid var(--color-brand);
  border-radius: var(--radius-pill);
  color: var(--color-brand);
  font-size: 0.72em;
  font-weight: var(--font-weight-semibold);
  line-height: 1;
  vertical-align: super;
  cursor: pointer;
  transition:
    color var(--duration-instant) var(--curve-standard),
    background-color var(--duration-instant) var(--curve-standard);
}

.md :deep(.md-cite:hover),
.md :deep(.md-cite:focus-visible) {
  color: var(--color-text-inverse);
  background: var(--color-brand);
  outline: none;
}

/* 回答底部：引用文档清单 */
.cites {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px var(--space-2);
  margin-top: var(--space-2);
  padding-top: var(--space-2);
  border-top: 1px dashed var(--color-border-subtle);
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
  z-index: 2000;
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

/* 引用预览 */
.cite-preview {
  position: fixed;
  inset: 0;
  z-index: 2001;
  display: grid;
  place-items: center;
  padding: var(--space-4);
  background: rgb(0 0 0 / 42%);
}

.cite-preview__panel {
  width: min(36rem, 100vw - 2rem);
  max-height: 74vh;
  display: flex;
  flex-direction: column;
  padding: var(--space-4);
  border-radius: var(--radius-m);
  background: var(--color-bg-base, #fff);
  box-shadow: var(--elevation-3);
}

.cite-preview__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
}

.cite-preview__kicker {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
}

.cite-preview__title {
  margin: 2px 0 0;
  font-size: var(--font-size-l);
  color: var(--color-text-primary);
}

.cite-preview__close {
  border: 0;
  background: transparent;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-l);
  cursor: pointer;
}

.cite-preview__meta {
  margin: var(--space-2) 0 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
}

.cite-preview__body {
  margin-top: var(--space-3);
  overflow-y: auto;
  white-space: pre-wrap;
  font-size: var(--font-size-s);
  line-height: 1.7;
  color: var(--color-text-secondary);
}

/* 表格：窄屏横向滚动，表头与正文用 Token 分隔线，不挤成竖排 */
.md :deep(.md-table-wrap) {
  margin: 0 0 var(--space-2);
  overflow-x: auto;
}

.md :deep(.md-table) {
  width: 100%;
  border-collapse: collapse;
  font-size: var(--font-size-xs);
}

.md :deep(.md-table th),
.md :deep(.md-table td) {
  padding: 4px var(--space-2);
  text-align: left;
  white-space: nowrap;
  border-bottom: 1px solid var(--color-border-subtle);
}

.md :deep(.md-table th) {
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
}

.md :deep(.md-table tbody tr:last-child td) {
  border-bottom: 0;
}

/* --- 输入区 --- */
.assistant__composer {
  display: flex;
  align-items: flex-end;
  gap: var(--space-2);
  padding: var(--space-2) var(--space-3);
  border-top: 1px solid var(--color-border-subtle);
}

.assistant__input {
  flex: 1 1 auto;
  min-height: 2.25rem;
  max-height: 5rem;
  padding: var(--space-1) var(--space-2);
  font: inherit;
  font-size: var(--font-size-s);
  color: var(--color-text-primary);
  resize: none;
  background: var(--color-bg-sunken);
  border: 1px solid transparent;
  border-radius: var(--radius-s);
}

.assistant__input:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
  background: var(--color-bg-surface);
}

.assistant__send,
.assistant__stop {
  width: 2.25rem;
  height: 2.25rem;
  flex: none;
  display: grid;
  place-items: center;
  color: var(--color-text-inverse);
  background: var(--color-brand);
  border: 0;
  border-radius: var(--radius-pill);
  cursor: pointer;
  transition:
    background-color var(--duration-instant) var(--curve-standard),
    transform var(--duration-short) var(--curve-standard);
}

.assistant__send:disabled {
  color: var(--color-text-disabled);
  background: var(--color-bg-sunken);
  cursor: not-allowed;
}

.assistant__send:not(:disabled):hover,
.assistant__stop:hover {
  background: var(--color-brand-hover);
}

.assistant__send:not(:disabled):active,
.assistant__stop:active {
  transform: scale(var(--scale-press));
}

.assistant__stop span {
  width: 0.6rem;
  height: 0.6rem;
  background: currentColor;
  border-radius: 2px;
}

/* --- 面板转场 --- */
.ai-panel-enter-active,
.ai-panel-leave-active {
  transition:
    opacity var(--duration-local) var(--curve-decelerate),
    transform var(--duration-move) var(--curve-decelerate);
  transform-origin: right bottom;
}

.ai-panel-enter-from,
.ai-panel-leave-to {
  opacity: 0;
  transform: translateY(var(--distance-l)) scale(0.97);
}

/* --- 窄屏 --- */
@media (max-width: 767px) {
  .fab {
    right: var(--space-4);
    bottom: calc(var(--bottom-nav-height) + var(--space-4));
  }

  .fab--open {
    transform: scale(0.82);
  }

  .assistant {
    right: var(--space-3);
    left: var(--space-3);
    width: auto;
    height: min(68dvh, 34rem);
    bottom: calc(var(--bottom-nav-height) + var(--space-4) + 4rem);
  }

  /* 窄屏不提供拖拽：由设备宽度决定，避免把手挡住内容 */
  .assistant__grip {
    display: none;
  }
}

@media (prefers-reduced-motion: reduce) {
  .fab,
  .fab__mark,
  .assistant__chip,
  .step__chevron {
    transition: none;
  }

  .fab:hover,
  .fab:active,
  .fab--open {
    transform: none;
  }

  .fab__burst,
  .assistant__badge--live,
  .step__dot--running,
  .message__typing i {
    animation: none;
  }

  .ai-panel-enter-from,
  .ai-panel-leave-to {
    transform: none;
  }
}
</style>
