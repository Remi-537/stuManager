/**
 * 站内消息接口（SysMessageController，基础路径 /system/message）。
 *
 * 注意路径：未读数是 `/unread-count`（短横线）。
 * docs/19 的 §五 表格里写成 `/unreadCount`，实测返回 404，**不可照抄**。
 */
import { http } from '../http'
import type { PageQuery, PageResult, SysMessage } from '../types'
import { normalizePageQuery } from '../http'

/** 我的未读消息数（顶栏铃铛角标）。权限：登录即可。 */
export function fetchUnreadCount(options?: { signal?: AbortSignal }): Promise<number> {
  return http.get<number>('/system/message/unread-count', {
    signal: options?.signal,
    silent: true,
  })
}

/** 分页查询我的消息。read：0 未读 / 1 已读；不传 = 全部。数据恒为本人。 */
export function fetchMyMessages(
  query: PageQuery & { read?: 0 | 1 } = {},
  options?: { signal?: AbortSignal },
): Promise<PageResult<SysMessage>> {
  const { pageNum, pageSize } = normalizePageQuery(query)
  return http.get<PageResult<SysMessage>>('/system/message/my/page', {
    params: { pageNum, pageSize, read: query.read },
    signal: options?.signal,
  })
}

/** 标记单条消息为已读：PUT /system/message/{id}/read。只能标本人消息，非本人 403。 */
export function markMessageRead(id: number): Promise<null> {
  return http.put<null>(`/system/message/${id}/read`)
}

/** 标记全部消息为已读：PUT /system/message/read-all。无未读时也返回成功。 */
export function markAllMessagesRead(): Promise<null> {
  return http.put<null>('/system/message/read-all')
}
