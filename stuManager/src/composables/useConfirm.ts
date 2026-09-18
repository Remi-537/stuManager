/**
 * 全局确认弹窗（Promise 化）。
 *
 * 用法：
 *   const confirmed = await confirm({ title: '退出登录', message: '确定要退出吗？' })
 *
 * 实现载体是原生 `<dialog>` + `showModal()`：
 *   焦点陷阱、Esc 关闭、顶层渲染（top layer）与背景 inert 全部由浏览器提供，
 *   不自绘遮罩与焦点管理，避免"看起来像系统"却丢掉默认可访问性。
 */
import { readonly, ref, type Ref } from 'vue'

export interface ConfirmOptions {
  title: string
  message: string
  /** 确认按钮文案，默认"确定" */
  confirmText?: string
  /** 取消按钮文案，默认"取消" */
  cancelText?: string
  /** danger 用于删除等不可逆操作（按钮用危险色） */
  tone?: 'default' | 'danger'
}

export interface ConfirmState extends ConfirmOptions {
  confirmText: string
  cancelText: string
  tone: 'default' | 'danger'
}

const state = ref<ConfirmState | null>(null)
let resolver: ((confirmed: boolean) => void) | null = null

function settle(confirmed: boolean): void {
  const resolve = resolver
  resolver = null
  state.value = null
  resolve?.(confirmed)
}

export interface ConfirmApi {
  state: Readonly<Ref<ConfirmState | null>>
  ask: (options: ConfirmOptions) => Promise<boolean>
  /** 由 AppConfirmHost 在用户确认/取消时调用 */
  resolve: (confirmed: boolean) => void
}

const api: ConfirmApi = {
  state: readonly(state) as Readonly<Ref<ConfirmState | null>>,
  ask(options) {
    // 上一个还没答完就被新请求覆盖时，先按"取消"结算，避免 Promise 悬挂
    if (resolver) settle(false)
    return new Promise<boolean>((resolve) => {
      resolver = resolve
      state.value = {
        ...options,
        confirmText: options.confirmText ?? '确定',
        cancelText: options.cancelText ?? '取消',
        tone: options.tone ?? 'default',
      }
    })
  },
  resolve: settle,
}

export function useConfirm(): ConfirmApi {
  return api
}
