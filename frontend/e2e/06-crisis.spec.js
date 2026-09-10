import { test, expect } from '@playwright/test'
import { loginAs, uniq, api, dismissMessages } from './helpers'

/**
 * 06 危机处理（上报即存 → 处置记录 → 标记已处置 → 总结复盘）
 * 全流程走界面；学生不可见性在 01-rbac 里已覆盖（菜单 + 接口 403）。
 */
test.describe('06 危机处理', () => {
  test('全链路-上报重大事件 → 处置 → 已处置 → 复盘', async ({ browser }) => {
    const dean = await loginAs(browser, 'dean')
    const title = uniq('E2E危机事件')

    // 上报（界面）
    await dean.page.goto('/#/crisis')
    await dean.page.getByRole('button', { name: '上报事件' }).click()
    const reportDlg = dean.page.getByRole('dialog', { name: '上报突发事件' })
    await reportDlg.getByPlaceholder('一句话概括').fill(title)
    // Element Plus 的单选框：真正的 input 是隐藏的（el-radio__original），能点的是外层 .el-radio 标签；
    // 另外 '重大' 是 '特别重大' 的子串，用锚定正则 /^重大$/ 精确匹配这一项
    await reportDlg.locator('.el-radio').filter({ hasText: /^重大$/ }).click()
    await reportDlg.getByPlaceholder('发生了什么、目前状况、已采取的措施').fill('E2E 自动化上报的事件描述')
    await reportDlg.getByRole('button', { name: '立即上报' }).click()
    await expect(dean.page.getByText(/上报成功/)).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)

    // 列表出现 + 状态"待处置"
    await dean.page.getByPlaceholder('标题/编号/学生').fill(title)
    await dean.page.getByRole('button', { name: '查询' }).click()
    const row = dean.page.locator('tr', { hasText: title })
    await expect(row).toBeVisible()
    await expect(row).toContainText('待处置')

    // 添加处置记录（首次自动转"处置中"）
    await row.getByRole('button', { name: '处置记录' }).click()
    const actionDlg = dean.page.getByRole('dialog', { name: '添加处置记录' })
    await actionDlg.getByPlaceholder('做了什么、谁做的').fill('E2E 第一时间到场处置')
    await actionDlg.getByPlaceholder('当前效果/后续安排').fill('现场稳定')
    await actionDlg.getByRole('button', { name: '保存' }).click()
    await expect(dean.page.getByText(/处置记录已保存/)).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)
    await dean.page.getByRole('button', { name: '查询' }).click()
    await expect(dean.page.locator('tr', { hasText: title })).toContainText('处置中')

    // 标记已处置（ElMessageBox.prompt 输入结论）
    await dean.page.locator('tr', { hasText: title }).getByRole('button', { name: '标记已处置' }).click()
    await dean.page.locator('.el-message-box__input input').fill('E2E 处置完成，情况稳定')
    await dean.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
    await expect(dean.page.getByText('已标记处置完成')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)
    await dean.page.getByRole('button', { name: '查询' }).click()
    await expect(dean.page.locator('tr', { hasText: title })).toContainText('已处置')

    // 总结复盘（四个文本框按顺序填）
    await dean.page.locator('tr', { hasText: title }).getByRole('button', { name: '总结复盘' }).click()
    const sumDlg = dean.page.getByRole('dialog', { name: '总结复盘' })
    const areas = sumDlg.locator('textarea')
    await areas.nth(0).fill('E2E 原因分析')
    await areas.nth(1).fill('E2E 处置经过')
    await areas.nth(2).fill('E2E 经验教训')
    await areas.nth(3).fill('E2E 改进措施')
    await sumDlg.getByRole('button', { name: /提交/ }).click()
    await expect(dean.page.getByText(/复盘已提交/)).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)
    await dean.page.getByRole('button', { name: '查询' }).click()
    await expect(dean.page.locator('tr', { hasText: title })).toContainText('已复盘')

    // 详情：时间线 + 复盘内容
    await dean.page.locator('tr', { hasText: title }).getByRole('button', { name: '详情' }).click()
    const detailDlg = dean.page.getByRole('dialog', { name: '事件详情' })
    await expect(detailDlg).toContainText('E2E 第一时间到场处置')
    await expect(detailDlg).toContainText('E2E 原因分析')
    // 关闭详情弹窗：必须在弹窗内部取关闭按钮。
    // 页面里同时存在已关闭但仍在 DOM 里的隐藏 dialog，用 .last() 会选中隐藏那个（点不动）。
    await detailDlg.locator('.el-dialog__headerbtn').click()
    await expect(detailDlg).toBeHidden()

    // 统计页：总数与分组
    await dean.page.getByRole('tab', { name: '统计分析' }).click()
    await expect(dean.page.getByText('事件总数')).toBeVisible()
    await expect(dean.page.getByText('按类型分布')).toBeVisible()

    // 清理：删除本次事件（含处置/总结）
    const page = await api(dean.page, 'get', `/api-dev/crisis/incident/page?keyword=${encodeURIComponent(title)}&pageNum=1&pageSize=5`)
    const incidentId = page.data.records[0]?.id
    expect(incidentId).toBeTruthy()
    // 危机事件无删除接口（审计数据），交给 e2e/cleanup.sql 统一清理
    await dean.context.close()
  })

  test('学生端-危机菜单不可见且接口 403（双保险）', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'student')
    const labels = await page.locator('.menu .el-menu-item').allTextContents()
    expect(labels.join('')).not.toContain('危机处理')
    const res = await api(page, 'get', '/api-dev/crisis/incident/page?pageNum=1&pageSize=10')
    expect(res.code).toBe(403)
    await context.close()
  })
})
