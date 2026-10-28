/**
 * 初始密码清单导出（CSV）。
 *
 * 带 UTF-8 BOM，Excel 双击打开中文不乱码；所有单元格加引号并转义，
 * 避免含逗号/引号/换行的值破坏列结构。
 */
export function saveCredentialCsv(filename: string, header: string[], rows: string[][]): void {
  const cell = (value: string) => `"${value.replace(/"/g, '""')}"`
  const lines = [header.map(cell).join(','), ...rows.map((row) => row.map(cell).join(','))]
  const blob = new Blob(['\ufeff' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  URL.revokeObjectURL(url)
}
