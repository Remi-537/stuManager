/** 学院/专业/班级三合一导入接口。 */
import { downloadFile, http } from '../http'

export type OrgImportMode = 'CREATE_ONLY' | 'SKIP_EXISTING' | 'UPSERT'

export interface OrgImportIssue {
  sheet: string
  rowNum: number
  code: string | null
  name: string | null
  level: 'ERROR' | 'WARNING'
  reason: string
}

/** 缺失学院：文件与库里都不存在，需用户确认新建或选择已有学院 */
export interface OrgImportMissingCollege {
  collegeCode: string
  rowNumbers: number[]
  majorNames: string[]
  count: number
}

export interface OrgImportSheetSummary {
  sheet: string
  total: number
  create: number
  skip: number
  update: number
  error: number
}

export interface OrgImportPreview {
  canCommit: boolean
  mode: OrgImportMode
  totalRows: number
  errorCount: number
  warningCount: number
  sheets: OrgImportSheetSummary[]
  issues: OrgImportIssue[]
  missingColleges: OrgImportMissingCollege[]
}

export interface OrgImportResult {
  committed: boolean
  collegeCreated: number
  majorCreated: number
  classCreated: number
  skipped: number
  updated: number
  durationMs: number
  issues: OrgImportIssue[]
}

/** 下载三 Sheet 模板（末尾附基础编码参照页）。 */
export function downloadOrgImportTemplate(): Promise<Blob> {
  return downloadFile('/edu/org-import/template')
}

/** 预览：只校验不写库；collegeMappings：缺失学院编码 → 用户确认后的实际学院 ID。 */
export function previewOrgImport(
  file: File,
  mode: OrgImportMode,
  collegeMappings: Record<string, number> = {},
): Promise<OrgImportPreview> {
  const formData = new FormData()
  formData.append('file', file)
  if (Object.keys(collegeMappings).length) {
    formData.append('collegeMappings', JSON.stringify(collegeMappings))
  }
  return http.post<OrgImportPreview>('/edu/org-import/preview', {
    formData,
    params: { mode },
    timeoutMs: 120_000,
  })
}

/** 提交：整批事务导入。 */
export function commitOrgImport(
  file: File,
  mode: OrgImportMode,
  collegeMappings: Record<string, number> = {},
): Promise<OrgImportResult> {
  const formData = new FormData()
  formData.append('file', file)
  if (Object.keys(collegeMappings).length) {
    formData.append('collegeMappings', JSON.stringify(collegeMappings))
  }
  return http.post<OrgImportResult>('/edu/org-import/commit', {
    formData,
    params: { mode },
    timeoutMs: 120_000,
  })
}
