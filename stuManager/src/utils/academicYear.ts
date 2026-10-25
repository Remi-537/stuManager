/** 学年工具：9/1 ~ 次年 8/31，文本形如 2026-2027。 */

export function currentAcademicYear(date = new Date()): string {
  const year = date.getFullYear()
  const start = date.getMonth() + 1 >= 9 ? year : year - 1
  return `${start}-${start + 1}`
}

/** 可选学年：当前学年 + 往前若干年（倒序）。 */
export function academicYearOptions(back = 4, date = new Date()): string[] {
  const current = currentAcademicYear(date)
  const start = Number(current.slice(0, 4))
  return Array.from({ length: back + 1 }, (_, index) => {
    const from = start - index
    return `${from}-${from + 1}`
  })
}
