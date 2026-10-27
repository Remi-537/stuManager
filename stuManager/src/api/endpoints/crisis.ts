/**
 * 危机处理接口（突发事件上报 / 处置时间线 / 总结复盘 / 统计）。
 *
 * 状态机：0待处置 → 1处置中（首次添加处置记录）→ 2已处置（标记已处置）→ 3已复盘（提交总结）。
 * 数据范围由后端强制（院长/书记本院、辅导员本班；学生不可见）。
 */
import { http } from '../http'
import type { PageResult } from '../types'

// ---------------------------------------------------------------------------
// VO
// ---------------------------------------------------------------------------

/** 危机事件列表项（CrisisIncidentVO）。 */
export interface CrisisIncidentVO {
  id: number
  incidentNo: string
  /** 1人身安全 2心理危机 3舆情 4公共卫生 5自然灾害 6其他 */
  incidentType: number
  incidentTypeText: string | null
  /** 1一般 2较大 3重大 4特别重大 */
  incidentLevel: number
  incidentLevelText: string | null
  title: string
  occurTime: string
  location: string | null
  studentId: number | null
  studentName: string | null
  className: string | null
  /** 涉及学生姓名（多个用「、」分隔） */
  involveStudentNames: string | null
  /** 涉及学生人数 */
  involveCount: number | null
  collegeName: string | null
  reporterId: number | null
  reporterName: string | null
  reportTime: string | null
  /** 0待处置 1处置中 2已处置 3已复盘 */
  status: number
  statusText: string | null
  conclusion: string | null
  actionCount: number | null
  createTime: string | null
}

/** 处置记录（时间线一项）。 */
export interface CrisisActionVO {
  id: number
  incidentId: number
  actionTime: string
  measure: string
  executorId: number | null
  executorName: string | null
  effect: string | null
  createTime: string | null
}

/** 总结复盘（四段式）。 */
export interface CrisisSummaryVO {
  id: number
  incidentId: number
  causeAnalysis: string | null
  handlingProcess: string | null
  lesson: string | null
  improvement: string | null
  summaryBy: number | null
  summaryByName: string | null
  summaryTime: string | null
  createTime: string | null
}

/** 涉及学生（详情展示，只含姓名/学号/班级/学院）。 */
export interface CrisisInvolvedStudentVO {
  name: string
  studentNo: string
  className: string | null
  collegeName: string | null
}

/** 危机事件详情（列表字段 + 描述全文 + 时间线 + 总结）。 */
export interface CrisisIncidentDetailVO extends CrisisIncidentVO {
  description: string
  involveStudents: CrisisInvolvedStudentVO[]
  actions: CrisisActionVO[]
  summary: CrisisSummaryVO | null
}

/** 统计项（类型/等级/学院分组）。 */
export interface CrisisStatsItemVO {
  code: string | null
  name: string | null
  count: number
}

/** 统计总览。 */
export interface CrisisStatsVO {
  total: number
  byType: CrisisStatsItemVO[]
  byLevel: CrisisStatsItemVO[]
  byCollege: CrisisStatsItemVO[]
}

// ---------------------------------------------------------------------------
// 入参
// ---------------------------------------------------------------------------

export interface CrisisIncidentQuery {
  incidentType?: number
  incidentLevel?: number
  status?: number
  keyword?: string
  /** yyyy-MM-dd */
  dateFrom?: string
  /** yyyy-MM-dd */
  dateTo?: string
  pageNum?: number
  pageSize?: number
}

export interface CrisisIncidentForm {
  incidentType: number
  incidentLevel: number
  title: string
  /** yyyy-MM-ddTHH:mm:ss */
  occurTime: string
  location?: string | null
  description: string
  /** 涉及学生档案 ID（逗号分隔，前端由姓名/班级/学号选择后生成） */
  involveStudentIds: string
}

export interface CrisisActionForm {
  incidentId: number
  /** yyyy-MM-ddTHH:mm:ss */
  actionTime: string
  measure: string
  effect?: string | null
}

export interface CrisisFinishForm {
  conclusion: string
}

export interface CrisisSummaryForm {
  incidentId: number
  causeAnalysis?: string | null
  handlingProcess?: string | null
  lesson?: string | null
  improvement?: string | null
}

// ---------------------------------------------------------------------------
// 接口
// ---------------------------------------------------------------------------

export function pageCrisisIncidents(
  query: CrisisIncidentQuery = {},
): Promise<PageResult<CrisisIncidentVO>> {
  return http.get<PageResult<CrisisIncidentVO>>('/crisis/incident/page', {
    params: { ...query },
    silent: true,
  })
}

export function fetchCrisisDetail(id: number): Promise<CrisisIncidentDetailVO> {
  return http.get<CrisisIncidentDetailVO>(`/crisis/incident/${id}`, { silent: true })
}

export function fetchCrisisActions(id: number): Promise<CrisisActionVO[]> {
  return http.get<CrisisActionVO[]>(`/crisis/incident/${id}/actions`, { silent: true })
}

export function reportCrisisIncident(data: CrisisIncidentForm): Promise<number> {
  return http.post<number>('/crisis/incident', { data })
}

export function addCrisisAction(data: CrisisActionForm): Promise<number> {
  return http.post<number>('/crisis/action', { data })
}

export function finishCrisisIncident(id: number, data: CrisisFinishForm): Promise<null> {
  return http.put<null>(`/crisis/incident/${id}/finish`, { data })
}

export function submitCrisisSummary(data: CrisisSummaryForm): Promise<number> {
  return http.post<number>('/crisis/summary', { data })
}

export function fetchCrisisStats(query: CrisisIncidentQuery = {}): Promise<CrisisStatsVO> {
  return http.get<CrisisStatsVO>('/crisis/stats', { params: { ...query }, silent: true })
}
