/**
 * 角色接口（系统管理）。
 *
 * 目前只用到「角色列表」：请假流程配置页要把角色编码翻译成角色名称
 * （文案出库——不在前端硬编码"辅导员"这类中文）。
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

/** 角色列表：GET /system/role/list（需 system:role:list）。 */
export function fetchRoles(): Promise<RoleVO[]> {
  return http.get<RoleVO[]>('/system/role/list', { silent: true })
}
