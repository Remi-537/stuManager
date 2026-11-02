/**
 * 轻量 Markdown 渲染（面向大模型输出，零依赖）。
 *
 * 支持：标题 / 粗体 / 斜体 / 列表 / 代码块 / 行内代码 / 链接 / **表格**。
 *
 * 【安全】先整体转义 HTML，再在已转义文本上插入受控标签；
 * 链接只允许 http/https；表格单元格内容同样是已转义文本。模型输出不会执行任何脚本。
 */
export function renderMarkdown(source: string): string {
  if (!source) return ''

  const normalized = source.replace(/\r\n?/g, '\n')

  // 1) 代码块先抽走，避免其中内容被当成 Markdown 再处理
  const codeBlocks: string[] = []
  let text = normalized.replace(/```([a-zA-Z0-9_+#.-]*)\n?([\s\S]*?)```/g, (_whole, _lang, code: string) => {
    const index = codeBlocks.length
    codeBlocks.push(`<pre class="md-pre"><code>${escapeHtml(code.replace(/\n$/, ''))}</code></pre>`)
    return `\n\nMDCODE${index}TOKEN\n\n`
  })

  // 2) 整体转义，后续只插入白名单标签
  text = escapeHtml(text)

  // 3) 行内语法
  text = text
    .replace(/`([^`\n]+)`/g, '<code class="md-inline">$1</code>')
    .replace(/\*\*([^*\n]+)\*\*/g, '<strong>$1</strong>')
    .replace(/(^|[^*])\*([^*\n]+)\*/g, '$1<em>$2</em>')
    .replace(
      /\[([^\]]+)\]\((https?:\/\/[^\s)]+)\)/g,
      '<a href="$2" target="_blank" rel="noopener noreferrer">$1</a>',
    )
    // 引用编号 [1] → 圈数字（data-cite 供面板做悬浮提示与预览）
    .replace(
      /\[(\d{1,2})\]/g,
      '<span class="md-cite" data-cite="$1" role="button" tabindex="0">$1</span>',
    )

  // 4) 还原代码块
  text = text.replace(/MDCODE(\d+)TOKEN/g, (_whole, index: string) => codeBlocks[Number(index)] ?? '')

  // 5) 行级结构：标题 / 列表 / 表格 / 段落
  return buildBlocks(text)
}

function buildBlocks(text: string): string {
  const lines = text.split('\n')
  const out: string[] = []
  let paragraph: string[] = []
  let list: { type: 'ul' | 'ol'; items: string[] } | null = null

  const flushParagraph = (): void => {
    if (paragraph.length) {
      out.push(`<p>${paragraph.join('<br>')}</p>`)
      paragraph = []
    }
  }
  const flushList = (): void => {
    if (list) {
      const items = list.items.map((item) => `<li>${item}</li>`).join('')
      out.push(`<${list.type}>${items}</${list.type}>`)
      list = null
    }
  }

  for (let i = 0; i < lines.length; i++) {
    const line = lines[i].trimEnd()

    if (!line.trim()) {
      flushParagraph()
      flushList()
      continue
    }

    // 代码块整体输出（已是 HTML）
    if (line.startsWith('<pre')) {
      flushParagraph()
      flushList()
      out.push(line)
      continue
    }

    // 表格：连续以 | 开头的行，且第二行是分隔行
    if (line.trim().startsWith('|')) {
      const tableLines: string[] = []
      let cursor = i
      while (cursor < lines.length && lines[cursor].trim().startsWith('|')) {
        tableLines.push(lines[cursor].trim())
        cursor++
      }
      if (tableLines.length >= 2 && isTableSeparator(tableLines[1])) {
        flushParagraph()
        flushList()
        out.push(renderTable(tableLines))
        i = cursor - 1
        continue
      }
      // 不是合法表格（缺少分隔行）→ 按普通文本处理
    }

    // 标题 # ~ ####
    const heading = /^(#{1,4})\s+(.*)$/.exec(line)
    if (heading) {
      flushParagraph()
      flushList()
      const level = heading[1].length
      out.push(`<h${level}>${heading[2]}</h${level}>`)
      continue
    }

    // 有序列表
    const ordered = /^\d+\.\s+(.*)$/.exec(line)
    if (ordered) {
      flushParagraph()
      if (list && list.type !== 'ol') flushList()
      if (!list) list = { type: 'ol', items: [] }
      list.items.push(ordered[1])
      continue
    }

    // 无序列表（- 或 * 或 •）
    const unordered = /^[-*•]\s+(.*)$/.exec(line)
    if (unordered) {
      flushParagraph()
      if (list && list.type !== 'ul') flushList()
      if (!list) list = { type: 'ul', items: [] }
      list.items.push(unordered[1])
      continue
    }

    flushList()
    paragraph.push(line)
  }

  flushParagraph()
  flushList()
  return out.join('')
}

/** 拆分表格行：去掉首尾竖线后按 | 切分 */
function splitRow(line: string): string[] {
  let value = line.trim()
  if (value.startsWith('|')) value = value.slice(1)
  if (value.endsWith('|')) value = value.slice(0, -1)
  return value.split('|').map((cell) => cell.trim())
}

/** 分隔行形如 | --- | :---: | ---: | */
function isTableSeparator(line: string): boolean {
  const cells = splitRow(line)
  if (!cells.length) return false
  return cells.every((cell) => cell === '' || /^:?-{2,}:?$/.test(cell))
}

/** 渲染 GFM 表格；列数按表头对齐，避免模型多/少写一列时错位 */
function renderTable(rows: string[]): string {
  const header = splitRow(rows[0])
  const columns = Math.max(1, header.length)
  const head = header
    .map((cell) => `<th>${cell}</th>`)
    .join('')
  const body = rows.slice(2)
    .map((row) => {
      const cells = splitRow(row)
      const normalized: string[] = []
      for (let i = 0; i < columns; i++) {
        normalized.push(cells[i] ?? '')
      }
      return `<tr>${normalized.map((cell) => `<td>${cell}</td>`).join('')}</tr>`
    })
    .join('')
  return `<div class="md-table-wrap"><table class="md-table"><thead><tr>${head}</tr></thead><tbody>${body}</tbody></table></div>`
}

/** HTML 转义：先处理 `&`，避免二次转义 */
function escapeHtml(value: string): string {
  return value
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}
