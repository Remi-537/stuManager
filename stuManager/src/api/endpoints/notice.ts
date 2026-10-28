/**
 * 公告通知接口（NoticeController，基础路径 /notice）。
 *
 * 读接口权限 notice:list；写接口权限 notice:manage（admin/院长/书记）。
 * 非管理角色后端强制只看已发布，跨院/草稿详情统一 404。
 */
import { http } from '../http'
import { normalizePageQuery } from '../http'
import type { NoticeVO, PageQuery, PageResult } from '../types'

export interface NoticeQueryParams extends PageQuery {
  keyword?: string
  noticeType?: number
  /** 0 草稿 / 1 已发布；仅管理角色生效 */
  status?: number
}

export interface NoticeAttachmentPayload {
  /** 原始文件名（展示与下载名） */
  name: string
  /** /file/upload 返回的地址，原样回传 */
  url: string
  /** 字节数 */
  size: number
}

export interface NoticePayload {
  title: string
  content: string
  /** 1公告 2通知 3紧急 */
  noticeType: number
  /** 仅新建生效：true=保存后立即发布 */
  publishNow?: boolean
  /** 附件（编辑时传空数组=清空；不传=保留原附件） */
  attachments?: NoticeAttachmentPayload[]
}

/**
 * 分页查公告。权限：notice:list。
 * status=1 只看已发布（学生端后端强制为 1）。
 */
export function fetchNotices(
  query: NoticeQueryParams = {},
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

/** 公告详情。权限：notice:list；不可见统一 404。 */
export function fetchNoticeDetail(id: number): Promise<NoticeVO> {
  return http.get<NoticeVO>(`/notice/${id}`)
}

/** 新建公告，返回新公告 ID。权限：notice:manage。 */
export function createNotice(payload: NoticePayload): Promise<number> {
  return http.post<number>('/notice', { data: payload })
}

/** 编辑公告（仅草稿）。权限：notice:manage。 */
export function updateNotice(id: number, payload: NoticePayload): Promise<null> {
  return http.put<null>(`/notice/${id}`, { data: payload })
}

/** 发布草稿。权限：notice:manage。 */
export function publishNotice(id: number): Promise<null> {
  return http.put<null>(`/notice/${id}/publish`, { data: {} })
}

/** 撤回已发布公告（回到草稿）。权限：notice:manage。 */
export function revokeNotice(id: number): Promise<null> {
  return http.put<null>(`/notice/${id}/revoke`, { data: {} })
}

/** 删除草稿（逻辑删除）。权限：notice:manage；已发布须先撤回。 */
export function deleteNotice(id: number): Promise<null> {
  return http.del<null>(`/notice/${id}`)
}
