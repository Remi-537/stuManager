/** 公寓管理接口。 */
import { downloadFile, http } from '../http'

export interface ApartmentResident {
  studentId: number
  studentNo: string
  studentName: string
  gender: number
  collegeName: string | null
  className: string | null
}

export interface ApartmentBed {
  id: number
  roomId: number
  bedNo: string
  status: number
  resident: ApartmentResident | null
}

export interface ApartmentRoom {
  id: number
  buildingId: number
  roomNo: string
  floorNo: number
  capacity: number
  roomType: string
  status: number
  statusText: string
  remark: string | null
  occupiedCount: number
  beds: ApartmentBed[]
}

export interface ApartmentFloor {
  floorNo: number
  roomCount: number
  bedCount: number
  occupiedCount: number
  rooms: ApartmentRoom[]
}

export interface ApartmentBuilding {
  id: number
  buildingCode: string
  buildingName: string
  genderLimit: number
  genderLimitText: string
  floorCount: number
  managerName: string | null
  managerPhone: string | null
  status: number
  statusText: string
  sort: number
  roomCount: number
  bedCount: number
  occupiedCount: number
}

export interface ApartmentOverview {
  buildings: ApartmentBuilding[]
  selectedBuilding: ApartmentBuilding | null
  floors: ApartmentFloor[]
  totalBuildingCount: number
  totalRoomCount: number
  totalBedCount: number
  totalOccupiedCount: number
}

export interface ApartmentStudentOption {
  id: number
  studentNo: string
  name: string
  gender: number
  collegeName: string | null
  className: string | null
}

export interface ApartmentStudentDetail {
  id: number
  studentNo: string
  name: string
  gender: number
  genderText: string
  birthDate: string | null
  phone: string | null
  nativePlace: string | null
  enrollYear: string | null
  status: number
  statusText: string
  collegeName: string | null
  majorName: string | null
  className: string | null
  bedId: number | null
  buildingId: number | null
  buildingName: string | null
  roomNo: string | null
  bedNo: string | null
}

export interface ApartmentBedOption {
  bedId: number
  buildingId: number
  buildingName: string
  genderLimit: number
  roomNo: string
  floorNo: number
  bedNo: string
  occupiedStudentId: number | null
  occupiedStudentNo: string | null
  occupiedStudentName: string | null
  occupiedStudentGender: number | null
}

export interface ApartmentImportResult {
  /** 正式导入逐行提交；少数历史响应可能缺少这些状态字段。 */
  mode?: 'IMPORT' | 'CHECK' | 'PRECHECK'
  committed?: boolean
  partialSuccess?: boolean
  total: number
  success: number
  fail: number
  errors: Array<{ rowNum: number; studentNo: string | null; reason: string }>
}

export interface ApartmentBuildingForm {
  buildingCode: string
  buildingName: string
  genderLimit: number
  floorCount: number
  managerName?: string
  managerPhone?: string
  status: number
  sort: number
}

export interface ApartmentRoomForm {
  buildingId: number
  roomNo: string
  floorNo: number
  capacity: number
  roomType: string
  status: number
  remark?: string
}

export function fetchApartmentOverview(params: {
  buildingId?: number
  keyword?: string
  floorNo?: number
  occupancy?: 'all' | 'vacant' | 'partial' | 'full'
}, options?: { signal?: AbortSignal }): Promise<ApartmentOverview> {
  return http.get<ApartmentOverview>('/apartment/overview', { params, signal: options?.signal, silent: true })
}

export function fetchApartmentStudentOptions(keyword?: string): Promise<ApartmentStudentOption[]> {
  return http.get<ApartmentStudentOption[]>('/apartment/student-options', { params: { keyword } })
}

export function createApartmentBuilding(data: ApartmentBuildingForm): Promise<number> {
  return http.post<number>('/apartment/building', { data })
}

export function updateApartmentBuilding(id: number, data: ApartmentBuildingForm): Promise<null> {
  return http.put<null>(`/apartment/building/${id}`, { data })
}

export function deleteApartmentBuilding(id: number): Promise<null> {
  return http.del<null>(`/apartment/building/${id}`)
}

export function createApartmentRoom(data: ApartmentRoomForm): Promise<number> {
  return http.post<number>('/apartment/room', { data })
}

export function updateApartmentRoom(id: number, data: ApartmentRoomForm): Promise<null> {
  return http.put<null>(`/apartment/room/${id}`, { data })
}

export function deleteApartmentRoom(id: number): Promise<null> {
  return http.del<null>(`/apartment/room/${id}`)
}

export function assignApartmentBed(bedId: number, studentId: number): Promise<null> {
  return http.post<null>(`/apartment/bed/${bedId}/assign`, { data: { studentId } })
}

export function unassignApartmentBed(bedId: number): Promise<null> {
  return http.del<null>(`/apartment/bed/${bedId}/assign`)
}

export function fetchApartmentStudentDetail(studentId: number): Promise<ApartmentStudentDetail> {
  return http.get<ApartmentStudentDetail>(`/apartment/student/${studentId}`)
}

export function fetchApartmentBedOptions(studentId: number, keyword?: string): Promise<ApartmentBedOption[]> {
  return http.get<ApartmentBedOption[]>(`/apartment/student/${studentId}/bed-options`, {
    params: { keyword },
  })
}

export function relocateApartmentStudent(studentId: number, targetBedId: number): Promise<null> {
  return http.post<null>(`/apartment/student/${studentId}/relocate`, { data: { targetBedId } })
}

export function importApartmentAssignments(file: File): Promise<ApartmentImportResult> {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<ApartmentImportResult>('/apartment/import', { formData, timeoutMs: 60_000 })
}

export function downloadApartmentTemplate(): Promise<Blob> {
  return downloadFile('/apartment/import-template')
}

export function exportApartmentAssignments(buildingId?: number): Promise<Blob> {
  return downloadFile('/apartment/export', { buildingId })
}
