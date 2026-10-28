/**
 * 征兵入伍接口。
 *
 * 学生：登记应征 / 查看本人记录与资助信息 / 上传材料。
 * 教师：花名册与学费资助汇总的查询、维护、导入导出、审核状态流转。
 * 数据范围由后端强制（院长/书记本院、辅导员本班；学生仅本人）。
 */
import { downloadFile, http } from '../http'
import type { PageResult } from '../types'

// ---------------------------------------------------------------------------
// VO
// ---------------------------------------------------------------------------

export interface EnlistAttachmentVO {
  id: number
  /** 原始文件名 */
  name: string
  /** 访问地址（/file/view/... 或 OSS 公网地址） */
  url: string
  /** 文件大小（字节） */
  size: number
}

/** 应征记录（列表与详情共用；详情额外返回 attachments）。 */
export interface EnlistRecordVO {
  id: number
  studentId: number
  studentName: string | null
  studentNo: string | null
  gender: number | null
  genderText: string | null
  idCard: string | null
  studentPhone: string | null
  studentNativePlace: string | null
  studentHouseholdAddress: string | null
  studentEnrollmentDate: string | null
  studentEducationLevel: string | null
  studentStudyLength: string | null
  className: string | null
  collegeName: string | null
  majorName: string | null
  applyYear: string
  /** 1陆军 2海军 3空军 4火箭军 5武警 6其他 */
  branch: number
  branchText: string | null
  /** 1地方入伍 2学校入伍 */
  source: number
  sourceText: string | null
  batch: string | null
  nativePlace: string | null
  contactPhone: string | null
  motherPhone: string | null
  fatherPhone: string | null
  homeAddress: string | null
  enrollDate: string | null
  expectedGraduateDate: string | null
  educationLevel: string | null
  /** 0否 1是 */
  suspended: number | null
  suspendedText: string | null
  enlistPlace: string | null
  noticeNo: string | null
  materialStatus: string | null
  schoolingYears: string | null
  remark: string | null
  /** 0已登记 1初审通过 2终审通过 3已入伍 9已驳回 */
  status: number
  statusText: string | null
  confirmByName: string | null
  confirmTime: string | null
  confirmOpinion: string | null
  auditByName: string | null
  auditTime: string | null
  auditOpinion: string | null
  rejectReason: string | null
  enlistTime: string | null
  retireTime: string | null
  resumeTime: string | null
  graduateTime: string | null
  resumeYears: string | null
  resumeEducationLevel: string | null
  retireTuitionDue: number | null
  tuitionAidAmount: number | null
  tuitionReduceDetail: string | null
  /** 学费减免表格是否寄送：0否 1是 */
  tuitionReduceFormSent: number | null
  tuitionReduceFormSentText: string | null
  /** 助学金是否发放：0否 1是 */
  grantPaid: number | null
  grantPaidText: string | null
  grantAmount: number | null
  /** 学费是否补偿：0否 1是 */
  tuitionCompensated: number | null
  tuitionCompensatedText: string | null
  compensationAmount: number | null
  /** 补偿明细（第 81 课） */
  compensationDetail: string | null
  /** 与学生关系（第 81 课） */
  relationship: string | null
  /** 持卡人手机号（第 81 课） */
  cardHolderPhone: string | null
  /** 联系人手机号（第 81 课） */
  contactPersonPhone: string | null
  /** 复学就读学制/在校就读时间（第 81 课） */
  studyDuration: string | null
  /** 退役身份：士兵/士官/军官（第 81 课） */
  retireIdentity: string | null
  /** 参加何种考试考入本校（第 81 课） */
  entranceExam: string | null
  /** 退役证书编号（第 81 课） */
  retireCertNo: string | null
  /** 助学金档次（第 81 课） */
  grantLevel: string | null
  /** 助学金学年（第 81 课） */
  grantYear: string | null
  /** 助学金学期（第 81 课） */
  grantTerm: string | null
  /** 父亲姓名（第 81 课） */
  fatherName: string | null
  /** 父亲身份证号（第 81 课） */
  fatherIdCard: string | null
  /** 母亲姓名（第 81 课） */
  motherName: string | null
  /** 母亲身份证号（第 81 课） */
  motherIdCard: string | null
  /** 家庭优待金称谓（第 81 课） */
  preferentialTitle: string | null
  /** 家庭优待金姓名（第 81 课） */
  preferentialName: string | null
  cardHolder: string | null
  bankCardNo: string | null
  bankBranch: string | null
  createTime: string | null
  updateTime: string | null
  attachments?: EnlistAttachmentVO[]
}

// ---------------------------------------------------------------------------
// 入参
// ---------------------------------------------------------------------------

export interface EnlistRecordQuery {
  applyYear?: string
  branch?: number
  source?: number
  batch?: string
  status?: number
  keyword?: string
  /** 学院筛选（前端筛选，不参与数据权限） */
  filterCollegeId?: number
  /** 班级筛选（前端筛选，不参与数据权限） */
  filterClassId?: number
  pageNum?: number
  pageSize?: number
}

export interface EnlistApplyForm {
  /** yyyy */
  applyYear: string
  branch: number
  contactPhone?: string
  remark?: string
}

/** 教师端全量维护：字段传 null 即清空。 */
export interface EnlistEditForm {
  source: number
  branch: number
  batch: string | null
  nativePlace: string | null
  contactPhone: string | null
  motherPhone: string | null
  fatherPhone: string | null
  homeAddress: string | null
  /** yyyy-MM-dd */
  enrollDate: string | null
  expectedGraduateDate: string | null
  educationLevel: string | null
  suspended: number | null
  enlistPlace: string | null
  noticeNo: string | null
  materialStatus: string | null
  schoolingYears: string | null
  /** yyyy-MM-dd */
  enlistTime: string | null
  remark: string | null
  retireTime: string | null
  resumeTime: string | null
  graduateTime: string | null
  resumeYears: string | null
  resumeEducationLevel: string | null
  retireTuitionDue: number | null
  tuitionAidAmount: number | null
  tuitionReduceDetail: string | null
  tuitionReduceFormSent: number | null
  grantPaid: number | null
  grantAmount: number | null
  tuitionCompensated: number | null
  compensationAmount: number | null
  // ===== 第 81 课新增 =====
  compensationDetail: string | null
  relationship: string | null
  cardHolderPhone: string | null
  contactPersonPhone: string | null
  studyDuration: string | null
  retireIdentity: string | null
  entranceExam: string | null
  retireCertNo: string | null
  grantLevel: string | null
  grantYear: string | null
  grantTerm: string | null
  fatherName: string | null
  fatherIdCard: string | null
  motherName: string | null
  motherIdCard: string | null
  preferentialTitle: string | null
  preferentialName: string | null
  cardHolder: string | null
  bankCardNo: string | null
  bankBranch: string | null
}

/** 政审统计行（第 81 课，/enlist/political/page）。 */
export interface EnlistPoliticalVO {
  id: number
  applyYear: string
  batch: string | null
  collegeName: string | null
  className: string | null
  classTeacher: string | null
  reviewStudents: string | null
  educationStatus: string | null
  schoolingYears: string | null
  trackingNo: string | null
  receiver: string | null
  receiverAddress: string | null
  sender: string | null
  remark: string | null
  createTime: string | null
  updateTime: string | null
}

export interface EnlistPoliticalQuery {
  applyYear?: string
  keyword?: string
  pageNum?: number
  pageSize?: number
}

/** 附件元数据：由 /file/upload 原样返回，前端不得改写 url。 */
export interface EnlistAttachmentPayload {
  name: string
  url: string
  size: number
}

export interface EnlistImportError {
  sheetName?: string
  rowNum: number
  studentNo: string | null
  idCard: string | null
  reason: string
}

export interface EnlistImportResult {
  total: number
  success: number
  fail: number
  errors: EnlistImportError[]
}

// ---------------------------------------------------------------------------
// 接口
// ---------------------------------------------------------------------------

export function pageEnlistRecords(
  query: EnlistRecordQuery = {},
): Promise<PageResult<EnlistRecordVO>> {
  return http.get<PageResult<EnlistRecordVO>>('/enlist/page', { params: { ...query }, silent: true })
}

export function pageMyEnlistRecords(
  query: EnlistRecordQuery = {},
): Promise<PageResult<EnlistRecordVO>> {
  return http.get<PageResult<EnlistRecordVO>>('/enlist/my/page', {
    params: { ...query },
    silent: true,
  })
}

export function fetchEnlistDetail(id: number): Promise<EnlistRecordVO> {
  return http.get<EnlistRecordVO>(`/enlist/${id}`, { silent: true })
}

export function applyEnlist(data: EnlistApplyForm): Promise<number> {
  return http.post<number>('/enlist', { data })
}

export function updateEnlistRecord(id: number, data: EnlistEditForm): Promise<null> {
  return http.put<null>(`/enlist/${id}`, { data })
}

export function addEnlistAttachment(
  id: number,
  data: EnlistAttachmentPayload,
): Promise<EnlistAttachmentVO> {
  return http.post<EnlistAttachmentVO>(`/enlist/${id}/attachment`, { data })
}

export function deleteEnlistAttachment(id: number, attachmentId: number): Promise<null> {
  return http.del<null>(`/enlist/${id}/attachment/${attachmentId}`)
}

export function confirmEnlist(id: number, opinion?: string): Promise<null> {
  return http.put<null>(`/enlist/${id}/confirm`, {
    params: opinion?.trim() ? { opinion: opinion.trim() } : undefined,
  })
}

export function auditEnlist(id: number, opinion?: string): Promise<null> {
  return http.put<null>(`/enlist/${id}/audit`, {
    params: opinion?.trim() ? { opinion: opinion.trim() } : undefined,
  })
}

export function rejectEnlist(id: number, rejectReason: string): Promise<null> {
  return http.put<null>(`/enlist/${id}/reject`, { data: { rejectReason: rejectReason.trim() } })
}

export function completeEnlist(id: number): Promise<null> {
  return http.put<null>(`/enlist/${id}/complete`)
}

export function importEnlistRoster(
  file: File,
  source: number,
  applyYear: string,
): Promise<EnlistImportResult> {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<EnlistImportResult>('/enlist/import/roster', {
    formData,
    params: { source, applyYear },
    timeoutMs: 120_000,
  })
}

export function importEnlistTuition(
  file: File,
  source: number,
  applyYear: string,
): Promise<EnlistImportResult> {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<EnlistImportResult>('/enlist/import/tuition', {
    formData,
    params: { source, applyYear },
    timeoutMs: 120_000,
  })
}

export function downloadEnlistRosterTemplate(): Promise<Blob> {
  return downloadFile('/enlist/import/roster/template')
}

export function downloadEnlistTuitionTemplate(): Promise<Blob> {
  return downloadFile('/enlist/import/tuition/template')
}

export function exportEnlistRoster(query: EnlistRecordQuery): Promise<Blob> {
  return downloadFile('/enlist/export/roster', { ...query })
}

/** 学费资助汇总导出：一个文件三 Sheet（补偿/减免/助学金），按数据归属自动归类 */
export function exportEnlistTuition(query: EnlistRecordQuery): Promise<Blob> {
  return downloadFile('/enlist/export/tuition', { ...query })
}

/** 信息采集表导出（含家长/优待金字段，双层表头） */
export function exportEnlistFamily(query: EnlistRecordQuery): Promise<Blob> {
  return downloadFile('/enlist/export/family', { ...query })
}

export function pageEnlistPolitical(
  query: EnlistPoliticalQuery = {},
): Promise<PageResult<EnlistPoliticalVO>> {
  return http.get<PageResult<EnlistPoliticalVO>>('/enlist/political/page', {
    params: { ...query },
    silent: true,
  })
}

export function exportEnlistPolitical(query: EnlistPoliticalQuery): Promise<Blob> {
  return downloadFile('/enlist/political/export', { ...query })
}
