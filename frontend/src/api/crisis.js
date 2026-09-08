import http from './http'

/**
 * 危机处理 API（第 26 课后端契约）。
 * 完整 URL = {context-path}/crisis/...（dev=/api-dev）；数据范围由后端按角色过滤。
 */

// ===== 事件 =====

/** 事件分页（数据范围：dean/书记本院、辅导员本班） */
export const pageIncidents = (params) => http.get('/crisis/incident/page', { params })

/** 事件详情（含处置时间线 + 总结复盘） */
export const incidentDetail = (id) => http.get(`/crisis/incident/${id}`)

/** 处置时间线 */
export const actionTimeline = (id) => http.get(`/crisis/incident/${id}/actions`)

/** 上报事件（★上报即存；重大事件自动通知书记/管理员） */
export const reportIncident = (data) => http.post('/crisis/incident', data)

/** 添加处置记录（首次添加自动转"处置中"） */
export const addAction = (data) => http.post('/crisis/action', data)

/** 标记已处置（处置中→已处置，写处置结论） */
export const finishIncident = (id, data) => http.put(`/crisis/incident/${id}/finish`, data)

/** 提交总结复盘（已处置→已复盘；重复提交=覆盖） */
export const submitSummary = (data) => http.post('/crisis/summary', data)

// ===== 统计 =====

/** 分级分类统计（总数 + 类型/等级/学院） */
export const stats = (params) => http.get('/crisis/stats', { params })

/** 学生下拉（上报涉及学生用） */
export const pageStudents = (params) => http.get('/student/page', { params })
