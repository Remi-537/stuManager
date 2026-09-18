/**
 * 未读消息数的**单一来源**。
 *
 * 顶栏铃铛角标与仪表盘"未读消息"卡片共用此状态，避免两处显示不同数字。
 * 数据源：`GET /system/message/unread-count`（注意是短横线；docs/19 §五 写的
 * `/unreadCount` 实测 404）。
 *
 * 刷新时机（相较于旧前端的 30 秒轮询，这里做了收敛）：
 *   1. 外壳挂载时拉一次；
 *   2. 标签页重新可见 / 窗口重新聚焦时拉一次（用户回到页面时数字是新的）；
 *   3. 仪表盘用 `/dashboard/summary` 的 `unreadMessages` 覆盖（两者同源，实测 9/9 一致）；
 *   4. 消息中心标记已读后由该页面主动调用 `refresh()`。
 * 不采用定时轮询：它会持续产生后台请求，且对"数字新鲜度"的提升有限。
 */
import { readonly, ref } from 'vue'

import { fetchUnreadCount } from '@/api/endpoints/message'
import { toCount } from '@/utils/format'

const count = ref(0)
let inflight: Promise<void> | null = null

/** 用已知值覆盖（如仪表盘 summary 的 unreadMessages）。 */
function set(value: number | null | undefined): void {
  count.value = toCount(value)
}

function refresh(): Promise<void> {
  if (inflight) return inflight
  inflight = (async () => {
    try {
      set(await fetchUnreadCount())
    } catch {
      // 角标是辅助信息：取数失败保持上一次的值，不打扰用户、不清零造成误解
    } finally {
      inflight = null
    }
  })()
  return inflight
}

function reset(): void {
  count.value = 0
}

/** 标签页可见时刷新一次（幂等挂载，重复调用不会叠加监听器）。 */
let listenerBound = false
function bindVisibilityRefresh(): void {
  if (listenerBound) return
  listenerBound = true
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') void refresh()
  })
}

export interface UnreadApi {
  count: Readonly<typeof count>
  set: (value: number | null | undefined) => void
  refresh: () => Promise<void>
  reset: () => void
  bindVisibilityRefresh: () => void
}

const api: UnreadApi = {
  count: readonly(count) as Readonly<typeof count>,
  set,
  refresh,
  reset,
  bindVisibilityRefresh,
}

export function useUnread(): UnreadApi {
  return api
}
