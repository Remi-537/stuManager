/**
 * PU 截图导入接口（学生上传 → AI 识别 → 教师审核 → 综测取数）。
 *
 * 学生接口只认登录态并自动限定为本人；教师列表/审核需要 assess:pu:review 权限。
 * 状态码：0 待识别 / 1 识别中 / 2 待审核 / 3 已生效 / 4 已驳回 / 5 识别失败 / 6 已被替换。
 */
import { http } from '../http'
import type { PageQuery, PageResult } from '../types'

/** 单类 PU 识别结果（9 = 其它，dimensionCode 为空，不计入五维但保留在 PU 记录中）。 */
export interface PuImportCategory {
  puCategory: number
  categoryName: string
  puScore: number
  dimensionCode: string | null
  dimensionLetter: string
  dimensionName: string
}

export interface PuImportVO {
  id: number
  studentId: number
  studentNo: string | null
  studentName: string | null
  className: string | null
  collegeName: string | null
  academicYear: string
  fileUrl: string
  fileName: string | null
  fileSize: number | null
  status: number
  statusText: string | null
  totalPu: number | null
  detectedYear: string | null
  detectedName: string | null
  detectedNo: string | null
  identityStatus: number | null
  identityMessage: string | null
  errorMessage: string | null
  reviewRemark: string | null
  reviewTime: string | null
  createTime: string | null
  categories: PuImportCategory[] | null
}

export interface PuImportQuery extends PageQuery {
  keyword?: string
  academicYear?: string
  status?: number | null
}

/** 上传截图并触发后台识别；返回新建记录（status=0）。 */
export function uploadPuImport(file: File, academicYear: string): Promise<PuImportVO> {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('academicYear', academicYear)
  return http.post<PuImportVO>('/pu/import', { formData, timeoutMs: 60_000 })
}

/** 我的截图记录（按学年倒序；不传学年 = 全部）。 */
export function fetchMyPuImports(academicYear?: string): Promise<PuImportVO[]> {
  return http.get<PuImportVO[]>('/pu/import/my', {
    params: academicYear ? { academicYear } : undefined,
  })
}

/** 单条详情（学生轮询识别进度用）。 */
export function fetchPuImportDetail(id: number): Promise<PuImportVO> {
  return http.get<PuImportVO>(`/pu/import/${id}`)
}

/** 教师审核列表（不含识别失败，待审核优先，其余按上传时间倒序）。 */
export function fetchPuImportPage(query: PuImportQuery): Promise<PageResult<PuImportVO>> {
  return http.get<PageResult<PuImportVO>>('/pu/import/page', {
    params: {
      keyword: query.keyword,
      academicYear: query.academicYear,
      status: query.status,
      pageNum: query.pageNum,
      pageSize: query.pageSize,
    },
  })
}

/** 审核通过：该记录成为该学年综测 PU 数据源（旧生效记录自动置为已被替换）。 */
export function approvePuImport(id: number, remark?: string): Promise<void> {
  return http.post<void>(`/pu/import/${id}/approve`, {
    data: { remark: remark?.trim() || null },
  })
}

/** 审核驳回：原因必填，学生可据此重新截图。 */
export function rejectPuImport(id: number, remark: string): Promise<void> {
  return http.post<void>(`/pu/import/${id}/reject`, {
    data: { remark: remark.trim() },
  })
}