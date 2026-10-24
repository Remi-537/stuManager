import { formatDateTime } from './format'

import type { NoticeVO } from '@/api/types'

export interface NoticeFileLike {
  name: string
  url: string
}

function withQuery(url: string, params: Record<string, string>): string {
  const query = Object.entries(params)
    .map(([key, value]) => `${key}=${encodeURIComponent(value)}`)
    .join('&')
  return `${url}${url.includes('?') ? '&' : '?'}${query}`
}

export function isImageFile(file: NoticeFileLike): boolean {
  return /\.(jpe?g|png|gif)$/i.test(file.name || file.url)
}

export function isPdfFile(file: NoticeFileLike): boolean {
  return /\.pdf$/i.test(file.name || file.url)
}

export function isPreviewable(file: NoticeFileLike): boolean {
  return isImageFile(file) || isPdfFile(file)
}

/** 图片默认内联；PDF 需显式 inline=1 才在浏览器内打开（后端默认仍按附件下载）。 */
export function previewUrl(file: NoticeFileLike): string {
  return isPdfFile(file) ? withQuery(file.url, { inline: '1' }) : file.url
}

/** download=1 强制下载，并让 Content-Disposition 回填原始文件名。 */
export function downloadUrl(file: NoticeFileLike): string {
  return withQuery(file.url, { download: '1', name: file.name })
}

export function formatFileSize(size: number | null | undefined): string {
  const value = typeof size === 'number' && Number.isFinite(size) && size > 0 ? size : 0
  if (value < 1024) return `${Math.round(value)} B`
  const units = ['KB', 'MB', 'GB']
  let scaled = value / 1024
  let index = 0
  while (scaled >= 1024 && index < units.length - 1) {
    scaled /= 1024
    index += 1
  }
  return `${scaled >= 10 ? Math.round(scaled) : scaled.toFixed(1)} ${units[index]}`
}

export function fileExt(name: string): string {
  const dot = name.lastIndexOf('.')
  return dot > 0 ? name.slice(dot + 1).toUpperCase().slice(0, 4) : 'FILE'
}

/** 撤回后后端仍保留历史发布时间，但状态为草稿时应显示“未发布”。 */
export function displayPublishTime(row: NoticeVO): string {
  return row.status === 1 ? formatDateTime(row.publishTime, '未发布') : '未发布'
}
