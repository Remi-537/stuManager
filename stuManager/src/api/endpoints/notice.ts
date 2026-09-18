/**
 * 公告通知接口（NoticeController，基础路径 /notice）。
 *
 * 模块 1 只用分页接口做仪表盘"最新公告"的降级取数；
 * 公告管理页属模块 13，本模块不实现。
 */
import { http } from '../http'
import { normalizePageQuery } from '../http'
import type { NoticeVO, PageQuery, PageResult } from '../types'

/**
 * 分页查公告。权限：notice:list。
 * status=1 只看已发布（学生端后端强制为 1）。
 */
export function fetchNotices(
  query: PageQuery & { status?: number; keyword?: string; noticeType?: number } = {},
  options?: { signal?: AbortSignal },
): Promise<PageResult<NoticeVO>> {
  const { pageNum, pageSize } = normalizePageQuery(query)
  return http.get<PageResult<NoticeVO>>('/notice/page', {
    params: {
      pageNum,
      pageSize,
      status: query.status,
      keyword: query.keyword,
      noticeType: query.noticeType,
    },
    signal: options?.signal,
    silent: true,
  })
}
