/** 后端日期时间转为 datetime-local 输入值。 */
export function toLocalInput(value: string | null | undefined): string {
  if (!value) return ''
  return value.replace(' ', 'T').slice(0, 16)
}

/** datetime-local 输入值补齐秒。 */
export function fromLocalInput(value: string): string {
  if (!value) return ''
  return value.length === 16 ? `${value}:00` : value
}
