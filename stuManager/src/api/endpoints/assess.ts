/** 综合素质测评接口（实时按 PU 五维计算，不依赖测评方案/结果快照）。 */
import { http } from '../http'

/** 维度下的 PU 类别构成。 */
export interface AssessScorePuDetail {
  puCategory: number
  categoryName: string
  puScore: number
  itemCount: number
}

/** 五维明细。 */
export interface AssessScoreDimension {
  dimensionCode: string
  dimensionName: string
  letter: string
  rawValue: number | null
  baseScore: number
  score: number
  weight: number
  weightedScore: number
  status: number
  statusText: string | null
  pending: boolean
  scoreSourceText: string | null
  puDetails: AssessScorePuDetail[]
}

/** 单个学生的实时综测成绩。 */
export interface AssessScore {
  studentId: number
  studentNo: string | null
  studentName: string | null
  classId: number | null
  className: string | null
  collegeId: number | null
  collegeName: string | null
  academicYear: string
  totalScore: number
  puTotal: number
  classRank: number | null
  collegeRank: number | null
  dimensions: AssessScoreDimension[]
}

/** 成绩分页（含当前学年口径与筛选范围汇总）。 */
export interface AssessScorePage {
  academicYear: string
  formulaText: string
  cultureNote: string
  total: number
  averageScore: number | null
  maxScore: number | null
  minScore: number | null
  records: AssessScore[]
}

export interface AssessScoreQuery {
  keyword?: string
  filterCollegeId?: number
  filterClassId?: number
  pageNum?: number
  pageSize?: number
}

/** 实时成绩分页：GET /assess/score/page（需 assess:result:list）。 */
export function fetchScorePage(query: AssessScoreQuery): Promise<AssessScorePage> {
  return http.get<AssessScorePage>('/assess/score/page', { params: { ...query } })
}

/** 本人实时成绩：GET /assess/score/me（需 assess:result:list；无学生档案时 data 为 null）。 */
export function fetchMyScore(): Promise<AssessScore | null> {
  return http.get<AssessScore | null>('/assess/score/me')
}
