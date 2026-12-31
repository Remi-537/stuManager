import MarkdownIt from 'markdown-it'
import hljs from 'highlight.js/lib/core'
import bash from 'highlight.js/lib/languages/bash'
import css from 'highlight.js/lib/languages/css'
import java from 'highlight.js/lib/languages/java'
import javascript from 'highlight.js/lib/languages/javascript'
import json from 'highlight.js/lib/languages/json'
import python from 'highlight.js/lib/languages/python'
import sql from 'highlight.js/lib/languages/sql'
import typescript from 'highlight.js/lib/languages/typescript'
import xml from 'highlight.js/lib/languages/xml'

const markdown = new MarkdownIt({ html: false, breaks: true })
const escape = markdown.utils.escapeHtml

for (const [name, language] of Object.entries({ bash, css, java, javascript, json, python, sql, typescript, xml })) {
  hljs.registerLanguage(name, language)
}

markdown.validateLink = (url) => /^https?:\/\//i.test(url)
markdown.renderer.rules.link_open = (tokens, index, options, _env, renderer) => {
  if (_env?.summary) return ''
  tokens[index].attrSet('target', '_blank')
  tokens[index].attrSet('rel', 'noopener noreferrer')
  return renderer.renderToken(tokens, index, options)
}
markdown.renderer.rules.link_close = (tokens, index, options, env, renderer) =>
  env?.summary ? '' : renderer.renderToken(tokens, index, options)

// 外部图片保留为可打开的链接，避免消息渲染时自动访问模型提供的地址。
markdown.renderer.rules.image = (tokens, index, options, env, renderer) => {
  const token = tokens[index]
  const label = String(renderer.renderInlineAsText(token.children ?? [], options, env))
  if (env?.summary) return escape(label)
  return `<a href="${escape(String(token.attrGet('src') ?? ''))}" target="_blank" rel="noopener noreferrer">${escape(label || '打开图片')}</a>`
}

markdown.inline.ruler.before('link', 'chatCitation', (state, silent) => {
  if (state.linkLevel > 0 || state.src[state.pos] !== '[') return false
  const match = /^\[(\d{1,2})\](?![([])/.exec(state.src.slice(state.pos, state.pos + 5))
  if (!match) return false
  if (!silent) state.push('chatCitation', '', 0).content = match[1]
  state.pos += match[0].length
  return true
})

markdown.renderer.rules.chatCitation = (tokens, index, _options, env) => {
  const citation = tokens[index].content
  const citationCount = typeof env?.citationCount === 'number' ? env.citationCount : 0
  return Number(citation) <= citationCount && Number(citation) > 0
    ? `<button type="button" class="md-cite" data-cite="${citation}" aria-label="查看引用 ${citation}">${citation}</button>`
    : `[${citation}]`
}

function codeBlock(code: string, language = ''): string {
  const safeLanguage = /^[\w+#.-]{1,32}$/.test(language) ? language : ''
  const highlighted = safeLanguage && hljs.getLanguage(safeLanguage)
    ? hljs.highlight(code, { language: safeLanguage, ignoreIllegals: true }).value
    : escape(code)
  return `<div class="md-code"><div class="md-code__header"><span>${escape(safeLanguage || '纯文本')}</span><button type="button" data-copy-code><svg width="14" height="14" viewBox="0 0 16 16" fill="none" aria-hidden="true"><rect x="5" y="5" width="9" height="9" rx="2" stroke="currentColor"/><path d="M11 5V4a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2v5a2 2 0 0 0 2 2h1" stroke="currentColor"/></svg>复制</button></div><pre class="md-pre"><code>${highlighted}</code></pre></div>`
}

markdown.renderer.rules.fence = (tokens, index, _options, env) => {
  const token = tokens[index]
  if (env?.summary) return `<pre class="md-pre"><code>${escape(token.content)}</code></pre>`
  return codeBlock(token.content, token.info.trim().split(/\s+/)[0])
}
markdown.renderer.rules.code_block = (tokens, index, _options, env) => env?.summary
  ? `<pre class="md-pre"><code>${escape(tokens[index].content)}</code></pre>`
  : codeBlock(tokens[index].content)
markdown.renderer.rules.table_open = () => '<div class="md-table-wrap"><table class="md-table">'
markdown.renderer.rules.table_close = () => '</table></div>'

export function renderMarkdown(source: string, citationCount = 0): string {
  return markdown.render(source, { citationCount })
}

export function renderReasoningMarkdown(source: string): string {
  return markdown.render(source, { summary: true })
}
