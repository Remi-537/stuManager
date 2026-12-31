/**
 * 用户管理接口（SysUserController，基础路径 /system/user）。
 *
 * 【两条口径，别混用】
 *  - `/system/user/options`：仅需登录，按登录人数据范围收口，**业务页选人必须用它**；
 *  - `/system/user/list`：需 `system:user:list`，仅"系统管理 → 用户管理"使用。
 *
 * 【危险操作】批量删除、彻底删除均不可恢复（彻底删除会同时清理用户-角色关联），
 * 且后端拒绝删除当前登录用户（400）。前端务必二次确认。
 */
import { http, normalizePageQuery, type RequestOptions } from '../http'
import type { PageQuery, PageResult } from '../types'

// ---------------------------------------------------------------------------
// 下拉（业务页用）
// ---------------------------------------------------------------------------

/** 用户下拉项（SysUserVO 裁剪）。 */
export interface UserOption {
  id: number
  username: string
  realName: string | null
  userNo: string | null
  userType: number | null
  collegeId: number | null
}

/**
 * 用户下拉：GET /system/user/options?userType=1
 *
 * @param userType 1 教师/管理岗，2 学生；不传默认查教师（与后端一致）
 */
export function fetchUserOptions(userType?: number): Promise<UserOption[]> {
  return http.get<UserOption[]>('/system/user/options', { params: { userType }, silent: true })
}

// ---------------------------------------------------------------------------
// 用户管理（系统管理用）
// ---------------------------------------------------------------------------

/** 用户（SysUserVO，不含密码；roles 为角色编码列表）。 */
export interface SysUserVO {
  id: number
  username: string
  realName: string | null
  /** 1 教师/管理岗，2 学生 */
  userType: number | null
  userNo: string | null
  collegeId: number | null
  phone: string | null
  email: string | null
  avatarUrl: string | null
  /** 0 正常 / 1 停用 */
  status: number | null
  deleted: number | null
  createTime: string | null
  roles: string[] | null
  perms: string[] | null
}

/** 用户分页查询条件（全部可空）。 */
export interface SysUserQuery extends PageQuery {
  /** 角色阶梯的成员筛选。 */
  roleCode?: string
  /** 登录账号 / 姓名模糊关键字 */
  keyword?: string
  /** 1 教师/管理岗，2 学生 */
  userType?: number
  /** 0 正常 / 1 停用 */
  status?: number
}

/** 新增用户入参（SysUserCreate）。初始密码必填，后端 BCrypt 加密入库。 */
export interface SysUserCreate {
  username: string
  password: string
  realName?: string | null
  userType?: number | null
  userNo?: string | null
  collegeId?: number | null
  /** 学生班级 ID（仅 userType=2 生效；可空=未分班） */
  classId?: number | null
  phone?: string | null
  email?: string | null
  status?: number | null
  roleIds?: number[] | null
}

/** 编辑用户入参（SysUserUpdate）。字段均可空，仅更新非 null 项；密码通过「修改密码」单独提交。 */
export interface SysUserUpdate {
  /** 登录账号（可修改，须全局唯一）；不传表示不修改。 */
  username?: string | null
  realName?: string | null
  userType?: number | null
  userNo?: string | null
  collegeId?: number | null
  phone?: string | null
  email?: string | null
  status?: number | null
  /** 管理员重置密码时填写（6~100 位）；不传表示不修改。 */
  password?: string | null
}

/** 分页查询用户：GET /system/user/list（需 system:user:list）。 */
export function fetchUserPage(
  query: SysUserQuery = {},
  options?: RequestOptions,
): Promise<PageResult<SysUserVO>> {
  const { pageNum, pageSize } = normalizePageQuery(query)
  return http.get<PageResult<SysUserVO>>('/system/user/list', {
    params: {
      pageNum,
      pageSize,
      keyword: query.keyword,
      userType: query.userType,
      status: query.status,
      roleCode: query.roleCode,
    },
    ...options,
  })
}

/** 按 ID 查询用户：GET /system/user/{id}。 */
export function fetchUserDetail(id: number): Promise<SysUserVO> {
  return http.get<SysUserVO>(`/system/user/${id}`)
}

/** 新增用户：POST /system/user（需 system:user:add）。返回新用户 ID；userType=2 时同时创建学生档案。 */
export function createUser(dto: SysUserCreate, options?: RequestOptions): Promise<number> {
  return http.post<number>('/system/user', { data: dto, ...options })
}

/** 编辑用户：PUT /system/user/{id}（需 system:user:update）。 */
export function updateUser(id: number, dto: SysUserUpdate, options?: RequestOptions): Promise<null> {
  return http.put<null>(`/system/user/${id}`, { data: dto, ...options })
}

/** 逻辑删除用户：DELETE /system/user/{id}（进回收站，可恢复）。 */
export function removeUser(id: number): Promise<null> {
  return http.del<null>(`/system/user/${id}`)
}

/** 彻底删除用户：DELETE /system/user/{id}/hard（同时清理用户-角色关联）。 */
export function removeUserHard(id: number): Promise<null> {
  return http.del<null>(`/system/user/${id}/hard`)
}

/** 批量逻辑删除：DELETE /system/user/batch（ID 含当前登录用户时整体拒绝）。 */
export function batchRemoveUsers(ids: number[]): Promise<null> {
  return http.del<null>('/system/user/batch', { data: ids })
}

/** 批量彻底删除：DELETE /system/user/batch-hard。 */
export function batchRemoveUsersHard(ids: number[]): Promise<null> {
  return http.del<null>('/system/user/batch-hard', { data: ids })
}

/** 为用户分配角色：POST /system/user/{id}/roles（覆盖式，空数组 400）。 */
export function assignUserRoles(id: number, roleIds: number[]): Promise<null> {
  return http.post<null>(`/system/user/${id}/roles`, { data: roleIds })
}
