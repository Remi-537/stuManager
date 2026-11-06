/**
 * 就业升学接口（纸质协议台账）。
 *
 * 学生：填报本人协议（一人一年可多条）、查看本人记录与确认状态。
 * 教师：班级总览 KPI、协议明细维护/作废/确认、去向统计、Excel 导入导出。
 * 数据范围由后端强制：admin 全量，书记/院长本院，辅导员本班，学生仅本人。
 */
import { downloadFile, http } from '../http'
import type { PageQuery, PageResult } from '../types'

// ---------------------------------------------------------------------------
// 字典
// ---------------------------------------------------------------------------

/** 去向类型：1升学 2入伍 3已就业 4考公 5未就业 */
export const AGREEMENT_TYPES = [
  { value: 1, label: '升学' },
  { value: 2, label: '入伍' },
  { value: 3, label: '已就业' },
  { value: 4, label: '考公' },
  { value: 5, label: '未就业' },
] as const

/** 协议阶段：仅「已就业」适用，由申请/盖章日期推导 */
export const AGREEMENT_STAGES = [
  { value: 1, label: '已申请纸质' },
  { value: 2, label: '网签完成' },
] as const

/** 单位性质：个体工商户是「网签完成」的子集 */
export const EMPLOYER_NATURES = [
  { value: 1, label: '个体工商户' },
  { value: 2, label: '企业' },
  { value: 3, label: '机关事业单位' },
  { value: 4, label: '其他' },
] as const

/** 去向类型编码 → 文案（列表兜底用，正常以后端 xxxText 为准） */
export function agreementTypeText(value: number | null | undefined): string {
  return AGREEMENT_TYPES.find((item) => item.value === value)?.label ?? '未知'
}

// ---------------------------------------------------------------------------
// VO
// ---------------------------------------------------------------------------

/** 就业协议记录（列表/详情共用）。 */
export interface EmploymentRecordVO {
  id: number
  studentId: number
  studentName: string | null
  studentNo: string | null
  className: string | null
  collegeName: string | null
  /** yyyy */
  graduateYear: string
  agreementType: number
  agreementTypeText: string | null
  /** 1已申请纸质协议 2网签完成；null=不适用 */
  stage: number | null
  stageText: string | null
  employerNature: number | null
  employerNatureText: string | null
  companyName: string | null
  position: string | null
  schoolName: string | null
  major: string | null
  salary: number | null
  /** yyyy-MM-dd */
  applyDate: string | null
  /** yyyy-MM-dd */
  stampDate: string | null
  teacherName: string | null
  /** 0正常 1已作废 */
  invalid: number
  /** 0待确认 1已确认 2已驳回 */
  status: number
  statusText: string | null
  confirmByName: string | null
  confirmTime: string | null
  rejectReason: string | null
  remark: string | null
  createTime: string | null
}

/** 班级总览行；总计行 classId=null、className=总数。 */
export interface EmploymentClassOverviewVO {
  classId: number | null
  className: string
  counselorName: string | null
  studentCount: number
  appliedCount: number
  completedCount: number
  individualCount: number
  /** 0~1，展示时转百分比 */
  completeRate: number
}

export interface EmploymentOverviewVO {
  /** 为空表示全部年份 */
  graduateYear: string | null
  records: EmploymentClassOverviewVO[]
  total: EmploymentClassOverviewVO
}

/** 去向统计行（5 类固定返回，无数据 count=0）。 */
export interface EmploymentStatsVO {
  agreementType: number
  agreementTypeText: string | null
  count: number
  /** 0~1 */
  ratio: number
}

export interface EmploymentImportError {
  sheetName: string | null
  rowNum: number
  studentNo: string | null
  studentName: string | null
  reason: string
}

export interface EmploymentImportResult {
  total: number
  inserted: number
  updated: number
  skipped: number
  fail: number
  errors: EmploymentImportError[]
}

// ---------------------------------------------------------------------------
// 入参
// ---------------------------------------------------------------------------

export interface EmploymentRecordQuery extends PageQuery {
  /** yyyy；空=全部 */
  graduateYear?: string
  agreementType?: number
  stage?: number
  employerNature?: number
  /** 0正常 1已作废；空=全部 */
  invalid?: number
  status?: number
  /** 学生姓名/学号模糊 */
  keyword?: string
  /** 学院筛选（不参与数据权限） */
  filterCollegeId?: number
  /** 班级筛选（不参与数据权限） */
  filterClassId?: number
}

/** 学生填报。 */
export interface EmploymentFillForm {
  /** yyyy */
  graduateYear: string
  agreementType: number
  companyName?: string | null
  position?: string | null
  schoolName?: string | null
  major?: string | null
  salary?: number | null
  employerNature?: number | null
  /** yyyy-MM-dd */
  applyDate?: string | null
  /** yyyy-MM-dd */
  stampDate?: string | null
  teacherName?: string | null
  remark?: string | null
}

/** 教师编辑：在填报字段基础上可显式指定阶段（不传按日期推导）。 */
export interface EmploymentUpdateForm extends EmploymentFillForm {
  stage?: number | null
}

export interface EmploymentConfirmForm {
  approved: boolean
  rejectReason?: string | null
}

// ---------------------------------------------------------------------------
// 接口
// ---------------------------------------------------------------------------

/** 学生填报，返回新记录 ID。 */
export function fillEmployment(data: EmploymentFillForm): Promise<number> {
  return http.post<number>('/employment/fill', { data })
}

/** 学生本人分页。 */
export function pageMyEmployment(
  query: EmploymentRecordQuery = {},
): Promise<PageResult<EmploymentRecordVO>> {
  return http.get<PageResult<EmploymentRecordVO>>('/employment/my/page', {
    params: { ...query },
    silent: true,
  })
}

/** 教师分页（数据范围由后端收口）。 */
export function pageEmployment(
  query: EmploymentRecordQuery = {},
): Promise<PageResult<EmploymentRecordVO>> {
  return http.get<PageResult<EmploymentRecordVO>>('/employment/page', {
    params: { ...query },
    silent: true,
  })
}

/** 班级总览（班主任 / 班级人数 / 申请数 / 网签完成数 / 个体工商户数 / 完成百分比）。 */
export function fetchEmploymentOverview(
  query: EmploymentRecordQuery = {},
): Promise<EmploymentOverviewVO> {
  return http.get<EmploymentOverviewVO>('/employment/class-overview', {
    params: { ...query },
    silent: true,
  })
}

/** 去向统计（5 类固定行）。 */
export function fetchEmploymentStats(graduateYear?: string): Promise<EmploymentStatsVO[]> {
  return http.get<EmploymentStatsVO[]>('/employment/stats', {
    params: graduateYear ? { graduateYear } : undefined,
    silent: true,
  })
}

/** 辅导员确认/驳回（仅待确认记录）。 */
export function confirmEmployment(id: number, data: EmploymentConfirmForm): Promise<null> {
  return http.put<null>(`/employment/${id}/confirm`, { data })
}

/** 教师编辑协议。 */
export function updateEmployment(id: number, data: EmploymentUpdateForm): Promise<null> {
  return http.put<null>(`/employment/${id}`, { data })
}

/** 作废（1）/恢复（0）协议；统计自动取该生最新有效记录。 */
export function setEmploymentInvalid(id: number, invalid: 0 | 1): Promise<null> {
  return http.put<null>(`/employment/${id}/invalid`, { params: { invalid } })
}

/** 导入班级明细工作簿（跳过总览/汇总 Sheet，按学号匹配档案）。 */
export function importEmployment(
  file: File,
  graduateYear: string,
): Promise<EmploymentImportResult> {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<EmploymentImportResult>('/employment/import', {
    formData,
    params: { graduateYear },
    timeoutMs: 120_000,
  })
}

/** 下载就业协议导入模板（表头与导入解析一致，含一行会被跳过的示例数据）。 */
export function downloadEmploymentTemplate(): Promise<Blob> {
  return downloadFile('/employment/import-template')
}

/** 导出总览 + 每班明细工作簿。 */
export function exportEmployment(query: EmploymentRecordQuery = {}): Promise<Blob> {
  return downloadFile('/employment/export', { ...query })
}
