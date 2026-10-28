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
  avatarUrl: string | null
  /** 0 正常 1 停用 */
  status: number | null
  /** 1 = 首次登录 / 管理员重置密码后，必须先改密才能访问其它接口 */
  mustChangePassword?: number | null
  deleted?: number | null
  createTime?: string | null
  /** 角色编码：admin/dean/secretary/counselor/student/student_admin/club_leader（未关联时为 null） */
  roles: string[] | null
  /** 权限标识（如 system:user:add），未关联时为 null */
  perms: string[] | null
}

/** GET /dashboard/summary 返回（DashboardVO）。 */
export interface DashboardVO {
  /** 党员数（含预备党员）—— 全局口径 */
  partyMemberCount: number
  /** 在读学生数（stu_student.deleted=0 AND status=0）—— 全局口径 */
  studentCount: number
  /** 在职教师数（院长/书记/辅导员，去重、不含停用）—— 全局口径 */
  teacherCount: number
  /** 最新公告（最多 5 条，已发布，按登录人可见范围）；无数据时可能为 null */
  latestNotices: NoticeVO[] | null
  /** 在读学生性别分布，供 ECharts 饼图使用。 */
  studentGenderStats: DashboardChartItem[] | null
  /** 党员人数按党支部分布，供 ECharts 条形图使用。 */
  partyBranchStats: DashboardChartItem[] | null
}

export interface DashboardChartItem {
  name: string
  value: number
}

/** 顶栏待办角标统计。 */
export interface TodoCountVO {
  leaveTodo: number
  orgTodo: number
  total: number
}

/** 公告（NoticeVO）。 */
/** 公告附件（后端返回）。 */
export interface NoticeAttachment {
  id: number
  /** 原始文件名 */
  name: string
  /** 访问地址：本地 /file/view/... 或 OSS 公网地址 */
  url: string
  /** 字节数 */
  size: number
}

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
  /** 附件（详情接口返回；列表为 null/未填充） */
  attachments: NoticeAttachment[] | null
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

/**
 * 新建账号后返回的初始凭据（InitialCredentialVO）。
 * 初始密码统一 123456（服务端 BCrypt 加密入库）；管理员需转交并提醒本人首次登录改密。
 */
export interface InitialCredential {
  /** 教师=用户 ID；学生=学生档案 ID */
  id: number
  /** 登录账号：教师为工号，学生为学号 */
  account: string
  realName: string | null
  /** 初始密码（统一 123456，首次登录强制改密） */
  initialPassword: string
}

/** 登录入参。username 支持 用户名 或 学号/工号 双通道。 */
export interface LoginPayload {
  username: string
  password: string
  rememberMe?: boolean
}

/** 登录前获取的一次性加密凭证。 */
export interface LoginCredential {
  keyId: string | null
  algorithm: 'RSA-OAEP-SHA256' | 'PLAINTEXT'
  publicKey: string | null
  nonce: string | null
  expireSeconds: number
}

/** 400 参数校验错误的首条文案（后端只回一条）。 */
export const MAX_PAGE_SIZE = 100
