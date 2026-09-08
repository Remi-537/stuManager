# Instructions

- Following Playwright test failed.
- Explain why, be concise, respect Playwright best practices.
- Provide a snippet of code with the fix, if possible.

# Test info

- Name: 03-leave.spec.js >> 03 请假 >> 学生提交 → 辅导员同意（阈值内一级审批）
- Location: e2e\03-leave.spec.js:10:3

# Error details

```
Error: expect(locator).toContainText(expected) failed

Locator: locator('tr').filter({ hasText: 'E2E请假事由-82345678' })
Expected substring: "已批准"
Timeout: 10000ms
Error: element(s) not found

Call log:
  - Expect "toContainText" locator('tr').filter({ hasText: 'E2E请假事由-82345678' }) with timeout 10000ms
  - waiting for locator('tr').filter({ hasText: 'E2E请假事由-82345678' })
    3 × locator resolved to <tr class="el-table__row">…</tr>
      - unexpected value "张三2024级软件工程1班事假2026-09-10 08:00:002026-09-11 18:00:001.5E2E请假事由-82345678待辅导员审批同意驳回"

```

```yaml
- complementary:
  - text: 学工管理系统
  - menubar:
    - menuitem "🎒 学生管理"
    - menuitem "✅ 请假审批"
    - menuitem "⚠️ 违纪管理"
    - menuitem "💰 资助管理"
    - menuitem "🚩 党团管理"
    - menuitem "📊 综合素质测评"
    - menuitem "🏆 评奖评优"
    - menuitem "🚨 危机处理"
    - menuitem "🔔 我的消息"
- text: 请假审批
- button "🔔"
- text: 测试辅导员 counselor
- button "退出登录"
- main:
  - text: 状态
  - combobox "状态"
  - text: 待辅导员审批
  - img
  - text: 学生姓名
  - textbox "学生姓名":
    - /placeholder: 姓名模糊
  - button "查询"
  - button "重置"
  - table:
    - rowgroup:
      - row "学生 班级 类型 开始时间 结束时间 天数 事由 状态 操作":
        - columnheader "学生"
        - columnheader "班级"
        - columnheader "类型"
        - columnheader "开始时间"
        - columnheader "结束时间"
        - columnheader "天数"
        - columnheader "事由"
        - columnheader "状态"
        - columnheader "操作"
  - table:
    - rowgroup
  - text: 暂无数据 共 0 条
  - combobox
  - text: 10条/页
  - img
  - button "上一页" [disabled]:
    - img
  - list:
    - listitem "第 1 页": "1"
  - button "下一页" [disabled]:
    - img
  - text: 前往
  - spinbutton "页": "1"
  - text: 页
```

# Test source

```ts
  1  | import { test, expect } from '@playwright/test'
  2  | import { loginAs, uniq, api } from './helpers'
  3  | 
  4  | /**
  5  |  * 03 请假模块（学生申请 → 辅导员审批 → 销假入口）
  6  |  * 说明：日期控件（el-date-picker）在 E2E 里输入不稳定，申请单用接口准备（arrange），
  7  |  * 界面负责"展示 + 审批"（act + assert）——这是 E2E 的常规分工。
  8  |  */
  9  | test.describe('03 请假', () => {
  10 |   test('学生提交 → 辅导员同意（阈值内一级审批）', async ({ browser }) => {
  11 |     const reason = uniq('E2E请假事由')
  12 |     const student = await loginAs(browser, 'student')
  13 |     const res = await api(student.page, 'post', '/api-dev/leave/apply', {
  14 |       leaveType: 'personal',
  15 |       startTime: '2026-09-10T08:00:00',
  16 |       endTime: '2026-09-11T18:00:00',
  17 |       reason,
  18 |     })
  19 |     expect(res.code, JSON.stringify(res)).toBe(200)
  20 | 
  21 |     // 学生端：我的请假列表可见该申请
  22 |     await student.page.goto('/#/leave')
  23 |     await expect(student.page.locator('.el-table__body')).toContainText(reason)
  24 | 
  25 |     // 辅导员端：请假审批列表可见 → 同意
  26 |     const counselor = await loginAs(browser, 'counselor')
  27 |     await counselor.page.goto('/#/approve')
  28 |     const row = counselor.page.locator('tr', { hasText: reason })
  29 |     await expect(row).toBeVisible()
  30 |     await row.getByRole('button', { name: '同意' }).click()
  31 |     await counselor.page.getByPlaceholder('审批意见（可空）').fill('E2E 同意')
  32 |     await counselor.page.getByRole('button', { name: '确认同意' }).click()
  33 | 
  34 |     // 状态变为已批准（阈值内一级审批直接生效）
> 35 |     await expect(counselor.page.locator('tr', { hasText: reason })).toContainText('已批准', { timeout: 10_000 })
     |                                                                     ^ Error: expect(locator).toContainText(expected) failed
  36 | 
  37 |     // 学生端状态同步
  38 |     await student.page.reload()
  39 |     await expect(student.page.locator('tr', { hasText: reason })).toContainText('已批准')
  40 | 
  41 |     await student.context.close()
  42 |     await counselor.context.close()
  43 |   })
  44 | 
  45 |   test('学生端界面提交入口存在（表单弹窗）', async ({ browser }) => {
  46 |     const { context, page } = await loginAs(browser, 'student')
  47 |     await page.goto('/#/leave')
  48 |     await page.getByRole('button', { name: /提交请假申请/ }).click()
  49 |     const dialog = page.locator('.el-dialog').filter({ hasText: '提交请假申请' })
  50 |     await expect(dialog).toBeVisible()
  51 |     await expect(dialog.getByPlaceholder('请填写请假事由')).toBeVisible()
  52 |     await dialog.getByRole('button', { name: '取消' }).click()
  53 |     await context.close()
  54 |   })
  55 | })
  56 | 
```