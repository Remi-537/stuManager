/** 违纪处分接口（第 13~18 课）。 */
import { http, downloadFile } from '../http'
import type { PageResult } from '../types'

/** 违纪事件（列表行）。 */
export interface DiscCaseVO {
  id: number
  studentId: number
  studentName: string | null
  className: string | null
  occurTime: string | null
  location: string | null
  description: string
  reporterId: number | null
  reporterName: string | null
  /** 0 待处理 / 1 已处分 / 2 已处理（无处分） */
  status: number
  statusText: string | null
  createTime: string | null
  decisionId: number | null
  decisionNo: string | null
  /** 0无 1警告 2严重警告 3记过 4留校察看 5开除学籍 */
  discLevel: number | null
  discLevelText: string | null
  /** 0决定中 1已生效 2已解除 */
  decisionStatus: number | null
  decisionStatusText: string | null
}

export interface DiscAppealVO {
  id: number
  decisionId: number
  decisionNo: string | null
  studentId: number
  studentName: string | null
  className: string | null
  reason: string
  /** 0 待处理 / 1 已处理 */
  status: number
  statusText: string | null
  handleBy: number | null
  handleTime: string | null
  remark: string | null
  createTime: string | null
}

export interface DiscRemoveVO {
  id: number
  decisionId: number
  decisionNo: string | null
  studentId: number
  studentName: string | null
  className: string | null
  reason: string
  /** 0 待审批 / 1 已批准 / 2 已驳回 */
  status: number
  statusText: string | null
  approveBy: number | null
  approveTime: string | null
  remark: string | null
  createTime: string | null
}

/** 违纪事件详情：事件 + 最新决定 + 申诉/解除记录。 */
export interface DiscCaseDetailVO extends DiscCaseVO {
  decisionDate: string | null
  validPeriod: number | null
  appeals: DiscAppealVO[]
  removes: DiscRemoveVO[]
}

export interface DiscQuery {
  keyword?: string
  status?: number
  filterCollegeId?: number
  filterClassId?: number
  pageNum?: number
  pageSize?: number
}

export interface DiscCaseForm {
  studentId: number
  occurTime: string
  location?: string | null
  description: string
}

export interface DiscDecisionForm {
  discLevel: number
  decisionNo: string
  decisionDate: string
  validPeriod?: number | null
  remark?: string | null
}

export interface DiscAppealForm {
  decisionId: number
  reason: string
}

export interface DiscRemoveForm {
  decisionId: number
  reason: string
}

export interface DiscReviewForm {
  /** 1 维持/批准；0 撤销/驳回 */
  result: number
  remark?: string | null
}

export function createDiscCase(data: DiscCaseForm): Promise<number> {
  return http.post<number>('/disc/case', { data })
}

export function pageDiscCases(query: DiscQuery): Promise<PageResult<DiscCaseVO>> {
  return http.get<PageResult<DiscCaseVO>>('/disc/case/page', { params: { ...query } })
}

export function exportDiscCases(query: DiscQuery): Promise<Blob> {
  return downloadFile('/disc/case/export', { ...query })
}

export function getDiscCaseDetail(id: number): Promise<DiscCaseDetailVO> {
  return http.get<DiscCaseDetailVO>(`/disc/case/${id}/detail`)
}

export function createDiscDecision(caseId: number, data: DiscDecisionForm): Promise<number> {
  return http.post<number>(`/disc/decision/${caseId}`, { data })
}

export function effectDecision(decisionId: number): Promise<null> {
  return http.put<null>(`/disc/decision/${decisionId}/effect`, { data: {} })
}

export function submitAppeal(data: DiscAppealForm): Promise<number> {
  return http.post<number>('/disc/appeal', { data })
}

export function submitRemoveApply(data: DiscRemoveForm): Promise<number> {
  return http.post<number>('/disc/remove', { data })
}

export function pageAppeals(query: DiscQuery): Promise<PageResult<DiscAppealVO>> {
  return http.get<PageResult<DiscAppealVO>>('/disc/appeal/page', { params: { ...query } })
}

export function handleAppeal(id: number, data: DiscReviewForm): Promise<string> {
  return http.put<string>(`/disc/appeal/${id}/handle`, { data })
}

export function pageRemoves(query: DiscQuery): Promise<PageResult<DiscRemoveVO>> {
  return http.get<PageResult<DiscRemoveVO>>('/disc/remove/page', { params: { ...query } })
}

export function approveRemove(id: number, data: DiscReviewForm): Promise<string> {
  return http.put<string>(`/disc/remove/${id}/approve`, { data })
}
