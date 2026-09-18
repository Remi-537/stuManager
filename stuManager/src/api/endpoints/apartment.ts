/** 公寓管理接口。 */
import { http } from '../http'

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
