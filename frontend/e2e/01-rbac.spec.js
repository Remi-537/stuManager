import { test, expect } from '@playwright/test'
import { ACCOUNTS, EXPECTED_MENUS, loginAs, menuLabels, api } from './helpers'

/**
 * 01 权限矩阵（RBAC 四层防御的端到端验证）
 *
 * ① 前端菜单：不同角色看到的左侧菜单必须与 docs/10 第 4.1 节一致；
 * ② 路由守卫：直接输无权 URL 必须被重定向（不能白屏、不能进入）；
 * ③ 接口鉴权：绕过界面直接调接口必须 403；
 * ④ 登录/退出：登录后进入系统、退出后回到登录页。
 */
test.describe('01 权限矩阵', () => {
  for (const [role, username] of Object.entries(ACCOUNTS)) {
    test(`菜单可见性-${role}`, async ({ browser }) => {
      const { context, page } = await loginAs(browser, role)
      const actual = (await menuLabels(page)).sort()
      const expected = [...EXPECTED_MENUS[role]].sort()
      expect(actual, `角色 ${role} 的菜单集合不符`).toEqual(expected)
      await context.close()
    })
  }

  test('路由守卫-学生直访 /crisis 被拦截', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'student')
    await page.goto('/#/crisis')
    await page.waitForTimeout(1000)
    expect(page.url(), '学生不应停留在 /crisis').not.toContain('#/crisis')
    // 不能白屏：菜单仍然可见
    await expect(page.locator('.menu')).toBeVisible()
    await context.close()
  })

  test('路由守卫-辅导员直访 /user（系统管理）被拦截', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'counselor')
    await page.goto('/#/user')
    await page.waitForTimeout(1000)
    expect(page.url()).not.toContain('#/user')
    await expect(page.locator('.menu')).toBeVisible()
    await context.close()
  })

  test('接口鉴权-学生调危机/系统接口 403', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'student')
    const crisis = await api(page, 'get', '/api-dev/crisis/incident/page?pageNum=1&pageSize=10')
    expect(crisis.code, '学生查危机事件应 403').toBe(403)
    const users = await api(page, 'get', '/api-dev/system/user/list?pageNum=1&pageSize=10')
    expect(users.code, '学生查用户列表应 403').toBe(403)
    await context.close()
  })

  test('接口鉴权-辅导员调危机事件可以（本班范围）', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'counselor')
    const res = await api(page, 'get', '/api-dev/crisis/incident/page?pageNum=1&pageSize=10')
    expect(res.code).toBe(200)
    await context.close()
  })

  test('登录与退出-退出后回到登录页', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'admin')
    await page.getByRole('button', { name: '退出登录' }).click()
    await expect(page.getByPlaceholder('请输入登录账号')).toBeVisible({ timeout: 10_000 })
    await context.close()
  })
})
