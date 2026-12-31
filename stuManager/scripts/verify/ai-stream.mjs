/** 独立验证流式对话与附件接口，不连接真实浏览器、后端或模型。 */
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import ts from 'typescript'

class NetError extends Error {}
class AbortError extends Error {}
class BizError extends Error { constructor(code, message) { super(message); this.code = code } }
const source = readFileSync(new URL('../../src/api/endpoints/ai.ts', import.meta.url), 'utf8')
const compiled = ts.transpileModule(source, { compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 } }).outputText
function adapter(fetchStub, http = {}) {
  const module = { exports: {} }
  new Function('require', 'module', 'exports', 'fetch', compiled)(() => ({ API_BASE: '/api', NetError, AbortError, BizError, http }), module, module.exports, fetchStub)
  return module.exports
}
function response(text, byteSize = 7) {
  const bytes = new TextEncoder().encode(text)
  return new Response(new ReadableStream({ start(controller) {
    for (let i = 0; i < bytes.length; i += byteSize) controller.enqueue(bytes.slice(i, i + byteSize))
    controller.close()
  } }), { headers: { 'content-type': 'text/event-stream' } })
}
const frame = (event, data) => `event: ${event}\r\ndata: ${JSON.stringify(data)}\r\n\r\n`
let passed = 0
async function test(name, run) { await run(); console.log(`PASS ${name}`); passed++ }
await test('UTF-8 split chunks, heartbeat, session, notices, business cards, tool denial and completion', async () => {
  const seen = []
  const text = ': keepalive\r\n\r\n' + frame('session', { conversationId: 'test-id', mode: 'STAFF' })
    + frame('notice', { message: '敏感内容已处理' }) + frame('tool', { id: 't', name: 'query_leave_records', label: '查询请假', status: 'error', summary: '无权限' })
    + frame('business_result', { id: 't', label: '请假', result: { status: 'DENIED_OR_INVALID' } })
    + frame('content', { text: '中文结果，不应乱码。' }) + frame('done', { providerName: '模拟模型', chatModel: 'test', thinking: 'none' })
  const api = adapter(async (_url, options) => { assert.equal(JSON.parse(options.body).conversationId, 'test-id'); return response(text, 1) })
  await api.streamChat({ question: '测试', conversationId: 'test-id' }, {
    onSession: v => seen.push(v.mode), onNotice: v => seen.push(v), onTool: v => seen.push(v.status),
    onBusinessResult: v => seen.push(v.result.status), onContent: v => seen.push(v), onDone: () => seen.push('done'),
  })
  assert.deepEqual(seen, ['STAFF', '敏感内容已处理', 'error', 'DENIED_OR_INVALID', '中文结果，不应乱码。', 'done'])
})
await test('思考状态、公开摘要和工具详情按流顺序交付', async () => {
  const seen = []
  const api = adapter(async (_url, options) => {
    assert.equal(JSON.parse(options.body).regenerateReplyId, 'previous-reply')
    return response(
      frame('reasoning_status', { status: 'running' })
      + frame('reasoning', { text: '公开摘要' })
      + frame('reasoning_status', { status: 'done', durationMs: 145 })
      + frame('tool', { id: 'first', name: 'get_current_time', status: 'running' })
      + frame('tool', { id: 'first', name: 'get_current_time', status: 'done', durationMs: 32, arguments: {}, result: { time: '10:00' } })
      + frame('tool', { id: 'second', status: 'error' })
      + frame('done', { replyId: 'new-reply' }),
    )
  })
  await api.streamChat({ question: '几点了', regenerateReplyId: 'previous-reply' }, {
    onReasoningStatus: (info) => seen.push([`思考-${info.status}`, info.durationMs]),
    onReasoning: (text) => seen.push(text),
    onTool: (tool) => seen.push([tool.id, tool.status, tool.arguments, tool.result]),
    onDone: ({ replyId }) => seen.push(replyId),
  })
  assert.deepEqual(seen, [
    ['思考-running', undefined], '公开摘要', ['思考-done', 145],
    ['first', 'running', undefined, undefined], ['first', 'done', {}, { time: '10:00' }],
    ['second', 'error', undefined, undefined], 'new-reply',
  ])
})
await test('premature EOF is not silently accepted as a successful answer', async () => {
  const api = adapter(async () => response(frame('content', { text: '半段结果' })))
  await assert.rejects(api.streamChat({ question: '测试' }, {}), /提前结束/)
})
await test('business error event is delivered as an explicit terminal error', async () => {
  let message = ''
  const api = adapter(async () => response(frame('error', { message: '权限已变更' })))
  await api.streamChat({ question: '测试' }, { onError: text => { message = text } })
  assert.equal(message, '权限已变更')
})
await test('pre-stream JSON business errors are preserved', async () => {
  const api = adapter(async () => new Response(JSON.stringify({ code: 403, msg: '无权查询' }), { headers: { 'content-type': 'application/json' } }))
  await assert.rejects(api.streamChat({ question: '测试' }, {}), error => error instanceof BizError && error.code === 403)
})
await test('request cancellation produces AbortError', async () => {
  const controller = new AbortController(); controller.abort()
  const api = adapter(async () => { throw new Error('aborted') })
  await assert.rejects(api.streamChat({ question: '测试' }, {}, controller.signal), error => error instanceof AbortError)
})
await test('oversized incomplete event is bounded', async () => {
  const api = adapter(async () => response('data: ' + 'x'.repeat(300_001), 64_000))
  await assert.rejects(api.streamChat({ question: '测试' }, {}), /超过限制/)
})
await test('附件上传携带文件、模型和取消信号，并等待解析完成', async () => {
  const signal = new AbortController().signal
  const file = new File(['# 测试'], '说明.md', { type: 'text/markdown' })
  const api = adapter(null, { post: async (url, options) => {
    assert.equal(url, '/ai/chat/attachments')
    assert.equal(options.formData.get('providerId'), '7')
    assert.equal(options.formData.get('file').name, '说明.md')
    assert.equal(options.signal, signal)
    assert.equal(options.timeoutMs, 170000)
    return { id: 'local-file-id', name: '说明.md', size: file.size }
  } })
  assert.equal((await api.uploadChatAttachment(file, 7, signal)).id, 'local-file-id')
})
await test('首次附件问答可先创建会话，并传递取消信号', async () => {
  const signal = new AbortController().signal
  const api = adapter(null, { post: async (url, options) => {
    assert.equal(url, '/ai/chat/conversations')
    assert.equal(options.signal, signal)
    return 'new-session-id'
  } })
  assert.equal(await api.createChatConversation(signal), 'new-session-id')
})
await test('移除附件只提交应用标识，失败不冒充删除成功', async () => {
  const api = adapter(null, { del: async (url) => {
    assert.equal(url, '/ai/chat/attachments/file%2Fid')
    throw new BizError(403, '无权移除此附件')
  } })
  await assert.rejects(api.deleteChatAttachment('file/id'), /无权移除此附件/)
})
await test('同一会话的连续问答可携带相同附件引用，不伪造历史', async () => {
  const requests = []
  const api = adapter(async (_url, options) => {
    requests.push(JSON.parse(options.body))
    return response(frame('done', {}))
  })
  await api.streamChat({ question: '分析附件', conversationId: 'session-id', attachmentIds: ['local-id'] }, {})
  await api.streamChat({ question: '继续核对原文', conversationId: 'session-id', attachmentIds: ['local-id'] }, {})
  assert.deepEqual(requests[0].attachmentIds, ['local-id'])
  assert.deepEqual(requests[1].attachmentIds, ['local-id'])
  assert.equal(requests[1].conversationId, 'session-id')
  assert.equal(requests[1].history, undefined)
})

// 无需后端，直接验证共享的滚动位置判断。
const scrollSource = readFileSync(new URL('../../src/utils/chatScroll.ts', import.meta.url), 'utf8')
const scrollModule = { exports: {} }
new Function('module', 'exports', ts.transpileModule(scrollSource, { compilerOptions: { module: ts.ModuleKind.CommonJS } }).outputText)(scrollModule, scrollModule.exports)
const { isNearChatBottom } = scrollModule.exports
assert.equal(isNearChatBottom({ scrollHeight: 1200, clientHeight: 400, scrollTop: 800 }), true)
assert.equal(isNearChatBottom({ scrollHeight: 1200, clientHeight: 400, scrollTop: 750 }), true)
assert.equal(isNearChatBottom({ scrollHeight: 1200, clientHeight: 400, scrollTop: 200 }), false)
assert.equal(isNearChatBottom({ scrollHeight: 200, clientHeight: 400, scrollTop: 0 }), true)
console.log('PASS chat scroll: bottom following, reading older messages and short content')

// 直接执行组件脚本验证附件状态，不引入新的浏览器测试依赖。
const vue = await import('vue')
function attachmentFixture() {
  const uploaded = [], removed = [], revoked = [], notices = [], requests = []
  let deleteFails = false
  let successReplyId = null
  const uiApi = {
    uploadChatAttachment: async file => { uploaded.push(file.name); return { id: `file-${uploaded.length}`, name: file.name, size: file.size } },
    createChatConversation: async () => 'session-id',
    listAiHistory: async () => [],
    saveAiHistoryDisplay: async () => {},
    streamChat: async (payload, handlers) => {
      requests.push(payload)
      handlers.onSession({ conversationId: 'session-id', mode: 'PUBLIC' })
      if (successReplyId) {
        handlers.onContent(`回答 ${successReplyId}`)
        handlers.onDone({ replyId: successReplyId })
      } else {
        handlers.onError('测试回答失败')
      }
    },
    deleteChatAttachment: async id => { if (deleteFails) throw new Error('移除失败'); removed.push(id) },
  }
  const component = readFileSync(new URL('../../src/layouts/AiAssistant.vue', import.meta.url), 'utf8').match(/<script setup lang="ts">([\s\S]*?)<\/script>/)[1]
  const expose = '\nexports.fixture = { options, providerId, attachmentSupported, chatAttachments, draftAttachments, attachmentDialog, imageLightbox, openChatAttachment, messages, input, send, regenerate, fileDragActive, streaming, canSend, addAttachments, onFileDragEnter, onFileDragLeave, onFileDrop, onFileDragOver, discardAttachment, clearAttachments };'
  const output = ts.transpileModule(component + expose, { compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 } }).outputText
  const mod = { exports: {} }
  const requireStub = name => {
    if (name === 'vue') return { ...vue, onBeforeUnmount: () => {}, watch: () => {} }
    if (name === '@/stores/user') return { useUserStore: () => ({ user: { id: 1 }, roles: [], perms: [] }) }
    if (name === '@/api/http') return { AbortError, BizError }
    if (name === '@/api/endpoints/ai') return uiApi
    if (name === '@/composables/useAiVoice') return {
      useAiVoice: () => ({ microphone: vue.ref('idle'), reading: vue.ref(null), stopReading() {}, cancelRecording() {} }),
    }
    if (name === '@/composables/useToast') return { useToast: () => ({ info: text => notices.push(text), error: text => notices.push(text) }) }
    return {}
  }
  const windowStub = { sessionStorage: { removeItem() {} }, addEventListener() {}, removeEventListener() {} }
  new Function('require', 'module', 'exports', 'window', 'document', 'URL', output)(requireStub, mod, mod.exports, windowStub, {}, {
    createObjectURL: () => 'blob:attachment-preview', revokeObjectURL: value => revoked.push(value),
  })
  const ui = mod.exports.fixture
  ui.options.value = [{ id: 1, chatModel: 'current-vision-model', apiType: 'CHAT_COMPLETIONS' }]
  ui.providerId.value = 1
  return { ui, uploaded, removed, revoked, notices, requests, failDelete: value => { deleteFails = value }, setReply: value => { successReplyId = value } }
}
await test('末轮重新生成失败保留旧回答，成功后原位更新', async () => {
  const { ui, requests, setReply } = attachmentFixture()
  setReply('first')
  await ui.send('查询当前时间')
  const first = ui.messages.value[1]
  setReply(null)
  await ui.regenerate(first)
  assert.equal(ui.messages.value[1].content, '回答 first')
  assert.equal(requests[1].regenerateReplyId, 'first')

  setReply('second')
  await ui.regenerate(ui.messages.value[1])
  assert.equal(requests[2].conversationId, 'session-id')
  assert.equal(ui.messages.value.length, 2)
  assert.equal(ui.messages.value[1].id, first.id)
  assert.equal(ui.messages.value[1].replyId, 'second')
  assert.equal(ui.messages.value[1].content, '回答 second')
})
await test('当前普通聊天模型直接支持附件，不再限制模型名称', async () => {
  const { ui, uploaded } = attachmentFixture()
  assert.equal(ui.attachmentSupported.value, true)
  ui.addAttachments([new File(['# 说明'], '说明.md')])
  assert.equal(ui.canSend.value, false)
  await Promise.resolve()
  assert.deepEqual(uploaded, ['说明.md'])
  assert.equal(ui.chatAttachments.value[0].status, 'ready')
  assert.equal(ui.canSend.value, true)
})
await test('文件拖入支持嵌套进出，放下上传；普通文本拖动不被拦截', async () => {
  const { ui, uploaded } = attachmentFixture()
  let prevented = 0
  const event = { dataTransfer: { types: ['Files'], files: [new File(['内容'], '拖拽.md')] }, preventDefault: () => { prevented++ } }
  ui.onFileDragEnter(event); ui.onFileDragEnter(event); ui.onFileDragLeave(event)
  assert.equal(ui.fileDragActive.value, true)
  ui.onFileDrop(event)
  await Promise.resolve()
  assert.equal(ui.fileDragActive.value, false)
  assert.deepEqual(uploaded, ['拖拽.md'])
  const before = prevented
  ui.onFileDragOver({ dataTransfer: { types: ['text/plain'] }, preventDefault: () => { prevented++ } })
  assert.equal(prevented, before)
})
await test('图片删除失败保留卡片，成功移除才释放缩略图', async () => {
  const fixture = attachmentFixture(), { ui, revoked, removed } = fixture
  ui.addAttachments([new File(['图片'], '图片.png', { type: 'image/png' })])
  await Promise.resolve()
  const item = ui.chatAttachments.value[0]
  fixture.failDelete(true)
  await ui.discardAttachment(item)
  assert.equal(ui.chatAttachments.value.length, 1)
  assert.equal(item.status, 'ready')
  assert.deepEqual(revoked, [])
  fixture.failDelete(false)
  await ui.discardAttachment(item)
  assert.equal(ui.chatAttachments.value.length, 0)
  assert.deepEqual(removed, ['file-1'])
  assert.deepEqual(revoked, ['blob:attachment-preview'])
})
await test('生成中不接收拖入文件，清空释放已有附件和预览', async () => {
  const { ui, uploaded, revoked } = attachmentFixture()
  ui.streaming.value = true
  ui.addAttachments([new File(['内容'], '文档.md')])
  assert.equal(uploaded.length, 0)
  ui.streaming.value = false
  ui.addAttachments([new File(['图片'], '图片.png')])
  await Promise.resolve()
  ui.clearAttachments()
  assert.equal(ui.chatAttachments.value.length, 0)
  assert.deepEqual(revoked, ['blob:attachment-preview'])
})
await test('点击发送立即清空附件，不等待后台事件，失败后仍可继续追问', async () => {
  const { ui, requests, uploaded, revoked, removed } = attachmentFixture()
  ui.addAttachments([new File(['图片'], '图片.png')])
  await Promise.resolve()
  ui.input.value = '这个是什么'
  const sending = ui.send()
  assert.equal(ui.draftAttachments.value.length, 0)
  assert.equal(requests.length, 0)
  assert.equal(ui.messages.value[0].attachments[0].file.name, '图片.png')
  await sending
  assert.equal(ui.chatAttachments.value.length, 1)
  assert.equal(ui.canSend.value, false)
  assert.deepEqual(revoked, [])
  assert.equal(ui.messages.value[0].attachments[0].preview, 'blob:attachment-preview')
  assert.deepEqual(removed, [])
  ui.input.value = '继续核对原文件'
  await ui.send()
  assert.equal(uploaded.length, 1)
  assert.deepEqual(requests[1].attachmentIds, requests[0].attachmentIds)
  assert.equal(requests[1].conversationId, 'session-id')
})
await test('草稿和已发送标题预览同一原文件，清空时关闭预览', async () => {
  const { ui } = attachmentFixture()
  const opened = []; let closed = 0
  ui.attachmentDialog.value = { openLocal: async file => { opened.push(file) }, close: () => { closed++ } }
  const file = new File(['# 文件内容'], '说明.md')
  ui.addAttachments([file]); await Promise.resolve()
  ui.openChatAttachment(ui.draftAttachments.value[0])
  ui.input.value = '分析文件'; await ui.send()
  ui.openChatAttachment(ui.messages.value[0].attachments[0])
  assert.deepEqual(opened, [file, file])
  ui.clearAttachments()
  assert.equal(closed, 1)
})

await test('聊天图片只打开灯箱，文档保持原预览，清空会话同时关闭灯箱', async () => {
  const { ui } = attachmentFixture()
  const images = [], documents = []; let closed = 0
  ui.imageLightbox.value = { openLocal: file => images.push(file), close: () => { closed++ } }
  ui.attachmentDialog.value = { openLocal: file => documents.push(file), close: () => {} }
  const picture = new File(['图片'], '照片.png')
  const document = new File(['文本'], '说明.md')
  ui.addAttachments([picture, document]); await Promise.resolve()
  ui.openChatAttachment(ui.chatAttachments.value[0]); ui.openChatAttachment(ui.chatAttachments.value[1])
  assert.deepEqual(images, [picture]); assert.deepEqual(documents, [document])
  ui.clearAttachments(); assert.equal(closed, 1)
})

// 预览直接读取原文件；文本不执行 HTML，关闭后释放临时地址。
function previewFixture() {
  const source = readFileSync(new URL('../../src/components/FilePreviewDialog.vue', import.meta.url), 'utf8').match(/<script setup lang="ts">([\s\S]*?)<\/script>/)[1]
  const output = ts.transpileModule(source + '\nexports.state = { kind, state, textContent, textTruncated, imageZoom, zoomImage, onClosed, file };', { compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 } }).outputText
  const module = { exports: {} }, revoked = []
  let methods, urls = 0
  new Function('require', 'module', 'exports', 'defineExpose', 'URL', output)(name => name === 'vue' ? { ...vue, onBeforeUnmount: () => {} } : {}, module, module.exports, value => { methods = value }, {
    createObjectURL: () => `blob:preview-${++urls}`, revokeObjectURL: url => revoked.push(url),
  })
  return { ...methods, ...module.exports.state, revoked }
}
await test('Markdown 本地预览保留原文，切换与关闭会释放地址', async () => {
  const ui = previewFixture()
  await ui.openLocal(new File(['# 标题\n<script>测试内容</script>'], '说明.md'))
  assert.equal(ui.kind.value, 'text'); assert.equal(ui.state.value, 'ready')
  assert.equal(ui.textContent.value, '# 标题\n<script>测试内容</script>')
  await ui.openLocal(new File(['下一文件'], '说明.txt'))
  assert.deepEqual(ui.revoked, ['blob:preview-1'])
  ui.onClosed()
  assert.deepEqual(ui.revoked, ['blob:preview-1', 'blob:preview-2'])
  assert.equal(ui.file.value, null)
})
await test('大文本预览限制体积，图片缩放可复位且有边界', async () => {
  const ui = previewFixture()
  await ui.openLocal(new File(['a'.repeat(300000)], '大文件.md'))
  assert.equal(ui.textTruncated.value, true)
  assert.equal(ui.textContent.value.length, 256 * 1024)
  await ui.openLocal(new File(['图片'], '图片.webp'))
  assert.equal(ui.kind.value, 'image')
  ui.zoomImage(10); assert.equal(ui.imageZoom.value, 4)
  ui.zoomImage(-10); assert.equal(ui.imageZoom.value, 0.25)
  ui.onClosed(); assert.equal(ui.imageZoom.value, 1)
})
console.log(`${passed} AI stream and attachment runtime tests passed`)
