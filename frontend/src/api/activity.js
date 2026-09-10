import http from './http'

/**
 * 活动管理 API（第 32 课后端契约，第 33 课前端接入）。
 * 完整 URL = {context-path}/activity/...（dev=/api-dev，prod=/api）。
 *
 * 两套接口对应两类角色：
 * - 管理端（activity:manage / activity:signup:list）：学生管理员 / admin
 * - 学生端（activity:list / activity:signup）：浏览、报名、取消、我的报名
 */

// ===== 活动管理（学生管理员 / 管理员）=====

/** 创建活动（落库即"草稿"，学生看不到） */
export const createActivity = (data) => http.post('/activity', data)

/** 编辑活动（仅草稿 / 报名中可改） */
export const updateActivity = (id, data) => http.put(`/activity/${id}`, data)

/** 发布活动（草稿 → 报名中） */
export const publishActivity = (id) => http.put(`/activity/${id}/publish`)

/** 取消活动（任意非终态 → 已取消） */
export const cancelActivity = (id) => http.put(`/activity/${id}/cancel`)

/** 删除活动（仅草稿，软删） */
export const deleteActivity = (id) => http.delete(`/activity/${id}`)

/** 报名名单（管理者）：{ keyword, status, pageNum, pageSize } */
export const signupPage = (id, params) => http.get(`/activity/${id}/signups`, { params })

// ===== 活动浏览 / 学生端 =====

/** 活动分页：{ keyword, category, status, pageNum, pageSize } */
export const pageActivities = (params) => http.get('/activity/page', { params })

/** 活动详情（学生视角会带 signedUp / mySignupStatus） */
export const activityDetail = (id) => http.get(`/activity/${id}`)

/** 报名（名额满 / 重复报名 / 已截止由后端拦，返回 400 提示） */
export const signupActivity = (id) => http.post(`/activity/${id}/signup`)

/** 取消报名（活动开始后不允许） */
export const cancelSignup = (id) => http.put(`/activity/${id}/signup/cancel`)

/** 我的报名（只返回本人，数据范围在后端按登录态推导） */
export const mySignups = (params) => http.get('/activity/my-signups', { params })
