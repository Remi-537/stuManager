/**
 * 教学组织（学院 / 专业 / 班级）接口。
 *
 * 【口径】
 *  - `/edu/college/options` 与 `/edu/class/options` 只需登录（整改后开放），
 *    学生、辅导员、书记、院长都能取到，用于业务页筛选与表单下拉；
 *  - 分页 / 详情 / 增删改属于"系统管理"，各自要求 `system:college:*` / `system:major:*` / `system:class:*` 权限点。
 *  - 后端业务错误时 HTTP 仍为 200，由 http 层按 body.code 抛 BizError（非 silent 时会自动弹 Toast）。
 */
import { downloadFile, http, normalizePageQuery, type RequestOptions } from '../http'
import type { PageQuery, PageResult } from '../types'

export interface EducationNode {
  id: number
  recordId: number
  name: string
  code: string
  kind: '学院' | '专业' | '班级'
  status: number | null
  children?: EducationNode[]
}

// ---------------------------------------------------------------------------
// 公共下拉
// ---------------------------------------------------------------------------

/** 学院下拉项（EduCollegeVO 裁剪）。 */
export interface CollegeOption {
  id: number
  collegeCode: string
  collegeName: string
  status: number
}

/** 班级下拉项（EduClassVO 裁剪）。 */
export interface ClassOption {
  id: number
  className: string
  grade: string
  collegeId: number | null
  collegeName: string | null
  majorId: number | null
  majorName: string | null
}

/** 学院下拉：GET /edu/college/options */
export function fetchCollegeOptions(): Promise<CollegeOption[]> {
  return http.get<CollegeOption[]>('/edu/college/options', { silent: true })
}

/** 班级下拉：GET /edu/class/options */
export function fetchClassOptions(): Promise<ClassOption[]> {
  return http.get<ClassOption[]>('/edu/class/options', { silent: true })
}

// ---------------------------------------------------------------------------
// 学院
// ---------------------------------------------------------------------------

/** 学院（EduCollegeVO）。 */
export interface EduCollegeVO {
  id: number
  collegeCode: string
  collegeName: string
  sort: number | null
  /** 0 正常 / 1 停用 */
  status: number | null
  createTime: string | null
}

/** 学院分页查询条件（全部可空）。 */
export interface EduCollegeQuery extends PageQuery {
  /** 学院编码 / 名称模糊匹配 */
  keyword?: string
}

/** 学院新增 / 修改入参（EduCollegeCreate）。修改时编码仅作占位，不生效。 */
export interface EduCollegeSave {
  collegeCode: string
  collegeName: string
  sort?: number | null
  status?: number | null
}

/** 分页查询学院：GET /edu/college/page（需 system:college:list）。 */
export function fetchCollegePage(
  query: EduCollegeQuery = {},
  options?: RequestOptions,
): Promise<PageResult<EduCollegeVO>> {
  const { pageNum, pageSize } = normalizePageQuery(query)
  return http.get<PageResult<EduCollegeVO>>('/edu/college/page', {
    params: { pageNum, pageSize, keyword: query.keyword },
    ...options,
  })
}

/** 按 ID 查询学院：GET /edu/college/{id}。 */
export function fetchCollegeDetail(id: number): Promise<EduCollegeVO> {
  return http.get<EduCollegeVO>(`/edu/college/${id}`)
}

/** 新增学院：POST /edu/college（需 system:college:add）。返回新学院 ID。 */
export function createCollege(dto: EduCollegeSave): Promise<number> {
  return http.post<number>('/edu/college', { data: dto })
}

/** 修改学院：PUT /edu/college/{id}（需 system:college:update）。 */
export function updateCollege(id: number, dto: EduCollegeSave): Promise<null> {
  return http.put<null>(`/edu/college/${id}`, { data: dto })
}

/** 逻辑删除学院：DELETE /edu/college/{id}（需 system:college:delete）。学院下存在专业时 400。 */
export function removeCollege(id: number): Promise<null> {
  return http.del<null>(`/edu/college/${id}`)
}

/** 彻底删除学院：DELETE /edu/college/{id}/hard（不可恢复，前端须二次确认）。 */
export function removeCollegeHard(id: number): Promise<null> {
  return http.del<null>(`/edu/college/${id}/hard`)
}

// ---------------------------------------------------------------------------
// 专业
// ---------------------------------------------------------------------------

/** 专业（EduMajorVO，含学院名）。 */
export interface EduMajorVO {
  id: number
  majorCode: string
  majorName: string
  collegeId: number
  collegeName: string | null
  sort: number | null
  status: number | null
  createTime: string | null
}

/** 专业分页查询条件。 */
export interface EduMajorQuery extends PageQuery {
  /** 专业编码 / 名称模糊匹配 */
  keyword?: string
  /** 所属学院 ID */
  collegeId?: number
}

/** 专业新增 / 修改入参（EduMajorCreate）。修改时编码不生效，可调整所属学院。 */
export interface EduMajorSave {
  majorCode: string
  majorName: string
  collegeId: number
  sort?: number | null
  status?: number | null
}

/** 分页查询专业：GET /edu/major/page（需 system:major:list）。 */
export function fetchMajorPage(
  query: EduMajorQuery = {},
  options?: RequestOptions,
): Promise<PageResult<EduMajorVO>> {
  const { pageNum, pageSize } = normalizePageQuery(query)
  return http.get<PageResult<EduMajorVO>>('/edu/major/page', {
    params: { pageNum, pageSize, keyword: query.keyword, collegeId: query.collegeId },
    ...options,
  })
}

/** 按 ID 查询专业：GET /edu/major/{id}。 */
export function fetchMajorDetail(id: number): Promise<EduMajorVO> {
  return http.get<EduMajorVO>(`/edu/major/${id}`)
}

/** 新增专业：POST /edu/major（需 system:major:add）。 */
export function createMajor(dto: EduMajorSave): Promise<number> {
  return http.post<number>('/edu/major', { data: dto })
}

/** 修改专业：PUT /edu/major/{id}（需 system:major:update）。 */
export function updateMajor(id: number, dto: EduMajorSave): Promise<null> {
  return http.put<null>(`/edu/major/${id}`, { data: dto })
}

/** 逻辑删除专业：DELETE /edu/major/{id}。专业下存在班级时 400。 */
export function removeMajor(id: number): Promise<null> {
  return http.del<null>(`/edu/major/${id}`)
}

/** 彻底删除专业：DELETE /edu/major/{id}/hard。 */
export function removeMajorHard(id: number): Promise<null> {
  return http.del<null>(`/edu/major/${id}/hard`)
}

// ---------------------------------------------------------------------------
// 班级
// ---------------------------------------------------------------------------

/** 班级（EduClassVO，含学院名 / 专业名 / 辅导员姓名）。 */
export interface EduClassVO {
  id: number
  classCode: string
  className: string
  grade: string
  collegeId: number
  collegeName: string | null
  majorId: number
  majorName: string | null
  counselorId: number | null
  counselorName: string | null
  sort: number | null
  status: number | null
  createTime: string | null
}

/** 班级分页查询条件。 */
export interface EduClassQuery extends PageQuery {
  /** 班级编码 / 名称模糊匹配 */
  keyword?: string
  collegeId?: number
  majorId?: number
  /** 年级，如 2024 */
  grade?: string
}

/** 班级新增 / 修改入参（EduClassCreate 的 id 版本；collegeCode/majorCode 仅导入用，不传）。 */
export interface EduClassSave {
  classCode: string
  className: string
  grade: string
  collegeId: number
  majorId: number
  counselorId?: number | null
  sort?: number | null
  status?: number | null
}

/** 分页查询班级：GET /edu/class/page（需 system:class:list）。 */
export function fetchClassPage(
  query: EduClassQuery = {},
  options?: RequestOptions,
): Promise<PageResult<EduClassVO>> {
  const { pageNum, pageSize } = normalizePageQuery(query)
  return http.get<PageResult<EduClassVO>>('/edu/class/page', {
    params: {
      pageNum,
      pageSize,
      keyword: query.keyword,
      collegeId: query.collegeId,
      majorId: query.majorId,
      grade: query.grade,
    },
    ...options,
  })
}

/** 按 ID 查询班级：GET /edu/class/{id}。 */
export function fetchClassDetail(id: number): Promise<EduClassVO> {
  return http.get<EduClassVO>(`/edu/class/${id}`)
}

/** 新增班级：POST /edu/class（需 system:class:add）。 */
export function createClass(dto: EduClassSave): Promise<number> {
  return http.post<number>('/edu/class', { data: dto })
}

/** 修改班级：PUT /edu/class/{id}（需 system:class:update）。 */
export function updateClass(id: number, dto: EduClassSave): Promise<null> {
  return http.put<null>(`/edu/class/${id}`, { data: dto })
}

/** 解除班级当前绑定的辅导员：PUT /edu/class/{id}/counselor/unbind。 */
export function unbindClassCounselor(id: number): Promise<null> {
  return http.put<null>(`/edu/class/${id}/counselor/unbind`)
}

/** 逻辑删除班级：DELETE /edu/class/{id}。班级下存在未删除学生时 400（msg 含学生名单）。 */
export function removeClass(id: number): Promise<null> {
  return http.del<null>(`/edu/class/${id}`)
}

/** 彻底删除班级：DELETE /edu/class/{id}/hard。 */
export function removeClassHard(id: number): Promise<null> {
  return http.del<null>(`/edu/class/${id}/hard`)
}

/** 班级导入结果（EduClassImportResult）。 */
export interface EduClassImportResult {
  total: number
  success: number
  fail: number
  errors: Array<{ rowNum: number; classCode: string | null; reason: string }>
}

/** 一键导入班级：POST /edu/class/import（需 system:class:add）。 */
export function importClasses(file: File): Promise<EduClassImportResult> {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<EduClassImportResult>('/edu/class/import', { formData })
}

/** 下载班级导入模板：GET /edu/class/import-template（需 system:class:add）。 */
export function downloadClassTemplate(): Promise<Blob> {
  return downloadFile('/edu/class/import-template')
}

/** 导出班级：GET /edu/class/export（需 system:class:list），导出条件与列表筛选一致。 */
export function exportClasses(query: EduClassQuery = {}): Promise<Blob> {
  return downloadFile('/edu/class/export', {
    keyword: query.keyword,
    collegeId: query.collegeId,
    majorId: query.majorId,
    grade: query.grade,
  })
}
