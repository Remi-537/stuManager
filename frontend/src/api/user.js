import http from './http'

/** 分页查询用户（支持 keyword/userType/status/deleted/pageNum/pageSize） */
export const pageUsers = (params) => http.get('/demo/user/list', { params })

/** 用户详情 */
export const getUser = (id) => http.get(`/demo/user/${id}`)

/** 管理员编辑用户 */
export const updateUser = (id, data) => http.put(`/demo/user/${id}`, data)

/** 覆盖式分配角色 */
export const assignRoles = (id, roleIds) => http.post(`/demo/user/${id}/roles`, roleIds)

/** 软删除（回收站） */
export const deleteUser = (id) => http.delete(`/demo/user/${id}`)

/** 彻底删除（仅限已软删用户） */
export const hardDeleteUser = (id) => http.delete(`/demo/user/${id}/hard`)

/** 批量软删除 */
export const batchDeleteUsers = (ids) => http.delete('/demo/user/batch', { data: ids })

/** 批量彻底删除（仅限已软删用户） */
export const batchHardDeleteUsers = (ids) => http.delete('/demo/user/batch-hard', { data: ids })
