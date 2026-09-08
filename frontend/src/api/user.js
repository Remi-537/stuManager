import http from './http'

/** 分页查询用户（支持 keyword/userType/status/deleted/pageNum/pageSize） */
export const pageUsers = (params) => http.get('/system/user/list', { params })

/** 用户详情 */
export const getUser = (id) => http.get(`/system/user/${id}`)

/** 用户下拉选项（登录即可；业务页选教师账号用，userType 1教师/2学生） */
export const userOptions = (userType = 1) => http.get('/system/user/options', { params: { userType } })

/** 管理员编辑用户 */
export const updateUser = (id, data) => http.put(`/system/user/${id}`, data)

/** 管理员新增用户（可指定身份/学院/初始角色） */
export const createUser = (data) => http.post('/system/user', data)

/** 覆盖式分配角色 */
export const assignRoles = (id, roleIds) => http.post(`/system/user/${id}/roles`, roleIds)

/** 软删除（回收站） */
export const deleteUser = (id) => http.delete(`/system/user/${id}`)

/** 彻底删除（仅限已软删用户） */
export const hardDeleteUser = (id) => http.delete(`/system/user/${id}/hard`)

/** 批量软删除 */
export const batchDeleteUsers = (ids) => http.delete('/system/user/batch', { data: ids })

/** 批量彻底删除（仅限已软删用户） */
export const batchHardDeleteUsers = (ids) => http.delete('/system/user/batch-hard', { data: ids })
