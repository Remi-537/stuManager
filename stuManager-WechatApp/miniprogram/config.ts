/**
 * 小程序接口地址配置。
 *
 * 开发：微信开发者工具 → 详情 → 本地设置 → 勾选「不校验合法域名、web-view（业务域名）、TLS 版本以及 HTTPS 证书」。
 * 当前指向服务器 HTTP 8089（Docker prod profile，context-path=/api），仅用于开发调试。
 * 真机/体验版/正式版：必须改为已备案的 HTTPS 域名（如 https://your-domain.com/api），并配置
 * request 与 uploadFile 合法域名；不能使用 IP、localhost，也不能请求未登记端口的地址。
 */
export const API_BASE_URL = 'https://stu.xinsheng139.site/api'

/** 普通请求超时（毫秒） */
export const REQUEST_TIMEOUT = 15000

/** 文件上传超时（毫秒） */
export const UPLOAD_TIMEOUT = 60000

/** 单次最多附件数（图片 + 文件） */
export const MAX_ATTACHMENTS = 6

/** 与后端 FileService 白名单保持一致 */
export const ALLOWED_FILE_EXTENSIONS = ['jpg', 'jpeg', 'png', 'gif', 'pdf', 'doc', 'docx', 'xls', 'xlsx', 'zip']

/** 单文件大小上限（后端 file.max-size = 10MB） */
export const MAX_FILE_SIZE = 10 * 1024 * 1024
