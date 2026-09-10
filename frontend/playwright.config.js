import { defineConfig } from '@playwright/test'

/**
 * Playwright 端到端测试配置（第 28 课）。
 *
 * 前置：
 *   1. 后端 mvn spring-boot:run（8080，context-path=/api-dev）
 *   2. 前端 npm run dev（5173，vite 代理 /api-dev → 8080）
 * 运行：
 *   npx playwright test            全部
 *   npx playwright test 01-rbac    只跑权限矩阵
 *   报告：playwright-report/index.html
 */
export default defineConfig({
  testDir: './e2e',
  // 单条超时给足：全链路用例要登录 2~3 个角色（每个都是一次真实 UI 登录 + 菜单加载），
  // 机器一忙（dev server 编译、后端 GC）单条能跑到 40s+，卡 60s 会变成"假红"——
  // 假红比不红更糟：会让人开始无视红灯。给 120s 的余量，真卡住仍然会失败。
  timeout: 120_000,
  expect: { timeout: 10_000 },
  // 单 worker：测试会写真实数据库，并行会互相干扰（数据范围断言尤其敏感）
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL: 'http://localhost:5173',
    headless: true,
    locale: 'zh-CN',
    screenshot: 'only-on-failure',
    video: 'retain-on-failure',
    trace: 'retain-on-failure',
  },
})
