/** 晚归登记接口（Web 管理端只读台账）。 */
import { http } from '../http'
import type { PageResult } from '../types'

/** 晚归登记附件。 */
export interface LateReturnAttachment {
  name: string
  url: string
  size: number
}

/** 晚归登记记录。 */
export interface LateReturnRecord {
  id: number
  studentNo: string
  studentName: string
  collegeName: string | null
  className: string | null
  buildingName: string | null
  roomNo: string | null
  bedNo: string | null
  dormText: string | null
  lateTime: string
  reason: string
  submitIp: string | null
  createTime: string
  attachments: LateReturnAttachment[]
}

/** 晚归记录查询条件（日期为闭区间）。 */
export interface LateReturnQuery {
  keyword?: string
  dateFrom?: string
  dateTo?: string
  pageNum?: number
  pageSize?: number
}

/** 晚归记录分页：GET /apartment/late-return/page（需 apartment:late:list）。 */
export function fetchLateReturnPage(
  query: LateReturnQuery,
  options?: { signal?: AbortSignal },
): Promise<PageResult<LateReturnRecord>> {
  return http.get<PageResult<LateReturnRecord>>('/apartment/late-return/page', {
    params: query as Record<string, unknown>,
    signal: options?.signal,
  })
}
