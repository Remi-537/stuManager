import { test, expect } from '@playwright/test'
import { loginAs } from './helpers'

/**
 * 07 全模块页面巡检（admin 视角）
 * 逐页打开每个已实现模块，断言：页面不白屏、无错误提示、关键元素渲染。
 * 这是"所有模块所有功能"的第一道网——页面级可达性 + 渲染正确性。
 */
const PAGES = [
  { path: '/#/user', name: '用户管理', expect: '新增用户' },
  { path: '/#/role', name: '角色管理', expect: '新增角色' },
  { path: '/#/menu', name: '菜单权限', expect: '用户管理' },
  { path: '/#/college', name: '学院管理', expect: '学院名称' },
  { path: '/#/major', name: '专业管理', expect: '专业名称' },
  { path: '/#/class', name: '班级管理', expect: '班级名称' },
  // 注意：expect 的文案要与页面**当前真实文案**一致（改文案时要同步改这里）。
  // 历史失效案例：学生管理曾期望「建档」，后来按钮改名为「新增学生」；我的消息页没有标题文字。
  { path: '/#/student', name: '学生管理', expect: '新增学生' },
  { path: '/#/approve', name: '请假审批', expect: '查询' },
  { path: '/#/disc', name: '违纪管理', expect: '查询' },
  { path: '/#/aid', name: '资助管理', expect: '资助项目' },
  // 第 49 课：党团管理拆页——/party 只剩"党员管理"（入党流程档案），/league 是新的"团员管理"
  { path: '/#/party', name: '党员管理', expect: '建党团档案' },
  { path: '/#/league', name: '团员管理', expect: '团员档案与入党流程相互独立' },
  { path: '/#/assess', name: '综合素质测评', expect: '测评方案' },
  { path: '/#/award', name: '评奖评优', expect: '奖项管理' },
  { path: '/#/crisis', name: '危机处理', expect: '事件列表' },
  { path: '/#/org', name: '社团学生会管理', expect: '学生会' },   // 第 47 课：树面板改三入口下钻，入口卡恒有"学生会"
  { path: '/#/message', name: '我的消息', expect: '标为已读' },
]

test.describe('07 全模块页面巡检', () => {
  for (const p of PAGES) {
    test(`admin 访问 ${p.name}`, async ({ browser }) => {
      const { context, page } = await loginAs(browser, 'admin')
      const errors = []
      page.on('console', (msg) => { if (msg.type() === 'error') errors.push(msg.text()) })

      await page.goto(p.path)
      // 页面不白屏：主内容区有元素
      await expect(page.locator('.main')).toBeVisible()
      // 关键文案渲染
      await expect(page.locator('.main')).toContainText(p.expect, { timeout: 10_000 })
      // 不出现错误提示（ElMessage.error）
      await page.waitForTimeout(800)
      const errorToast = await page.locator('.el-message--error').count()
      expect(errorToast, `${p.name} 出现错误提示`).toBe(0)

      await context.close()
    })
  }

  test('dean 访问业务模块全部可达', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'dean')
    // 第 49 课：党团拆页 → 党员管理(/party) + 团员管理(/league)
    for (const path of ['/#/student', '/#/approve', '/#/disc', '/#/aid', '/#/party', '/#/league', '/#/assess', '/#/award', '/#/crisis', '/#/org']) {
      await page.goto(path)
      await expect(page.locator('.main')).toBeVisible()
      await expect(page.locator('.el-message--error')).toHaveCount(0)
    }
    await context.close()
  })

  test('student 访问学生端模块全部可达', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'student')
    // 第 49 课：旧 /#/party 学生视角下线 → 我的入党(/my-party) + 我的团员(/my-league)
    for (const path of ['/#/leave', '/#/disc', '/#/aid', '/#/my-party', '/#/my-league', '/#/assess', '/#/award', '/#/org', '/#/my-org', '/#/message']) {
      await page.goto(path)
      await expect(page.locator('.main')).toBeVisible()
      await expect(page.locator('.el-message--error')).toHaveCount(0)
    }
    await context.close()
  })
})
