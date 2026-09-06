import http from './http'

/**
 * 学生档案管理 API（管理员/辅导员/书记按数据权限使用）。
 * 导入/校验走 FormData（multipart）；模板下载与导出是文件流，用 window.open 携带 Cookie 直接下载。
 */

// 下载地址不经过 axios（走浏览器直连/同源导航），所以单独取一次基址，
// 与 http.js 同一套规则：环境变量优先，默认开发环境 /api-dev（= 后端 context-path，即接口前缀）
const DOWNLOAD_BASE = import.meta.env.VITE_API_BASE_URL || '/api-dev'

/** 分页查询（keyword 模糊 姓名/学号/账号 + collegeId/status 过滤） */
export const pageStudents = (params) => http.get('/student/page', { params })

/** 学生详情（含班级链信息） */
export const getStudent = (id) => http.get(`/student/${id}`)

/** 建档（学号=登录账号，事务双写） */
export const createStudent = (data) => http.post('/student', data)

/** 编辑档案（学号不可改；classId 可改=转班） */
export const updateStudent = (id, data) => http.put(`/student/${id}`, data)

/** 软删除（进回收站） */
export const deleteStudent = (id) => http.delete(`/student/${id}`)

/** 彻底删除（物理 DELETE，不可恢复） */
export const hardDeleteStudent = (id) => http.delete(`/student/${id}/hard`)

/** 批量导入（FormData，字段名 file；逐行容错，返回 {total, success, fail, errors}） */
export const importStudents = (file) => {
  const fd = new FormData()
  fd.append('file', file)
  return http.post('/student/import', fd)
}

/** 导入前校验（dry-run：只体检不建档，返回 {total, success, fail, errors}） */
export const checkImportStudents = (file) => {
  const fd = new FormData()
  fd.append('file', file)
  return http.post('/student/import/check', fd)
}

/** 模板下载地址（同源 window.open，Cookie 自动携带） */
export const importTemplateUrl = `${DOWNLOAD_BASE}/student/import-template`

/** 花名册导出地址（拼接查询参数；导出范围与分页查询同一把数据权限尺子） */
export const buildExportUrl = (params = {}) => {
  const qs = new URLSearchParams()
  Object.entries(params).forEach(([k, v]) => {
    if (v !== null && v !== undefined && v !== '') qs.append(k, v)
  })
  const s = qs.toString()
  return `${DOWNLOAD_BASE}/student/export${s ? '?' + s : ''}`
}
