import http from './http'

/**
 * 媒体信息 API（第 39 课后端契约）。
 */

/** 管理列表分页（辅导员本班、书记/院长本院） */
export const pageMedia = (params) => http.get('/media/page', { params })

/** 我的媒体信息分页（学生本人） */
export const myMediaPage = (params) => http.get('/media/my/page', { params })

/** 详情 */
export const mediaDetail = (id) => http.get(`/media/${id}`)

/** 登记（教师为学生登记） */
export const createMedia = (data) => http.post('/media', data)

/** 编辑 */
export const updateMedia = (id, data) => http.put(`/media/${id}`, data)

/** 删除（书记/院长） */
export const deleteMedia = (id) => http.delete(`/media/${id}`)

/** 学生下拉 */
export const pageStudents = (params) => http.get('/student/page', { params })