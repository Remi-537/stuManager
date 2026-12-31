import { http } from '../http'
import type { PageResult } from '../types'
import type { HeatCell } from '@/utils/heatmap'

export interface AuditRecord {
  id: number
  module: string
  action: string
  username: string | null
  method: string | null
  params: string | null
  ip: string | null
  result: number
  errorMsg: string | null
  costTime: number | null
  createTime: string
}

export type AuditRange = '24h' | '7d' | '30d'

export interface TimelineBlock {
  startSec: number
  endSec: number
  count: number
  failed: number
  maxCost: number
}

interface AuditStats {
  trend: { bucket: string; total: number; failed: number }[]
  heat: HeatCell[]
  timeline: (Omit<TimelineBlock, 'endSec'> & { module: string })[]
  nowSec: number
}

export function fetchAuditPage(params: {
  pageNum: number
  pageSize: number
  keyword: string
  result: number | undefined
  loginOnly: boolean
  operationOnly: boolean
}): Promise<PageResult<AuditRecord>> {
  return http.get('/system/operlog/page', { params, silent: true })
}

export function fetchAuditStats(range: AuditRange, loginOnly: boolean): Promise<AuditStats> {
  return http.get('/system/operlog/statistics', { params: { range, loginOnly, operationOnly: !loginOnly }, silent: true })
}
