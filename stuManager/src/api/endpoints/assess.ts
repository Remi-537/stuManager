/** 综合素质测评接口。 */
import { downloadFile, http } from '../http'
import type { PageResult } from '../types'

export type AssessSchemeStatus = 0 | 1 | 2

export interface AssessIndicator {
  id: number
  parentId: number
  name: string
  code: string
  level: number
  maxScore: number
  sort: number
  status: number
  children: AssessIndicator[] | null
}

export interface AssessScheme {
  id: number
  collegeId: number | null
  collegeName: string | null
  name: string
  academicYear: string
  term: number
  status: AssessSchemeStatus
  statusText: string | null
  startDate: string
  endDate: string
  indicatorCount: number
  createTime: string | null
}

export interface AssessIndicatorWeight {
  indicatorId: number
  indicatorName: string | null
  indicatorCode: string | null
  weight: number
}

export interface AssessRecord {
  id: number
  schemeId: number
  studentId: number
  indicatorId: number
  scorerType: number
  scorerId: number | null
  score: number
  remark: string | null
  createTime: string | null
  updateTime: string | null
}

export interface AssessResult {
  id: number
  schemeId: number
  studentId: number
  studentName: string | null
  className: string | null
  totalScore: number
  classRank: number | null
  collegeRank: number | null
  status: number
  statusText: string | null
  createTime: string | null
}

export interface AssessImportResult {
  total: number
  success: number
  fail: number
  errors: string[]
}

export interface AssessSchemeQuery {
  name?: string
  academicYear?: string
  term?: number
  status?: number
  pageNum?: number
  pageSize?: number
}

export interface AssessResultQuery {
  schemeId: number
  keyword?: string
  filterCollegeId?: number
  filterClassId?: number
  pageNum?: number
  pageSize?: number
}

export interface AssessSchemeForm {
  name: string
  academicYear: string
  term: number
  startDate: string
  endDate: string
  collegeId?: number
  indicators: Array<{ indicatorId: number; weight: number }>
}

export interface AssessIndicatorForm {
  id?: number
  parentId: number
  name: string
  code: string
  maxScore: number
  sort?: number
}

export interface AssessRecordForm {
  schemeId: number
  studentId: number
  indicatorId: number
  scorerType: 1 | 2 | 3
  score: number
  remark?: string
}

export function fetchIndicatorTree(): Promise<AssessIndicator[]> {
  return http.get<AssessIndicator[]>('/assess/indicator/tree')
}

export function saveIndicator(data: AssessIndicatorForm): Promise<number> {
  return http.post<number>('/assess/indicator', { data })
}

export function removeIndicator(id: number): Promise<null> {
  return http.del<null>(`/assess/indicator/${id}`)
}

export function fetchSchemePage(query: AssessSchemeQuery): Promise<PageResult<AssessScheme>> {
  return http.get<PageResult<AssessScheme>>('/assess/scheme/page', { params: { ...query } })
}

export function createScheme(data: AssessSchemeForm): Promise<number> {
  return http.post<number>('/assess/scheme', { data })
}

export function updateScheme(id: number, data: AssessSchemeForm): Promise<null> {
  return http.put<null>(`/assess/scheme/${id}`, { data })
}

export function fetchSchemeIndicators(id: number): Promise<AssessIndicatorWeight[]> {
  return http.get<AssessIndicatorWeight[]>(`/assess/scheme/${id}/indicators`)
}

export function enableScheme(id: number): Promise<null> {
  return http.put<null>(`/assess/scheme/${id}/enable`, { data: {} })
}

export function calculateScheme(id: number): Promise<null> {
  return http.put<null>(`/assess/scheme/${id}/calculate`, { data: {} })
}

export function lockScheme(id: number): Promise<null> {
  return http.put<null>(`/assess/scheme/${id}/lock`, { data: {} })
}

export function fetchRecordPanel(schemeId: number, studentId: number): Promise<AssessRecord[]> {
  return http.get<AssessRecord[]>('/assess/record/panel', { params: { schemeId, studentId } })
}

export function submitRecord(data: AssessRecordForm): Promise<null> {
  return http.post<null>('/assess/record', { data })
}

export function downloadAssessTemplate(): Promise<Blob> {
  return downloadFile('/assess/record/import-template')
}

export function importAssessRecords(schemeId: number, file: File): Promise<AssessImportResult> {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<AssessImportResult>('/assess/record/import', {
    formData,
    params: { schemeId },
    timeoutMs: 120_000,
  })
}

export function fetchResultPage(query: AssessResultQuery): Promise<PageResult<AssessResult>> {
  return http.get<PageResult<AssessResult>>('/assess/result/page', { params: { ...query } })
}

export function publishResult(schemeId: number): Promise<null> {
  return http.put<null>(`/assess/scheme/${schemeId}/publish`, { data: {} })
}

export function publicizeResult(schemeId: number): Promise<null> {
  return http.put<null>(`/assess/scheme/${schemeId}/publicize`, { data: {} })
}
