import { test, expect } from '@playwright/test'
import { loginAs, uniq, api } from './helpers'

/**
 * 03 请假模块（学生申请 → 辅导员审批 → 销假入口）
 * 说明：日期控件（el-date-picker）在 E2E 里输入不稳定，申请单用接口准备（arrange），
 * 界面负责"展示 + 审批"（act + assert）——这是 E2E 的常规分工。
 */
test.describe('03 请假', () => {
  test('学生提交 → 辅导员同意（阈值内一级审批）', async ({ browser }) => {
    const reason = uniq('E2E请假事由')
    const student = await loginAs(browser, 'student')
    const res = await api(student.page, 'post', '/api-dev/leave/apply', {
      leaveType: 'personal',
      startTime: '2026-09-10T08:00:00',
      endTime: '2026-09-11T18:00:00',
      reason,
    })
    expect(res.code, JSON.stringify(res)).toBe(200)

    // 学生端：我的请假列表可见该申请
    await student.page.goto('/#/leave')
    await expect(student.page.locator('.el-table__body')).toContainText(reason)

    // 辅导员端：请假审批列表可见 → 同意
    const counselor = await loginAs(browser, 'counselor')
    await counselor.page.goto('/#/approve')
    const row = counselor.page.locator('tr', { hasText: reason })
    // 前置条件：辅导员必须"带班"（数据范围=本班；没带班则空范围，列表为空）。
    // 由 lesson28-e2e-accounts.sql 绑定（班级 1 ← counselor 账号），被班级编辑操作改掉后需重跑该脚本。
    await expect(row, '辅导员看不到该请假单：请先执行 src/main/resources/db/lesson28-e2e-accounts.sql（含"辅导员带班"绑定）')
        .toBeVisible({ timeout: 10_000 })
    await row.getByRole('button', { name: '同意' }).click()
    await counselor.page.getByPlaceholder('审批意见（可空）').fill('E2E 同意')
    await counselor.page.getByRole('button', { name: '确认同意' }).click()

    // 状态变为已批准（阈值内一级审批直接生效）
    // ⚠️ 列表默认只筛「待辅导员审批」——审批后该单已流转出去，会从当前筛选结果里消失，
    //    所以要先切换筛选条件到「已批准」再断言（这也是"按条件过滤后再断言"的意义）
    await counselor.page.locator('.el-select').first().click()
    await counselor.page.getByRole('option', { name: '已批准' }).click()
    await counselor.page.getByRole('button', { name: '查询' }).click()
    await expect(counselor.page.locator('tr', { hasText: reason })).toContainText('已批准', { timeout: 10_000 })

    // 第 44 课：查看详情弹窗——请假单全字段（行数据渲染）+ 审批记录时间线（GET /leave/apply/{id}/approves）
    await counselor.page.locator('tr', { hasText: reason }).getByRole('button', { name: '查看详情' }).click()
    const detailDlg = counselor.page.locator('.el-dialog:visible').filter({ hasText: '请假单详情' })
    await expect(detailDlg.getByRole('button', { name: '关闭' }).first()).toBeVisible()
    await expect(detailDlg).toContainText('审批记录')
    await expect(detailDlg).toContainText('辅导员')      // 审批级别文案（一级）
    await expect(detailDlg).toContainText('同意')        // 结论文案
    await expect(detailDlg).toContainText('E2E 同意')    // 审批意见
    await expect(detailDlg).toContainText(reason)        // 事由回显
    await detailDlg.getByRole('button', { name: '关闭' }).first().click()

    // 学生端状态同步
    await student.page.reload()
    await expect(student.page.locator('tr', { hasText: reason })).toContainText('已批准')

    await student.context.close()
    await counselor.context.close()
  })

  test('学生端界面提交入口存在（表单弹窗）', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'student')
    await page.goto('/#/leave')
    await page.getByRole('button', { name: /提交请假申请/ }).click()
    const dialog = page.locator('.el-dialog:visible').filter({ hasText: '提交请假申请' })
    await expect(dialog).toBeVisible()
    await expect(dialog.getByPlaceholder('请填写请假事由')).toBeVisible()
    await dialog.getByRole('button', { name: '取消' }).click()
    await context.close()
  })
})
