import http from './http'

/**
 * 请假管理 API（学生端：提交申请 + 我的申请分页；审批端：审批列表/审批/销假）。
 * 后端数据权限：身份从登录态推导，前端不传任何"我是谁"的参数。
 */

/** 提交请假申请（leaveType 字典值 / startTime endTime ISO / reason），返回新申请 ID */
export const applyLeave = (data) => http.post('/leave/apply', data)

/** 我的请假申请分页（最新在前） */
export const pageMyLeaves = (params) => http.get('/leave/my/page', { params })

// ===== 第 12 课：审批端 =====

/** 审批列表分页（keyword 学生姓名 / status 状态筛选；数据范围由后端按角色过滤） */
export const pageApproveLeaves = (params) => http.get('/leave/approve/page', { params })

/** 审批（result：1同意 0驳回；opinion 意见） */
export const approveLeave = (id, data) => http.post(`/leave/approve/${id}`, data)

/** 销假（已批准 → 已销假；returnRemark 备注可空） */
export const returnLeave = (id, data) => http.put(`/leave/return/${id}`, data)
