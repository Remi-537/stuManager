import { test, expect } from '@playwright/test'
import { loginAs, uniq, api, dismissMessages } from './helpers'

/**
 * 04 综合素质测评（dean）
 * 覆盖：指标树渲染、方案列表/启用、结果查询页可达。
 * 方案创建涉及"选叶子指标 + 配权重"，用接口准备数据，界面验证列表与状态流转。
 * 第 43 课"方案院级化"：dean 建方案不带 collegeId 也能成——后端强制落本院（计算机学院 1），
 * 列表"归属学院"列回显本院名，这里顺带断言（admin 参与建方案的选学院步骤由后端 400 兜底，不在本 spec）。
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
    // 第 43 课：接口建方案没传 collegeId，dean 被强制落本院 → 列表学院列应显示"计算机学院"
    await expect(row).toContainText('计算机学院')

    await row.getByRole('button', { name: '启用' }).click()
    // 页面在"权重合计 ≠ 100%"时会先弹一个确认框（提示后端会拒绝）——出现就点确定，
    // 用「最多等 1.5 秒」的方式处理可选弹窗，避免为它多等完整超时
    const box = page.locator('.el-message-box')
    if (await box.waitFor({ state: 'visible', timeout: 1500 }).then(() => true).catch(() => false)) {
      await box.getByRole('button', { name: '确定' }).click()
    }
    // 页面成功提示的文案是「已启用」（不是「启用成功」）——断言要与真实文案一致，
    // 否则改文案就会让用例变红（这类"文案耦合"是 E2E 最常见的失效原因，见 docs/10 规范）
    await expect(page.getByText(/已启用|启用成功/).first()).toBeVisible({ timeout: 10_000 })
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
