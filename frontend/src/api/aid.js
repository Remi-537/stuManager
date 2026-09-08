import http from './http'

/**
 * 资助工作 API。
 * 完整 URL = {context-path}/aid/...（dev=/api-dev，prod=/api）；数据范围由后端按角色过滤
 * （dean/书记本院 / 辅导员本班 / 学生本人）。
 */

/** 资助项目分页 */
export const pageFundItems = (params) => http.get('/aid/fund/page', { params })

/** 创建资助项目（初始=草稿） */
export const createFundItem = (data) => http.post('/aid/fund', data)

/** 编辑资助项目（仅草稿可改） */
export const updateFundItem = (id, data) => http.put(`/aid/fund/${id}`, data)

/** 删除资助项目（有人申请过禁止删） */
export const deleteFundItem = (id) => http.delete(`/aid/fund/${id}`)

/** 发布项目（草稿 → 报名中） */
export const publishFundItem = (id) => http.put(`/aid/fund/${id}/publish`)

/** 开始评审（报名中 → 评审中，须已过截止日） */
export const startReviewFundItem = (id) => http.put(`/aid/fund/${id}/start-review`)

/** 结束项目（评审中 → 已结束） */
export const finishFundItem = (id) => http.put(`/aid/fund/${id}/finish`)

/** 申请困难认定（学生） */
export const applyDifficulty = (data) => http.post('/aid/difficulty', data)

/** 困难认定分页（数据权限过滤） */
export const pageDifficulties = (params) => http.get('/aid/difficulty/page', { params })

/** 申请资助（学生；金额/等级由后端快照） */
export const applyAid = (data) => http.post('/aid/apply', data)

/** 资助申请分页（数据权限过滤） */
export const pageAidApplications = (params) => http.get('/aid/apply/page', { params })

/**
 * 评审（困难认定/资助申请共用）。
 * data：bizType(difficulty|aid)、bizId、reviewLevel(1|2|3)、result(1|0)、level(认定等级，仅 difficulty)、opinion
 */
export const reviewAid = (data) => http.post('/aid/review', data)
