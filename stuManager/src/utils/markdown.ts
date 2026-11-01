/**
 * 轻量 Markdown 渲染（面向大模型输出，零依赖）。
 *
 * 【为什么不用 marked / markdown-it】
 * 对话只需要「标题 / 粗体 / 斜体 / 列表 / 代码 / 链接」这几类；
 * 自写一遍反而更可控，也不会把第三方包的体积带进主 chunk。
 *
 * 【安全】先整体转义 HTML，再在已转义文本上插入受控标签；
 * 链接只允许 http/https，禁止 javascript: 等协议。模型输出不会执行任何脚本。
 */
export function renderMarkdown(source: string): string {
  if (!source) return ''

  const normalized = source.replace(/\r\n?/g, '\n')

  // 1) 先把代码块抽走，避免其中内容被当成 Markdown 再处理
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

  // 4) 还原代码块
  text = text.replace(/MDCODE(\d+)TOKEN/g, (_whole, index: string) => codeBlocks[Number(index)] ?? '')

  // 5) 行级结构：标题 / 列表 / 段落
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

  for (const rawLine of lines) {
    const line = rawLine.trimEnd()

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

/** HTML 转义：先处理 `&`，避免二次转义 */
function escapeHtml(value: string): string {
  return value
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}
