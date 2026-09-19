/** 管理员回收站接口。 */
import { http } from '../http'
import type { PageResult } from '../types'

export interface RecycleRow { id: number; name?: string; username?: string; realName?: string; title?: string; unitName?: string; createTime?: string }

export interface RecycleTab {
  key: string
  label: string
  pageUrl: string
  restoreUrl: (id: number) => string
}

export const RECYCLE_TABS: RecycleTab[] = [
  { key: 'user', label: '用户账号', pageUrl: '/system/user/recycle/page', restoreUrl: (id) => `/system/user/recycle/${id}/restore` },
  { key: 'student', label: '学生档案', pageUrl: '/student/recycle/page', restoreUrl: (id) => `/student/recycle/${id}/restore` },
  { key: 'college', label: '学院', pageUrl: '/edu/college/recycle/page', restoreUrl: (id) => `/edu/college/recycle/${id}/restore` },
  { key: 'major', label: '专业', pageUrl: '/edu/major/recycle/page', restoreUrl: (id) => `/edu/major/recycle/${id}/restore` },
  { key: 'class', label: '班级', pageUrl: '/edu/class/recycle/page', restoreUrl: (id) => `/edu/class/recycle/${id}/restore` },
  { key: 'activity', label: '活动', pageUrl: '/activity/recycle/page', restoreUrl: (id) => `/activity/recycle/${id}/restore` },
  { key: 'award', label: '奖项', pageUrl: '/award/item/recycle/page', restoreUrl: (id) => `/award/item/recycle/${id}/restore` },
  { key: 'assess', label: '测评方案', pageUrl: '/assess/scheme/recycle/page', restoreUrl: (id) => `/assess/scheme/recycle/${id}/restore` },
]

export function fetchRecycle(tab: RecycleTab, pageNum = 1, pageSize = 10): Promise<PageResult<RecycleRow>> {
  return http.get<PageResult<RecycleRow>>(tab.pageUrl, { params: { pageNum, pageSize } })
}

export function restoreRecycle(tab: RecycleTab, id: number): Promise<null> {
  return http.put<null>(tab.restoreUrl(id), { data: {} })
}
