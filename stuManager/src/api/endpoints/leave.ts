/**
 * 请假管理接口（第 11~12 课后端，M4 前端对接）。
 *
 * 【与后端契约逐条对齐（源码 LeaveApplyController / LeaveApplyServiceImpl）】
 *   - 后端 6 个端点：apply / my/page / apply/{id}/withdraw / approve/{id} / approve/page / apply/{id}/approves；
 *   - 数据范围由后端按登录态推导，**前端不传也不该传** studentId / collegeId / classIds（传了会被 Service 覆盖）；
 *   - 学生只能操作本人的申请：非本人与"不存在"同返 404（防探测）；
 *   - 审批是"状态机 + 角色闸 + 数据范围"三重校验，前端按钮显隐只是体验层；
 *   - statusText / leaveTypeText / resultText 全部由后端翻译，前端不建映射表。
 *
 * 【第 29 课整改】销假已下线：已批准即为终态（LeaveStatus.APPROVED 无后继状态）。
 */
import { http } from '../http'
import type { PageResult } from '../types'

/**
 * 请假状态码（与后端 LeaveStatus 一一对应）。
 *
 * 只用于**展示样式与按钮显隐**（哪种色调、能否撤回/审批），不用于文案：
 * 文案一律用后端返回的 statusText。
 */
export const LEAVE_STATUS = {
  DRAFT: 0,
  /** 审批中（第 57 课起不再区分级别；走到第几级看 currentLevel） */
  PENDING: 1,
  APPROVED: 3,
  REJECTED: 4,
  CANCELED: 7,
} as const

/** 请假申请（LeaveApplyVO）。 */
export interface LeaveApplyVO {
  id: number
  studentId: number
  /** 学生姓名（仅审批列表联表带出，我的请假列表为 null） */
  studentName: string | null
  /** 班级名称（仅审批列表联表带出） */
  className: string | null
  /** 请假类型编码（字典 leave_type） */
  leaveType: string
  /** 请假类型文案（后端按字典翻译） */
  leaveTypeText: string | null
  startTime: string
  endTime: string
  /** 请假天数（0.5 天步进，后端计算） */
  days: number
  reason: string
  status: number
  statusText: string
  /** 当前审批级别（1..N；终态时表示最后停留的级别） */
  currentLevel: number | null
  /** 当前级别文案（如 第1级 · 辅导员） */
  currentLevelText: string | null
  /** 当前登录人此刻能否审批这一单（后端算好，前端只做按钮显隐） */
  canApprove?: boolean | null
  createTime: string | null
}

/**
 * 审批层级配置（LeaveFlowLevelVO，第 57 课：层级数不限）。
 *
 * 语义：levelNo 越小越先审批；maxDays = 本级负责的天数上限，超过则进入下一级；
 * 最后一级 maxDays 为 null（不设上限）。roleText / levelText 由后端翻译。
 */
export interface LeaveFlowLevelVO {
  levelNo: number
  roleCodes: string[]
  roleText: string
  levelText: string
  maxDays: number | null
  remark: string | null
}

/** 审批留痕（LeaveApproveVO）。 */
export interface LeaveApproveVO {
  id: number
  applyId: number
  /** 审批级别码：1 辅导员 / 2 书记 */
  approveLevel: number | null
  approveLevelText: string | null
  approverId: number | null
  /** 审批人姓名（联表带出，审批人被物理删除时为 null） */
  approverName: string | null
  /** 结论码：1 同意 / 0 驳回 */
  result: number | null
  resultText: string | null
  opinion: string | null
  approveTime: string | null
}

/**
 * 有权限审批人（LeaveApproverVO）。
 *
 * 【语义】回答"这一单**谁有权限批**"，不是"谁已经批过"（后者看审批留痕）。
 * 名单 = 管理员在「系统管理 → 请假流程配置」里配置的审批角色对应人员（按数据范围取人）
 *      + 角色闸恒放行的兜底角色（院长 / 管理员）。
 * roleText / levelText 由后端按 sys_role.role_name 翻译，前端不自建映射。
 */
export interface LeaveApproverVO {
  /** 审批级别（1..N，与配置的 levelNo 对应） */
  level: number
  /** 级别文案（如 辅导员审批 / 院长审批，由配置的角色名拼出） */
  levelText: string
  /** 角色编码（如 counselor） */
  roleCode: string
  /** 角色名称（如 辅导员） */
  roleText: string
  userId: number
  realName: string | null
  /** 权限来源（如 本班辅导员 / 本院院长（兜底）） */
  sourceText: string
  /** 0 配置角色的责任人；1 角色闸兜底 */
  fallback: number
}

/** 提交申请入参（LeaveApplyCreate）：时间按 ISO-8601 传，如 2026-09-01T08:00。 */
export interface LeaveApplyForm {
  leaveType: string
  startTime: string
  endTime: string
  reason: string
}

/** 审批入参（LeaveApproveCreate）。 */
export interface LeaveApproveForm {
  /** 1 同意 / 0 驳回 */
  result: 1 | 0
  opinion?: string
}

/** 审批列表查询条件（LeaveApplyQuery 的前端可见部分）。 */
export interface LeaveApproveQuery {
  keyword?: string
  /** 状态（1 审批中 / 3 已批准 / 4 已驳回 / 7 已撤销）；不传 = 全部 */
  status?: number
  /** 审批级别（1..N）；不传 = 不限 */
  level?: number
  /** 只看"该我批的"（状态=审批中 且 本级角色包含我的角色）；不传 = 不限 */
  mine?: boolean
  /** 学院筛选（与数据范围字段区分：这里叫 filterCollegeId） */
  filterCollegeId?: number
  /** 班级筛选 */
  filterClassId?: number
  pageNum?: number
  pageSize?: number
}

/** 提交请假申请：POST /leave/apply → data = 新申请 ID。 */
export function applyLeave(data: LeaveApplyForm): Promise<number> {
  return http.post<number>('/leave/apply', { data })
}

/** 我的请假分页：GET /leave/my/page（数据范围恒为本人，由后端推导）。 */
export function fetchMyLeaves(
  params: { pageNum?: number; pageSize?: number },
  options?: { signal?: AbortSignal },
): Promise<PageResult<LeaveApplyVO>> {
  return http.get<PageResult<LeaveApplyVO>>('/leave/my/page', {
    params,
    signal: options?.signal,
  })
}

/** 撤回本人尚未审批完成的申请：PUT /leave/apply/{id}/withdraw（仅待辅导员/待书记可撤回）。 */
export function withdrawLeave(id: number): Promise<null> {
  return http.put<null>(`/leave/apply/${id}/withdraw`, { data: {} })
}

/** 审批：POST /leave/approve/{id}（一级辅导员、二级书记；dean/admin 兜底放行）。 */
export function approveLeave(id: number, data: LeaveApproveForm): Promise<null> {
  return http.post<null>(`/leave/approve/${id}`, { data })
}

/** 审批列表分页：GET /leave/approve/page（数据范围：dean/书记本院、辅导员本班、admin 全量）。 */
export function fetchLeaveApproves(
  query: LeaveApproveQuery,
  options?: { signal?: AbortSignal },
): Promise<PageResult<LeaveApplyVO>> {
  return http.get<PageResult<LeaveApplyVO>>('/leave/approve/page', {
    params: query as Record<string, unknown>,
    signal: options?.signal,
  })
}

/** 审批留痕：GET /leave/apply/{id}/approves（需 leave:approve；学生不可见）。 */
export function fetchLeaveApproveRecords(
  applyId: number,
  options?: { signal?: AbortSignal },
): Promise<LeaveApproveVO[]> {
  return http.get<LeaveApproveVO[]>(`/leave/apply/${applyId}/approves`, { signal: options?.signal })
}

/**
 * 有权限审批人：GET /leave/apply/{id}/approvers（仅需登录，可见性由后端复核）。
 *
 * 学生本人与范围内审批人都能看——流程图要显示"该谁批"。
 * silent：失败时不弹全局提示，流程图静默降级（不显示名单），不打断主流程。
 */
export function fetchLeaveApprovers(
  applyId: number,
  options?: { signal?: AbortSignal },
): Promise<LeaveApproverVO[]> {
  return http.get<LeaveApproverVO[]>(`/leave/apply/${applyId}/approvers`, {
    signal: options?.signal,
    silent: true,
  })
}

/**
 * 审批层级配置：GET /leave/flow/levels（登录即可读）。
 *
 * 用途：审批页按级别出页签、流程图按配置渲染 N 个审批节点。
 * silent：读不到配置不弹全局错误，页面按"无配置"降级（流程图只画状态，不画级别节点）。
 */
export function fetchFlowLevels(options?: { signal?: AbortSignal }): Promise<LeaveFlowLevelVO[]> {
  return http.get<LeaveFlowLevelVO[]>('/leave/flow/levels', { signal: options?.signal, silent: true })
}

/** 覆盖式保存层级配置：PUT /leave/flow/levels（需 system:config:update，管理员专属）。 */
export function saveFlowLevels(
  levels: Array<{ roleCodes: string[]; maxDays: number | null; remark?: string }>,
): Promise<null> {
  return http.put<null>('/leave/flow/levels', { data: { levels } })
}

/** 内联错误文案：后端 msg 优先（如"请假结束时间必须晚于开始时间"），否则给兜底。 */
export function leaveErrorMessage(error: unknown, fallback: string): string {
  return error instanceof Error && error.message ? error.message : fallback
}
