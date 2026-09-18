/**
 * 异步取数的三态封装（loading / error / data）。
 *
 * 设计要点：
 *   - **分区降级**：每个数据区块各自持有实例，一个区块失败不影响其他区块；
 *   - **反向打断**：重新取数或组件卸载时 abort 上一请求，避免竞态与"设置已卸载组件状态"；
 *   - 取消（AbortError）**不**视为错误，也不进入 error 态；
 *   - 不做乐观更新：调用方在写操作成功后显式 `run()` 回读。
 */
import { onScopeDispose, ref, shallowRef, type Ref, type ShallowRef } from 'vue'

import { AbortError } from '@/api/http'

export interface UseAsyncResult<T> {
  data: ShallowRef<T | null>
  error: Ref<Error | null>
  loading: Ref<boolean>
  /** 是否至少成功完成过一次（用于区分"首次骨架"与"刷新中"） */
  settled: Ref<boolean>
  run: () => Promise<void>
  reset: () => void
}

export interface UseAsyncOptions {
  /** 是否在 setup 阶段立即执行，默认 false（由调用方在 onMounted 中 run，便于控制时序） */
  immediate?: boolean
}

export function useAsync<T>(
  loader: (signal: AbortSignal) => Promise<T>,
  options: UseAsyncOptions = {},
): UseAsyncResult<T> {
  const data = shallowRef<T | null>(null)
  const error = ref<Error | null>(null)
  const loading = ref(false)
  const settled = ref(false)

  let controller: AbortController | null = null

  function reset(): void {
    controller?.abort()
    controller = null
    data.value = null
    error.value = null
    loading.value = false
    settled.value = false
  }

  async function run(): Promise<void> {
    // 反向打断：取消上一次未完成的请求
    controller?.abort()
    const current = new AbortController()
    controller = current

    loading.value = true
    error.value = null
    try {
      const result = await loader(current.signal)
      // 已被更新的请求取代 → 丢弃本次结果
      if (current.signal.aborted) return
      data.value = result
      settled.value = true
    } catch (caught) {
      if (caught instanceof AbortError || current.signal.aborted) return
      error.value = caught instanceof Error ? caught : new Error(String(caught))
    } finally {
      if (controller === current) {
        loading.value = false
        controller = null
      }
    }
  }

  onScopeDispose(() => {
    controller?.abort()
    controller = null
  })

  if (options.immediate) void run()

  return { data, error, loading, settled, run, reset }
}
