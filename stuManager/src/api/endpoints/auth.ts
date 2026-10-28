/**
 * 认证接口（AuthController，基础路径 /auth）。
 * 来源：docs/12-接口文档.md §认证 + 对运行中后端的实测。
 */
import { BizError, http } from '../http'
import type { CtxUser, LoginCredential, LoginPayload } from '../types'

const LOGIN_CREDENTIAL_INVALID = 1001

/** 上传当前用户头像，返回刷新后的用户资料。 */
export function uploadAvatar(file: File): Promise<CtxUser> {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<CtxUser>('/auth/avatar', { formData })
}

/** Base64 编码的 SPKI 公钥转为 Web Crypto 可读取的字节。 */
function decodeBase64(value: string): ArrayBuffer {
  const binary = atob(value.replace(/\s/g, ''))
  const bytes = new Uint8Array(binary.length)
  for (let index = 0; index < binary.length; index += 1) bytes[index] = binary.charCodeAt(index)
  return bytes.buffer
}

/** 用后端下发的 RSA-OAEP 公钥加密密码，明文只在当前函数调用期间存在。 */
async function encryptPassword(password: string, publicKey: string): Promise<string> {
  if (!globalThis.crypto?.subtle) {
    throw new Error('当前浏览器不支持安全加密，请升级浏览器后重试')
  }
  const key = await globalThis.crypto.subtle.importKey(
    'spki',
    decodeBase64(publicKey),
    { name: 'RSA-OAEP', hash: 'SHA-256' },
    false,
    ['encrypt'],
  )
  const encrypted = await globalThis.crypto.subtle.encrypt(
    { name: 'RSA-OAEP' },
    key,
    new TextEncoder().encode(password),
  )
  const bytes = new Uint8Array(encrypted)
  let binary = ''
  for (const byte of bytes) binary += String.fromCharCode(byte)
  return btoa(binary)
}

async function fetchLoginCredential(): Promise<LoginCredential> {
  return http.get<LoginCredential>('/auth/login/credential', {
    authRedirect: false,
    silent: true,
  })
}

async function loginOnce(payload: LoginPayload): Promise<CtxUser> {
  const credential = await fetchLoginCredential()
  if (credential.algorithm === 'PLAINTEXT') {
    return http.post<CtxUser>('/auth/login', {
      data: payload,
      authRedirect: false,
      silent: true,
    })
  }
  if (!credential.publicKey || !credential.keyId || !credential.nonce) {
    throw new Error('登录加密凭证不完整，请稍后重试')
  }
  const encryptedPassword = await encryptPassword(payload.password, credential.publicKey)
  return http.post<CtxUser>('/auth/login', {
    data: {
      username: payload.username,
      password: encryptedPassword,
      rememberMe: payload.rememberMe ?? false,
      keyId: credential.keyId,
      nonce: credential.nonce,
    },
    authRedirect: false,
    silent: true,
  })
}

/**
 * 用户登录。成功时服务端下发 Set-Cookie（HttpOnly + SameSite=Lax）。
 *
 * username 支持 **用户名 或 学号/工号** 双通道（实测：zhangsan / 20230001 等价）。
 *
 * 注意：`authRedirect: false` —— 凭证错误的响应码也是 401，
 * 但语义是"账号或密码错误"，绝不能触发"清登录态 + 跳登录"。
 * `silent: true` —— 由登录表单内联展示错误，不弹全局 Toast（避免双提示）。
 */
export async function login(payload: LoginPayload): Promise<CtxUser> {
  try {
    return await loginOnce(payload)
  } catch (error) {
    // 服务端换钥或 nonce 恰好过期时，重新取一次凭证；只重试一次，避免故障时循环请求。
    if (error instanceof BizError && error.code === LOGIN_CREDENTIAL_INVALID) {
      return loginOnce(payload)
    }
    throw error
  }
}

/** 查询当前登录用户信息。用于刷新页面后恢复登录态；未登录时 code=401。 */
export function fetchMe(options?: { signal?: AbortSignal; silent?: boolean }): Promise<CtxUser> {
  return http.get<CtxUser>('/auth/me', {
    signal: options?.signal,
    // 应用启动时的探测失败不应弹 Toast，也不应再次跳转（守卫会处理）
    silent: options?.silent ?? true,
    authRedirect: false,
  })
}

/** 退出登录。data 恒为 null；服务端清会话，Cookie 由服务端置 Max-Age=0。 */
export function logout(): Promise<null> {
  return http.post<null>('/auth/logout', { silent: true })
}

/**
 * 修改本人密码（首次登录强制改密 / 日常自助改密）。
 *
 * 成功时服务端清除「必须改密」标记并注销该用户**全部会话**（含当前端），
 * 因此调用方随后必须清本地登录态并回到登录页，用新密码重新登录。
 */
export function changePassword(data: { oldPassword: string; newPassword: string }): Promise<null> {
  return http.post<null>('/auth/change-password', { data, silent: true })
}
