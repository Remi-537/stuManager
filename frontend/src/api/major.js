import http from './http'

/** 分页查询专业（支持 keyword/collegeId/pageNum/pageSize） */
export const pageMajors = (params) => http.get('/edu/major/page', { params })

/** 专业详情（含学院名） */
export const getMajor = (id) => http.get(`/edu/major/${id}`)

/** 新增专业 */
export const createMajor = (data) => http.post('/edu/major', data)

/** 修改专业（majorCode 不可改） */
export const updateMajor = (id, data) => http.put(`/edu/major/${id}`, data)

/** 软删除（回收站） */
export const deleteMajor = (id) => http.delete(`/edu/major/${id}`)

/** 彻底删除（物理删除，无需先软删；不可恢复） */
export const hardDeleteMajor = (id) => http.delete(`/edu/major/${id}/hard`)
