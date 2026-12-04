/** 综合素质测评接口（实时按 PU 和最终 B 成绩计算，不依赖测评方案/结果快照）。 */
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

/** 单学年汇总（“全部学年”视图的年度卡片）。 */
export interface AssessYearSummary {
  academicYear: string
  studentCount: number
  averageScore: number | null
  maxScore: number | null
  minScore: number | null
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
  /** 可切换的学年列表（倒序） */
  availableYears: string[]
  /** 全部学年视图下的分学年汇总 */
  yearSummaries: AssessYearSummary[]
  records: AssessScore[]
}

export interface AssessScoreQuery {
  keyword?: string
  /** 学年（不传 = 当前学年；all = 全部学年；如 2026-2027） */
  academicYear?: string
  filterCollegeId?: number
  filterClassId?: number
  pageNum?: number
  pageSize?: number
}

/** 实时成绩分页：GET /assess/score/page（需 assess:result:list）。 */
export function fetchScorePage(query: AssessScoreQuery): Promise<AssessScorePage> {
  return http.get<AssessScorePage>('/assess/score/page', { params: { ...query } })
}

/** 本人某学年实时成绩：GET /assess/score/me（需 assess:result:list；无学生档案时 data 为 null）。 */
export function fetchMyScore(academicYear?: string): Promise<AssessScore | null> {
  return http.get<AssessScore | null>('/assess/score/me', {
    params: academicYear ? { academicYear } : undefined,
  })
}

/** 本人全部学年成绩：GET /assess/score/me/history（每年一条，不跨年求和）。 */
export function fetchMyHistory(): Promise<AssessScore[]> {
  return http.get<AssessScore[]>('/assess/score/me/history')
}

/** 保存指定学生、学年的最终 B 成绩，需要独立录入权限。 */
export function saveCultureScore(payload: { studentId: number; academicYear: string; score: number }): Promise<void> {
  return http.put<void>('/assess/culture-score', { data: payload })
}
