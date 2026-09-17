import http from './http'

/**
 * 党团管理 API（第 49 课：党团发展流程改造——拆"党员管理/团员管理/我的入党/我的团员"四页）。
 * 完整 URL = {context-path}/party/...（dev=/api-dev，prod=/api）；数据范围由后端按角色过滤。
 *
 * 本轮契约要点：
 *  · 入党流程五阶段拆为 39 个材料步骤（party_dev_step），材料为图片（party_dev_material），
 *    图片文件本身复用第 44 课文件服务 POST /file/upload（local 返回相对 url，oss 返回绝对地址）；
 *  · 学生旧"myProfile"类接口废弃，以 /party/my/develop、/party/my/league 为准；
 *  · 推进接口从 /party/profile/{id}/advance 迁到 /party/process/{profileId}/advance。
 */

// ===== 档案（教师端） =====

/**
 * 党团档案分页。
 * 第 49 课新增参数 profileType（1=入党流程档案 3=团员），VO 新增 derivedIdentityText、stageProgressText。
 * 党员管理页固定传 profileType=1；团员管理页固定传 profileType=3。
 */
export const pagePartyProfiles = (params) => http.get('/party/profile/page', { params })

/** 建党团档案（辅导员/书记/院长；profileType：1=入党流程档案 3=团员档案） */
export const createPartyProfile = (data) => http.post('/party/profile', data)

/** 编辑档案（支部/入团日期/备注等；旧的"档案身份"手选口径已废除，身份由流程推导） */
export const updatePartyProfile = (id, data) => http.put(`/party/profile/${id}`, data)

/** 软删除档案 */
export const deletePartyProfile = (id) => http.delete(`/party/profile/${id}`)

/** 彻底删除档案（物理删除，仅院长/管理员） */
export const hardDeletePartyProfile = (id) => http.delete(`/party/profile/${id}/hard`)

/** 支部下拉选项（已存在支部名称去重） */
export const branchOptions = () => http.get('/party/branch/options')

// ===== 发展流程（第 49 课新契约） =====

/** 步骤字典：[{id,stage,stepName,required,onlyLeague,timeHint,sortOrder}] */
export const stepList = () => http.get('/party/step/list')

/** 本人入党发展详情（学生；无档案时 data=null） */
export const getMyDevelop = () => http.get('/party/my/develop')

/** 指定学生的入党发展详情（教师端"材料审查"弹窗数据源，结构同 getMyDevelop） */
export const getDevelopDetail = (profileId) => http.get(`/party/develop/${profileId}`)

/** 群众递交入党申请书（建档 + 申请书图片入阶段1步骤101）→ data=profileId */
export const applyParty = (data) => http.post('/party/apply', data)

/** 新增材料 {profileId,stepId,imageUrl,title?} → data=materialId（重复图/第10张/无权阶段等 400 文案由拦截器 toast） */
export const addMaterial = (data) => http.post('/party/material', data)

/** 编辑材料 {imageUrl?,title?} */
export const updateMaterial = (id, data) => http.put(`/party/material/${id}`, data)

/** 删除材料（软删；auditStatus=1 的图后端拒绝） */
export const deleteMaterial = (id) => http.delete(`/party/material/${id}`)

/** 教师逐条审核 {pass,opinion?}（打回必填意见；打回后所属待审阶段自动回到"进行中"） */
export const auditMaterial = (id, data) => http.put(`/party/material/${id}/audit`, data)

/** 学生"提交审核"（缺必答材料时 400 msg 含"材料未齐全：xx、xx"） */
export const submitPartyProcess = (profileId) => http.put(`/party/process/${profileId}/submit`)

/** 书记/院长推进当前阶段（未审齐 400 msg 含"以下材料未审核通过：…"；第5阶段完成=转正终态） */
export const advancePartyProcess = (profileId) => http.put(`/party/process/${profileId}/advance`)

// ===== 团员档案（学生端） =====

/** 本人团员档案（profileType=3）；无档案 data=null */
export const getMyLeague = () => http.get('/party/my/league')

// ===== 图片上传（复用第 44 课文件服务，Cookie 鉴权） =====

/**
 * 上传图片文件：POST /file/upload（form-data 字段名 file）。
 * 返回 {url,name,size}：local 模式 url 形如 /api-dev/file/view/2026/09/xxx.png（相对路径，
 * 与页面同源，<img> 直接可用）；oss 模式为 https 绝对地址。
 * 大小/类型白名单校验在后端（400 文案由 http 拦截器统一 toast），前端只做 accept="image/*" 体验过滤。
 */
export const uploadImage = (file) => {
  const fd = new FormData()
  fd.append('file', file)
  return http.post('/file/upload', fd)
}
