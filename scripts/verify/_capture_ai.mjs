// 采集 AI 助手与知识库/模型管理页面截图
import fs from 'node:fs'
import path from 'node:path'
import { chromium } from 'playwright-core'

const OUT = process.argv[2] || 'D:/Remi/Desktop/DocumentInDesktop/document/大学资料/2027届 开题材料/_work/ai_shots'
fs.mkdirSync(OUT, { recursive: true })

const browser = await chromium.launch({ channel: 'chrome', headless: true })
const page = await browser.newPage({ viewport: { width: 1440, height: 900 }, deviceScaleFactor: 1 })
page.on('console', (m) => { if (m.type() === 'error') console.log('console:', m.text().slice(0, 200)) })

async function shot(name) {
  await page.waitForTimeout(600)
  await page.screenshot({ path: path.join(OUT, name + '.png') })
  console.log('shot', name)
}

await page.goto('http://localhost:5173/login', { waitUntil: 'networkidle' })
await page.fill('input[placeholder*="学生"]', 'admin')
await page.fill('input[type="password"]', '123456')
await page.click('button[type="submit"]')
await page.waitForURL(/dashboard/, { timeout: 30000 })
console.log('logged in, url =', page.url())

// 查询 AI 配置与知识库情况
const info = await page.evaluate(async () => {
  const get = async (u) => {
    try {
      const r = await fetch(u, { credentials: 'include' })
      return await r.json()
    } catch (e) {
      return { error: String(e) }
    }
  }
  return {
    providers: await get('/api-dev/ai/providers/options'),
    knowledge: await get('/api-dev/ai/knowledge?pageNum=1&pageSize=10'),
  }
})
console.log('INFO', JSON.stringify(info, null, 2).slice(0, 3000))
await shot('01-dashboard')

// 打开智能助手
await page.click('button[aria-label="打开智能助手"]')
await page.waitForTimeout(1000)
await shot('02-ai-empty')

// 提问并等待流式回答
const ask = '学校请假超过三天需要谁审批？需要哪些材料？'
await page.fill('textarea[aria-label="输入问题"]', ask)
await page.click('button[aria-label="发送"]')
// 等停止按钮消失（生成结束）或超时
try {
  await page.waitForFunction(() => !document.querySelector('button[aria-label="停止生成"]'), { timeout: 60000 })
} catch (e) {
  console.log('stream timeout')
}
await page.waitForTimeout(1500)
await shot('03-ai-answer')

// 知识库管理
await page.goto('http://localhost:5173/#/ai-knowledge', { waitUntil: 'networkidle' })
await page.waitForTimeout(1200)
await shot('04-ai-knowledge')

// 模型管理
await page.goto('http://localhost:5173/#/ai-model', { waitUntil: 'networkidle' })
await page.waitForTimeout(1200)
await shot('05-ai-model')

await browser.close()
console.log('done')
