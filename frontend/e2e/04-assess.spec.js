import { test, expect } from '@playwright/test'
import { loginAs, uniq, api, dismissMessages } from './helpers'

/**
 * 04 综合素质测评（dean）
 * 覆盖：指标树渲染、方案列表/启用、结果查询页可达。
 * 方案创建涉及"选叶子指标 + 配权重"，用接口准备数据，界面验证列表与状态流转。
 */
test.describe('04 综合素质测评', () => {
  test('指标树-两级结构与种子指标', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'dean')
    await page.goto('/#/assess')
    await page.getByRole('tab', { name: '指标维护' }).click()
    await expect(page.locator('.indicator-tree')).toBeVisible({ timeout: 10_000 })
    await expect(page.locator('.indicator-tree')).toContainText('思想品德')
    await expect(page.locator('.indicator-tree')).toContainText('政治表现')
    await context.close()
  })

  test('方案-创建（接口准备）→ 列表可见 → 启用', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'dean')
    const name = uniq('E2E综测方案')
    const res = await api(page, 'post', '/api-dev/assess/scheme', {
      name,
      academicYear: '2025-2026',
      term: 1,
      startDate: '2026-09-01',
      endDate: '2026-09-30',
      indicators: [
        { indicatorId: 11, weight: 50 },
        { indicatorId: 21, weight: 50 },
      ],
    })
    expect(res.code, JSON.stringify(res)).toBe(200)

    await page.goto('/#/assess')
    await page.getByPlaceholder('名称模糊').fill(name)
    await page.getByRole('button', { name: '查询' }).click()
    const row = page.locator('tr', { hasText: name })
    await expect(row).toBeVisible()
    await expect(row).toContainText('草稿')

    await row.getByRole('button', { name: '启用' }).click()
    await expect(page.getByText(/启用成功|操作成功/).first()).toBeVisible({ timeout: 10_000 })
    await dismissMessages(page)
    await page.getByRole('button', { name: '查询' }).click()
    await expect(page.locator('tr', { hasText: name })).toContainText('启用')
    await context.close()
  })

  test('结果查询页-可正常加载', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'dean')
    await page.goto('/#/assess')
    await page.getByRole('tab', { name: '结果查询' }).click()
    await expect(page.getByRole('button', { name: '查询' })).toBeVisible()
    await context.close()
  })
})
