/**
 * 奖助学金管理接口（原资助管理，第 68 课改名）。
 *
 * 业务口径：
 *  - 有权限的老师发布奖助学金项目 → 学生在报名窗口内申请 → 有审核权限的老师单级审核；
 *  - 困难认定保留两级评审（辅导员 → 书记），奖助学金申请已改为单级；
 *  - 数据范围由后端强制（本院/本班/本人），前端按钮显隐只按权限点。
 */
import { http } from '../http'
import type { PageResult } from '../types'

// ---------------------------------------------------------------------------
// VO
// ---------------------------------------------------------------------------

/** 申请附件（上传接口原样返回的元数据）。 */
export interface AidAttachmentVO {
  name: string
  url: string
  size: number | null
}

/** 奖助学金项目（AidFundItemVO）。 */
export interface AidFundItemVO {
  id: number
  itemName: string
  /** 字典 fund_type 编码 */
  fundType: string
  academicYear: string
  collegeId: number | null
  collegeName: string | null
  /** 0 = 不限 */
  quota: number
  amount: number | string
  /** 所需困难等级编码，null = 不限 */
  difficultyLevel: string | null
  startDate: string
  endDate: string
  /** 0 草稿 / 1 报名中 / 2 评审中 / 3 已结束 */
  status: number
  statusText: string | null
  remark: string | null
  createTime: string | null
}

/** 困难认定申请（AidDifficultyApplyVO）。 */
export interface AidDifficultyApplyVO {
  id: number
  studentId: number
  studentName: string | null
  className: string | null
  reason: string
  attachments: AidAttachmentVO[] | null
  level: string | null
  levelText: string | null
  /** 0 待评议 / 1 待学院审核 / 2 已认定 / 3 未通过 */
  status: number
  statusText: string | null
  remark: string | null
  createTime: string | null
}

/** 奖助学金申请（AidApplicationVO）。 */
export interface AidApplicationVO {
  id: number
  studentId: number
  studentName: string | null
  className: string | null
  fundItemId: number
  itemName: string | null
  difficultyLevel: string | null
  difficultyLevelText: string | null
  amount: number | string | null
  reason: string
  attachments: AidAttachmentVO[] | null
  /** 0 待评议 / 1 待学院审核 / 2 待学院复审 / 3 已通过 / 4 未通过 */
  status: number
  statusText: string | null
  remark: string | null
  createTime: string | null
}

// ---------------------------------------------------------------------------
// 入参
// ---------------------------------------------------------------------------

export interface AidFundItemForm {
  itemName: string
  fundType: string
  academicYear: string
  /** 仅 admin 创建时必传 */
  collegeId?: number | null
  quota: number
  amount: number
  difficultyLevel?: string | null
  /** yyyy-MM-dd */
  startDate: string
  /** yyyy-MM-dd */
  endDate: string
  remark?: string | null
}

export interface AidFundItemQuery {
  keyword?: string
  fundType?: string
  status?: number
  pageNum?: number
  pageSize?: number
}

export interface AidDifficultyApplyQuery {
  keyword?: string
  status?: number
  pageNum?: number
  pageSize?: number
}

export interface AidApplicationQuery {
  keyword?: string
  fundItemId?: number
  status?: number
  pageNum?: number
  pageSize?: number
}

/** 困难认定申请。学生本人不传 studentId，教师代申请才传。 */
export interface AidDifficultyApplyForm {
  reason: string
  studentId?: number | null
  attachments?: AidAttachmentVO[] | null
}

/** 奖助学金申请。金额与困难等级由后端快照，前端不传。 */
export interface AidApplyForm {
  fundItemId: number
  reason: string
  attachments?: AidAttachmentVO[] | null
}

/** 评审入参（困难认定 / 奖助学金申请共用）。 */
export interface AidReviewForm {
  /** difficulty 困难认定 / aid 奖助学金申请 */
  bizType: 'difficulty' | 'aid'
  bizId: number
  /** 困难认定按阶段 1/2；奖助学金申请单级审核恒为 1 */
  reviewLevel: number
  /** 1 通过 / 0 不通过 */
  result: number
  /** 困难认定通过时必填（字典 difficulty_level） */
  level?: string | null
  opinion?: string | null
}

// ---------------------------------------------------------------------------
// 奖助学金项目
// ---------------------------------------------------------------------------

export function pageAidFunds(query: AidFundItemQuery = {}): Promise<PageResult<AidFundItemVO>> {
  return http.get<PageResult<AidFundItemVO>>('/aid/fund/page', { params: { ...query }, silent: true })
}

export function createAidFund(data: AidFundItemForm): Promise<number> {
  return http.post<number>('/aid/fund', { data })
}

export function updateAidFund(id: number, data: AidFundItemForm): Promise<null> {
  return http.put<null>(`/aid/fund/${id}`, { data })
}

export function deleteAidFund(id: number): Promise<null> {
  return http.del<null>(`/aid/fund/${id}`)
}

export function publishAidFund(id: number): Promise<null> {
  return http.put<null>(`/aid/fund/${id}/publish`, { data: {} })
}

export function startAidFundReview(id: number): Promise<null> {
  return http.put<null>(`/aid/fund/${id}/start-review`, { data: {} })
}

export function finishAidFund(id: number): Promise<null> {
  return http.put<null>(`/aid/fund/${id}/finish`, { data: {} })
}

// ---------------------------------------------------------------------------
// 困难认定
// ---------------------------------------------------------------------------

export function pageAidDifficulties(
  query: AidDifficultyApplyQuery = {},
): Promise<PageResult<AidDifficultyApplyVO>> {
  return http.get<PageResult<AidDifficultyApplyVO>>('/aid/difficulty/page', {
    params: { ...query },
    silent: true,
  })
}

export function applyAidDifficulty(data: AidDifficultyApplyForm): Promise<number> {
  return http.post<number>('/aid/difficulty', { data })
}

// ---------------------------------------------------------------------------
// 奖助学金申请
// ---------------------------------------------------------------------------

export function pageAidApplications(
  query: AidApplicationQuery = {},
): Promise<PageResult<AidApplicationVO>> {
  return http.get<PageResult<AidApplicationVO>>('/aid/apply/page', {
    params: { ...query },
    silent: true,
  })
}

export function applyAid(data: AidApplyForm): Promise<number> {
  return http.post<number>('/aid/apply', { data })
}

// ---------------------------------------------------------------------------
// 审核（单级：任意拥有 aid:review:add 的教师）
// ---------------------------------------------------------------------------

export function reviewAid(data: AidReviewForm): Promise<null> {
  return http.post<null>('/aid/review', { data })
}
