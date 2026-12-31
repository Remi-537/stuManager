/**
 * 全局消息提示（Toast）。
 *
 * 只做"告知"，不做确认（确认走 useConfirm）。
 * 读屏友好：Toast 容器分别用 role="status"/aria-live="polite"（成功/信息）
 * 与 role="alert"/aria-live="assertive"（错误）播报。
 *
 * 【提示文案来源】错误提示直接使用后端返回的 msg（中文），前端不自造。
 */
import { readonly, ref, type Ref } from 'vue'

export type ToastKind = 'success' | 'error' | 'info' | 'warning'

export interface ToastItem {
  id: number
  kind: ToastKind
  message: string
  durationMs: number
}

/**
 * 停留时间（毫秒）—— 这是**阅读停留时间**，不是 Motion Token，故不放进 --duration-*。
 * 错误信息更重要，给更长阅读窗口。
 */
const DWELL_MS: Record<ToastKind, number> = {
  success: 3000,
  info: 3000,
  warning: 4000,
  error: 6000,
}

const items = ref<ToastItem[]>([])
const timers = new Map<number, ReturnType<typeof setTimeout>>()
let seed = 0

function dismiss(id: number): void {
  const timer = timers.get(id)
  if (timer !== undefined) {
    clearTimeout(timer)
    timers.delete(id)
  }
  items.value = items.value.filter((item) => item.id !== id)
}

function push(kind: ToastKind, message: string): number {
  const text = (message ?? '').trim()
  if (!text) return -1
  const id = ++seed
  const durationMs = DWELL_MS[kind]
  items.value = [...items.value, { id, kind, message: text, durationMs }]
  timers.set(
    id,
    setTimeout(() => dismiss(id), durationMs),
  )
  return id
}

export interface ToastApi {
  items: Readonly<Ref<ToastItem[]>>
  push: (kind: ToastKind, message: string) => number
  success: (message: string) => number
  error: (message: string) => number
  info: (message: string) => number
  warning: (message: string) => number
  dismiss: (id: number) => void
  clear: () => void
}

const api: ToastApi = {
  items: readonly(items) as Readonly<Ref<ToastItem[]>>,
  push,
  success: (message) => push('success', message),
  error: (message) => push('error', message),
  info: (message) => push('info', message),
  warning: (message) => push('warning', message),
  dismiss,
  clear: () => {
    for (const id of [...timers.keys()]) dismiss(id)
    items.value = []
  },
}

export function useToast(): ToastApi {
  return api
}
