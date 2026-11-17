/** 学生管理接口。 */
import { http, downloadFile } from '../http'
import type { PageResult } from '../types'

export interface StudentVO {
  id: number
  userId: number
  username: string | null
  userNo: string | null
  avatarUrl: string | null
  name: string
  gender: number
  birthDate: string | null
  idCard: string | null
  phone: string | null
  nativePlace: string | null
  email: string | null
  formerName: string | null
  englishName: string | null
  nationality: string | null
  politicalStatus: string | null
  politicalJoinDate: string | null
  householdAddress: string | null
  bloodType: string | null
  studentCategory: string | null
  enrollmentDate: string | null
  educationLevel: string | null
  studyLength: string | null
  enrollmentType: string | null
  contactAddress: string | null
  homePhone: string | null
  postalCode: string | null
  qq: string | null
  maritalStatus: string | null
  heightCm: number | null
  weightKg: number | null
  healthStatus: string | null
  religion: string | null
  sourceProvince: string | null
  highSchool: string | null
  schoolStudentId?: string | null
  candidateSource?: string | null
  examType?: string | null
  candidateNo: string | null
  classId: number | null
  className: string | null
  collegeId: number | null
  collegeName: string | null
  majorId: number | null
  majorName: string | null
  enrollYear: string | null
  status: number
  dormBuilding: string | null
  dormRoom: string | null
  createTime: string | null
  /** 录取通知书编号 */
  admissionNoticeNo?: string | null
  foreignLanguage?: string | null
  specialty?: string | null
  volunteerNo?: number | null
  admissionScore?: number | null
  candidateType?: string | null
  examCategory?: string | null
  candidateCategory?: string | null
  graduationCategory?: string | null
  highSchoolCode?: string | null
  nationality1?: string | null
  idType?: string | null
  phone2?: string | null
  recipient?: string | null
  rewardsPunishments?: string | null
  totalScore?: number | null
  informationTechnologyScore?: number | null
  bonusScore?: number | null
  cultureTotalScore?: number | null
  cultureAdmissionScore?: number | null
  majorBaseScore?: number | null
  /** 归档状态：0 未归档 1 已归档 */
  archived?: number
  archiveTime?: string | null
  archiveBy?: number | null
  archiveByName?: string | null
  archiveReason?: string | null
  archiveBatchNo?: string | null
}

export interface StudentQuery {
  keyword?: string
  filterCollegeId?: number
  filterClassId?: number
  status?: number
  pageNum?: number
  pageSize?: number
}

export function fetchStudents(query: StudentQuery): Promise<PageResult<StudentVO>> {
  return http.get<PageResult<StudentVO>>('/student/page', { params: { ...query } })
}

export function fetchStudent(id: number): Promise<StudentVO> {
  return http.get<StudentVO>(`/student/${id}`)
}

/** 学生建档入参（POST /student）：学号同时作为登录账号，密码留空时后端使用统一初始密码 123456。 */
export interface StudentCreatePayload {
  studentNo: string
  name: string
  password?: string
  gender?: number
  birthDate?: string | null
  idCard?: string | null
  phone?: string | null
  email?: string | null
  classId?: number | null
  enrollYear?: string | null
  status?: number
}

/** 建档后返回的初始凭据（明文密码仅此一次）。 */
export interface InitialCredentialVO {
  /** 学生档案 ID */
  id: number
  /** 登录账号（=学号） */
  account: string
  realName: string
  initialPassword: string
}

/** 学生建档：POST /student（需 system:student:add）。同时创建登录账号、学生角色与档案。 */
export function createStudent(payload: StudentCreatePayload): Promise<InitialCredentialVO> {
  return http.post<InitialCredentialVO>('/student', { data: payload, silent: true })
}

/** 归档学生分页（仅在档数据，常规列表默认不展示） */
export function fetchArchiveStudents(query: StudentQuery): Promise<PageResult<StudentVO>> {
  return http.get<PageResult<StudentVO>>('/student/archive/page', { params: { ...query } })
}

/** 整班归档前待归档名单（毕业 + 未归档） */
export function fetchArchiveCandidates(classId: number): Promise<StudentVO[]> {
  return http.get<StudentVO[]>(`/student/archive/class/${classId}/candidates`)
}

/** 单条归档 */
export function archiveStudent(id: number, reason: string): Promise<null> {
  return http.post<null>(`/student/${id}/archive`, { data: { reason } })
}

export interface ArchiveBatchPayload {
  classId: number
  studentIds: number[]
  reason: string
}

/** 整班批量归档 */
export function batchArchiveStudents(payload: ArchiveBatchPayload): Promise<number> {
  return http.post<number>('/student/archive/batch', { data: payload })
}

export interface ArchiveLogVO {
  id: number
  batchNo: string
  studentId: number
  studentName: string | null
  studentNo: string | null
  className: string | null
  beforeStatus: number
  archiveBy: number
  archiveByName: string | null
  archiveTime: string
  archiveReason: string
  source: string
}

/** 某学生的归档操作历史 */
export function fetchArchiveLogs(studentId: number): Promise<ArchiveLogVO[]> {
  return http.get<ArchiveLogVO[]>(`/student/${studentId}/archive/logs`)
}

export interface ClassOption {
  id: number
  className: string
  grade: string
  collegeName: string | null
  majorName: string | null
}

export function fetchClassOptions(): Promise<ClassOption[]> {
  return http.get<ClassOption[]>('/edu/class/options', { silent: true })
}

export function updateStudent(id: number, data: Record<string, unknown>): Promise<null> {
  return http.put<null>(`/student/${id}`, { data })
}

export function deleteStudent(id: number): Promise<null> {
  return http.del<null>(`/student/${id}`)
}

export function exportStudents(query: StudentQuery): Promise<Blob> {
  return downloadFile('/student/export', { ...query })
}

export interface StudentImportResult {
  /** 后端导入阶段：预检不落库；旧响应兼容缺省。 */
  mode?: 'IMPORT' | 'CHECK' | 'PRECHECK'
  committed?: boolean
  partialSuccess?: boolean
  total: number
  success: number
  fail: number
  errors: Array<{ rowNum: number; studentNo: string; reason: string }>
  /** 成功建档的初始密码（统一 123456；校验（dry-run）时为空数组） */
  initialCredentials?: Array<{ studentNo: string; name: string; initialPassword: string }>
  /** 预检发现的缺失班级，前端据此弹窗选择已有班级或新建 */
  missingClasses?: Array<{
    className: string
    collegeName: string | null
    majorName: string | null
    collegeId: number | null
    majorId: number | null
    gradeSuggestion: string
    rowNumbers: number[]
    count: number
  }>
}

/** 导入预检：只校验不落库，返回缺失班级列表 */
export function precheckImport(file: File): Promise<StudentImportResult> {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<StudentImportResult>('/student/import/precheck', { formData, timeoutMs: 120_000 })
}

/** 正式导入；classMappings: 原班级名称 → 用户确认后的班级 ID */
export function importStudents(file: File, classMappings: Record<string, number> = {}): Promise<StudentImportResult> {
  const formData = new FormData()
  formData.append('file', file)
  if (Object.keys(classMappings).length) formData.append('classMappings', JSON.stringify(classMappings))
  return http.post<StudentImportResult>('/student/import', { formData, timeoutMs: 120_000 })
}

export function downloadStudentTemplate(): Promise<Blob> {
  return downloadFile('/student/import-template')
}

export interface ProfileChange extends Partial<StudentVO> {
  id: number
  studentId: number
  studentNo: string
  studentName: string
  status: number
  statusText: string
  reviewRemark: string | null
  submitTime: string
  reviewTime: string | null
}

export function fetchProfileEditConfig(): Promise<{ enabled: boolean }> {
  return http.get<{ enabled: boolean }>('/student/profile/edit-config')
}

export function setProfileEditConfig(enabled: boolean): Promise<null> {
  return http.put<null>(`/student/profile/edit-config/${enabled}`, { data: {} })
}

export function fetchMyProfileChange(): Promise<ProfileChange | null> {
  return http.get<ProfileChange | null>('/student/profile/change/my', { silent: true })
}

export function submitProfileChange(data: Record<string, unknown>): Promise<number> {
  return http.post<number>('/student/profile/change', { data })
}

export function fetchPendingProfileChanges(): Promise<ProfileChange[]> {
  return http.get<ProfileChange[]>('/student/profile/change/pending')
}

export function reviewProfileChange(id: number, decision: 1 | 2, remark?: string): Promise<null> {
  return http.post<null>(`/student/profile/change/${id}/review`, { data: { decision, remark } })
}
