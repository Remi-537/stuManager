/**
 * 党团管理接口（后的"五阶段三十九步材料图片审核制"）。
 *
 * 【本文件服务 /party 党员管理页】文档 docs/19 列出的接口已全部覆盖：
 *   列表 / 建档 / 编辑 / 删除 / 支部下拉 / 流程详情 / 材料审核 / 流程推进，外加阶段与步骤字典。
 *
 * 【契约要点（读源码得到，不猜）】
 *   - 只处理入党流程档案（profileType=1）：已整体下线团员档案；
 *   - 阶段码：1入党申请 2积极分子确定培养 3发展对象确定考察 4预备党员接收 5预备党员教育考察转正 6正式党员；
 *   - 阶段状态：0进行中 1已提交待审 2已通过已推进；null = 该阶段尚未开始；
 *   - 材料审核状态：0待审核 1已通过 2已打回；
 *   - 推进（party:process:advance，书记/院长）要求：阶段已提交待审 + 该阶段**计入必答**的每张已传材料全部过审；
 *   - 文案字段（*Text）一律由后端翻译，前端不建数字→中文映射。
 */
import { downloadFile, http } from '../http'
import type { PageResult } from '../types'

/** 党团档案（PartyProfileVO）。 */
export interface PartyProfileVO {
  id: number
  studentId: number | null
  /** 1教师 2学生 */
  personType: number | null
  personTypeText: string | null
  /** 姓名（学生取学籍姓名，教师取账号姓名） */
  personName: string | null
  studentName: string | null
  studentNo: string | null
  className: string | null
  /** 档案类型（起只剩 1入党流程；2预备党员为存量废弃值） */
  profileType: number
  profileTypeText: string | null
  branchName: string | null
  joinDate: string | null
  remark: string | null
  currentStage: number | null
  currentStageText: string | null
  /** 0进行中 1已提交待审（无停留行时为 null） */
  currentStageStatus: number | null
  finished: boolean
  derivedIdentity: number | null
  /** 列表"身份"列（由流程推导，与阶段永不矛盾） */
  derivedIdentityText: string | null
  /** 当前阶段材料进度，如「已传3/应传9·待审2」 */
  stageProgressText: string | null
  createTime: string | null
}

/** 材料（PartyMaterialVO）。 */
export interface PartyMaterialVO {
  id: number
  stepId: number
  stepName: string | null
  title: string | null
  imageUrl: string
  /** 0待审核 1已通过 2已打回 */
  auditStatus: number | null
  auditStatusText: string | null
  auditOpinion: string | null
  auditByName: string | null
  uploaderName: string | null
  uploadTime: string | null
}

/** 步骤（PartyDevelopStepVO）。 */
export interface PartyDevelopStepVO {
  stepId: number
  stepName: string
  /** 1必答 0可选 */
  required: number
  timeHint: string | null
  materials: PartyMaterialVO[]
}

/** 阶段（PartyDevelopStageVO）。 */
export interface PartyDevelopStageVO {
  stage: number
  stageText: string
  /** 0进行中 1已提交待审 2已通过已推进；null = 未到 */
  status: number | null
  steps: PartyDevelopStepVO[]
}

/** 发展流程详情（PartyDevelopDetailVO）。 */
export interface PartyDevelopDetailVO {
  profileId: number
  studentName: string | null
  studentNo: string | null
  collegeName: string | null
  derivedIdentityText: string | null
  currentStage: number | null
  currentStageText: string | null
  currentStageStatus: number | null
  finished: boolean
  isLeagueMember: boolean | null
  stages: PartyDevelopStageVO[]
}

/** 阶段字典（PartyStageVO）。 */
export interface PartyStageVO {
  code: number
  text: string
  /** true = 可作为建档起始阶段（1~6；6 表示直接补录为正式党员） */
  selectable: boolean
}

/** 列表查询条件（PartyProfileQuery 的前端可见部分）。 */
export interface PartyProfileQuery {
  keyword?: string
  /** 固定传 1（入党流程档案） */
  profileType?: number
  personType?: number
  currentStage?: number
  /** 0进行中 1已提交待审 */
  currentStageStatus?: number
  filterCollegeId?: number
  filterClassId?: number
  /** 党支部名称（精确匹配；空 = 全部） */
  branchName?: string
  pageNum?: number
  pageSize?: number
}

/** 建档/编辑入参（PartyProfileCreate）。编辑时 personType/studentId/userId 不参与更新。 */
export interface PartyProfileForm {
  personType?: number
  studentId?: number
  userId?: number
  profileType?: number
  branchName?: string
  joinDate?: string
  remark?: string
  currentStage?: number
}

/** 档案分页：GET /party/profile/page（需 party:profile:list）。 */
export function pagePartyProfiles(
  query: PartyProfileQuery,
  options?: { signal?: AbortSignal },
): Promise<PageResult<PartyProfileVO>> {
  return http.get<PageResult<PartyProfileVO>>('/party/profile/page', {
    params: query as Record<string, unknown>,
    signal: options?.signal,
  })
}

/** 流程详情（五阶段全量矩阵）：GET /party/develop/{profileId}（需 party:profile:list）。 */
export function getDevelopDetail(
  profileId: number,
  options?: { signal?: AbortSignal },
): Promise<PartyDevelopDetailVO> {
  return http.get<PartyDevelopDetailVO>(`/party/develop/${profileId}`, { signal: options?.signal })
}

/** 材料审核：PUT /party/material/{id}/audit（需 party:material:audit；打回时 opinion 必填）。 */
export function auditMaterial(id: number, data: { pass: boolean; opinion?: string }): Promise<null> {
  return http.put<null>(`/party/material/${id}/audit`, { data })
}

/** 流程推进：PUT /party/process/{profileId}/advance（需 party:process:advance，书记/院长）。 */
export function advancePartyProcess(profileId: number): Promise<null> {
  return http.put<null>(`/party/process/${profileId}/advance`, { data: {} })
}

/** 支部下拉：GET /party/branch/options（需 party:profile:list；返回已用过的支部名，可直接输入新支部）。 */
export function branchOptions(): Promise<string[]> {
  return http.get<string[]>('/party/branch/options', { silent: true })
}

/** 建档：POST /party/profile（需 party:profile:add）。 */
export function createPartyProfile(data: PartyProfileForm): Promise<number> {
  return http.post<number>('/party/profile', { data })
}

/** 编辑：PUT /party/profile/{id}（需 party:profile:update）。 */
export function updatePartyProfile(id: number, data: PartyProfileForm): Promise<null> {
  return http.put<null>(`/party/profile/${id}`, { data })
}

/** 删除（软删，进回收站）：DELETE /party/profile/{id}（需 party:profile:delete）。 */
export function deletePartyProfile(id: number): Promise<null> {
  return http.del<null>(`/party/profile/${id}`)
}

/** 阶段字典：GET /party/stage/list（登录即可读；文案来自后端枚举）。 */
export function fetchPartyStages(options?: { signal?: AbortSignal }): Promise<PartyStageVO[]> {
  return http.get<PartyStageVO[]>('/party/stage/list', { signal: options?.signal, silent: true })
}

// ===========================================================================
// 党员档案批量导入（/party/import）
// ===========================================================================

/** 导入模式：默认跳过已存在的入党档案。 */
export type PartyImportMode = 'CREATE_ONLY' | 'SKIP_EXISTING'

export interface PartyImportIssue {
  /** Excel 行号（表头为第 1 行） */
  rowNum: number
  userNo: string | null
  name: string | null
  level: 'ERROR' | 'WARNING'
  reason: string
}

/** 预览行（已解析的人员与阶段）。 */
export interface PartyImportPreviewRow {
  rowNum: number
  personTypeText: string | null
  userNo: string | null
  name: string | null
  /** 学生班级 / 教师学院 */
  unitName: string | null
  stage: number | null
  stageText: string | null
  identityText: string | null
  branchName: string | null
  action: 'CREATE' | 'SKIP' | null
  reason: string | null
}

export interface PartyImportPreview {
  canCommit: boolean
  mode: PartyImportMode
  totalRows: number
  createCount: number
  skipCount: number
  errorCount: number
  warningCount: number
  rows: PartyImportPreviewRow[]
  issues: PartyImportIssue[]
}

export interface PartyImportResult {
  committed: boolean
  created: number
  skipped: number
  durationMs: number
  issues: PartyImportIssue[]
}

/** 下载党员档案导入模板（党员档案 / 填写说明 / 支部参照 / 阶段参照）。 */
export function downloadPartyImportTemplate(): Promise<Blob> {
  return downloadFile('/party/import/template')
}

/** 预览：只校验不写库。 */
export function previewPartyImport(file: File, mode: PartyImportMode): Promise<PartyImportPreview> {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<PartyImportPreview>('/party/import/preview', {
    formData,
    params: { mode },
    timeoutMs: 120_000,
  })
}

/** 提交：整批事务，任一行失败全部回滚。 */
export function commitPartyImport(file: File, mode: PartyImportMode): Promise<PartyImportResult> {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<PartyImportResult>('/party/import/commit', {
    formData,
    params: { mode },
    timeoutMs: 120_000,
  })
}

// ===========================================================================
// 学生端（/my-party、/my-league）
// ===========================================================================

/**
 * 我的入党流程：GET /party/my/develop（需 party:my:develop）。
 *
 * ⚠️ **没有入党流程档案时返回 `data: null`（不是 404）** —— 前端据此显示"递交入党申请书"入口，
 * 而不是把 null 当错误。学生只能看自己的，数据范围由后端按登录态推导。
 */
export function fetchMyDevelop(options?: { signal?: AbortSignal }): Promise<PartyDevelopDetailVO | null> {
  return http.get<PartyDevelopDetailVO | null>('/party/my/develop', { signal: options?.signal })
}

/**
 * 递交入党申请书：POST /party/apply（需 party:apply:submit）。
 *
 * 后端一步完成三件事：建入党流程档案 + 开阶段 1 行 + 把这张图登记为「入党申请书」步骤的材料。
 * 已有档案（含软删）会返回 400，前端直接透出文案。
 */
export function applyParty(data: { imageUrl: string; title?: string }): Promise<number> {
  return http.post<number>('/party/apply', { data })
}

/** 上传发展材料：POST /party/material（需 party:material:add）。可补传当前及以前阶段，每步≤9张、同图去重。 */
export function addPartyMaterial(data: {
  profileId: number
  stepId: number
  imageUrl: string
  title?: string
}): Promise<number> {
  return http.post<number>('/party/material', { data })
}

/** 修改材料（换图/改标题）：PUT /party/material/{id}（需 party:material:edit；已通过审核的材料锁定）。 */
export function updatePartyMaterial(
  id: number,
  data: { imageUrl?: string; title?: string },
): Promise<null> {
  return http.put<null>(`/party/material/${id}`, { data })
}

/** 删除材料：DELETE /party/material/{id}（需 party:material:delete；已通过审核的材料锁定）。 */
export function deletePartyMaterial(id: number): Promise<null> {
  return http.del<null>(`/party/material/${id}`)
}

/**
 * 提交阶段审核：PUT /party/process/{profileId}/submit（需 party:process:apply）。
 *
 * 前置：本阶段**计入必答**的每个步骤各 ≥1 张材料（可选步骤不查）；
 * 不满足时后端返回「材料未齐全：谈话、入党申请人公示」，前端原样透出。
 * 提交后阶段冻结（学生不能再传/改/删），等待老师审核。
 */
export function submitPartyStage(profileId: number): Promise<null> {
  return http.put<null>(`/party/process/${profileId}/submit`, { data: {} })
}
