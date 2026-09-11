import http from './http'

/**
 * 违纪处分 API。
 * 完整 URL = {context-path}/disc/...（dev=/api-dev，prod=/api）；数据范围由后端按角色过滤。
 */

/** 违纪事件分页 */
export const pageDiscCases = (params) => http.get('/disc/case/page', { params })

/** 违纪事件详情聚合（事件+最新决定+申诉/解除记录；disc:case:list，越权/不存在均 404） */
export const getDiscCaseDetail = (id) => http.get(`/disc/case/${id}/detail`)

/** 登记违纪事件 */
export const createDiscCase = (data) => http.post('/disc/case', data)

/** 作出处分决定 */
export const createDiscDecision = (caseId, data) => http.post(`/disc/decision/${caseId}`, data)

/** 处分告知生效 */
export const effectDecision = (id) => http.put(`/disc/decision/${id}/effect`)

/** 申诉列表分页 */
export const pageAppeals = (params) => http.get('/disc/appeal/page', { params })

/** 处理申诉（1维持原决定 0撤销处分） */
export const handleAppeal = (id, data) => http.put(`/disc/appeal/${id}/handle`, data)

/** 解除申请列表分页 */
export const pageRemoves = (params) => http.get('/disc/remove/page', { params })

/** 审批解除申请（1批准 0驳回） */
export const approveRemove = (id, data) => http.put(`/disc/remove/${id}/approve`, data)

/** 学生下拉数据源（建档对话框选学生用） */
export const pageStudents = (params) => http.get('/student/page', { params })

// ===== 学生端 =====

/** 学生提交申诉（disc:appeal:add） */
export const submitAppeal = (data) => http.post('/disc/appeal', data)

/** 学生申请解除处分（disc:remove:add） */
export const submitRemoveApply = (data) => http.post('/disc/remove', data)
