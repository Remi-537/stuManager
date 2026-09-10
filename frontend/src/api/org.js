import http from './http'

/**
 * 社团与学生会 API（第 35 课后端契约）。
 * 完整 URL = {context-path}/org/...（dev=/api-dev，prod=/api）。
 *
 * 三类调用方：
 * - 浏览端（org:list）：组织树、组织详情——所有登录用户都能看本院组织；
 * - 管理端（org:manage / org:member:list / org:member:manage）：组织 CRUD、成员增删改；
 * - 申请端（org:apply / org:my）：学生提交入社/任职申请、看我的组织与我的申请；
 * - 审批端（org:approve / org:member:manage）：院团委（书记/院长）审批成立解散，组织管理身份审批入社任职。
 */

// ===== 组织 =====

/** 组织树（除 admin 外只看本院；平铺数据在后端组装成 children） */
export const unitTree = () => http.get('/org/unit/tree')

/** 组织详情（含学院名/负责人拼接/在册人数；跨院 404） */
export const unitDetail = (id) => http.get(`/org/unit/${id}`)

/** 新建组织（院级管理者；负责人产生走申请审批流程） */
export const createUnit = (data) => http.post('/org/unit', data)

/** 编辑组织（正职/团委副书记/院级管理者；编号与类型不可改） */
export const updateUnit = (id, data) => http.put(`/org/unit/${id}`, data)

/** 删除组织（仅院级管理者；须无子组织、无在册成员） */
export const deleteUnit = (id) => http.delete(`/org/unit/${id}`)

/** 解散组织（仅院级管理者；成员全部置退出） */
export const dissolveUnit = (id) => http.put(`/org/unit/${id}/dissolve`)

// ===== 成员 =====

/** 成员分页：{ keyword, status, pageNum, pageSize } */
export const memberPage = (unitId, params) => http.get(`/org/unit/${unitId}/member/page`, { params })

/** 添加成员：{ studentId, memberRole, joinDate?, remark? } */
export const addMember = (unitId, data) => http.post(`/org/unit/${unitId}/member`, data)

/** 编辑成员（改身份 / 置退出）：{ memberRole?, status?, remark? } */
export const updateMember = (id, data) => http.put(`/org/member/${id}`, data)

/** 删除成员行（纠正误录用；正常退出请用"置退出"） */
export const deleteMember = (id) => http.delete(`/org/member/${id}`)

// ===== 我的组织 =====

/** 我的组织（在册身份 + 组织信息 + 在册人数） */
export const myOrgs = () => http.get('/org/my')

// ===== 组织成立/解散申请 =====

/** 提交成立/解散申请：{ applyType, unitType?, unitName?, parentId?, targetUnitId?, advisor?, reason } */
export const submitOrgApply = (data) => http.post('/org/apply', data)

/** 我的组织申请：{ applyType, status, pageNum, pageSize } */
export const myOrgApplyPage = (params) => http.get('/org/apply/page', { params })

/** 待我审批的组织申请（院团委/院长，本院） */
export const auditOrgApplyPage = (params) => http.get('/org/apply/audit/page', { params })

/** 审批通过（成立→建组织+申请人成正职；解散→组织解散+成员退出） */
export const approveOrgApply = (id) => http.put(`/org/apply/${id}/approve`)

/** 驳回组织申请：{ opinion }（必填） */
export const rejectOrgApply = (id, data) => http.put(`/org/apply/${id}/reject`, data)

// ===== 入社/任职申请 =====

/** 提交入社/任职申请：{ applyType, unitId, targetRole?, reason } */
export const submitMemberApply = (data) => http.post('/org/apply/member', data)

/** 我的入社/任职申请：{ applyType, status, pageNum, pageSize } */
export const myMemberApplyPage = (params) => http.get('/org/apply/member/page', { params })

/** 待我审批的入社/任职申请（组织管理身份按所管组织；院级按本院） */
export const auditMemberApplyPage = (params) => http.get('/org/apply/member/audit/page', { params })

/** 审批成员申请（入社→入册成员；任职→身份变更+补绑角色） */
export const approveMemberApply = (id) => http.put(`/org/apply/member/${id}/approve`)

/** 驳回成员申请：{ opinion }（必填） */
export const rejectMemberApply = (id, data) => http.put(`/org/apply/member/${id}/reject`, data)
