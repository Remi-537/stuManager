/**
 * AI 模块接口封装。
 *
 * 三个特殊点（与普通 CRUD 不同）：
 *  1. 对话是 SSE 流：用 fetch + ReadableStream 手动解析 `event:/data:` 帧，
 *     不用 EventSource（它只支持 GET，且无法携带问题与历史）。
 *  2. 知识库上传用 XMLHttpRequest 展示进度；聊天附件需等待服务端解析完成。
 *  3. 失败语义沿用全局铁律：业务错误看 body.code，绝不只看 HTTP 状态码。
 */
import { API_BASE, AbortError, BizError, NetError, http } from '../http'
import type { PageResult, PageQuery } from '../types'

// ---------------------------------------------------------------------------
// 类型
// ---------------------------------------------------------------------------

export type AiApiType = 'CHAT_COMPLETIONS' | 'RESPONSES' | 'DASHSCOPE'
export type AiThinkingCode = 'none' | 'low' | 'high' | 'max'
export type AiProviderKind = 'CHAT' | 'EMBEDDING'

export interface AiProviderVO {
  id: number
  providerCode: string
  /** CHAT 聊天模型 / EMBEDDING 向量模型 */
  providerKind: AiProviderKind
  providerKindLabel: string
  providerName: string
  apiType: AiApiType
  apiTypeLabel: string
  baseUrl: string
  chatModel: string
  /** 视觉识别模型名（PU 截图识别用；为空表示未开启截图识别） */
  visionModel: string | null
  apiKeySet: boolean
  apiKeyMask: string
  embeddingBaseUrl: string | null
  embeddingModel: string | null
  embeddingDim: number | null
  embeddingKeySet: boolean
  embeddingKeyMask: string
  defaultThinking: AiThinkingCode
  defaultThinkingLabel: string
  enabled: number
  isDefault: number
  sort: number
  remark: string | null
  createTime: string | null
}

export interface AiProviderOption {
  id: number
  providerName: string
  chatModel: string
  apiType: AiApiType
  defaultThinking: AiThinkingCode
  /** 1 = 全局默认 */
  isDefault?: number | null
}

export interface AiProviderSavePayload {
  providerCode: string
  providerName: string
  /** CHAT 聊天模型 / EMBEDDING 向量模型 */
  providerKind: AiProviderKind
  apiType?: AiApiType
  baseUrl?: string
  /** 留空 = 沿用原密钥 */
  apiKey?: string
  chatModel?: string
  /** 视觉识别模型名；留空 = 关闭 PU 截图识别 */
  visionModel?: string
  embeddingBaseUrl?: string
  embeddingApiKey?: string
  embeddingModel?: string
  embeddingDim?: number | null
  defaultThinking: AiThinkingCode
  enabled: number
  isDefault: number
  sort?: number
  remark?: string
}

export interface AiKnowledgeDoc {
  chatPublished: number
  id: number
  docName: string
  fileName: string
  fileExt: string
  fileSize: number
  chunkCount: number
  charCount: number
  /** 0 排队中 1 解析中 2 已入库 3 失败 */
  status: number
  statusLabel: string
  errorMsg: string | null
  createTime: string | null
}

export interface AiChatSource {
  docId: number
  docName: string
  snippet: string
  /** 预览正文（后端做了邻块合并，最多 800 字） */
  content?: string
  score: number
}

/** 工具调用过程事件（只读工具，后端已按数据范围过滤并剔除隐私字段） */
export interface AiToolEvent {
  id: string
  name: string
  label: string
  status: 'running' | 'done' | 'error'
  summary?: string
  durationMs?: number
  arguments?: unknown
  result?: unknown
}

export interface AiWebSearchSource {
  title: string
  url: string
  snippet: string
}

export interface AiKnowledgeHealth {
  embeddingReady: boolean
  embeddingModel: string
  embeddingDim: number
  vectorReady: boolean
}

export interface AiChatHistoryItem {
  role: 'user' | 'assistant'
  content: string
}

export interface AiChatAttachment {
  id: string
  name: string
  size: number
}

export interface AiChatPayload {
  conversationId?: string | null
  providerId?: number | null
  question: string
  regenerateReplyId?: string
  replaceLatestQuestion?: boolean
  attachmentIds?: string[]
  thinkingLevel?: AiThinkingCode
  useKnowledge?: boolean
  saveHistory?: boolean
  webSearch?: boolean
  history?: AiChatHistoryItem[]
}

export interface AiHistorySummary {
  id: string
  title: string
  createdAt: number
  updatedAt: number
}

export interface AiHistoryDetail {
  summary: AiHistorySummary
  turns: AiChatHistoryItem[]
  display: unknown
  latestReply?: { id: string; providerId: number | null; thinking: AiThinkingCode; webSearch?: boolean }
}

const historyPath = '/ai/chat/history'

export function listAiHistory(): Promise<AiHistorySummary[]> {
  return http.get<AiHistorySummary[]>(historyPath)
}

export function getAiHistory(id: string): Promise<AiHistoryDetail> {
  return http.get<AiHistoryDetail>(`${historyPath}/${encodeURIComponent(id)}`)
}

export function renameAiHistory(id: string, title: string): Promise<void> {
  return http.put<void>(`${historyPath}/${encodeURIComponent(id)}/title`, { data: { title } })
}

export function saveAiHistoryDisplay(id: string, replyId: string, messages: unknown[]): Promise<void> {
  return http.put<void>(`${historyPath}/${encodeURIComponent(id)}/display`, { data: { replyId, messages } })
}

export type AiVoice = 'stella' | 'tide'

export async function transcribeAiAudio(
  recording: Blob, providerId: number | null, signal?: AbortSignal,
): Promise<string> {
  const form = new FormData()
  form.append('file', recording, 'recording.wav')
  if (providerId != null) form.append('providerId', String(providerId))
  const response = await fetch(`${API_BASE}/ai/chat/speech/asr`, {
    method: 'POST', body: form, credentials: 'include', signal,
  })
  const result = await response.json() as { code: number; data?: string; msg?: string }
  if (!response.ok || typeof result.data !== 'string') throw new BizError(result.code, result.msg || '语音识别失败')
  return result.data
}

export async function synthesizeAiSpeech(
  text: string, providerId: number | null, voice: AiVoice, signal: AbortSignal,
): Promise<ReadableStream<Uint8Array>> {
  const encoded = await http.post<string>('/ai/chat/speech/tts', {
    data: { text, providerId, voice }, signal, timeoutMs: 70_000,
  })
  const bytes = Uint8Array.from(atob(encoded), (character) => character.charCodeAt(0))
  return new Blob([bytes]).stream()
}

export interface AiBusinessResult {
  id: string
  label: string
  result: Record<string, unknown>
}

export interface AiStreamHandlers {
  onSession?: (info: { conversationId: string; mode: 'PUBLIC' | 'STAFF' }) => void
  onNotice?: (message: string) => void
  onBusinessResult?: (info: AiBusinessResult) => void
  onSources?: (items: AiChatSource[]) => void
  onReasoning?: (text: string) => void
  onReasoningStatus?: (info: { status: 'running' | 'done'; durationMs?: number }) => void
  onContent?: (text: string) => void
  onTool?: (info: AiToolEvent) => void
  onDone?: (info: { providerName: string; chatModel: string; thinking: AiThinkingCode; replyId?: string }) => void
  onError?: (message: string) => void
}

// ---------------------------------------------------------------------------
// 模型配置
// ---------------------------------------------------------------------------

export function listProviders(kind?: AiProviderKind, signal?: AbortSignal): Promise<AiProviderVO[]> {
  return http.get<AiProviderVO[]>('/ai/providers', { params: { kind }, signal, silent: Boolean(signal) })
}

export function listProviderOptions(): Promise<AiProviderOption[]> {
  return http.get<AiProviderOption[]>('/ai/providers/options')
}

export function createProvider(payload: AiProviderSavePayload): Promise<number> {
  return http.post<number>('/ai/providers', { data: payload })
}

export function updateProvider(id: number, payload: AiProviderSavePayload): Promise<void> {
  return http.put<void>(`/ai/providers/${id}`, { data: payload })
}

export function deleteProvider(id: number): Promise<void> {
  return http.del<void>(`/ai/providers/${id}`)
}

// ---------------------------------------------------------------------------
// 知识库
// ---------------------------------------------------------------------------

export interface AiKnowledgeQuery extends PageQuery {
  keyword?: string
  status?: number | null
}

export function listKnowledge(query: AiKnowledgeQuery): Promise<PageResult<AiKnowledgeDoc>> {
  return http.get<PageResult<AiKnowledgeDoc>>('/ai/knowledge', {
    params: {
      keyword: query.keyword,
      status: query.status,
      pageNum: query.pageNum,
      pageSize: query.pageSize,
    },
  })
}

export function deleteKnowledge(id: number): Promise<void> {
  return http.del<void>(`/ai/knowledge/${id}`)
}

export function searchKnowledge(keyword: string, topK = 5): Promise<AiChatSource[]> {
  return http.get<AiChatSource[]>('/ai/knowledge/search', { params: { keyword, topK } })
}

export function knowledgeHealth(): Promise<AiKnowledgeHealth> {
  return http.get<AiKnowledgeHealth>('/ai/knowledge/health')
}

/**
 * 上传知识库文件（带真实进度）。
 *
 * @param onProgress 0-100 的整数百分比
 */
export function uploadKnowledge(
  file: File,
  onProgress: (percent: number) => void,
  signal?: AbortSignal,
): Promise<number> {
  return new Promise<number>((resolve, reject) => {
    const xhr = new XMLHttpRequest()
    xhr.open('POST', `${API_BASE}/ai/knowledge/upload`)
    xhr.withCredentials = true
    xhr.responseType = 'text'

    xhr.upload.onprogress = (event) => {
      if (event.lengthComputable && event.total > 0) {
        onProgress(Math.min(99, Math.round((event.loaded / event.total) * 100)))
      }
    }
    xhr.onload = () => {
      let body: { code?: number; msg?: string; data?: number } | null = null
      try {
        body = JSON.parse(xhr.responseText) as { code?: number; msg?: string; data?: number }
      } catch {
        reject(new NetError(`上传失败（HTTP ${xhr.status}）`, xhr.status))
        return
      }
      if (!body || typeof body.code !== 'number') {
        reject(new NetError(`上传失败（HTTP ${xhr.status}）`, xhr.status))
        return
      }
      if (body.code !== 200) {
        reject(new BizError(body.code, body.msg || '上传失败'))
        return
      }
      onProgress(100)
      resolve(Number(body.data ?? 0))
    }
    xhr.onerror = () => reject(new NetError('网络连接失败，请检查网络后重试'))
    xhr.onabort = () => reject(new AbortError())

    if (signal) {
      if (signal.aborted) {
        xhr.abort()
        return
      }
      signal.addEventListener('abort', () => xhr.abort(), { once: true })
    }

    const form = new FormData()
    form.append('file', file)
    xhr.send(form)
  })
}

/** 上传后会在模型服务完成解析；附件绑定会话后可在后续问答继续引用。 */
export function uploadChatAttachment(file: File, providerId: number, signal?: AbortSignal): Promise<AiChatAttachment> {
  const formData = new FormData()
  formData.append('providerId', String(providerId))
  formData.append('file', file)
  return http.post<AiChatAttachment>('/ai/chat/attachments', { formData, signal, timeoutMs: 170000, silent: true })
}

export function deleteChatAttachment(id: string): Promise<void> {
  return http.del<void>(`/ai/chat/attachments/${encodeURIComponent(id)}`, { silent: true })
}

// ---------------------------------------------------------------------------
// 流式对话
// ---------------------------------------------------------------------------

/**
 * 发起流式对话。事件契约与后端一致：
 * sources / reasoning / content / done / error。
 */
/** 先取得会话编号，取消首次附件问答后仍能在同一会话重试。 */
export function createChatConversation(signal?: AbortSignal): Promise<string> {
  return http.post<string>('/ai/chat/conversations', { signal, silent: true })
}

export function deleteChatConversation(id: string): Promise<void> {
  return http.del<void>(`/ai/chat/conversations/${encodeURIComponent(id)}`)
}

export function publishKnowledge(id: number, published: boolean): Promise<void> {
  return http.put<void>(`/ai/knowledge/${id}/publication?published=${published}`)
}

export async function streamChat(
  payload: AiChatPayload,
  handlers: AiStreamHandlers,
  signal?: AbortSignal,
): Promise<void> {
  let response: Response
  try {
    response = await fetch(`${API_BASE}/ai/chat/stream`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream' },
      credentials: 'include',
      body: JSON.stringify(payload),
      signal,
    })
  } catch {
    if (signal?.aborted) throw new AbortError()
    throw new NetError('网络连接失败，请检查网络后重试')
  }

  if (!response.ok) {
    throw new NetError(`对话请求失败（HTTP ${response.status}）`, response.status)
  }

  // 未登录/参数错误时后端回的是统一 JSON（不是事件流），先分流
  const contentType = response.headers.get('content-type') ?? ''
  if (contentType.includes('application/json')) {
    const body = (await response.json()) as { code: number; msg?: string }
    throw new BizError(body.code, body.msg || '对话失败')
  }
  if (!response.body) {
    throw new NetError('当前浏览器不支持流式响应')
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  let terminal = false

  const consume = (block: string): void => {
    const lines = block.split(/\r?\n/)
    let event = 'message'
    const dataLines: string[] = []
    for (const line of lines) {
      if (line.startsWith('event:')) event = line.slice(6).trim()
      else if (line.startsWith('data:')) dataLines.push(line.slice(5).trim())
    }
    if (!dataLines.length) return
    const raw = dataLines.join('\n')
    if (!raw) return
    let data: Record<string, unknown>
    // reasoning / content 是 {"text":"..."} 增量；兼容历史版本直接发纯文本
    if (event === 'reasoning' || event === 'content') {
      const text = extractDelta(raw)
      if (event === 'reasoning') handlers.onReasoning?.(text)
      else handlers.onContent?.(text)
      return
    }
    try {
      const parsed = JSON.parse(raw) as unknown
      // 兼容后端曾用 application/json 发送字符串导致的二次编码
      data = (typeof parsed === 'string' ? JSON.parse(parsed) : parsed) as Record<string, unknown>
    } catch {
      return
    }
    switch (event) {
      case 'session':
        handlers.onSession?.({ conversationId: String(data.conversationId ?? ''), mode: data.mode === 'STAFF' ? 'STAFF' : 'PUBLIC' })
        break
      case 'notice':
        handlers.onNotice?.(String(data.message ?? ''))
        break
      case 'business_result':
        handlers.onBusinessResult?.(data as unknown as AiBusinessResult)
        break
      case 'sources':
        handlers.onSources?.((data.items as AiChatSource[]) ?? [])
        break
      case 'reasoning_status':
        if (data.status === 'running' || data.status === 'done') {
          handlers.onReasoningStatus?.({
            status: data.status,
            durationMs: typeof data.durationMs === 'number' ? data.durationMs : undefined,
          })
        }
        break
      case 'tool':
        handlers.onTool?.({
          id: String(data.id ?? data.name ?? ''),
          name: String(data.name ?? ''),
          label: String(data.label ?? '工具'),
          status: (data.status as 'running' | 'done' | 'error') ?? 'running',
          summary: String(data.summary ?? ''),
          durationMs: typeof data.durationMs === 'number' ? data.durationMs : undefined,
          arguments: data.arguments,
          result: data.result,
        })
        break
      case 'done':
        terminal = true
        handlers.onDone?.({
          providerName: String(data.providerName ?? ''),
          chatModel: String(data.chatModel ?? ''),
          thinking: (data.thinking as AiThinkingCode) ?? 'high',
          replyId: typeof data.replyId === 'string' ? data.replyId : undefined,
        })
        break
      case 'error':
        terminal = true
        handlers.onError?.(String(data.message ?? '对话失败'))
        break
      default:
        break
    }
  }

  try {
    for (;;) {
      const { done, value } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      if (buffer.length > 300_000) throw new NetError('响应数据超过限制')
      const blocks = buffer.split(/\r?\n\r?\n/)
      buffer = blocks.pop() ?? ''
      for (const block of blocks) {
        if (block.trim()) consume(block)
      }
    }
    buffer += decoder.decode()
    if (buffer.trim()) consume(buffer)
    if (!terminal) throw new NetError('对话连接提前结束，请重新查询')
  } catch (error) {
    if (signal?.aborted) throw new AbortError()
    throw new NetError(error instanceof Error ? error.message : '读取响应失败')
  } finally {
    reader.releaseLock()
  }
}

/** 取增量文本：新格式 {"text":"..."}；旧格式为裸文本；再兜底二次编码 */
function extractDelta(raw: string): string {
  try {
    const parsed = JSON.parse(raw) as unknown
    if (typeof parsed === 'string') {
      try {
        const inner = JSON.parse(parsed) as { text?: string }
        return String(inner?.text ?? parsed)
      } catch {
        return parsed
      }
    }
    if (parsed && typeof parsed === 'object' && 'text' in parsed) {
      return String((parsed as { text?: string }).text ?? '')
    }
    return ''
  } catch {
    return raw
  }
}
