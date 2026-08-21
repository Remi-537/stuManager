import http from './http'

/** 角色列表 */
export const listRoles = () => http.get('/system/role/list')

/** 角色详情 */
export const getRole = (id) => http.get(`/system/role/${id}`)

/** 新增角色：返回新角色 ID */
export const createRole = (data) => http.post('/system/role', data)

/** 修改角色 */
export const updateRole = (id, data) => http.put(`/system/role/${id}`, data)

/** 删除角色 */
export const deleteRole = (id) => http.delete(`/system/role/${id}`)
