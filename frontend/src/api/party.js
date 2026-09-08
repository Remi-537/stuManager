import http from './http'

/**
 * 党团管理 API。
 * 完整 URL = {context-path}/party/...（dev=/api-dev，prod=/api）；数据范围由后端按角色过滤
 * （dean/书记本院 / 辅导员本班 / 学生本人）。
 */

/** 党团档案分页（含当前阶段） */
export const pagePartyProfiles = (params) => http.get('/party/profile/page', { params })

/** 建党团档案（辅导员/书记/院长；建档同时插入流程第 1 阶段行） */
export const createPartyProfile = (data) => http.post('/party/profile', data)

/** 推进入党流程（书记/院长；完成当前阶段 → 进入下一阶段，第 5 阶段完成联动转正） */
export const advancePartyProfile = (id, data) => http.put(`/party/profile/${id}/advance`, data)

/** 支部下拉选项（已存在支部名称去重；第 29 课建档时选择支部） */
export const branchOptions = () => http.get('/party/branch/options')

/** 编辑档案（身份/支部/入团日期/备注） */
export const updatePartyProfile = (id, data) => http.put(`/party/profile/${id}`, data)

/** 软删除档案 */
export const deletePartyProfile = (id) => http.delete(`/party/profile/${id}`)

/** 彻底删除档案（物理删除，仅院长/管理员） */
export const hardDeletePartyProfile = (id) => http.delete(`/party/profile/${id}/hard`)
