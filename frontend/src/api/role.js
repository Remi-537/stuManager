import http from './http'

/** 角色列表 */
export const listRoles = () => http.get('/system/role/list')

/** 角色详情 */
export const getRole = (id) => http.get(`/system/role/${id}`)

/** 新增角色：返回新角色 ID */
export const createRole = (data) => http.post('/system/role', data)

/** 修改角色 */
export const updateRole = (id, data) => http.put(`/system/role/${id}`, data)

/** 删除角色（软删除：权限立即失效） */
export const deleteRole = (id) => http.delete(`/system/role/${id}`)

/** 彻底删除角色（物理删除，无需先软删；不可恢复） */
export const hardDeleteRole = (id) => http.delete(`/system/role/${id}/hard`)
