/**
 * 角色接口（系统管理）。
 *
 * 角色编码 `role_code` 是权限聚合的关键字段（如 counselor/dean/secretary），
 * 请假流程配置等页面需要把编码翻译成中文名称 —— **文案出库，不在前端硬编码**。
 */
import { http } from '../http'

/** 角色（SysRoleVO）。 */
export interface RoleVO {
  id: number
  roleCode: string
  roleName: string
  sort: number | null
  status: number | null
  remark: string | null
  createTime: string | null
}

/** 角色新增 / 修改入参（SysRoleCreate）。修改时 roleCode 仅作占位，不生效。 */
export interface RoleSave {
  roleCode: string
  roleName: string
  sort?: number | null
  status?: number | null
  remark?: string | null
  /** 附带授权：携带时后端要求额外具备 system:role:assign */
  menuIds?: number[] | null
}

/** 角色列表：GET /system/role/list（需 system:role:list）。按 sort 升序，不含已软删。 */
export function fetchRoles(): Promise<RoleVO[]> {
  return http.get<RoleVO[]>('/system/role/list', { silent: true })
}

/** 按 ID 查询角色：GET /system/role/{id}。 */
export function fetchRoleDetail(id: number): Promise<RoleVO> {
  return http.get<RoleVO>(`/system/role/${id}`)
}

/** 新增角色：POST /system/role（需 system:role:add；带 menuIds 时另需 system:role:assign）。 */
export function createRole(dto: RoleSave): Promise<number> {
  return http.post<number>('/system/role', { data: dto })
}

/** 修改角色：PUT /system/role/{id}（需 system:role:update）。 */
export function updateRole(id: number, dto: RoleSave): Promise<null> {
  return http.put<null>(`/system/role/${id}`, { data: dto })
}

/** 逻辑删除角色：DELETE /system/role/{id}。删除后该角色的权限立即失效。 */
export function removeRole(id: number): Promise<null> {
  return http.del<null>(`/system/role/${id}`)
}

/** 彻底删除角色：DELETE /system/role/{id}/hard（同时清理用户-角色、角色-菜单关联）。 */
export function removeRoleHard(id: number): Promise<null> {
  return http.del<null>(`/system/role/${id}/hard`)
}
