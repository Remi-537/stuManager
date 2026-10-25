/** 评奖评优接口（院级、两级审核）。 */
import { http } from '../http'
import type { PageResult } from '../types'

export interface AwardItemVO {
  id: number
  itemName: string
  itemType: number
  itemTypeText: string | null
  academicYear: string
  quota: number
  amount: number | string | null
  applyStart: string
  applyEnd: string
  minPu: number | string | null
  requireActivityCategory: number | null
  requireActivityCategoryText: string | null
  requireActivityCount: number | null
  requireOrgRole: number | null
  requireOrgRoleText: string | null
  requireAssessRankType: number | null
  requireAssessRank: number | null
  requireDifficultyLevel: string | null
  requireNoDiscipline: number
  collegeId: number | null
  collegeName: string | null
  publisherId: number | null
  publisherName: string | null
  status: number
  statusText: string | null
  remark: string | null
  createTime: string | null
  applied: boolean | null
  eligible: boolean | null
  eligibilityHint: string | null
  myApplicationStatus: number | null
  myApplicationStatusText: string | null
}

export interface AwardApplicationVO {
  id: number
  itemId: number
  itemName: string
  academicYear: string
  quota: number
  studentNo: string | null
  studentName: string | null
  studentUserId: number | null
  classId: number | null
  className: string | null
  collegeId: number | null
  collegeName: string | null
  applyReason: string | null
  puSnapshot: number | string | null
  activityCountSnapshot: number
  orgRoleSnapshot: number | null
  orgRoleText: string | null
  assessClassRankSnapshot: number | null
  assessCollegeRankSnapshot: number | null
  difficultySnapshot: string | null
  disciplineSnapshot: number
  status: number
  statusText: string | null
  reviewRemark: string | null
  applyTime: string | null
}

export interface AwardEligibilityLine {
  code: string
  name: string
  pass: boolean
  actual: string
  required: string
  text: string
}

export interface AwardEligibility {
  itemId: number
  itemName: string
  academicYear: string
  eligible: boolean
  lines: AwardEligibilityLine[]
  hasActiveDiscipline: boolean
  disciplineWarning: string | null
  pendingPuNote: string | null
}

export interface AwardItemForm {
  itemName: string
  itemType: number
  academicYear: string
  quota: number
  amount?: number | null
  applyStart: string
  applyEnd: string
  minPu?: number | null
  requireActivityCategory?: number | null
  requireActivityCount?: number | null
  requireOrgRole?: number | null
  requireAssessRankType?: number | null
  requireAssessRank?: number | null
  requireDifficultyLevel?: string | null
  requireNoDiscipline?: number | null
  remark?: string | null
  collegeId?: number | null
}

export interface AwardItemQuery {
  keyword?: string
  academicYear?: string
  status?: number
  pageNum?: number
  pageSize?: number
}

export interface AwardApplicationQuery {
  itemId?: number
  status?: number
  keyword?: string
  pageNum?: number
  pageSize?: number
}

export interface AwardReviewForm {
  applicationId: number
  /** 1 通过 / 0 驳回 */
  result: number
  opinion?: string | null
}

export function pageAwardItems(query: AwardItemQuery): Promise<PageResult<AwardItemVO>> {
  return http.get<PageResult<AwardItemVO>>('/award/item/page', { params: { ...query }, silent: true })
}

export function createAwardItem(data: AwardItemForm): Promise<number> {
  return http.post<number>('/award/item', { data })
}

export function updateAwardItem(id: number, data: AwardItemForm): Promise<null> {
  return http.put<null>(`/award/item/${id}`, { data })
}

export function publishAwardItem(id: number): Promise<null> {
  return http.put<null>(`/award/item/${id}/publish`, { data: {} })
}

export function startAwardReview(id: number): Promise<null> {
  return http.put<null>(`/award/item/${id}/start-review`, { data: {} })
}

export function finishAwardItem(id: number): Promise<null> {
  return http.put<null>(`/award/item/${id}/finish`, { data: {} })
}

export function cancelAwardItem(id: number): Promise<null> {
  return http.put<null>(`/award/item/${id}/cancel`, { data: {} })
}

export function deleteAwardItem(id: number): Promise<null> {
  return http.del<null>(`/award/item/${id}`)
}

export function fetchEligibleItems(): Promise<AwardItemVO[]> {
  return http.get<AwardItemVO[]>('/award/eligible/list', { silent: true })
}

export function fetchEligibility(itemId: number): Promise<AwardEligibility> {
  return http.get<AwardEligibility>('/award/eligibility', { params: { itemId }, silent: true })
}

export function applyAward(itemId: number, applyReason?: string): Promise<number> {
  return http.post<number>('/award/application', {
    data: { itemId, applyReason: applyReason || null },
  })
}

export function pageMyAwardApplications(
  query: AwardApplicationQuery = {},
): Promise<PageResult<AwardApplicationVO>> {
  return http.get<PageResult<AwardApplicationVO>>('/award/my/page', {
    params: { ...query },
    silent: true,
  })
}

export function pageAwardApplications(
  query: AwardApplicationQuery = {},
): Promise<PageResult<AwardApplicationVO>> {
  return http.get<PageResult<AwardApplicationVO>>('/award/application/page', {
    params: { ...query },
    silent: true,
  })
}

export function fetchAwardApplication(id: number): Promise<AwardApplicationVO> {
  return http.get<AwardApplicationVO>(`/award/application/${id}`, { silent: true })
}

export function reviewAward(data: AwardReviewForm): Promise<null> {
  return http.post<null>('/award/review', { data })
}

export function fetchApprovedCount(itemId: number): Promise<number> {
  return http.get<number>('/award/approved-count', { params: { itemId }, silent: true })
}
