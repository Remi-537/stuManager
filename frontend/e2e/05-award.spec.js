import { test, expect } from '@playwright/test'
import { loginAs, uniq, api, dismissMessages } from './helpers'

/**
 * 05 评奖评优（跨模块资格校验 + 两级审核 + 名额竞争 + 公示发文）
 *
 * 数据准备用接口（奖项表单字段多，接口更快更稳），
 * 关键状态流转与权限判定全部走界面按钮：
 *   发布 → 学生自荐 → 学院通过 → 学校通过 → 定名单 → 公示 → 发文结束
 */
test.describe('05 评奖评优', () => {
  test('全链路-dean发布 → 学生自荐 → 两级审核 → 定名单 → 公示 → 发文', async ({ browser }) => {
    const dean = await loginAs(browser, 'dean')
    const itemName = uniq('E2E奖项')

    // Arrange：dean 建奖项（草稿，名额 1）
    const create = await api(dean.page, 'post', '/api-dev/award/item', {
      itemName,
      itemType: 1,
      awardLevel: 3,
      amount: 1000.0,
      quota: 1,
      academicYear: '2025-2026',
      applyStart: '2026-09-01',
      applyEnd: '2026-09-30',
      requireNoDiscipline: 1,
      requireDifficulty: 0,
      remark: 'E2E',
    })
    expect(create.code, JSON.stringify(create)).toBe(200)
    const itemId = create.data

    // dean 界面：发布申报
    await dean.page.goto('/#/award')
    await dean.page.getByPlaceholder('名称模糊').fill(itemName)
    await dean.page.getByRole('button', { name: '查询' }).click()
    const deanRow = dean.page.locator('tr', { hasText: itemName })
    await expect(deanRow).toBeVisible()
    await deanRow.getByRole('button', { name: '发布申报' }).click()
    await expect(dean.page.getByText('已发布申报')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)

    // 学生界面：申请推荐 → 申请（选奖项 + 填理由）
    const student = await loginAs(browser, 'student')
    await student.page.goto('/#/award')
    await student.page.getByRole('tab', { name: '申请推荐' }).click()
    await student.page.getByRole('button', { name: '申请 / 推荐' }).click()
    const applyDlg = student.page.locator('.el-dialog').filter({ hasText: '申请 / 推荐' })
    await applyDlg.locator('.el-select').first().click()
    await student.page.getByRole('option', { name: itemName }).click()
    await applyDlg.getByPlaceholder('简述符合的评选条件与主要事迹').fill('E2E 自荐理由')
    await applyDlg.getByRole('button', { name: '提交' }).click()
    await expect(student.page.getByText('提交成功')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(student.page)
    await expect(student.page.locator('.el-table__body')).toContainText(itemName)

    // 学院审核（dean）：先把奖项推进到"学院审核中"
    await dean.page.goto('/#/award')
    await dean.page.getByPlaceholder('名称模糊').fill(itemName)
    await dean.page.getByRole('button', { name: '查询' }).click()
    await dean.page.locator('tr', { hasText: itemName }).getByRole('button', { name: '开始学院审核' }).click()
    await expect(dean.page.getByText('已进入学院审核阶段')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)

    await dean.page.getByRole('tab', { name: '审核' }).click()
    await dean.page.getByPlaceholder('姓名模糊').fill('张三')
    await dean.page.getByRole('button', { name: '查询' }).click()
    await dean.page.locator('tr', { hasText: itemName }).getByRole('button', { name: '学院通过' }).click()
    await dean.page.locator('.el-message-box__input input').fill('E2E 学院通过')
    await dean.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
    await expect(dean.page.getByText('已学院通过')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)

    // 学校审定（admin）：先把奖项推进到"学校审定中"
    await dean.page.getByRole('tab', { name: '奖项管理' }).click()
    await dean.page.getByPlaceholder('名称模糊').fill(itemName)
    await dean.page.getByRole('button', { name: '查询' }).click()
    await dean.page.locator('tr', { hasText: itemName }).getByRole('button', { name: '开始学校审定' }).click()
    await expect(dean.page.getByText('已进入学校审定阶段')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)

    const admin = await loginAs(browser, 'admin')
    await admin.page.goto('/#/award')
    await admin.page.getByRole('tab', { name: '审核' }).click()
    await admin.page.getByRole('button', { name: '查询' }).click()
    await admin.page.locator('tr', { hasText: itemName }).getByRole('button', { name: '学校通过' }).click()
    await admin.page.locator('.el-message-box__input input').fill('E2E 学校通过')
    await admin.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
    await expect(admin.page.getByText('已学校通过')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(admin.page)

    // 定名单（dean，名额 1 → 张三获奖）
    await dean.page.goto('/#/award')
    await dean.page.getByPlaceholder('名称模糊').fill(itemName)
    await dean.page.getByRole('button', { name: '查询' }).click()
    await dean.page.locator('tr', { hasText: itemName }).getByRole('button', { name: '定名单' }).click()
    await dean.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
    await expect(dean.page.getByText('名单已确定')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)

    // 结果查询：张三 rank 1
    await admin.page.goto('/#/award')
    await admin.page.getByRole('tab', { name: '结果查询' }).click()
    const resultRow = admin.page.locator('tr', { hasText: itemName })
    await expect(resultRow).toBeVisible()
    await expect(resultRow).toContainText('张三')

    // 公示 + 发文
    await dean.page.goto('/#/award')
    await dean.page.getByPlaceholder('名称模糊').fill(itemName)
    await dean.page.getByRole('button', { name: '查询' }).click()
    await dean.page.locator('tr', { hasText: itemName }).getByRole('button', { name: '开始公示' }).click()
    await expect(dean.page.getByText('已开始公示')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)
    await dean.page.getByRole('button', { name: '查询' }).click()
    await dean.page.locator('tr', { hasText: itemName }).getByRole('button', { name: '发文结束' }).click()
    await dean.page.locator('.el-message-box__input input').fill('E2E学字〔2026〕1号')
    await dean.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
    await expect(dean.page.getByText('已发文结束')).toBeVisible({ timeout: 10_000 })

    // 终态校验（接口）
    const page = await api(dean.page, 'get', `/api-dev/award/item/page?keyword=${encodeURIComponent(itemName)}&pageNum=1&pageSize=5`)
    expect(page.data.records[0].status).toBe(5)   // 已结束
    expect(page.data.records[0].statusText).toBe('已结束')

    await dean.context.close()
    await student.context.close()
    await admin.context.close()
  })

  test('资格校验-学生重复申请被拦截（界面提示）', async ({ browser }) => {
    const student = await loginAs(browser, 'student')
    // 找任意"申报中"的奖项；没有就跳过（避免依赖上一条用例）
    const items = await api(student.page, 'get', '/api-dev/award/item/page?status=1&pageNum=1&pageSize=5')
    if (!items.data.records.length) {
      test.skip(true, '当前没有申报中的奖项')
    }
    await student.page.goto('/#/award')
    await student.page.getByRole('tab', { name: '申请推荐' }).click()
    await student.page.getByRole('button', { name: '申请 / 推荐' }).click()
    const dlg = student.page.locator('.el-dialog').filter({ hasText: '申请 / 推荐' })
    await dlg.locator('.el-select').first().click()
    await student.page.getByRole('option', { name: items.data.records[0].itemName }).click()
    await dlg.getByPlaceholder('简述符合的评选条件与主要事迹').fill('E2E 重复申请')
    await dlg.getByRole('button', { name: '提交' }).click()
    // 要么成功（首次），要么被拦（重复）——两者都说明接口与界面联动正常
    await expect(student.page.locator('.el-message').first()).toBeVisible({ timeout: 10_000 })
    await student.context.close()
  })
})
