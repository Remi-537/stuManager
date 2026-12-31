/**
 * localStorage 访问的唯一出口。
 *
 * 【安全边界】前端**只允许**写入以下白名单键，这些键均不含任何凭据：
 *   - rememberedUsername：用户勾选"记住账号"时的账号文本
 *   - hadSession：仅 '1'，用于区分"从未登录的新访客"与"登录后会话失效"
 *   - theme：light/dark/system，用户主动选择的显示主题
 *   - density / sidebarCollapsed：表格密度和侧栏折叠偏好
 * 真实凭据是服务端 Sa-Token 的 HttpOnly Cookie，前端读不到、也不存。
 * 外观偏好不含用户身份或权限数据。
 *
 * 所有访问都包在 try/catch 里：隐私模式 / 存储被禁用时不能让登录流程失败。
 */

export const STORAGE_KEYS = {
  rememberedUsername: 'stu-manager:remembered-username',
  hadSession: 'stu-manager:had-session',
  theme: 'stu-manager:theme',
  density: 'stu-manager:density',
  sidebarCollapsed: 'stu-manager:sidebar-collapsed',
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
