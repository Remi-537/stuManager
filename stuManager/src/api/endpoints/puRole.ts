/** 活动 PU 档位（全局模板）管理接口，仅 admin（activity:pu:role）。 */
import { http } from '../http'
import type { PuRoleVO } from './activity'

export interface PuRoleForm {
  roleCode: string
  roleName: string
  defaultPu: number
  sort?: number | null
  /** 0 启用 / 1 停用 */
  status?: number | null
  remark?: string | null
}

export function listPuRoles(keyword?: string, status?: number): Promise<PuRoleVO[]> {
  return http.get<PuRoleVO[]>('/pu-role/list', {
    params: { keyword: keyword || undefined, status },
    silent: true,
  })
}

export function createPuRole(data: PuRoleForm): Promise<number> {
  return http.post<number>('/pu-role', { data })
}

export function updatePuRole(id: number, data: PuRoleForm): Promise<null> {
  return http.put<null>(`/pu-role/${id}`, { data })
}

export function deletePuRole(id: number): Promise<null> {
  return http.del<null>(`/pu-role/${id}`)
}
