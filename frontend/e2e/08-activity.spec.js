import { test, expect } from '@playwright/test'
import { loginAs, uniq, api, dismissMessages } from './helpers'

/**
 * 08 活动管理（第 32 课后端 + 第 33 课前端）
 *
 * ① 全链路：学生管理员建活动 → 发布 → 学生报名 → 我的报名 → 取消报名 → 名单
 * ② 权限反例：非管理者建活动一律 403；没有 activity:signup 的角色报名 403
 * ③ 可见性：学生看不到草稿（列表 0 条 + 详情 404）
 *
 * 前置：后端 mvn spring-boot:run（8080）+ 前端 npm run dev（5173）+ lesson32-activity.sql 已执行
 */

const API = '/api-dev'

/** 造一个"报名截止 < 开始 < 结束"的活动入参（全部在未来，保证可报名） */
function payload(title, capacity) {
  const iso = (offsetHours) =>
    new Date(Date.now() + offsetHours * 3600 * 1000).toISOString().slice(0, 19)
  return {
    title,
    category: 1,
    location: 'E2E 活动地点',
    content: 'E2E 自动化创建的活动',
    signupDeadline: iso(12),
    startTime: iso(24),
    endTime: iso(48),
    capacity,
  }
}

test.describe('08 活动管理', () => {
  test('全链路-建活动 → 发布 → 学生报名 → 我的报名 → 取消报名 → 名单', async ({ browser }) => {
    const admin = await loginAs(browser, 'stuadmin')
    const title = uniq('E2E活动')

    // ① 建活动（界面）：日期直接键盘输入 ISO 字符串（带 T），避免日历面板点击不稳定
    await admin.page.goto('/#/activity')
    await admin.page.getByRole('button', { name: '新建活动' }).click()
    const dlg = admin.page.locator('.el-dialog:visible').filter({ hasText: '新建活动' })
    const p = payload(title, 2)
    await dlg.getByPlaceholder('如：2025 年秋季运动会').fill(title)
    await dlg.getByPlaceholder('如：大学生活动中心').fill(p.location)
    for (const [ph, val] of [['报名截止时间', p.signupDeadline], ['活动开始时间', p.startTime], ['活动结束时间', p.endTime]]) {
      const input = dlg.getByPlaceholder(ph)
      await input.fill(val)
      await input.press('Enter')      // 让 el-date-picker 把输入值写回 v-model
      await input.press('Tab')        // 移开焦点收起日历面板（不能用 Escape：那会连整个对话框一起关掉）
    }
    await dlg.locator('.el-input-number input').fill('2')
    await dlg.getByRole('button', { name: '保存' }).click()
    await expect(admin.page.getByText('保存成功')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(admin.page)

    // 列表里能看到，且状态是"草稿"（新建即草稿）
    await admin.page.getByPlaceholder('活动标题').fill(title)
    await admin.page.getByRole('button', { name: '查询' }).click()
    const row = admin.page.locator('tr', { hasText: title })
    await expect(row).toBeVisible()
    await expect(row).toContainText('草稿')

    // ② 发布（草稿 → 报名中）
    await row.getByRole('button', { name: '发布' }).click()
    await admin.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
    await expect(admin.page.getByText('已发布')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(admin.page)
    await admin.page.getByRole('button', { name: '查询' }).click()
    await expect(admin.page.locator('tr', { hasText: title })).toContainText('报名中')

    // ③ 学生报名（界面）
    const stu = await loginAs(browser, 'student')
    await stu.page.goto('/#/my-activity')
    await stu.page.getByPlaceholder('活动标题').fill(title)
    await stu.page.getByRole('button', { name: '查询' }).click()
    const srow = stu.page.locator('tr', { hasText: title })
    await expect(srow).toBeVisible()
    await expect(srow).toContainText('报名中')
    await srow.getByRole('button', { name: '报名' }).click()
    await stu.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
    await expect(stu.page.getByText('报名成功')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(stu.page)

    // ④ 我的报名：应看到"已报名"
    await stu.page.getByRole('tab', { name: '我的报名' }).click()
    // ⚠️ el-tabs 会把两个标签页都留在 DOM 里（未激活的只是 display:none），
    //    所以必须用 :visible 限定到当前可见的标签页，否则 tr 会匹配到 2 个元素（strict mode 报错）
    const minePane = stu.page.locator('.el-tab-pane:visible')
    const mine = minePane.locator('tr', { hasText: title })
    await expect(mine).toBeVisible()
    await expect(mine).toContainText('已报名')

    // ⑤ 取消报名 → 名额释放
    await mine.getByRole('button', { name: '取消报名' }).click()
    await stu.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
    await expect(stu.page.getByText('已取消报名')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(stu.page)
    await expect(minePane.locator('tr', { hasText: title })).toContainText('已取消')

    // ⑥ 名单（学生管理员）：能看到这条报名痕迹，状态"已取消"
    await admin.page.getByRole('button', { name: '查询' }).click()
    await admin.page.locator('tr', { hasText: title }).getByRole('button', { name: '名单' }).click()
    const signupDlg = admin.page.locator('.el-dialog:visible').filter({ hasText: '报名名单' })
    await expect(signupDlg.locator('tr', { hasText: '已取消' })).toBeVisible()

    await admin.context.close()
    await stu.context.close()
  })

  test('权限反例-非管理者建活动一律 403', async ({ browser }) => {
    for (const role of ['dean', 'secretary', 'counselor', 'student']) {
      const { context, page } = await loginAs(browser, role)
      const res = await api(page, 'post', `${API}/activity`, payload(uniq(`E2E-${role}`), 5))
      expect(res.code, `${role} 创建活动应 403`).toBe(403)
      await context.close()
    }
  })

  test('权限反例-没有 activity:signup 的角色不能报名', async ({ browser }) => {
    for (const role of ['dean', 'secretary', 'counselor']) {
      const { context, page } = await loginAs(browser, role)
      const res = await api(page, 'post', `${API}/activity/1/signup`)
      expect(res.code, `${role} 报名应 403`).toBe(403)
      await context.close()
    }
  })

  test('可见性-学生看不到草稿（列表 0 条 + 详情 404）', async ({ browser }) => {
    const admin = await loginAs(browser, 'stuadmin')
    const title = uniq('E2E草稿')
    const created = await api(admin.page, 'post', `${API}/activity`, payload(title, 5))
    expect(created.code, '学生管理员建活动应成功').toBe(200)

    const stu = await loginAs(browser, 'student')
    const list = await api(stu.page, 'get',
      `${API}/activity/page?pageNum=1&pageSize=100&keyword=${encodeURIComponent(title)}`)
    expect(list.code).toBe(200)
    expect(list.data.total, '学生列表里不应出现草稿').toBe(0)

    const detail = await api(stu.page, 'get', `${API}/activity/${created.data}`)
    expect(detail.code, '学生查草稿详情应 404（不暴露存在性）').toBe(404)

    // 管理岗（辅导员）同样看不到草稿——只读浏览范围与学生一致
    await admin.context.close()
    const counselor = await loginAs(browser, 'counselor')
    const cList = await api(counselor.page, 'get',
      `${API}/activity/page?pageNum=1&pageSize=100&keyword=${encodeURIComponent(title)}`)
    expect(cList.data.total, '管理岗也不应看到草稿').toBe(0)
    await counselor.context.close()
    await stu.context.close()
  })
})
