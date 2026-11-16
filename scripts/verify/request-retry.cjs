// node --test scripts/verify/request-retry.cjs
// 直接转译两端真实请求层，在隔离网络桩中验证“已提交但响应坏了”不会重发。
const { test } = require('node:test')
const assert = require('node:assert/strict')
const fs = require('node:fs')
const vm = require('node:vm')
const ts = require('../../stuManager/node_modules/typescript')

function load(client, responses, brokenResponse = false) {
  let sent = 0
  let invalidated = 0
  const session = { sessionId: 'test-session' }
  const crypto = {
    ensureCryptoSession: async () => session,
    invalidateCryptoSession: () => { invalidated++ },
    utf8Encode: s => new TextEncoder().encode(s),
    decodeUtf8: b => new TextDecoder().decode(b),
    sealRequest: async () => ({ session, aad: 'test', body: 'cipher', headers: {} }),
    openResponse: input => {
      if (brokenResponse) throw new Error('invalid GCM tag after server commit')
      return client === 'web' ? null : input
    },
  }
  const filename = client === 'web'
    ? 'stuManager/src/api/http.ts'
    : 'stuManager-WechatApp/miniprogram/utils/request.ts'
  const next = () => {
    const response = responses[Math.min(sent, responses.length - 1)]
    sent++
    return response
  }
  const context = {
    exports: {}, AbortController, setTimeout, clearTimeout, URLSearchParams, TextEncoder, TextDecoder,
    require: name => name.includes('config')
      ? { API_BASE_URL: 'https://invalid.test', REQUEST_TIMEOUT: 1000 }
      : name.includes('base') ? { API_BASE: 'https://invalid.test' }
      : name.includes('types') ? { MAX_PAGE_SIZE: 100 } : crypto,
    fetch: async () => {
      const body = next()
      return { status: 200, text: async () => JSON.stringify(body) }
    },
    wx: { request: opts => opts.success({
      statusCode: 200, data: next(), header: { 'X-Crypto-Encrypted': '1' },
    }) },
  }
  const code = ts.transpileModule(fs.readFileSync(filename, 'utf8'), {
    compilerOptions: { target: ts.ScriptTarget.ES2017, module: ts.ModuleKind.CommonJS },
  }).outputText
  vm.runInNewContext(code, context, { filename })
  return {
    send: method => client === 'web'
      ? context.exports.request(method, '/write', { data: { value: 1 } })
      : context.exports.request({ method, url: '/write', data: { value: 1 } }),
    count: () => sent,
    invalidated: () => invalidated,
  }
}

for (const client of ['web', 'mini']) {
  for (const method of ['POST', 'PUT', 'DELETE']) {
    test(`${client}: ${method} response authentication failure never resends`, async () => {
      const api = load(client, [{ code: 200, data: 42 }], true)
      await assert.rejects(api.send(method), /操作结果未知/)
      assert.equal(api.count(), 1)
      assert.equal(api.invalidated(), 1)
    })
  }
  for (const code of [1003, 1004, 1006]) {
    test(`${client}: pre-business error ${code} can retry once`, async () => {
      const api = load(client, [{ code, msg: 'session expired' }, { code: 200, data: 42 }])
      assert.equal(await api.send('POST'), 42)
      assert.equal(api.count(), 2)
    })
  }
  test(`${client}: repeated pre-business failure stops after one retry`, async () => {
    const api = load(client, [{ code: 1004, msg: 'session expired' }])
    await assert.rejects(api.send('POST'), /加密通道校验失败/)
    assert.equal(api.count(), 2)
  })
  test(`${client}: business rejection is not retried`, async () => {
    const api = load(client, [{ code: 400, msg: 'business failure' }])
    await assert.rejects(api.send('POST'), /business failure/)
    assert.equal(api.count(), 1)
  })
}
