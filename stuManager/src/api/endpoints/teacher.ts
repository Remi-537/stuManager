/** 教师管理接口。 */
import { downloadFile, http } from '../http'
import type { InitialCredential, PageQuery, PageResult } from '../types'

export interface TeacherVO {
  id: number
  username: string
  userNo: string
  avatarUrl: string | null
  realName: string
  roleCodes: string
  roleText: string
  collegeId: number | null
  collegeName: string | null
  classNames: string | null
  phone: string | null
  email: string | null
  gender: number | null
  birthDate: string | null
  idCard: string | null
  department: string | null
  jobTitle: string | null
  hireDate: string | null
  education: string | null
  specialty: string | null
  officeLocation: string | null
  address: string | null
  emergencyContact: string | null
  emergencyPhone: string | null
  status: number
  statusText: string
  createTime: string | null
}

export interface TeacherQuery extends PageQuery {
  keyword?: string
  roleCode?: string
  filterCollegeId?: number
  status?: number
}

export interface TeacherForm {
  userNo?: string
  username?: string
  realName?: string
  roleCode?: string
  collegeId?: number | null
  phone?: string
  email?: string
  status?: number
  gender?: number
  birthDate?: string | null
  idCard?: string
  department?: string
  jobTitle?: string
  hireDate?: string | null
  education?: string
  specialty?: string
  officeLocation?: string
  address?: string
  emergencyContact?: string
  emergencyPhone?: string
}

export interface TeacherImportResult {
  /** 正式导入逐行提交；少数历史响应可能缺少这些状态字段。 */
  mode?: 'IMPORT' | 'CHECK' | 'PRECHECK'
  committed?: boolean
  partialSuccess?: boolean
  total: number
  success: number
  fail: number
  errors: Array<{ rowNum: number; userNo: string | null; reason: string }>
  /** 成功建号的初始密码（统一 123456；校验（dry-run）时为空数组） */
  initialCredentials?: Array<{ userNo: string; realName: string | null; initialPassword: string }>
}

export interface CollegeOption {
  id: number
  collegeCode: string
  collegeName: string
  status: number
}

export function fetchTeachers(query: TeacherQuery): Promise<PageResult<TeacherVO>> {
  return http.get<PageResult<TeacherVO>>('/system/teacher/page', { params: { ...query } })
}

export function fetchTeacher(id: number): Promise<TeacherVO> {
  return http.get<TeacherVO>(`/system/teacher/${id}`)
}

export function createTeacher(data: TeacherForm): Promise<InitialCredential> {
  return http.post<InitialCredential>('/system/teacher', { data })
}

export function updateTeacher(id: number, data: TeacherForm): Promise<null> {
  return http.put<null>(`/system/teacher/${id}`, { data })
}

export function deleteTeacher(id: number): Promise<null> {
  return http.del<null>(`/system/teacher/${id}`)
}

export function importTeachers(file: File): Promise<TeacherImportResult> {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<TeacherImportResult>('/system/teacher/import', { formData })
}

export function downloadTeacherTemplate(): Promise<Blob> {
  return downloadFile('/system/teacher/import-template')
}

export function exportTeachers(query: TeacherQuery): Promise<Blob> {
  return downloadFile('/system/teacher/export', { ...query })
}

export function fetchCollegeOptions(): Promise<CollegeOption[]> {
  return http.get<CollegeOption[]>('/edu/college/options', { silent: true })
}
