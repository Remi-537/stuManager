import { API_BASE_URL, REQUEST_TIMEOUT } from '../config'
import {
  ensureCryptoSession,
  invalidateCryptoSession,
  openResponse,
  sealRequest,
  utf8Encode,
  type CryptoSession,
  type SealedRequest,
} from './transportCrypto'

export interface ApiEnvelope<T> {
  code: number
  msg: string
  data: T
}

interface RequestOptions {
  url: string
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  data?: Record<string, unknown>
  timeout?: number
  /** false = 不走报文加密（登录/上传等明文接口）；默认 true。 */
  crypto?: boolean
}

interface RawResponse {
  statusCode: number
  data: unknown
  header: Record<string, string>
}

class CryptoSessionError extends Error {
  readonly session?: CryptoSession

  constructor(session?: CryptoSession) {
    super('加密会话已失效')
    this.session = session
  }
}

/**
 * 统一请求：按后端 Result.code 判成败，成功直接返回 data。
 *
 * 报文加密：默认所有 JSON 请求都走加密通道；服务端重启/换钥导致
 * 1003/1004/1006 时自动重建会话并重试一次（这三类错误都在业务处理之前返回）。
 */
export function request<T>(options: RequestOptions): Promise<T> {
  return requestWithRetry<T>(options)
}

async function requestWithRetry<T>(options: RequestOptions): Promise<T> {
  const allowCrypto = options.crypto !== false
  try {
    return await perform<T>(options, allowCrypto)
  } catch (error) {
    if (error instanceof CryptoSessionError && allowCrypto) {
      invalidateCryptoSession(error.session)
      try {
        return await perform<T>(options, allowCrypto)
      } catch (retryError) {
        if (retryError instanceof CryptoSessionError) {
          throw new Error('加密通道校验失败，请重新进入页面后重试')
        }
        throw retryError
      }
    }
    throw error
  }
}

async function perform<T>(options: RequestOptions, allowCrypto: boolean): Promise<T> {
  const method = options.method || 'GET'

  let sealed: SealedRequest | null = null
  if (allowCrypto) {
    try {
      const session = await ensureCryptoSession()
      if (session) {
        const plainBody = options.data === undefined
          ? null
          : utf8Encode(JSON.stringify(options.data))
        sealed = await sealRequest(session, method, options.url, plainBody)
      }
    } catch (error) {
      throw new Error(error instanceof Error ? error.message : '加密通道建立失败，请稍后重试')
    }
  }

  const header: Record<string, string> = { 'Content-Type': 'application/json' }
  if (sealed) Object.assign(header, sealed.headers)

  const response = await send({
    url: options.url,
    method,
    body: sealed
      ? sealed.body || undefined
      : options.data === undefined ? undefined : JSON.stringify(options.data),
    header,
    timeout: options.timeout || REQUEST_TIMEOUT,
  })

  let raw = response.data
  if (sealed && headerValue(response.header, 'x-crypto-encrypted') === '1') {
    try {
      raw = openResponse(raw, sealed.session, sealed.aad)
    } catch {
      // 服务端可能已完成写入；只清会话，绝不据响应解密失败重发请求。
      invalidateCryptoSession(sealed.session)
      throw new Error('响应校验失败，操作结果未知，请先查询结果，不要重复提交')
    }
  }

  const body = parseEnvelope<T>(raw)
  if (response.statusCode < 200 || response.statusCode >= 300) {
    throw new Error(body && body.msg ? body.msg : `网络请求失败（HTTP ${response.statusCode}）`)
  }
  if (!body || typeof body.code !== 'number') {
    throw new Error('服务返回格式异常，请稍后重试')
  }
  if (body.code !== 200) {
    if (sealed && (body.code === 1003 || body.code === 1004 || body.code === 1006)) {
      throw new CryptoSessionError(sealed.session)
    }
    throw new Error(body.msg || '请求失败')
  }
  return body.data
}

function send(options: {
  url: string
  method: 'GET' | 'POST' | 'PUT' | 'DELETE'
  body?: string
  header: Record<string, string>
  timeout: number
}): Promise<RawResponse> {
  return new Promise((resolve, reject) => {
    wx.request({
      url: `${API_BASE_URL}${options.url}`,
      method: options.method,
      data: options.body,
      header: options.header,
      timeout: options.timeout,
      success: (res) => {
        resolve({
          statusCode: res.statusCode,
          data: res.data,
          header: (res.header || {}) as Record<string, string>,
        })
      },
      fail: (error) => {
        reject(new Error(error.errMsg || '网络异常，请稍后重试'))
      },
    })
  })
}

function parseEnvelope<T>(raw: unknown): ApiEnvelope<T> | null {
  let value = raw
  if (typeof value === 'string') {
    try {
      value = JSON.parse(value)
    } catch {
      return null
    }
  }
  if (!value || typeof value !== 'object') return null
  return value as ApiEnvelope<T>
}

function headerValue(header: Record<string, string>, name: string): string | null {
  const key = Object.keys(header).find((item) => item.toLowerCase() === name)
  return key ? header[key] : null
}
