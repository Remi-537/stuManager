/** 管理员回收站接口。 */
import { http } from '../http'
import type { PageResult } from '../types'

export interface RecycleRow {
  id: number
  [field: string]: unknown
}

export interface RecycleTab {
  key: string
  label: string
  pageUrl: string
  restoreUrl: (id: number) => string
  hardDeleteUrl: (id: number) => string
}

export const RECYCLE_TABS: RecycleTab[] = [
  { key: 'user', label: '用户账号', pageUrl: '/system/user/recycle/page', restoreUrl: (id) => `/system/user/recycle/${id}/restore`, hardDeleteUrl: (id) => `/system/user/${id}/hard` },
  { key: 'student', label: '学生档案', pageUrl: '/student/recycle/page', restoreUrl: (id) => `/student/recycle/${id}/restore`, hardDeleteUrl: (id) => `/student/${id}/hard` },
  { key: 'college', label: '学院', pageUrl: '/edu/college/recycle/page', restoreUrl: (id) => `/edu/college/recycle/${id}/restore`, hardDeleteUrl: (id) => `/edu/college/${id}/hard` },
  { key: 'major', label: '专业', pageUrl: '/edu/major/recycle/page', restoreUrl: (id) => `/edu/major/recycle/${id}/restore`, hardDeleteUrl: (id) => `/edu/major/${id}/hard` },
  { key: 'class', label: '班级', pageUrl: '/edu/class/recycle/page', restoreUrl: (id) => `/edu/class/recycle/${id}/restore`, hardDeleteUrl: (id) => `/edu/class/${id}/hard` },
  { key: 'building', label: '公寓楼栋', pageUrl: '/apartment/building/recycle/page', restoreUrl: (id) => `/apartment/building/recycle/${id}/restore`, hardDeleteUrl: (id) => `/apartment/building/${id}/hard` },
  { key: 'room', label: '公寓房间', pageUrl: '/apartment/room/recycle/page', restoreUrl: (id) => `/apartment/room/recycle/${id}/restore`, hardDeleteUrl: (id) => `/apartment/room/${id}/hard` },
  { key: 'activity', label: '活动', pageUrl: '/activity/recycle/page', restoreUrl: (id) => `/activity/recycle/${id}/restore`, hardDeleteUrl: (id) => `/activity/${id}/recycle/hard` },
  { key: 'assess', label: '测评方案', pageUrl: '/assess/scheme/recycle/page', restoreUrl: (id) => `/assess/scheme/recycle/${id}/restore`, hardDeleteUrl: (id) => `/assess/scheme/${id}/recycle/hard` },
  { key: 'notice', label: '公告', pageUrl: '/notice/recycle/page', restoreUrl: (id) => `/notice/recycle/${id}/restore`, hardDeleteUrl: (id) => `/notice/${id}/recycle/hard` },
]

export function fetchRecycle(tab: RecycleTab, pageNum = 1, pageSize = 10, keyword?: string): Promise<PageResult<RecycleRow>> {
  return http.get<PageResult<RecycleRow>>(tab.pageUrl, { params: { pageNum, pageSize, keyword: tab.key === 'user' ? keyword : undefined } })
}

export function restoreRecycle(tab: RecycleTab, id: number): Promise<null> {
  return http.put<null>(tab.restoreUrl(id), { data: {} })
}

export function hardDeleteRecycle(tab: RecycleTab, id: number): Promise<null> {
  return http.del<null>(tab.hardDeleteUrl(id))
}
