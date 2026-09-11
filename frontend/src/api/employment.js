import http from './http'

/**
 * 就业升学 API（第 40 课后端契约）。
 */

/** 学生填报 */
export const fillEmployment = (data) => http.post('/employment/fill', data)

/** 我的就业信息分页（学生本人） */
export const myEmploymentPage = (params) => http.get('/employment/my/page', { params })

/** 管理列表分页（辅导员本班、书记/院长本院） */
export const employmentPage = (params) => http.get('/employment/page', { params })

/** 确认/驳回（辅导员） */
export const confirmEmployment = (id, data) => http.put(`/employment/${id}/confirm`, data)

/** 统计（按去向类型汇总已确认记录） */
export const employmentStats = (params) => http.get('/employment/stats', { params })