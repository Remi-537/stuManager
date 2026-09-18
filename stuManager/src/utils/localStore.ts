/**
 * localStorage 访问的唯一出口。
 *
 * 【安全边界】前端**只允许**写入下面两个键，且两者都不含任何凭据：
 *   - rememberedUsername：用户勾选"记住账号"时的账号文本
 *   - hadSession：仅 '1'，用于区分"从未登录的新访客"与"登录后会话失效"
 * 真实凭据是服务端 Sa-Token 的 HttpOnly Cookie，前端读不到、也不存。
 * 验收脚本会断言 localStorage 里只有这两个键，且取值不含 token 形态字符串。
 *
 * 所有访问都包在 try/catch 里：隐私模式 / 存储被禁用时不能让登录流程失败。
 */

export const STORAGE_KEYS = {
  rememberedUsername: 'stu-manager:remembered-username',
  hadSession: 'stu-manager:had-session',
} as const

export type StorageKey = (typeof STORAGE_KEYS)[keyof typeof STORAGE_KEYS]

export function readString(key: StorageKey): string {
  try {
    return window.localStorage.getItem(key) ?? ''
  } catch {
    return ''
  }
}

export function writeString(key: StorageKey, value: string): void {
  try {
    if (value) window.localStorage.setItem(key, value)
    else window.localStorage.removeItem(key)
  } catch {
    /* 忽略：属可选便利功能 */
  }
}

export function readFlag(key: StorageKey): boolean {
  return readString(key) === '1'
}

export function writeFlag(key: StorageKey, on: boolean): void {
  writeString(key, on ? '1' : '')
}
