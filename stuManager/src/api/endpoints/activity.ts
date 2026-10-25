/**
 * 活动管理接口（第 32 / 60 课后端，M11 前端对接）。
 *
 * 【契约要点】
 *   - 活动状态：0草稿 1报名中 2报名结束 3进行中 4已结束 5已取消；
 *   - 活动类别：1文体艺术 2学术创新 3实习创业 4道德修养 5技能培训 6身心发展 7社会工作 8志愿服务 9其它；
 *   - 报名状态：1已报名 2已取消 3已签到 4已签退；
 *   - PU 是"签到只产生待发放、主办方确认后才到账"，所以发放/撤销都是管理动作；
 *   - 所有 xxxText 均由后端翻译，列表展示一律用后端文案。
 *
 * 【数据范围】学院/组织范围由后端按登录态推导，前端不传 filterCollegeId/studentId/offset。
 */
import { http } from '../http'
import type { PageQuery, PageResult } from '../types'

// ---------------------------------------------------------------------------
// 类型
// ---------------------------------------------------------------------------

/** 活动（ActivityVO）。时间字段为 ISO-8601 字符串。 */
export interface ActivityVO {
  id: number
  title: string
  category: number
  categoryText: string
  content: string | null
  location: string | null
  startTime: string
  endTime: string
  signupDeadline: string
  /** 0 = 不限 */
  capacity: number
  signupCount: number
  /** 0草稿 1报名中 2报名结束 3进行中 4已结束 5已取消 */
  status: number
  statusText: string
  /** 所属学年（如 2026-2027；决定本活动 PU 的学年归属） */
  academicYear: string | null
  publisherId: number | null
  publisherName: string | null
  collegeId: number | null
  collegeName: string | null
  remark: string | null
  createTime: string | null
  /** 仅学生视角：本人是否已报名 */
  signedUp: boolean | null
  /** 仅学生视角：1已报名 2已取消 3已签到 4已签退 */
  mySignupStatus: number | null
  /** 主办组织（NULL = 学院/校级活动） */
  orgUnitId: number | null
  /** 兜底 PU 单值（开放档位时以档位为准） */
  puScore: number | string | null
  /** 0否 1是（开启后签退成功才计分） */
  needCheckout: number | null
  checkinAdvanceMinutes: number | null
  checkinDelayMinutes: number | null
  checkoutAdvanceMinutes: number | null
  checkoutDelayMinutes: number | null
}

/** 活动分页查询。 */
export interface ActivityQuery extends PageQuery {
  keyword?: string
  category?: number
  status?: number
  /** 学年筛选（不传 = 全部学年） */
  academicYear?: string
}

/** 新增 / 编辑活动入参（ActivityCreate）。 */
export interface ActivityForm {
  title: string
  category: number
  content?: string | null
  location?: string | null
  /** ISO-8601，如 2026-09-09T01:04:00 */
  startTime: string
  endTime: string
  signupDeadline: string
  /** 0 = 不限 */
  capacity?: number | null
  remark?: string | null
  /** 仅 admin 创建必填；其他角色服务端强制本院 */
  collegeId?: number | null
  /** 所属学年（不传 = 当前学年；格式 2026-2027） */
  academicYear?: string | null
  /** club_leader 必填，且必须是本人负责的组织 */
  orgUnitId?: number | null
  puScore?: number | null
  needCheckout?: number | null
  checkinAdvanceMinutes?: number | null
  checkinDelayMinutes?: number | null
  checkoutAdvanceMinutes?: number | null
  checkoutDelayMinutes?: number | null
}

/** 报名名单行（SignupVO）。 */
export interface SignupVO {
  id: number
  activityId: number
  studentId: number
  studentName: string | null
  studentNo: string | null
  className: string | null
  /** 1已报名 2已取消 3已签到 4已签退 */
  status: number
  statusText: string
  signupTime: string | null
  cancelTime: string | null
  remark: string | null
}

export interface SignupQuery extends PageQuery {
  keyword?: string
  status?: number
}

/** 签到 / 签退二维码。 */
export interface CheckinCodeVO {
  token: string
  expireTime: string
  qrContent: string
  qrImageUrl: string | null
}

/** 扫码预览（学生端用；管理端主要用签到码）。 */
export interface CheckinPreviewVO {
  activityId: number
  title: string
  location: string | null
  startTime: string
  endTime: string
  needCheckout: boolean
  /** 1签到 2签退 */
  purpose: number
  myStatus: number | null
  myStatusText: string
  myRoleName: string | null
  myPuScore: string | null
}

/** 签到 / 签退结果。 */
export interface CheckinResultVO {
  title: string
  roleName: string | null
  puScore: string | null
  statusText: string
  puNote: string | null
}

/** PU 待发放 / 已发放行。 */
export interface PuPendingVO {
  signupId: number
  studentId: number
  studentNo: string | null
  studentName: string | null
  className: string | null
  puRoleId: number | null
  roleName: string | null
  puScore: number | string | null
  /** 3已签到 4已签退 */
  signupStatus: number
  signupStatusText: string
  checkinTime: string | null
  checkinType: number | null
  checkinTypeText: string | null
  checkoutTime: string | null
  checkoutType: number | null
  checkoutTypeText: string | null
  ledgerId: number | null
  /** 0待发放 1已到账 2已撤销 */
  puStatus: number | null
  puStatusText: string | null
  issueTime: string | null
  issueByName: string | null
  eligible: boolean
  reason: string | null
}

/** PU 流水。 */
export interface PuLedgerVO {
  id: number
  sourceType: number
  sourceTypeText: string | null
  sourceId: number | null
  sourceName: string | null
  roleName: string | null
  puScore: number | string | null
  status: number
  statusText: string | null
  occurDate: string | null
  academicYear: string | null
  reverseOf: number | null
  issueTime: string | null
  issueByName: string | null
  remark: string | null
  pendingNote: string | null
}

/** 我的 PU / 指定学生 PU 汇总。 */
export interface PuMyVO {
  academicYear: string | null
  /** "全部学年" 或具体学年 */
  scopeLabel: string
  /** 可切换的学年列表（倒序） */
  availableYears: string[]
  totalPu: number | string | null
  pendingPu: number | string | null
  issuedCount: number
  pendingCount: number
  items: PuLedgerVO[] | null
}

/** PU 档位（PuRoleVO）。 */
export interface PuRoleVO {
  id: number
  roleCode: string
  roleName: string
  defaultPu: number | string | null
  sort: number | null
  /** 0启用 1停用 */
  status: number | null
  statusText: string | null
  remark: string | null
  createTime: string | null
}

/** 某活动开放的档位（含活动覆盖后的生效分值）。 */
export interface ActivityPuRoleVO {
  puRoleId: number
  roleCode: string
  roleName: string
  defaultPu: number | string | null
  puScore: number | string | null
  overridden: boolean
  sort: number | null
}

/** 活动参与身份配置项：不传 puRoleId = 新建本活动专属身份。 */
export interface ActivityPuRoleAssignItem {
  puRoleId?: number | null
  /** 身份名称由发布者自定义（≤30 字，活动内唯一） */
  roleName: string
  puScore?: number | null
}

export interface ActivityPuRoleAssign {
  roles: ActivityPuRoleAssignItem[]
}

// ---------------------------------------------------------------------------
// 活动 CRUD / 状态动作
// ---------------------------------------------------------------------------

export function pageActivities(
  query: ActivityQuery,
  options?: { signal?: AbortSignal },
): Promise<PageResult<ActivityVO>> {
  return http.get<PageResult<ActivityVO>>('/activity/page', {
    params: { ...query },
    signal: options?.signal,
    silent: true,
  })
}

export function getActivity(id: number, options?: { signal?: AbortSignal }): Promise<ActivityVO> {
  return http.get<ActivityVO>(`/activity/${id}`, { signal: options?.signal, silent: true })
}

export function createActivity(data: ActivityForm): Promise<number> {
  return http.post<number>('/activity', { data })
}

export function updateActivity(id: number, data: ActivityForm): Promise<null> {
  return http.put<null>(`/activity/${id}`, { data })
}

/** 草稿 → 报名中。 */
export function publishActivity(id: number): Promise<null> {
  return http.put<null>(`/activity/${id}/publish`, { data: {} })
}

/** 任意非终态 → 已取消（会站内通知已报名学生）。 */
export function cancelActivity(id: number): Promise<null> {
  return http.put<null>(`/activity/${id}/cancel`, { data: {} })
}

/** 仅草稿可删（软删，进回收站）。 */
export function deleteActivity(id: number): Promise<null> {
  return http.del<null>(`/activity/${id}`)
}

// ---------------------------------------------------------------------------
// 报名 / 名单
// ---------------------------------------------------------------------------

/** 报名名单（需 activity:signup:list；只能按路径上的活动查）。 */
export function fetchSignupPage(
  activityId: number,
  query: SignupQuery = {},
  options?: { signal?: AbortSignal },
): Promise<PageResult<SignupVO>> {
  return http.get<PageResult<SignupVO>>(`/activity/${activityId}/signups`, {
    params: { pageNum: query.pageNum, pageSize: query.pageSize, keyword: query.keyword, status: query.status },
    signal: options?.signal,
    silent: true,
  })
}

/** 学生报名（活动开放档位时必须传 puRoleId）。 */
export function signupActivity(activityId: number, puRoleId?: number | null): Promise<null> {
  return http.post<null>(`/activity/${activityId}/signup`, {
    data: puRoleId === null || puRoleId === undefined ? {} : { puRoleId },
  })
}

export function cancelSignup(activityId: number): Promise<null> {
  return http.put<null>(`/activity/${activityId}/signup/cancel`, { data: {} })
}

/** 我的报名（学生本人）。 */
export function fetchMySignups(
  query: ActivityQuery = {},
  options?: { signal?: AbortSignal },
): Promise<PageResult<ActivityVO>> {
  return http.get<PageResult<ActivityVO>>('/activity/my-signups', {
    params: { ...query },
    signal: options?.signal,
    silent: true,
  })
}

// ---------------------------------------------------------------------------
// 签到 / 签退
// ---------------------------------------------------------------------------

/** 生成签到码：purpose 1签到 2签退；10 秒有效，生成即作废旧码。 */
export function generateCheckinCode(activityId: number, purpose: 1 | 2): Promise<CheckinCodeVO> {
  return http.post<CheckinCodeVO>(`/activity/${activityId}/checkin-code`, { data: { purpose } })
}

/** H5 签到页自己展示错误，避免与全局 Toast 重复。 */
export function previewCheckin(token: string): Promise<CheckinPreviewVO> {
  return http.get<CheckinPreviewVO>(`/activity/checkin/${encodeURIComponent(token)}`, { silent: true })
}

export function submitCheckin(token: string): Promise<CheckinResultVO> {
  return http.post<CheckinResultVO>('/activity/checkin', { data: { token }, silent: true })
}

export function submitCheckout(token: string): Promise<CheckinResultVO> {
  return http.post<CheckinResultVO>('/activity/checkout', { data: { token }, silent: true })
}

/** 教师补签（不校验时间窗，方式记为 2）。 */
export function manualCheckin(activityId: number, signupId: number, remark?: string): Promise<null> {
  return http.put<null>(`/activity/${activityId}/signups/${signupId}/checkin`, {
    data: remark ? { remark } : {},
  })
}

/** 教师补签退（需签退的活动；补签退成功才产生 PU）。 */
export function manualCheckout(activityId: number, signupId: number, remark?: string): Promise<null> {
  return http.put<null>(`/activity/${activityId}/signups/${signupId}/checkout`, {
    data: remark ? { remark } : {},
  })
}

// ---------------------------------------------------------------------------
// PU 发放 / 撤销 / 查询
// ---------------------------------------------------------------------------

/** 本活动已签到/已签退名单（含是否可发放与原因）。 */
export function fetchPuPending(
  activityId: number,
  options?: { signal?: AbortSignal },
): Promise<PuPendingVO[]> {
  return http.get<PuPendingVO[]>(`/activity/${activityId}/pu/pending`, {
    signal: options?.signal,
    silent: true,
  })
}

export function issuePu(activityId: number, signupIds: number[], remark?: string): Promise<number> {
  return http.post<number>(`/activity/${activityId}/pu/issue`, {
    data: remark ? { signupIds, remark } : { signupIds },
  })
}

export function issueAllPu(activityId: number, remark?: string): Promise<number> {
  return http.post<number>(`/activity/${activityId}/pu/issue-all`, {
    data: remark ? { remark } : {},
  })
}

/** 撤销已到账流水（插负值冲正留痕）。 */
export function revokePu(ledgerId: number, remark?: string): Promise<null> {
  return http.post<null>(`/pu/ledger/${ledgerId}/revoke`, {
    data: remark ? { remark } : {},
  })
}

/** 我的 PU（学生本人；academicYear 不传 = 当前学年）。 */
export function fetchMyPu(academicYear?: string): Promise<PuMyVO> {
  return http.get<PuMyVO>('/pu/my', { params: { academicYear } })
}

/** 指定学生的 PU 明细（教师复核）。 */
export function fetchStudentPu(studentId: number, academicYear?: string): Promise<PuMyVO> {
  return http.get<PuMyVO>(`/pu/student/${studentId}`, { params: { academicYear } })
}

// ---------------------------------------------------------------------------
// PU 档位（活动开放配置；档位字典由初始化数据内置）
// ---------------------------------------------------------------------------

/** 启用中的档位（报名选角色 / 活动配置可用）。 */
export function listEnabledPuRoles(): Promise<PuRoleVO[]> {
  return http.get<PuRoleVO[]>('/pu-role/enabled', { silent: true })
}

/** 某活动开放的档位（报名弹窗与配置页共用）。 */
export function fetchActivityPuRoles(activityId: number): Promise<ActivityPuRoleVO[]> {
  return http.get<ActivityPuRoleVO[]>(`/pu-role/activity/${activityId}`, { silent: true })
}

/** 覆盖式配置活动档位（仅草稿/报名中可改）。 */
export function assignActivityPuRoles(
  activityId: number,
  data: ActivityPuRoleAssign,
): Promise<null> {
  return http.put<null>(`/pu-role/activity/${activityId}`, { data })
}
