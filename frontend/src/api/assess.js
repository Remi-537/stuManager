import http from './http'

/**
 * 综合素质测评 API（第 23 课后端契约）。
 * 完整 URL = {context-path}/assess/...（dev=/api-dev）；数据范围由后端按角色过滤。
 */

// 下载类 URL 不经过 axios，需要独立基址（与 student.js 同规则）
const DOWNLOAD_BASE = import.meta.env.VITE_API_BASE_URL || '/api-dev'

/** 打分导入模板下载地址（浏览器直接打开，Cookie 自动携带） */
export const importTemplateUrl = `${DOWNLOAD_BASE}/assess/record/import-template`

/** 打分模板导入（Excel，按学号+指标编码逐行 upsert） */
export const importRecords = (schemeId, file) => {
  const fd = new FormData()
  fd.append('file', file)
  return http.post(`/assess/record/import?schemeId=${schemeId}`, fd)
}

// ===== 指标库 =====

/** 指标树（两级：维度→叶子） */
export const indicatorTree = () => http.get('/assess/indicator/tree')

/** 新建/编辑指标（id 有值=编辑） */
export const saveIndicator = (data) => http.post('/assess/indicator', data)

/** 删除指标（被方案引用会 400） */
export const deleteIndicator = (id) => http.delete(`/assess/indicator/${id}`)

// ===== 测评方案 =====

/** 方案分页（第 43 课"方案院级化"：dean/书记/学生侧只见本院方案，admin 全量；学院范围由后端按角色拼，前端不传） */
export const pageSchemes = (params) => http.get('/assess/scheme/page', { params })

/** 建方案（含指标权重整批提交；第 43 课：data 多 collegeId 字段——admin 必填，教师侧传了也忽略、后端强制本院） */
export const createScheme = (data) => http.post('/assess/scheme', data)

/** 编辑方案（仅草稿；权重整批重建） */
export const updateScheme = (id, data) => http.put(`/assess/scheme/${id}`, data)

/** 方案权重明细（编辑回显） */
export const schemeIndicators = (id) => http.get(`/assess/scheme/${id}/indicators`)

/** 启用（草稿→启用；校验权重和=100） */
export const enableScheme = (id) => http.put(`/assess/scheme/${id}/enable`)

/** 计算总分与排名（启用态 + 已截止） */
export const calculateScheme = (id) => http.put(`/assess/scheme/${id}/calculate`)

/** 锁定（启用→锁定） */
export const lockScheme = (id) => http.put(`/assess/scheme/${id}/lock`)

// ===== 打分 =====

/** 提交打分（upsert：重评=改分） */
export const submitRecord = (data) => http.post('/assess/record', data)

/** 打分面板回显（某方案某学生已有评分） */
export const recordPanel = (params) => http.get('/assess/record/panel', { params })

// ===== 结果 =====

/** 结果分页（数据范围：本院/本班/本人） */
export const pageResults = (params) => http.get('/assess/result/page', { params })

/** 发布结果（0→1，学生可见） */
export const publishResult = (schemeId) => http.put(`/assess/scheme/${schemeId}/publish`)

/** 公示结果（1→2，终态） */
export const publicizeResult = (schemeId) => http.put(`/assess/scheme/${schemeId}/publicize`)

/** 学生下拉（打分选人用；学生角色只会返回本人） */
export const pageStudents = (params) => http.get('/student/page', { params })
