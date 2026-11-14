/**
 * 报文加密客户端（微信小程序）。
 *
 * 与 Web 端同一协议：ECDH P-256 + HKDF-SHA256 + AES-256-GCM。
 * 小程序没有 WebCrypto，使用纯 JS 的 @noble 系列库；随机数来自 wx.getRandomValues。
 * 密码学实现已由 rolldown 打包进 utils/nobleVendor.js，无需执行「构建 npm」。
 */
import { gcm, hkdf, p256, sha256 } from './nobleVendor'

import { API_BASE_URL } from '../config'

interface HandshakeVO {
  enabled: boolean
  algorithm?: string
  keyId?: string
  publicKey?: string
  sessionTtlSeconds?: number
  serverTime?: number
}

interface SessionVO {
  sessionId: string
  ttlSeconds: number
  serverTime: number
}

interface ApiEnvelope<T> {
  code: number
  msg: string
  data: T
}

export interface CryptoSession {
  sessionId: string
  key: Uint8Array
  keyId: string
}

export interface SealedRequest {
  session: CryptoSession
  aad: string
  body: string | null
  headers: Record<string, string>
}

const HKDF_INFO = utf8Encode('stuManager-transport-v1')
const SPKI_PREFIX = new Uint8Array([
  0x30, 0x59, 0x30, 0x13, 0x06, 0x07, 0x2a, 0x86, 0x48, 0xce, 0x3d, 0x02, 0x01,
  0x06, 0x08, 0x2a, 0x86, 0x48, 0xce, 0x3d, 0x03, 0x01, 0x07, 0x03, 0x42, 0x00,
])

let current: CryptoSession | null = null
let pending: Promise<CryptoSession | null> | null = null
let disabled = false

export function ensureCryptoSession(): Promise<CryptoSession | null> {
  if (current) return Promise.resolve(current)
  if (disabled) return Promise.resolve(null)
  if (!pending) {
    pending = createSession().then(
      (session) => {
        current = session
        pending = null
        return session
      },
      (error) => {
        pending = null
        throw error
      },
    )
  }
  return pending
}

export function invalidateCryptoSession(failed?: CryptoSession): void {
  if (!failed || current === failed) current = null
}

async function createSession(): Promise<CryptoSession | null> {
  const handshake = await handshakeRequest<HandshakeVO>('GET', '/crypto/handshake')
  if (!handshake || !handshake.enabled || !handshake.publicKey || !handshake.keyId) {
    disabled = true
    return null
  }
  // noble 1.9.x 的 randomPrivateKey(seed) 要求 48 字节（32 字节标量 + 16 字节抗模偏差）
  const seed = await randomBytes(48)
  const privateKey = p256.utils.randomPrivateKey(seed)
  const clientRaw = p256.getPublicKey(privateKey, false)
  const clientSpki = concatBytes(SPKI_PREFIX, clientRaw)
  const serverSpki = base64ToBytes(handshake.publicKey)
  if (serverSpki.length !== SPKI_PREFIX.length + 65) {
    throw new Error('服务端加密公钥格式异常')
  }
  const serverRaw = serverSpki.slice(SPKI_PREFIX.length)
  const shared = p256.getSharedSecret(privateKey, serverRaw, false).slice(1, 33)
  const salt = sha256(concatBytes(clientSpki, serverSpki))
  const key = hkdf(sha256, shared, salt, HKDF_INFO, 32)
  const created = await handshakeRequest<SessionVO>('POST', '/crypto/session', {
    keyId: handshake.keyId,
    clientPublicKey: bytesToBase64(clientSpki),
  })
  if (!created || !created.sessionId) {
    throw new Error('加密会话建立失败，请稍后重试')
  }
  return { sessionId: created.sessionId, key, keyId: handshake.keyId }
}

/** 加密请求体并生成加密头；GET 等无体请求只带会话头。 */
export async function sealRequest(
  session: CryptoSession,
  method: string,
  target: string,
  plainBody: Uint8Array | null,
): Promise<SealedRequest> {
  const timestamp = String(Date.now())
  const nonce = toHex(await randomBytes(16))
  const aad = `${method}\n${target}\n${timestamp}\n${nonce}`
  const headers: Record<string, string> = {
    'X-Crypto-Session': session.sessionId,
    'X-Crypto-Ts': timestamp,
    'X-Crypto-Nonce': nonce,
  }
  if (!plainBody) {
    return { session, aad, body: null, headers }
  }
  const iv = await randomBytes(12)
  const encrypted = gcm(session.key, iv, utf8Encode(aad)).encrypt(plainBody)
  const envelope = JSON.stringify({
    iv: bytesToBase64(iv),
    data: bytesToBase64(encrypted),
  })
  return { session, aad, body: envelope, headers }
}

/** 服务端返回 X-Crypto-Encrypted: 1 时解密；调用方保证 header 命中后再调用。 */
export function openResponse(raw: unknown, session: CryptoSession, requestAad: string): string {
  const envelope = (typeof raw === 'string' ? JSON.parse(raw) : raw) as {
    iv?: string
    data?: string
  }
  if (!envelope || !envelope.iv || !envelope.data) {
    throw new Error('加密响应格式错误')
  }
  const plain = gcm(
    session.key,
    base64ToBytes(envelope.iv),
    utf8Encode(`${requestAad}\nresponse`),
  ).decrypt(base64ToBytes(envelope.data))
  return utf8Decode(plain)
}

async function handshakeRequest<T>(
  method: 'GET' | 'POST',
  path: string,
  data?: unknown,
): Promise<T> {
  const response = await new Promise<WechatMiniprogram.RequestSuccessCallbackResult>(
    (resolve, reject) => {
      wx.request({
        url: `${API_BASE_URL}${path}`,
        method,
        data: data === undefined ? undefined : JSON.stringify(data),
        header: { 'Content-Type': 'application/json' },
        success: resolve,
        fail: (error) => reject(new Error(error.errMsg || '网络异常，无法建立加密通道')),
      })
    },
  )
  const body = parseJson<ApiEnvelope<T>>(response.data)
  if (!body || typeof body.code !== 'number') {
    throw new Error('加密通道返回格式异常')
  }
  if (body.code !== 200) {
    throw new Error(body.msg || '加密通道建立失败')
  }
  return body.data
}

function parseJson<T>(raw: unknown): T | null {
  if (typeof raw === 'string') {
    try {
      return JSON.parse(raw) as T
    } catch {
      return null
    }
  }
  return (raw as T) || null
}

export function randomBytes(length: number): Promise<Uint8Array> {
  return new Promise((resolve, reject) => {
    wx.getRandomValues({
      length,
      success: (result) => resolve(new Uint8Array(result.randomValues)),
      fail: (error) => reject(new Error(error.errMsg || '随机数生成失败')),
    })
  })
}

export function utf8Encode(input: string): Uint8Array {
  const bytes: number[] = []
  for (let index = 0; index < input.length; index += 1) {
    let code = input.charCodeAt(index)
    if (code >= 0xd800 && code <= 0xdbff && index + 1 < input.length) {
      const next = input.charCodeAt(index + 1)
      if (next >= 0xdc00 && next <= 0xdfff) {
        code = 0x10000 + ((code - 0xd800) << 10) + (next - 0xdc00)
        index += 1
      }
    }
    if (code < 0x80) {
      bytes.push(code)
    } else if (code < 0x800) {
      bytes.push(0xc0 | (code >> 6), 0x80 | (code & 0x3f))
    } else if (code < 0x10000) {
      bytes.push(0xe0 | (code >> 12), 0x80 | ((code >> 6) & 0x3f), 0x80 | (code & 0x3f))
    } else {
      bytes.push(
        0xf0 | (code >> 18),
        0x80 | ((code >> 12) & 0x3f),
        0x80 | ((code >> 6) & 0x3f),
        0x80 | (code & 0x3f),
      )
    }
  }
  return new Uint8Array(bytes)
}

export function utf8Decode(bytes: Uint8Array): string {
  let output = ''
  let index = 0
  while (index < bytes.length) {
    const first = bytes[index]
    let code: number
    let size: number
    if (first < 0x80) {
      code = first
      size = 1
    } else if ((first & 0xe0) === 0xc0) {
      code = first & 0x1f
      size = 2
    } else if ((first & 0xf0) === 0xe0) {
      code = first & 0x0f
      size = 3
    } else {
      code = first & 0x07
      size = 4
    }
    for (let offset = 1; offset < size; offset += 1) {
      code = (code << 6) | (bytes[index + offset] & 0x3f)
    }
    index += size
    if (code > 0xffff) {
      code -= 0x10000
      output += String.fromCharCode(0xd800 + (code >> 10), 0xdc00 + (code & 0x3ff))
    } else {
      output += String.fromCharCode(code)
    }
  }
  return output
}

function concatBytes(first: Uint8Array, second: Uint8Array): Uint8Array {
  const result = new Uint8Array(first.length + second.length)
  result.set(first, 0)
  result.set(second, first.length)
  return result
}

const BASE64_CHARS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/'

function bytesToBase64(bytes: Uint8Array): string {
  let result = ''
  for (let index = 0; index < bytes.length; index += 3) {
    const first = bytes[index]
    const second = index + 1 < bytes.length ? bytes[index + 1] : 0
    const third = index + 2 < bytes.length ? bytes[index + 2] : 0
    result += BASE64_CHARS[first >> 2]
    result += BASE64_CHARS[((first & 0x03) << 4) | (second >> 4)]
    result += index + 1 < bytes.length ? BASE64_CHARS[((second & 0x0f) << 2) | (third >> 6)] : '='
    result += index + 2 < bytes.length ? BASE64_CHARS[third & 0x3f] : '='
  }
  return result
}

function base64ToBytes(value: string): Uint8Array {
  const clean = value.replace(/\s/g, '').replace(/=+$/, '')
  const bytes = new Uint8Array(Math.floor((clean.length * 3) / 4))
  let buffer = 0
  let bits = 0
  let offset = 0
  for (let index = 0; index < clean.length; index += 1) {
    const code = BASE64_CHARS.indexOf(clean[index])
    if (code < 0) throw new Error('Base64 数据无效')
    buffer = (buffer << 6) | code
    bits += 6
    if (bits >= 8) {
      bits -= 8
      bytes[offset] = (buffer >> bits) & 0xff
      offset += 1
    }
  }
  return bytes
}

function toHex(bytes: Uint8Array): string {
  let result = ''
  for (const byte of bytes) result += byte.toString(16).padStart(2, '0')
  return result
}
