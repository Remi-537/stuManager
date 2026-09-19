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

export function updateStudent(id: number, data: Record<string, unknown>): Promise<null> {
  return http.put<null>(`/student/${id}`, { data })
}

export function deleteStudent(id: number): Promise<null> {
  return http.del<null>(`/student/${id}`)
}

export function downloadStudentExport(query: StudentQuery): Promise<Blob> {
  return downloadFile('/student/export', { ...query })
}
