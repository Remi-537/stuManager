/** 验证加密通道统一提示，保留重试边界与普通业务错误。 */
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { webcrypto } from 'node:crypto'
import ts from 'typescript'

const message = '后台服务异常，请联系辅导员'
const compile = path => ts.transpileModule(readFileSync(new URL(path, import.meta.url), 'utf8'), {
  compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 },
}).outputText
const transportSource = compile('../../src/api/transportCrypto.ts')
const httpSource = compile('../../src/api/http.ts')
function transport(fetchStub, crypto = webcrypto) {
  const module = { exports: {} }
  new Function('require', 'module', 'exports', 'fetch', 'globalThis', transportSource)(
    () => ({ API_BASE: '/api' }), module, module.exports, fetchStub, { crypto })
  return module.exports
}
function http(fetchStub, overrides = {}) {
  const module = { exports: {} }
  const session = { sessionId: 'test-session' }
  const crypto = {
    TRANSPORT_ERROR_MESSAGE: message,
    ensureCryptoSession: async () => session,
    sealRequest: async () => ({ session, aad: 'test-aad', headers: {}, body: null }),
    openResponse: async () => null,
    invalidateCryptoSession: () => {},
    ...overrides,
  }
  new Function('require', 'module', 'exports', 'fetch', httpSource)(name => {
    if (name === './transportCrypto') return crypto
    return { API_BASE: '/api', MAX_PAGE_SIZE: 100 }
  }, module, module.exports, fetchStub)
  return module.exports
}
const result = (code, msg) => new Response(JSON.stringify({ code, msg }), { headers: { 'Content-Type': 'application/json' } })
let passed = 0
async function test(name, run) { await run(); passed++; console.log(`通过：${name}`) }
await test('握手网络错误、非 JSON 和服务端错误均显示统一提示', async () => {
  for (const fetchStub of [async () => { throw new Error('测试断网') }, async () => new Response('错误页'), async () => result(500, '内部加密会话原因')]) {
    await assert.rejects(transport(fetchStub).ensureCryptoSession(), { message })
  }
  await assert.rejects(transport(null, {}).ensureCryptoSession(), { message })
})
await test('错误的加密响应不暴露内部格式信息', async () => {
  const response = new Response('{}', { headers: { 'X-Crypto-Encrypted': '1' } })
  await assert.rejects(transport(null).openResponse(response, {}, 'aad'), { message })
})
await test('原生加密异常不会直接展示给用户', async () => {
  const api = http(null, { ensureCryptoSession: async () => { throw new Error('内部密钥原因') } })
  await assert.rejects(api.http.get('/students'), { message })
})
await test('失效会话只重试一次，不触发退出登录', async () => {
  let calls = 0, logouts = 0
  const api = http(async () => { calls++; return result(1004, '内部会话已过期') })
  api.setUnauthorizedHandler(() => { logouts++ })
  await assert.rejects(api.http.get('/students'), { message })
  assert.equal(calls, 2)
  assert.equal(logouts, 0)
})
await test('密文校验失败不重试，仍保留原有业务错误码', async () => {
  let calls = 0
  const api = http(async () => { calls++; return result(1005, '内部密文原因') })
  await assert.rejects(api.http.get('/students'), error => error.code === 1005 && error.message === message)
  assert.equal(calls, 1)
})
await test('响应解密失败不重试，避免重复提交业务', async () => {
  let calls = 0
  const api = http(async () => { calls++; return result(200, '') }, { openResponse: async () => { throw new Error('内部解密原因') } })
  await assert.rejects(api.http.post('/students', { data: { name: '测试' } }), { message })
  assert.equal(calls, 1)
})
await test('普通业务错误仍保留原文案', async () => {
  const api = http(async () => result(400, '请先选择学生'))
  await assert.rejects(api.http.get('/students'), { message: '请先选择学生' })
})
console.log(`加密通道提示检查：${passed} 项通过`)
