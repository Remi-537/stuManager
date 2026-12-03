/**
 * 统一请求封装。
 *
 * 【铁律】
 *  1. 业务成败只看 `body.code`，**绝不**用 HTTP 状态码判断（后端业务错误时 HTTP 仍为 200）。
 *  2. 登录态是 Sa-Token 的 HttpOnly Cookie：**不读 Cookie、不存 localStorage/sessionStorage、
 *     不自己拼 Authorization 头**，只依赖浏览器自动携带（credentials: 'include'）。
 *  3. 成功后直接返回 `body.data`，调用方不要再取一次 `.data`。
 *  4. `msg` 是后端原生中文文案，直接透出，前端不自造。
 *
 * 【依赖倒置】本模块不 import store / router（否则与 stores/user.ts → api/auth.ts 形成循环）。
 * 由 main.ts 通过 setToastHandler / setUnauthorizedHandler 注入副作用。
 */
import { API_BASE } from './base'
import {
  TRANSPORT_ERROR_MESSAGE,
  decodeUtf8,
  ensureCryptoSession,
  invalidateCryptoSession,
  openResponse,
  sealRequest,
  type CryptoSession,
  type SealedRequest,
} from './transportCrypto'
import type { PageQuery, Result } from './types'
import { MAX_PAGE_SIZE } from './types'

export { API_BASE } from './base'

type HttpMethod = 'GET' | 'POST' | 'PUT' | 'DELETE'
type ToastKind = 'success' | 'error' | 'info' | 'warning'
export type AuthFailureReason = 'replaced' | 'expired'

/** 业务错误（code !== 200）。msg 为后端文案。 */
export class BizError extends Error {
  readonly code: number

  constructor(code: number, msg: string) {
    super(msg)
    this.name = 'BizError'
    this.code = code
  }
}

/** 网络层错误：连不上、超时、非 JSON、非统一返回体。 */
export class NetError extends Error {
  readonly httpStatus: number | null

  constructor(msg: string, httpStatus: number | null = null) {
    super(msg)
    this.name = 'NetError'
    this.httpStatus = httpStatus
  }
}

/** 请求被主动取消（组件卸载 / 用户离开页面），调用方通常应静默忽略。 */
export class AbortError extends Error {
  constructor() {
    super('请求已取消')
    this.name = 'AbortError'
  }
}

// ---------------------------------------------------------------------------
// 副作用注入点
// ---------------------------------------------------------------------------
type ToastFn = (msg: string, kind: ToastKind) => void
type UnauthorizedFn = (reason: AuthFailureReason) => void
type PendingFn = (pending: number) => void

let toastHandler: ToastFn | null = null
let unauthorizedHandler: UnauthorizedFn | null = null
let passwordChangeHandler: (() => void) | null = null

export function setToastHandler(fn: ToastFn | null): void {
  toastHandler = fn
}

export function setUnauthorizedHandler(fn: UnauthorizedFn | null): void {
  unauthorizedHandler = fn
}

/** 1002（必须改密）统一处理：由 main.ts 注入"跳转改密页"的副作用。 */
export function setPasswordChangeHandler(fn: (() => void) | null): void {
  passwordChangeHandler = fn
}

/**
 * 全局进行中请求计数（供顶栏进度条使用）。
 * 订阅后立即回调一次当前值；返回取消订阅函数。
 */
let pendingCount = 0
const pendingSubscribers = new Set<PendingFn>()

function bumpPending(delta: number): void {
  pendingCount = Math.max(0, pendingCount + delta)
  for (const fn of pendingSubscribers) fn(pendingCount)
}

export function subscribePending(fn: PendingFn): () => void {
  pendingSubscribers.add(fn)
  fn(pendingCount)
  return () => {
    pendingSubscribers.delete(fn)
  }
}

/**
 * 区分 401 的两种含义。
 *
 * 后端未登录异常同码不同文案（实测）：
 *   - 被顶下线：`你的账号已在别处登录，如非本人操作请及时修改密码`（is-concurrent=false）
 *   - 会话过期：`未登录或登录已过期`
 * 目前没有独立错误码，只能按文案判定 —— 这是**有意的临时方案**，已在验收记录中标注为待改进项。
 */
export const AUTH_REPLACED_MARK = '已在别处登录'

export function classifyAuthMessage(msg: string): AuthFailureReason {
  return msg.includes(AUTH_REPLACED_MARK) ? 'replaced' : 'expired'
}

// ---------------------------------------------------------------------------
// 基础地址与 URL 拼装
// ---------------------------------------------------------------------------
const DEFAULT_TIMEOUT_MS = 20_000

/** 序列化查询串：跳过 undefined / null / 空串；数组展开为重复 key。 */
export function buildQuery(params?: Record<string, unknown>): string {
  if (!params) return ''
  const search = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value === undefined || value === null || value === '') continue
    if (Array.isArray(value)) {
      for (const item of value) {
        if (item === undefined || item === null || item === '') continue
        search.append(key, String(item))
      }
    } else {
      search.append(key, String(value))
    }
  }
  const qs = search.toString()
  return qs ? `?${qs}` : ''
}

/** 分页参数归一：pageNum ≥ 1，pageSize 收敛到 1~100（与后端口径一致）。 */
export function normalizePageQuery(query: PageQuery = {}): Required<PageQuery> {
  const pageNum = Math.max(1, Math.floor(query.pageNum ?? 1) || 1)
  const rawSize = Math.floor(query.pageSize ?? 10) || 10
  const pageSize = Math.min(MAX_PAGE_SIZE, Math.max(1, rawSize))
  return { pageNum, pageSize }
}

// ---------------------------------------------------------------------------
// 请求
// ---------------------------------------------------------------------------
export interface RequestOptions {
  /** 查询参数（自动跳过空值） */
  params?: Record<string, unknown>
  /** JSON 请求体 */
  data?: unknown
  /** 文件上传表单；设置后不手动写 Content-Type，由浏览器补 multipart boundary。 */
  formData?: FormData
  /** 调用方取消信号（组件卸载时 abort） */
  signal?: AbortSignal
  /** true = 不弹全局 Toast（由调用方内联展示错误，例如登录表单） */
  silent?: boolean
  /**
   * false = 该请求的 401 不触发"清登录态 + 跳登录"。
   * 用于登录接口本身：凭证错误的 401 语义是"账号或密码错误"，不是"会话失效"。
   */
  authRedirect?: boolean
  /**
   * false = 该请求不参与报文加密（明文端点：登录、登录凭证、上传等）。
   * 默认 true；multipart（formData）请求始终不加密。
   */
  crypto?: boolean
  /** 超时（毫秒），默认 20s */
  timeoutMs?: number
}

/** 会话失效信号：仅在请求已加密时抛出，由外层重建会话后重试一次。 */
class CryptoSessionError extends Error {
  readonly session?: CryptoSession

  constructor(session?: CryptoSession) {
    super(TRANSPORT_ERROR_MESSAGE)
    this.name = 'CryptoSessionError'
    this.session = session
  }
}

/**
 * 发起请求并拆包。成功返回 `body.data`（可能为 null，调用方按需容错）。
 *
 * 报文加密：默认所有 JSON GET/POST 都走加密通道；服务端重启/换钥导致
 * 1003/1004/1006 时自动重建会话并重试一次（这三类错误都在业务处理之前返回，
 * 重试不会重复写数据）。1005 表示校验失败，不重试。
 *
 * @throws {BizError} code !== 200
 * @throws {NetError} 网络失败 / 超时 / 非统一返回体
 * @throws {AbortError} 被 signal 取消
 */
export async function request<T>(
  method: HttpMethod,
  url: string,
  options: RequestOptions = {},
): Promise<T> {
  const allowCrypto = options.crypto !== false && !options.formData
  try {
    return await performRequest<T>(method, url, options, allowCrypto)
  } catch (error) {
    if (error instanceof CryptoSessionError && allowCrypto) {
      invalidateCryptoSession(error.session)
      try {
        return await performRequest<T>(method, url, options, allowCrypto)
      } catch (retryError) {
        if (retryError instanceof CryptoSessionError) {
          throw new NetError(TRANSPORT_ERROR_MESSAGE)
        }
        throw retryError
      }
    }
    throw error
  }
}

async function performRequest<T>(
  method: HttpMethod,
  url: string,
  options: RequestOptions,
  allowCrypto: boolean,
): Promise<T> {
  const { params, data, formData, signal, silent = false, authRedirect = true } = options

  let sealed: SealedRequest | null = null
  if (allowCrypto) {
    try {
      const session = await ensureCryptoSession()
      if (session) {
        const plainBody = data === undefined
          ? null
          : new TextEncoder().encode(JSON.stringify(data))
        sealed = await sealRequest(session, method, url + buildQuery(params), plainBody)
      }
    } catch {
      throw new NetError(TRANSPORT_ERROR_MESSAGE)
    }
  }

  const controller = new AbortController()
  const timeoutMs = options.timeoutMs ?? DEFAULT_TIMEOUT_MS
  const timer = setTimeout(() => controller.abort(), timeoutMs)

  // 把调用方的 signal 桥接到本地 controller（不用 AbortSignal.any，规避 Baseline 风险）
  const onCallerAbort = () => controller.abort()
  if (signal) {
    if (signal.aborted) {
      clearTimeout(timer)
      throw new AbortError()
    }
    signal.addEventListener('abort', onCallerAbort, { once: true })
  }

  const headers: Record<string, string> = { Accept: 'application/json', ...sealed?.headers }
  if (data !== undefined && !formData) headers['Content-Type'] = 'application/json'

  bumpPending(1)
  let response: Response
  try {
    response = await fetch(`${API_BASE}${url}${buildQuery(params)}`, {
      method,
      headers,
      body: formData ?? sealed?.body ?? (data === undefined ? undefined : JSON.stringify(data)),
      // Sa-Token Cookie 模式：必须带凭据（HttpOnly Cookie 由浏览器自动携带）
      credentials: 'include',
      signal: controller.signal,
    })
  } catch (error) {
    if (controller.signal.aborted) {
      throw signal?.aborted ? new AbortError() : new NetError('请求超时，请稍后重试')
    }
    throw new NetError('网络连接失败，请检查网络后重试')
  } finally {
    clearTimeout(timer)
    signal?.removeEventListener('abort', onCallerAbort)
    bumpPending(-1)
  }

  let text: string
  try {
    const decrypted = sealed
      ? await openResponse(response, sealed.session, sealed.aad)
      : null
    text = decrypted ? decodeUtf8(decrypted) : await response.text()
  } catch {
    // 读取响应体阶段被取消/中断
    if (controller.signal.aborted) throw new AbortError()
    if (sealed) {
      // 收到响应时业务可能已提交，不能与“业务执行前拒绝”共用自动重试分支。
      invalidateCryptoSession(sealed.session)
      throw new NetError(TRANSPORT_ERROR_MESSAGE, response.status)
    }
    throw new NetError('读取响应失败，请稍后重试', response.status)
  }

  let body: unknown = null
  if (text) {
    try {
      body = JSON.parse(text)
    } catch {
      // 非 JSON（例如网关返回 HTML 错误页）—— 这是唯一允许参考 HTTP 状态码的兜底分支
      throw new NetError(`服务返回异常（HTTP ${response.status}），请稍后重试`, response.status)
    }
  }

  if (body === null || typeof body !== 'object' || !('code' in body)) {
    throw new NetError(`服务返回异常（HTTP ${response.status}），请稍后重试`, response.status)
  }

  const result = body as Result<T>

  if (result.code !== 200) {
    // 加密层错误都在业务处理之前产生，重建会话重试不会造成重复写入
    if (sealed && (result.code === 1003 || result.code === 1004 || result.code === 1006)) {
      throw new CryptoSessionError(sealed.session)
    }
    const message = result.code >= 1003 && result.code <= 1006 ? TRANSPORT_ERROR_MESSAGE : result.msg || '请求失败'
    const bizError = new BizError(result.code, message)

    // 1002「请先修改初始密码」：不能当普通 400 弹提示，必须把用户送到改密页
    if (result.code === 1002) {
      passwordChangeHandler?.()
      throw bizError
    }

    if (result.code === 401) {
      if (authRedirect) {
        // 清登录态 + 跳登录由注入的 handler 负责（含单飞控制，避免并发 401 重复跳转）
        unauthorizedHandler?.(classifyAuthMessage(result.msg ?? ''))
      } else if (!silent) {
        toastHandler?.(bizError.message, 'error')
      }
      throw bizError
    }

    // 400 / 403 / 404 / 500：msg 直接展示后端文案
    if (!silent) toastHandler?.(bizError.message, 'error')
    throw bizError
  }

  return result.data as T
}

export const http = {
  get: <T>(url: string, options?: RequestOptions) => request<T>('GET', url, options),
  post: <T>(url: string, options?: RequestOptions) => request<T>('POST', url, options),
  put: <T>(url: string, options?: RequestOptions) => request<T>('PUT', url, options),
  del: <T>(url: string, options?: RequestOptions) => request<T>('DELETE', url, options),
}

/**
 * 下载二进制文件。下载接口成功时不是统一 JSON，因此单独处理；若服务端返回 JSON 错误，
 * 仍按统一业务码转成 BizError，调用方可以直接展示后端原文。
 */
export async function downloadFile(
  url: string,
  params?: Record<string, unknown>,
): Promise<Blob> {
  bumpPending(1)
  let response: Response
  try {
    response = await fetch(`${API_BASE}${url}${buildQuery(params)}`, {
      method: 'GET',
      credentials: 'include',
      headers: { Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' },
    })
  } catch {
    throw new NetError('网络连接失败，请检查网络后重试')
  } finally {
    bumpPending(-1)
  }

  const contentType = response.headers.get('content-type') ?? ''
  if (contentType.includes('application/json')) {
    const result = (await response.json()) as Result<unknown>
    if (result.code === 401) unauthorizedHandler?.(classifyAuthMessage(result.msg ?? ''))
    throw new BizError(result.code, result.msg || '下载失败')
  }
  if (!response.ok) throw new NetError(`文件下载失败（HTTP ${response.status}）`, response.status)
  return response.blob()
}
