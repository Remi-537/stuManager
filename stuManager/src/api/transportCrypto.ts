/**
 * 报文加密客户端（Web）。
 *
 * 协议：ECDH P-256 握手 → HKDF-SHA256 派生 AES-256-GCM 会话密钥。
 *   GET  /crypto/handshake  → 服务端公钥、keyId
 *   POST /crypto/session    → 客户端临时公钥换 sessionId
 *   业务请求带 X-Crypto-Session / X-Crypto-Ts / X-Crypto-Nonce，请求体为 {iv, data} 信封，
 *   AAD = METHOD \n 相对路径?查询串 \n ts \n nonce；响应 AAD 末尾加 "\nresponse"。
 *
 * 会话密钥只存在内存里（CryptoKey，不可导出），刷新页面即重新握手；
 * 服务端重启/换钥时旧 sessionId 失效，http.ts 收到 1004/1006 会重建一次并重试。
 */
import { API_BASE } from './base'
import type { Result } from './types'

export interface CryptoSession {
  sessionId: string
  key: CryptoKey
  keyId: string
}

export interface SealedRequest {
  session: CryptoSession
  aad: string
  body: ArrayBuffer | null
  headers: Record<string, string>
}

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

export const TRANSPORT_ERROR_MESSAGE = '后台服务异常，请联系辅导员'

const HKDF_INFO = 'stuManager-transport-v1'
const encoder = new TextEncoder()
const decoder = new TextDecoder()

let current: CryptoSession | null = null
let pending: Promise<CryptoSession | null> | null = null
let disabled = false

function subtleCrypto(): SubtleCrypto {
  const subtle = globalThis.crypto?.subtle
  if (!subtle) {
    throw new Error(TRANSPORT_ERROR_MESSAGE)
  }
  return subtle
}

/** 取当前会话；未建立则单飞握手。服务端关闭加密时返回 null（走明文）。 */
export function ensureCryptoSession(): Promise<CryptoSession | null> {
  if (current) return Promise.resolve(current)
  if (disabled) return Promise.resolve(null)
  if (!pending) {
    pending = createSession()
      .then((session) => {
        current = session
        return session
      })
      .finally(() => {
        pending = null
      })
  }
  return pending
}

/** 只在"失败的就是当前会话"时清除，避免并发请求互相踩掉刚建好的新会话。 */
export function invalidateCryptoSession(failed?: CryptoSession): void {
  if (!failed || current === failed) current = null
}

async function createSession(): Promise<CryptoSession | null> {
  const subtle = subtleCrypto()
  const handshake = await fetchResult<HandshakeVO>('GET', '/crypto/handshake')
  if (!handshake?.enabled || !handshake.publicKey || !handshake.keyId) {
    disabled = true
    return null
  }

  const clientPair = await subtle.generateKey(
    { name: 'ECDH', namedCurve: 'P-256' },
    false,
    ['deriveBits'],
  )
  const clientSpki = new Uint8Array(await subtle.exportKey('spki', clientPair.publicKey))
  const serverSpki = base64ToBytes(handshake.publicKey)
  const serverKey = await subtle.importKey(
    'spki',
    serverSpki,
    { name: 'ECDH', namedCurve: 'P-256' },
    false,
    [],
  )
  const sharedSecret = await subtle.deriveBits(
    { name: 'ECDH', public: serverKey },
    clientPair.privateKey,
    256,
  )
  const salt = await subtle.digest('SHA-256', concatBytes(clientSpki, serverSpki))
  const hkdfKey = await subtle.importKey('raw', sharedSecret, 'HKDF', false, ['deriveKey'])
  const sessionKey = await subtle.deriveKey(
    { name: 'HKDF', hash: 'SHA-256', salt, info: encoder.encode(HKDF_INFO) },
    hkdfKey,
    { name: 'AES-GCM', length: 256 },
    false,
    ['encrypt', 'decrypt'],
  )
  const created = await fetchResult<SessionVO>('POST', '/crypto/session', {
    keyId: handshake.keyId,
    clientPublicKey: bytesToBase64(clientSpki),
  })
  if (!created?.sessionId) {
    throw new Error(TRANSPORT_ERROR_MESSAGE)
  }
  return { sessionId: created.sessionId, key: sessionKey, keyId: handshake.keyId }
}

/** 加密请求体并生成加密头；无请求体（GET/DELETE）时只带会话头。 */
export async function sealRequest(
  session: CryptoSession,
  method: string,
  target: string,
  plainBody: Uint8Array<ArrayBuffer> | null,
): Promise<SealedRequest> {
  const timestamp = String(Date.now())
  const nonce = randomToken()
  const aad = `${method}\n${target}\n${timestamp}\n${nonce}`
  const headers: Record<string, string> = {
    'X-Crypto-Session': session.sessionId,
    'X-Crypto-Ts': timestamp,
    'X-Crypto-Nonce': nonce,
  }
  if (!plainBody) {
    return { session, aad, body: null, headers }
  }
  const subtle = subtleCrypto()
  const iv = globalThis.crypto.getRandomValues(new Uint8Array(12))
  const encrypted = await subtle.encrypt(
    { name: 'AES-GCM', iv, additionalData: encoder.encode(aad), tagLength: 128 },
    session.key,
    plainBody,
  )
  const envelope = JSON.stringify({
    iv: bytesToBase64(iv),
    data: bytesToBase64(new Uint8Array(encrypted)),
  })
  return { session, aad, body: encoder.encode(envelope).buffer as ArrayBuffer, headers }
}

/** 响应带 X-Crypto-Encrypted: 1 时解密；否则返回 null，调用方按明文读取。 */
export async function openResponse(
  response: Response,
  session: CryptoSession,
  requestAad: string,
): Promise<Uint8Array | null> {
  if (response.headers.get('X-Crypto-Encrypted') !== '1') return null
  const envelope = (await response.json()) as { iv?: string; data?: string }
  if (!envelope?.iv || !envelope?.data) {
    throw new Error(TRANSPORT_ERROR_MESSAGE)
  }
  const subtle = subtleCrypto()
  const plain = await subtle.decrypt(
    {
      name: 'AES-GCM',
      iv: base64ToBytes(envelope.iv),
      additionalData: encoder.encode(`${requestAad}\nresponse`),
      tagLength: 128,
    },
    session.key,
    base64ToBytes(envelope.data),
  )
  return new Uint8Array(plain)
}

export function decodeUtf8(bytes: Uint8Array): string {
  return decoder.decode(bytes)
}

async function fetchResult<T>(method: 'GET' | 'POST', path: string, body?: unknown): Promise<T> {
  let response: Response
  try {
    response = await fetch(`${API_BASE}${path}`, {
      method,
      credentials: 'include',
      headers: body === undefined ? { Accept: 'application/json' } : {
        Accept: 'application/json',
        'Content-Type': 'application/json',
      },
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new Error(TRANSPORT_ERROR_MESSAGE)
  }
  let result: Result<T>
  try {
    result = (await response.json()) as Result<T>
  } catch {
    throw new Error(TRANSPORT_ERROR_MESSAGE)
  }
  if (result.code !== 200) {
    throw new Error(TRANSPORT_ERROR_MESSAGE)
  }
  return result.data as T
}

function randomToken(): string {
  const bytes = globalThis.crypto.getRandomValues(new Uint8Array(16))
  let binary = ''
  for (const byte of bytes) binary += String.fromCharCode(byte)
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '')
}

function concatBytes(first: Uint8Array<ArrayBuffer>, second: Uint8Array<ArrayBuffer>): Uint8Array<ArrayBuffer> {
  const result = new Uint8Array(first.length + second.length)
  result.set(first, 0)
  result.set(second, first.length)
  return result
}

export function bytesToBase64(bytes: Uint8Array): string {
  let binary = ''
  const chunk = 0x8000
  for (let index = 0; index < bytes.length; index += chunk) {
    binary += String.fromCharCode(...bytes.subarray(index, index + chunk))
  }
  return btoa(binary)
}

export function base64ToBytes(value: string): Uint8Array<ArrayBuffer> {
  const binary = atob(value.replace(/\s/g, ''))
  const bytes = new Uint8Array(binary.length)
  for (let index = 0; index < binary.length; index += 1) bytes[index] = binary.charCodeAt(index)
  return bytes
}
