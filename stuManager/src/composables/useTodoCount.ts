/**
 * 顶栏“我的待办”角标的共享状态。
 *
 * 只在进入应用与重新回到标签页时刷新，不做固定间隔轮询，避免每个页面持续产生后台请求。
 */
import { readonly, ref } from 'vue'

import { fetchTodoCount } from '@/api/endpoints/dashboard'
import type { TodoCountVO } from '@/api/types'
import { toCount } from '@/utils/format'

const EMPTY: TodoCountVO = { leaveTodo: 0, orgTodo: 0, total: 0 }
const counts = ref<TodoCountVO>({ ...EMPTY })
let inflight: Promise<void> | null = null

function refresh(): Promise<void> {
  if (inflight) return inflight
  inflight = (async () => {
    try {
      const result = await fetchTodoCount()
      counts.value = {
        leaveTodo: toCount(result?.leaveTodo),
        orgTodo: toCount(result?.orgTodo),
        total: toCount(result?.total),
      }
    } catch {
      // 角标是辅助信息：失败时保留上次成功值，不用错误提示打断当前工作。
    } finally {
      inflight = null
    }
  })()
  return inflight
}

function reset(): void {
  counts.value = { ...EMPTY }
}

let listenerBound = false
function bindVisibilityRefresh(): void {
  if (listenerBound) return
  listenerBound = true
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') void refresh()
  })
}

export function useTodoCount() {
  return {
    counts: readonly(counts),
    refresh,
    reset,
    bindVisibilityRefresh,
  }
}
