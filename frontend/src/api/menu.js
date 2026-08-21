import http from './http'

/** 菜单树（目录/菜单/按钮三级） */
export const getMenuTree = () => http.get('/system/menu/tree')

/** 某角色已分配的菜单 ID 集合（回显勾选） */
export const getRoleMenuIds = (roleId) => http.get(`/system/menu/role-menu/${roleId}`)

/** 覆盖式分配角色菜单权限 */
export const assignRoleMenus = (roleId, menuIds) => http.put(`/system/menu/role-menu/${roleId}`, menuIds)
