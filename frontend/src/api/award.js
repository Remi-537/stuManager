import http from './http'

/**
 * 评奖评优 API（第 25 课后端契约）。
 * 完整 URL = {context-path}/award/...（dev=/api-dev）；数据范围由后端按角色过滤。
 */

// ===== 奖项 =====

/** 奖项分页（第 43 课奖项院级化：admin 全量，其余角色只见本院奖项） */
export const pageItems = (params) => http.get('/award/item/page', { params })

/** 新建/编辑奖项（id 有值=编辑，仅草稿可改） */
export const saveItem = (data) => http.post('/award/item', data)

/** 删除奖项（仅草稿/已取消且无申请） */
export const deleteItem = (id) => http.delete(`/award/item/${id}`)

/** 发布申报（草稿→申报中） */
export const publishItem = (id) => http.put(`/award/item/${id}/publish`)

/** 开始审核（申报中→学院复审中；第 44 课项 9 两级合并单级，替代原 college-review + final-review 两个动作） */
export const startReview = (id) => http.put(`/award/item/${id}/start-review`)

/** 定名单并进入公示（学院复审中→公示中；★名额竞争） */
export const startPublicity = (id) => http.put(`/award/item/${id}/publicity`)

/** 发文结束（公示中→已结束；结果生效 + 回填发文号） */
export const finishItem = (id, docNo) =>
  http.put(`/award/item/${id}/finish`, null, { params: { docNo } })

/** 取消奖项（申报中/学院初审中(历史)/学院复审中→已取消） */
export const cancelItem = (id) => http.put(`/award/item/${id}/cancel`)

// ===== 申请 / 推荐 =====

/** 申请/推荐（★后端做跨模块资格校验） */
export const apply = (data) => http.post('/award/application', data)

/** 申请分页（数据范围：本院/本班/本人） */
export const pageApplications = (params) => http.get('/award/application/page', { params })

// ===== 审核 =====

/** 审核（第 44 课项 9 单级审核：1通过→复审通过(候选池) 2驳回→复审驳回(终态)；reviewLevel 字段保留但服务端已忽略，可不传） */
export const review = (data) => http.post('/award/review', data)

// ===== 结果 =====

/** 结果分页（数据范围：本院/本班/本人且仅已公示） */
export const pageResults = (params) => http.get('/award/result/page', { params })

/** 开始公示（结果 0→1，写公示期） */
export const publicizeResult = (itemId) => http.put(`/award/result/${itemId}/publicize`)

/** 学生下拉（辅导员推荐选人用） */
export const pageStudents = (params) => http.get('/student/page', { params })
