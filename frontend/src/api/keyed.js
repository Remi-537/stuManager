import http from './http'

/**
 * 重点建档 API（第 37 课后端契约）。
 */

/** 分页查询重点建档（数据范围：dean/书记本院、辅导员本班） */
export const pageKeyed = (params) => http.get('/keyed/page', { params })

/** 建档详情（含跟踪记录时间线） */
export const keyedDetail = (id) => http.get(`/keyed/${id}`)

/** 建档（教师为学生建档） */
export const createKeyed = (data) => http.post('/keyed', data)

/** 编辑建档 */
export const updateKeyed = (id, data) => http.put(`/keyed/${id}`, data)

/** 解除建档（在档→已解除） */
export const resolveKeyed = (id, data) => http.put(`/keyed/${id}/resolve`, data)

/** 软删除 */
export const deleteKeyed = (id) => http.delete(`/keyed/${id}`)

/** 添加跟踪记录 */
export const addRecord = (data) => http.post('/keyed/record', data)

/** 学生下拉（建档涉及学生用） */
export const pageStudents = (params) => http.get('/student/page', { params })