import http from './http'

/** 角色列表 */
export const listRoles = () => http.get('/system/role/list')

/** 角色详情 */
export const getRole = (id) => http.get(`/system/role/${id}`)

/**
 * 新增角色：返回新角色 ID。
 * data 可选带 menuIds（菜单 ID 数组）——勾选的父节点要含半选，见 RoleManage 的 collectMenuIds。
 * 不传/空数组 = 本次不动菜单权限。
 */
export const createRole = (data) => http.post('/system/role', data)

/** 修改角色（data 同 createRole：带 menuIds 则覆盖式更新该角色的菜单权限） */
export const updateRole = (id, data) => http.put(`/system/role/${id}`, data)

/** 删除角色（软删除：权限立即失效） */
export const deleteRole = (id) => http.delete(`/system/role/${id}`)

/** 彻底删除角色（物理删除，无需先软删；不可恢复） */
export const hardDeleteRole = (id) => http.delete(`/system/role/${id}/hard`)
