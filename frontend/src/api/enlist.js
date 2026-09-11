import http from './http'

/**
 * 征兵入伍 API（第 38 课后端契约）。
 */

/** 学生登记应征 */
export const applyEnlist = (data) => http.post('/enlist', data)

/** 我的应征分页（学生本人） */
export const myEnlistPage = (params) => http.get('/enlist/my/page', { params })

/** 应征记录分页（辅导员本班、书记/院长本院） */
export const enlistPage = (params) => http.get('/enlist/page', { params })

/** 初审（辅导员；0→1） */
export const confirmEnlist = (id, opinion) => http.put(`/enlist/${id}/confirm`, null, { params: { opinion } })

/** 终审（书记/院长；1→2） */
export const auditEnlist = (id, opinion) => http.put(`/enlist/${id}/audit`, null, { params: { opinion } })

/** 驳回（0/1→9） */
export const rejectEnlist = (id, data) => http.put(`/enlist/${id}/reject`, data)

/** 标记已入伍（2→3） */
export const completeEnlist = (id) => http.put(`/enlist/${id}/complete`)