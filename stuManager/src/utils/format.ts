/**
 * 时间与文本格式化。
 *
 * 后端契约（docs/12 §通用约定，已实测）：
 *   - LocalDateTime 序列化为 ISO-8601：`2026-09-11T21:41:30`
 *   - 纯日期：`2026-09-10`
 *   - 后端也兼容 `yyyy-MM-dd HH:mm:ss` / `yyyy-MM-dd HH:mm` 入参
 * 展示层负责把 `T` 换成空格（后端不做展示格式化）。
 */

/** ISO 字符串 → 本地展示（`2026-09-11 21:41`）。非法/空值返回兜底文案。 */
export function formatDateTime(value: string | null | undefined, fallback = '—'): string {
  if (!value) return fallback
  const normalized = value.replace('T', ' ')
  // 形如 2026-09-11 21:41:30 → 截到分钟；纯日期原样返回
  const match = normalized.match(/^(\d{4}-\d{2}-\d{2})(?:[ ](\d{2}:\d{2}))?/)
  if (!match) return normalized
  return match[2] ? `${match[1]} ${match[2]}` : match[1]
}

/** ISO 字符串 → 纯日期（`2026-09-11`）。 */
export function formatDate(value: string | null | undefined, fallback = '—'): string {
  if (!value) return fallback
  const match = value.match(/^(\d{4}-\d{2}-\d{2})/)
  return match ? match[1] : value
}

/** 列表用短文本：超过 max 个字符截断并追加省略号。 */
export function truncate(value: string | null | undefined, max = 60): string {
  if (!value) return ''
  const text = value.replace(/\s+/g, ' ').trim()
  return text.length > max ? `${text.slice(0, max)}…` : text
}

/** 数字兜底：null / undefined / NaN → 0（后端数字字段可能缺失）。 */
export function toCount(value: number | null | undefined): number {
  return typeof value === 'number' && Number.isFinite(value) ? value : 0
}

/** 大数缩写，仅用于角标等窄空间：1234 → 999+（保留可读的上限语义）。 */
export function formatBadgeCount(value: number | null | undefined, max = 99): string {
  const count = toCount(value)
  if (count <= 0) return ''
  return count > max ? `${max}+` : String(count)
}

/** 系统管理列表中的 0/空值为正常、1 为停用；学籍状态不得使用此映射。 */
export function enabledStatusText(status: number | null): string {
  return status === 1 ? '停用' : '正常'
}

/** 表单可选数字：空值或非法数字都按未填写处理。活动表单采用 NaN 校验，不使用本函数。 */
export function toNullableNumber(value: string): number | null {
  if (!value.trim()) return null
  const number = Number(value)
  return Number.isFinite(number) ? number : null
}
