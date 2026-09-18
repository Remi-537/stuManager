/**
 * 表单 / 按钮提交防重复。
 *
 * 为什么需要：提交类按钮连点会产生重复写请求（后端虽有 CAS/唯一键兜底，但用户体验差）。
 * 做法：`pending` 期间按钮 `disabled` + `aria-busy`，并**在函数入口处**直接短路，
 *      即使程序化调用（回车 + 点击同时发生）也只会发出一次。
 */
import { ref, type Ref } from 'vue'

export interface SubmitGuard {
  pending: Ref<boolean>
  /** 包裹异步提交：pending 期间重复调用直接忽略并返回 undefined */
  guard: <T>(task: () => Promise<T>) => Promise<T | undefined>
}

export function useSubmitGuard(): SubmitGuard {
  const pending = ref(false)

  async function guard<T>(task: () => Promise<T>): Promise<T | undefined> {
    if (pending.value) return undefined
    pending.value = true
    try {
      return await task()
    } finally {
      pending.value = false
    }
  }

  return { pending, guard }
}
