/**
 * 活动页共享常量与小工具。
 *
 * 【为什么筛选器文案写在前端】
 * 后端没有"活动状态/类别下拉"接口，筛选器必须有一份稳定选项；
 * 但**列表行内的文案仍然只用后端返回的 statusText/categoryText**，不在前端翻译数据。
 */
import type { ActivityVO } from '@/api/endpoints/activity'

export const CATEGORY_OPTIONS = [
  { value: 1, label: '文体艺术' },
  { value: 2, label: '学术创新' },
  { value: 3, label: '实习创业' },
  { value: 4, label: '道德修养' },
  { value: 5, label: '技能培训' },
  { value: 6, label: '身心发展' },
  { value: 7, label: '社会工作' },
  { value: 8, label: '志愿服务' },
  { value: 9, label: '其它' },
] as const

export const STATUS_OPTIONS = [
  { value: 0, label: '草稿' },
  { value: 1, label: '报名中' },
  { value: 2, label: '报名结束' },
  { value: 3, label: '进行中' },
  { value: 4, label: '已结束' },
  { value: 5, label: '已取消' },
] as const

export const SIGNUP_STATUS_OPTIONS = [
  { value: 1, label: '已报名' },
  { value: 2, label: '已取消' },
  { value: 3, label: '已签到' },
  { value: 4, label: '已签退' },
] as const

/** 可编辑：只有草稿 / 报名中。 */
export function canEdit(activity: ActivityVO): boolean {
  return activity.status === 0 || activity.status === 1
}

/** 可发布：只有草稿。 */
export function canPublish(activity: ActivityVO): boolean {
  return activity.status === 0
}

/** 可取消：任意非终态（已结束 / 已取消不能取消）。 */
export function canCancel(activity: ActivityVO): boolean {
  return activity.status !== 4 && activity.status !== 5
}

/** 可删除：草稿 / 已取消（软删入回收站）。 */
export function canDelete(activity: ActivityVO): boolean {
  return activity.status === 0 || activity.status === 5
}

/** 状态色调：0 草稿灰、1 报名中品牌色、2/3 进行中信息色、4 已结束灰、5 已取消危险色。 */
export function statusTone(status: number): 'neutral' | 'brand' | 'info' | 'danger' {
  if (status === 1) return 'brand'
  if (status === 2 || status === 3) return 'info'
  if (status === 5) return 'danger'
  return 'neutral'
}

/** ISO 字符串 → `<input type="datetime-local">` 需要的 `YYYY-MM-DDTHH:mm`。 */
export function toLocalInput(value: string | null | undefined): string {
  if (!value) return ''
  return value.replace(' ', 'T').slice(0, 16)
}

/** `<input type="datetime-local">` 的值 → 后端可解析的 ISO（补秒）。 */
export function fromLocalInput(value: string): string {
  if (!value) return ''
  return value.length === 16 ? `${value}:00` : value
}

/** 空串 / null → null，其余转数字；非法数字返回 NaN 由调用方判断。 */
export function toNumberOrNull(value: string | number): number | null {
  // `<input type="number">` 的 v-model 会被 Vue 自动转成 number，这里要能同时接住两种类型
  if (typeof value === 'number') return Number.isFinite(value) ? value : NaN
  const text = value.trim()
  if (text === '') return null
  const number = Number(text)
  return Number.isFinite(number) ? number : NaN
}

/** BigDecimal 可能是数字或字符串，统一展示成短文本。 */
export function formatPu(value: number | string | null | undefined): string {
  if (value === null || value === undefined || value === '') return '0'
  const number = Number(value)
  if (!Number.isFinite(number)) return String(value)
  return Number.isInteger(number) ? String(number) : number.toFixed(1)
}

/** 名额展示：0 = 不限。 */
export function capacityText(activity: ActivityVO): string {
  const used = activity.signupCount ?? 0
  const capacity = activity.capacity ?? 0
  return capacity > 0 ? `${used}/${capacity}` : `${used}/不限`
}
