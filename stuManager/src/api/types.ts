/**
 * 与后端 docs/12-接口文档.md 对齐的类型定义。
 *
 * 约定（全部来自实测 + 接口文档，不臆造字段）：
 *   - 所有响应恒为 { code, msg, data }；业务错误时 HTTP 状态码仍为 200；
 *   - 分页 data = { total, records }；
 *   - `data` 可能为 null 或字段缺失，调用方需容错；
 *   - 时间：后端序列化为 ISO-8601（2026-09-10T14:30:00）；纯日期为 2026-09-10；
 *   - 枚举文案（xxxText）一律由后端 textOf() 翻译，前端**禁止**自建数字→中文映射。
 */

/** 统一返回体。 */
export interface Result<T> {
  code: number
  msg: string
  data: T | null
}

/** 分页返回体。 */
export interface PageResult<T> {
  total: number
  records: T[]
}

/** 分页入参（pageSize 上限 100，由后端收敛，前端也做一次归一）。 */
export interface PageQuery {
  pageNum?: number
  pageSize?: number
}

/**
 * 登录 / auth/me 返回的当前用户信息。
 * 实测字段（比 docs/12 记载多 collegeId / deleted / createTime）：
 *   id, username, realName, userType, userNo, collegeId, phone, email, status, deleted, createTime, roles, perms
 */
export interface CtxUser {
  id: number
  username: string
  realName: string | null
  /** 1 教师/管理岗，2 学生。实测：stuadmin 为 1 但角色是 student_admin —— **不要用它判断师生视角**。 */
  userType: number | null
  userNo: string | null
  collegeId: number | null
  /** 已脱敏（前3后4）或 null */
  phone: string | null
  email: string | null
  /** 0 正常 1 停用 */
  status: number | null
  deleted?: number | null
  createTime?: string | null
  /** 角色编码：admin/dean/secretary/counselor/student/student_admin/club_leader（未关联时为 null） */
  roles: string[] | null
  /** 权限标识（如 system:user:add），未关联时为 null */
  perms: string[] | null
}

/** GET /dashboard/summary 返回（DashboardVO）。 */
export interface DashboardVO {
  /** 在职教师数（院长/书记/辅导员，去重、不含停用）—— 全局口径，与登录角色无关 */
  teacherCount: number
  /** 在读学生数（stu_student.deleted=0 AND status=0）—— 全局口径 */
  studentCount: number
  /** 社团数（org_unit status=0 且 unit_type=2）—— 全局口径 */
  clubCount: number
  /** 学生会数（unit_type=1 的顶层组织，不含部门）—— 全局口径 */
  studentUnionCount: number
  /** 待办：请假审批数（按登录人角色口径；学生为"本人进行中"） */
  leaveTodo: number
  /** 待办：组织申请数（成立/解散 + 入社/任职；后端口径仅对院长/书记/admin 统计，其余恒 0） */
  orgTodo: number
  /** 待办：我的未读消息数 */
  unreadMessages: number
  /** 最新公告（最多 5 条，已发布，按登录人可见范围）；无数据时可能为 null */
  latestNotices: NoticeVO[] | null
}

/** 公告（NoticeVO）。 */
export interface NoticeVO {
  id: number
  title: string
  content: string
  /** 类型码：1公告 2通知 3紧急 */
  noticeType: number
  /** 类型文案（后端翻译） */
  noticeTypeText: string
  /** 状态码：0草稿/已撤回 1已发布 */
  status: number
  /** 状态文案（后端翻译） */
  statusText: string
  publisherName: string | null
  /** NULL = 全校可见 */
  collegeId: number | null
  collegeName: string | null
  publishTime: string | null
  createTime: string | null
}

/** 站内消息（SysMessage）。 */
export interface SysMessage {
  id: number
  userId: number
  title: string
  content: string
  /** 0 未读 / 1 已读 */
  isRead: number
  createTime: string | null
}

/** 文件上传返回（FileUploadVO）。url 必须原样回传入库，禁止改写前缀。 */
export interface FileUploadVO {
  url: string
  name: string
  size: number
}

/** 登录入参。username 支持 用户名 或 学号/工号 双通道。 */
export interface LoginPayload {
  username: string
  password: string
}

/** 400 参数校验错误的首条文案（后端只回一条）。 */
export const MAX_PAGE_SIZE = 100
