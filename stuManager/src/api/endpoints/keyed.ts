/**
 * 重点建档接口（长期关注：建档 → 跟踪时间线 → 解除）。
 *
 * 与危机处理分工：crisis 管突发事件，keyed 管长期关注。
 * 数据范围由后端强制（院长/书记本院、辅导员本班），学生不可见。
 */
import { http } from '../http'
import type { PageResult } from '../types'

// ---------------------------------------------------------------------------
// VO
// ---------------------------------------------------------------------------

/** 重点档案列表项。 */
export interface KeyedCaseVO {
  id: number
  studentId: number
  studentName: string | null
  studentNo: string | null
  className: string | null
  collegeName: string | null
  /** 1心理健康 2宗教信仰 3身体疾病 4学业困难 5行为困难 6经济困难 7其他 */
  category: number
  categoryText: string | null
  /** 1一般 2重点 3紧急 */
  level: number
  levelText: string | null
  reason: string
  /** 0在档 1已解除 */
  status: number
  statusText: string | null
  resolveReason: string | null
  resolveByName: string | null
  resolveTime: string | null
  creatorName: string | null
  recordCount: number | null
  createTime: string | null
}

/** 跟踪帮扶记录（时间线一项，append-only）。 */
export interface KeyedRecordVO {
  id: number
  keyedId: number
  recordTime: string
  content: string
  helperName: string | null
  effect: string | null
  createTime: string | null
}

/** 重点档案附件（建档/编辑时上传，详情可预览/下载）。 */
export interface KeyedAttachmentVO {
  id: number
  /** 原始文件名 */
  name: string
  /** 访问地址（/file/view/... 或 OSS 公网地址） */
  url: string
  /** 文件大小（字节） */
  size: number
}

/** 重点档案详情：列表字段 + 跟踪时间线 + 附件。 */
export interface KeyedCaseDetailVO extends KeyedCaseVO {
  records: KeyedRecordVO[]
  attachments: KeyedAttachmentVO[]
}

// ---------------------------------------------------------------------------
// 入参
// ---------------------------------------------------------------------------

export interface KeyedCaseQuery {
  category?: number
  level?: number
  status?: number
  /** 学生姓名 / 学号 / 建档原因 */
  keyword?: string
  /** 学院筛选（前端筛选，不参与数据权限） */
  filterCollegeId?: number
  /** 班级筛选（前端筛选，不参与数据权限） */
  filterClassId?: number
  pageNum?: number
  pageSize?: number
}

/** 附件元数据：由 /file/upload 原样返回，前端不得改写 url。 */
export interface KeyedAttachmentPayload {
  name: string
  url: string
  size: number
}

export interface KeyedCaseForm {
  studentId: number
  category: number
  level: number
  reason: string
  /**
   * 建档附件（最多 10 个）。编辑时：null/缺省 = 不改动；数组（含空数组）= 整体替换。
   */
  attachments?: KeyedAttachmentPayload[] | null
}

export interface KeyedResolveForm {
  resolveReason: string
}

export interface KeyedRecordForm {
  keyedId: number
  /** yyyy-MM-ddTHH:mm:ss */
  recordTime: string
  content: string
  effect?: string | null
}

// ---------------------------------------------------------------------------
// 接口
// ---------------------------------------------------------------------------

export function pageKeyedCases(
  query: KeyedCaseQuery = {},
): Promise<PageResult<KeyedCaseVO>> {
  return http.get<PageResult<KeyedCaseVO>>('/keyed/page', { params: { ...query }, silent: true })
}

export function fetchKeyedDetail(id: number): Promise<KeyedCaseDetailVO> {
  return http.get<KeyedCaseDetailVO>(`/keyed/${id}`, { silent: true })
}

export function createKeyedCase(data: KeyedCaseForm): Promise<number> {
  return http.post<number>('/keyed', { data })
}

export function updateKeyedCase(id: number, data: KeyedCaseForm): Promise<null> {
  return http.put<null>(`/keyed/${id}`, { data })
}

export function resolveKeyedCase(id: number, data: KeyedResolveForm): Promise<null> {
  return http.put<null>(`/keyed/${id}/resolve`, { data })
}

export function deleteKeyedCase(id: number): Promise<null> {
  return http.del<null>(`/keyed/${id}`)
}

export function addKeyedRecord(data: KeyedRecordForm): Promise<number> {
  return http.post<number>('/keyed/record', { data })
}
