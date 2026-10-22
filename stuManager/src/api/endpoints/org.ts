/**
 * 社团 / 学生会（org）接口。
 *
 * 【口径】
 *   - 组织树与详情：全员可读，非 admin 只看本院；
 *   - 组织维护：org:manage（院级管理者，或本组织正职/团委副书记）；
 *   - 成员名单：org:member:list；成员维护：org:member:manage（副职不能增删成员）；
 *   - 我的组织：org:my；申请：org:apply；组织审批：org:approve；
 *   - 成员申请审批沿用 org:member:manage（院级或该组织管理身份）。
 *
 * 所有 xxxText 均由后端翻译；筛选器里的编码只用于提交查询。
 */
import { http } from '../http'
import type { PageQuery, PageResult } from '../types'

// ---------------------------------------------------------------------------
// 类型
// ---------------------------------------------------------------------------

/** 组织树节点。 */
export interface OrgUnitTreeVO {
  id: number
  unitCode: string
  unitName: string
  /** 1社团 2学生会 3团委 */
  unitType: number
  unitTypeText: string
  parentId: number
  collegeId: number | null
  collegeName: string | null
  advisor: string | null
  description: string | null
  /** 1正常 2已解散 */
  status: number
  statusText: string
  leaderNames: string | null
  memberCount: number | null
  children: OrgUnitTreeVO[]
}

/** 组织详情。 */
export interface OrgUnitVO {
  id: number
  unitCode: string
  unitName: string
  unitType: number
  unitTypeText: string
  parentId: number
  parentName: string | null
  collegeId: number | null
  collegeName: string | null
  advisor: string | null
  description: string | null
  foundedDate: string | null
  status: number
  statusText: string
  leaderNames: string | null
  memberCount: number | null
  sort: number | null
  createTime: string | null
}

/** 组织成员行。 */
export interface OrgMemberVO {
  id: number
  unitId: number
  studentId: number
  studentName: string | null
  studentNo: string | null
  className: string | null
  /** 1正职 2副职 3团委副书记 4干事 5成员 */
  memberRole: number
  memberRoleText: string
  joinDate: string | null
  quitDate: string | null
  /** 1在册 2已退出 */
  status: number
  statusText: string
  remark: string | null
}

/** 组织成立/解散申请。 */
export interface OrgApplyVO {
  id: number
  /** 1成立 2解散 */
  applyType: number
  applyTypeText: string
  targetUnitId: number | null
  targetUnitName: string | null
  applicantStudentId: number | null
  applicantName: string | null
  unitType: number | null
  unitTypeText: string | null
  unitName: string | null
  parentId: number | null
  collegeId: number | null
  collegeName: string | null
  advisor: string | null
  reason: string | null
  /** 0待审批 1通过 2驳回 3撤回 */
  status: number
  statusText: string
  reviewerId: number | null
  reviewerName: string | null
  reviewOpinion: string | null
  reviewTime: string | null
  applyTime: string | null
}

/** 入社 / 任职申请。 */
export interface OrgMemberApplyVO {
  id: number
  /** 1入社 2任职 */
  applyType: number
  applyTypeText: string
  unitId: number
  unitName: string
  unitType: number | null
  unitTypeText: string | null
  studentId: number
  studentName: string | null
  targetRole: number | null
  targetRoleText: string | null
  reason: string | null
  /** 0待审批 1通过 2驳回 */
  status: number
  statusText: string
  reviewerId: number | null
  reviewerName: string | null
  reviewOpinion: string | null
  reviewTime: string | null
  applyTime: string | null
}

/** 我的组织卡片。 */
export interface MyOrgVO {
  unitId: number
  unitCode: string
  unitName: string
  unitType: number
  unitTypeText: string
  collegeName: string | null
  /** 1正职 2副职 3团委副书记 4干事 5成员 */
  myRole: number
  myRoleText: string
  memberCount: number
  joinDate: string | null
}

export interface OrgUnitForm {
  unitCode?: string | null
  unitName: string
  unitType: number
  parentId?: number | null
  collegeId?: number | null
  advisor?: string | null
  description?: string | null
  foundedDate?: string | null
  sort?: number | null
}

export interface OrgMemberQuery extends PageQuery {
  keyword?: string
  status?: number
}

export interface OrgMemberForm {
  studentId: number
  memberRole: number
  joinDate?: string | null
  remark?: string | null
}

export interface OrgMemberUpdateForm {
  memberRole?: number | null
  status?: number | null
  remark?: string | null
}

export interface OrgApplyForm {
  applyType: 1 | 2
  targetUnitId?: number | null
  unitType?: number | null
  unitName?: string | null
  parentId?: number | null
  advisor?: string | null
  reason: string
}

export interface OrgApplyQuery extends PageQuery {
  applyType?: number
  status?: number
}

export interface OrgMemberApplyForm {
  applyType: 1 | 2
  unitId: number
  targetRole?: number | null
  reason: string
}

export interface OrgMemberApplyQuery extends PageQuery {
  applyType?: number
  status?: number
}

// ---------------------------------------------------------------------------
// 组织
// ---------------------------------------------------------------------------

export function fetchOrgTree(options?: { signal?: AbortSignal }): Promise<OrgUnitTreeVO[]> {
  return http.get<OrgUnitTreeVO[]>('/org/unit/tree', { signal: options?.signal, silent: true })
}

export function fetchOrgDetail(id: number): Promise<OrgUnitVO> {
  return http.get<OrgUnitVO>(`/org/unit/${id}`)
}

export function createOrgUnit(data: OrgUnitForm): Promise<number> {
  return http.post<number>('/org/unit', { data })
}

export function updateOrgUnit(id: number, data: OrgUnitForm): Promise<null> {
  return http.put<null>(`/org/unit/${id}`, { data })
}

/** 删除组织：须无子组织、无在册成员。 */
export function deleteOrgUnit(id: number): Promise<null> {
  return http.del<null>(`/org/unit/${id}`)
}

/** 解散组织：成员全部置退出，数据保留。 */
export function dissolveOrgUnit(id: number): Promise<null> {
  return http.put<null>(`/org/unit/${id}/dissolve`, { data: {} })
}

// ---------------------------------------------------------------------------
// 成员
// ---------------------------------------------------------------------------

export function fetchOrgMembers(
  unitId: number,
  query: OrgMemberQuery = {},
  options?: { signal?: AbortSignal },
): Promise<PageResult<OrgMemberVO>> {
  return http.get<PageResult<OrgMemberVO>>(`/org/unit/${unitId}/member/page`, {
    params: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword,
      status: query.status,
    },
    signal: options?.signal,
    silent: true,
  })
}

export function addOrgMember(unitId: number, data: OrgMemberForm): Promise<number> {
  return http.post<number>(`/org/unit/${unitId}/member`, { data })
}

export function updateOrgMember(memberId: number, data: OrgMemberUpdateForm): Promise<null> {
  return http.put<null>(`/org/member/${memberId}`, { data })
}

export function deleteOrgMember(memberId: number): Promise<null> {
  return http.del<null>(`/org/member/${memberId}`)
}

// ---------------------------------------------------------------------------
// 我的组织 / 组织申请
// ---------------------------------------------------------------------------

export function fetchMyOrgs(): Promise<MyOrgVO[]> {
  return http.get<MyOrgVO[]>('/org/my', { silent: true })
}

export function submitOrgApply(data: OrgApplyForm): Promise<number> {
  return http.post<number>('/org/apply', { data })
}

export function fetchMyOrgApplies(
  query: OrgApplyQuery = {},
  options?: { signal?: AbortSignal },
): Promise<PageResult<OrgApplyVO>> {
  return http.get<PageResult<OrgApplyVO>>('/org/apply/page', {
    params: { ...query },
    signal: options?.signal,
    silent: true,
  })
}

/** 待审组织申请（org:approve）。 */
export function fetchOrgApplyAuditPage(
  query: OrgApplyQuery = {},
  options?: { signal?: AbortSignal },
): Promise<PageResult<OrgApplyVO>> {
  return http.get<PageResult<OrgApplyVO>>('/org/apply/audit/page', {
    params: { ...query },
    signal: options?.signal,
    silent: true,
  })
}

export function approveOrgApply(id: number): Promise<null> {
  return http.put<null>(`/org/apply/${id}/approve`, { data: {} })
}

export function rejectOrgApply(id: number, opinion: string): Promise<null> {
  return http.put<null>(`/org/apply/${id}/reject`, { data: { opinion } })
}

// ---------------------------------------------------------------------------
// 入社 / 任职申请
// ---------------------------------------------------------------------------

export function submitMemberApply(data: OrgMemberApplyForm): Promise<number> {
  return http.post<number>('/org/apply/member', { data })
}

export function fetchMyMemberApplies(
  query: OrgMemberApplyQuery = {},
  options?: { signal?: AbortSignal },
): Promise<PageResult<OrgMemberApplyVO>> {
  return http.get<PageResult<OrgMemberApplyVO>>('/org/apply/member/page', {
    params: { ...query },
    signal: options?.signal,
    silent: true,
  })
}

/** 待审成员申请（org:member:manage）。 */
export function fetchMemberApplyAuditPage(
  query: OrgMemberApplyQuery = {},
  options?: { signal?: AbortSignal },
): Promise<PageResult<OrgMemberApplyVO>> {
  return http.get<PageResult<OrgMemberApplyVO>>('/org/apply/member/audit/page', {
    params: { ...query },
    signal: options?.signal,
    silent: true,
  })
}

export function approveMemberApply(id: number): Promise<null> {
  return http.put<null>(`/org/apply/member/${id}/approve`, { data: {} })
}

export function rejectMemberApply(id: number, opinion: string): Promise<null> {
  return http.put<null>(`/org/apply/member/${id}/reject`, { data: { opinion } })
}
