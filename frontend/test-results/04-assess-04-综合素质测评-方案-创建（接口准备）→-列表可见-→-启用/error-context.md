# Instructions

- Following Playwright test failed.
- Explain why, be concise, respect Playwright best practices.
- Provide a snippet of code with the fix, if possible.

# Test info

- Name: 04-assess.spec.js >> 04 综合素质测评 >> 方案-创建（接口准备）→ 列表可见 → 启用
- Location: e2e\04-assess.spec.js:20:3

# Error details

```
Error: expect(locator).toBeVisible() failed

Locator: getByText(/启用成功|操作成功/).first()
Expected: visible
Timeout: 10000ms
Error: element(s) not found

Call log:
  - Expect "toBeVisible" getByText(/启用成功|操作成功/).first() with timeout 10000ms
  - waiting for getByText(/启用成功|操作成功/).first()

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
- text: 综合素质测评
- button "🔔"
- text: 院长 dean
- button "退出登录"
- main:
  - tablist:
    - tab "测评方案" [selected]
    - tab "指标维护"
    - tab "打分录入"
    - tab "结果查询"
  - tabpanel "测评方案":
    - text: 方案名称
    - textbox "方案名称":
      - /placeholder: 名称模糊
      - text: E2E综测方案-82378311
    - text: 学年
    - textbox "学年":
      - /placeholder: 如 2025-2026
    - text: 学期
    - combobox "学期"
    - text: 全部
    - img
    - text: 状态
    - combobox "状态"
    - text: 全部
    - img
    - button "查询"
    - button "重置"
    - button "新建方案"
    - table:
      - rowgroup:
        - row "方案名称 学年 学期 打分窗口 指标数 状态 操作":
          - columnheader "方案名称"
          - columnheader "学年"
          - columnheader "学期"
          - columnheader "打分窗口"
          - columnheader "指标数"
          - columnheader "状态"
          - columnheader "操作"
    - table:
      - rowgroup:
        - row "E2E综测方案-82378311 2025-2026 上 2026-09-01 ~ 2026-09-30 2 草稿 编辑 启用":
          - cell "E2E综测方案-82378311"
          - cell "2025-2026"
          - cell "上"
          - cell "2026-09-01 ~ 2026-09-30"
          - cell "2"
          - cell "草稿"
          - cell "编辑 启用":
            - button "编辑"
            - button "启用"
    - text: 共 1 条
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
- dialog "提示":
  - text: 提示
  - button "关闭此对话框":
    - img
  - img
  - paragraph: 当前方案权重合计 0.00%（需 100%），仍要提交？后端会拒绝。
  - button "取消"
  - button "确定"
```

# Test source

```ts
  1  | import { test, expect } from '@playwright/test'
  2  | import { loginAs, uniq, api, dismissMessages } from './helpers'
  3  | 
  4  | /**
  5  |  * 04 综合素质测评（dean）
  6  |  * 覆盖：指标树渲染、方案列表/启用、结果查询页可达。
  7  |  * 方案创建涉及"选叶子指标 + 配权重"，用接口准备数据，界面验证列表与状态流转。
  8  |  */
  9  | test.describe('04 综合素质测评', () => {
  10 |   test('指标树-两级结构与种子指标', async ({ browser }) => {
  11 |     const { context, page } = await loginAs(browser, 'dean')
  12 |     await page.goto('/#/assess')
  13 |     await page.getByRole('tab', { name: '指标维护' }).click()
  14 |     await expect(page.locator('.indicator-tree')).toBeVisible({ timeout: 10_000 })
  15 |     await expect(page.locator('.indicator-tree')).toContainText('思想品德')
  16 |     await expect(page.locator('.indicator-tree')).toContainText('政治表现')
  17 |     await context.close()
  18 |   })
  19 | 
  20 |   test('方案-创建（接口准备）→ 列表可见 → 启用', async ({ browser }) => {
  21 |     const { context, page } = await loginAs(browser, 'dean')
  22 |     const name = uniq('E2E综测方案')
  23 |     const res = await api(page, 'post', '/api-dev/assess/scheme', {
  24 |       name,
  25 |       academicYear: '2025-2026',
  26 |       term: 1,
  27 |       startDate: '2026-09-01',
  28 |       endDate: '2026-09-30',
  29 |       indicators: [
  30 |         { indicatorId: 11, weight: 50 },
  31 |         { indicatorId: 21, weight: 50 },
  32 |       ],
  33 |     })
  34 |     expect(res.code, JSON.stringify(res)).toBe(200)
  35 | 
  36 |     await page.goto('/#/assess')
  37 |     await page.getByPlaceholder('名称模糊').fill(name)
  38 |     await page.getByRole('button', { name: '查询' }).click()
  39 |     const row = page.locator('tr', { hasText: name })
  40 |     await expect(row).toBeVisible()
  41 |     await expect(row).toContainText('草稿')
  42 | 
  43 |     await row.getByRole('button', { name: '启用' }).click()
> 44 |     await expect(page.getByText(/启用成功|操作成功/).first()).toBeVisible({ timeout: 10_000 })
     |                                                       ^ Error: expect(locator).toBeVisible() failed
  45 |     await dismissMessages(page)
  46 |     await page.getByRole('button', { name: '查询' }).click()
  47 |     await expect(page.locator('tr', { hasText: name })).toContainText('启用')
  48 |     await context.close()
  49 |   })
  50 | 
  51 |   test('结果查询页-可正常加载', async ({ browser }) => {
  52 |     const { context, page } = await loginAs(browser, 'dean')
  53 |     await page.goto('/#/assess')
  54 |     await page.getByRole('tab', { name: '结果查询' }).click()
  55 |     await expect(page.getByRole('button', { name: '查询' })).toBeVisible()
  56 |     await context.close()
  57 |   })
  58 | })
  59 | 
```