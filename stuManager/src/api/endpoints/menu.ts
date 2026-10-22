/**
 * 菜单与角色授权接口（SysMenuController，基础路径 /system/menu）。
 *
 * 【为什么侧边栏不用它】`/system/menu/tree` 要求 `system:role:assign`，
 * 业务角色（辅导员/学生等）没有该权限（实测 403），所以侧边栏由 router/nav.ts 静态表生成；
 * 本接口只服务于"角色授权"这一张管理页。
 */
import { http } from '../http'

/** 菜单节点（SysMenuVO）。menuType：D 目录 / C 菜单 / F 按钮；根节点 parentId=0。 */
export interface MenuNode {
  id: number
  parentId: number
  menuName: string
  menuType: string
  path: string | null
  perms: string | null
  sort: number | null
  createTime: string | null
  children?: MenuNode[] | null
}

/** 查询菜单树：GET /system/menu/tree（需 system:role:assign）。 */
export function fetchMenuTree(): Promise<MenuNode[]> {
  return http.get<MenuNode[]>('/system/menu/tree')
}

/** 查询角色已分配的菜单 ID：GET /system/menu/role-menu/{roleId}（授权页勾选回显）。 */
export function fetchRoleMenuIds(roleId: number): Promise<number[]> {
  return http.get<number[]>(`/system/menu/role-menu/${roleId}`)
}

/** 覆盖式分配角色菜单：PUT /system/menu/role-menu/{roleId}（空数组 400，防误清空）。 */
export function saveRoleMenuIds(roleId: number, menuIds: number[]): Promise<null> {
  return http.put<null>(`/system/menu/role-menu/${roleId}`, { data: menuIds })
}
