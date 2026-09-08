# Instructions

- Following Playwright test failed.
- Explain why, be concise, respect Playwright best practices.
- Provide a snippet of code with the fix, if possible.

# Test info

- Name: 05-award.spec.js >> 05 评奖评优 >> 全链路-dean发布 → 学生自荐 → 两级审核 → 定名单 → 公示 → 发文
- Location: e2e\05-award.spec.js:12:3

# Error details

```
Error: expect(locator).toBeVisible() failed

Locator: getByText('提交成功')
Expected: visible
Timeout: 10000ms
Error: element(s) not found

Call log:
  - Expect "toBeVisible" getByText('提交成功') with timeout 10000ms
  - waiting for getByText('提交成功')

```

```yaml
- complementary:
  - text: 学工管理系统
  - menubar:
    - menuitem "🎒 学生管理"
    - menuitem "📝 我的请假"
    - menuitem "⚠️ 违纪管理"
    - menuitem "💰 资助管理"
    - menuitem "🚩 党团管理"
    - menuitem "📊 综合素质测评"
    - menuitem "🏆 评奖评优"
    - menuitem "🔔 我的消息"
- text: 评奖评优
- button "🔔"
- superscript: "1"
- text: 张三 student
- button "退出登录"
- main:
  - tablist:
    - tab "奖项管理"
    - tab "申请推荐" [selected]
    - tab "结果查询"
  - tabpanel "申请推荐":
    - text: 奖项
    - combobox "奖项"
    - text: 全部
    - img
    - text: 学生姓名
    - textbox "学生姓名":
      - /placeholder: 姓名模糊
    - text: 状态
    - combobox "状态"
    - text: 全部
    - img
    - button "查询"
    - button "重置"
    - button "申请 / 推荐"
    - table:
      - rowgroup:
        - row "奖项 学生 班级 学院 方式 申请理由 推荐人 状态 申请时间":
          - columnheader "奖项"
          - columnheader "学生"
          - columnheader "班级"
          - columnheader "学院"
          - columnheader "方式"
          - columnheader "申请理由"
          - columnheader "推荐人"
          - columnheader "状态"
          - columnheader "申请时间"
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
  - dialog "申请 / 推荐":
    - heading "申请 / 推荐" [level=2]
    - button "关闭此对话框":
      - img
    - text: 奖项
    - combobox "奖项"
    - text: E2E奖项-82399688
    - img
    - text: 申请方式
    - radiogroup "申请方式":
      - radio "自荐" [checked]
      - text: 自荐
      - radio "辅导员推荐" [disabled]
      - text: 辅导员推荐
    - text: 申请理由
    - textbox "申请理由":
      - /placeholder: 简述符合的评选条件与主要事迹
      - text: E2E 自荐理由
    - text: 证明材料
    - textbox "证明材料":
      - /placeholder: 材料清单说明（可选）
    - button "取消"
    - button "提交"
```

# Test source

```ts
  1   | import { test, expect } from '@playwright/test'
  2   | import { loginAs, uniq, api, dismissMessages } from './helpers'
  3   | 
  4   | /**
  5   |  * 05 评奖评优（跨模块资格校验 + 两级审核 + 名额竞争 + 公示发文）
  6   |  *
  7   |  * 数据准备用接口（奖项表单字段多，接口更快更稳），
  8   |  * 关键状态流转与权限判定全部走界面按钮：
  9   |  *   发布 → 学生自荐 → 学院通过 → 学校通过 → 定名单 → 公示 → 发文结束
  10  |  */
  11  | test.describe('05 评奖评优', () => {
  12  |   test('全链路-dean发布 → 学生自荐 → 两级审核 → 定名单 → 公示 → 发文', async ({ browser }) => {
  13  |     const dean = await loginAs(browser, 'dean')
  14  |     const itemName = uniq('E2E奖项')
  15  | 
  16  |     // Arrange：dean 建奖项（草稿，名额 1）
  17  |     const create = await api(dean.page, 'post', '/api-dev/award/item', {
  18  |       itemName,
  19  |       itemType: 1,
  20  |       awardLevel: 3,
  21  |       amount: 1000.0,
  22  |       quota: 1,
  23  |       academicYear: '2025-2026',
  24  |       applyStart: '2026-09-01',
  25  |       applyEnd: '2026-09-30',
  26  |       requireNoDiscipline: 1,
  27  |       requireDifficulty: 0,
  28  |       remark: 'E2E',
  29  |     })
  30  |     expect(create.code, JSON.stringify(create)).toBe(200)
  31  |     const itemId = create.data
  32  | 
  33  |     // dean 界面：发布申报
  34  |     await dean.page.goto('/#/award')
  35  |     await dean.page.getByPlaceholder('名称模糊').fill(itemName)
  36  |     await dean.page.getByRole('button', { name: '查询' }).click()
  37  |     const deanRow = dean.page.locator('tr', { hasText: itemName })
  38  |     await expect(deanRow).toBeVisible()
  39  |     await deanRow.getByRole('button', { name: '发布申报' }).click()
  40  |     await expect(dean.page.getByText('已发布申报')).toBeVisible({ timeout: 10_000 })
  41  |     await dismissMessages(dean.page)
  42  | 
  43  |     // 学生界面：申请推荐 → 申请（选奖项 + 填理由）
  44  |     const student = await loginAs(browser, 'student')
  45  |     await student.page.goto('/#/award')
  46  |     await student.page.getByRole('tab', { name: '申请推荐' }).click()
  47  |     await student.page.getByRole('button', { name: '申请 / 推荐' }).click()
  48  |     const applyDlg = student.page.locator('.el-dialog').filter({ hasText: '申请 / 推荐' })
  49  |     await applyDlg.locator('.el-select').first().click()
  50  |     await student.page.getByRole('option', { name: itemName }).click()
  51  |     await applyDlg.getByPlaceholder('简述符合的评选条件与主要事迹').fill('E2E 自荐理由')
  52  |     await applyDlg.getByRole('button', { name: '提交' }).click()
> 53  |     await expect(student.page.getByText('提交成功')).toBeVisible({ timeout: 10_000 })
      |                                                  ^ Error: expect(locator).toBeVisible() failed
  54  |     await dismissMessages(student.page)
  55  |     await expect(student.page.locator('.el-table__body')).toContainText(itemName)
  56  | 
  57  |     // 学院审核（dean）：先把奖项推进到"学院审核中"
  58  |     await dean.page.goto('/#/award')
  59  |     await dean.page.getByPlaceholder('名称模糊').fill(itemName)
  60  |     await dean.page.getByRole('button', { name: '查询' }).click()
  61  |     await dean.page.locator('tr', { hasText: itemName }).getByRole('button', { name: '开始学院审核' }).click()
  62  |     await expect(dean.page.getByText('已进入学院审核阶段')).toBeVisible({ timeout: 10_000 })
  63  |     await dismissMessages(dean.page)
  64  | 
  65  |     await dean.page.getByRole('tab', { name: '审核' }).click()
  66  |     await dean.page.getByPlaceholder('姓名模糊').fill('张三')
  67  |     await dean.page.getByRole('button', { name: '查询' }).click()
  68  |     await dean.page.locator('tr', { hasText: itemName }).getByRole('button', { name: '学院通过' }).click()
  69  |     await dean.page.locator('.el-message-box__input input').fill('E2E 学院通过')
  70  |     await dean.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
  71  |     await expect(dean.page.getByText('已学院通过')).toBeVisible({ timeout: 10_000 })
  72  |     await dismissMessages(dean.page)
  73  | 
  74  |     // 学校审定（admin）：先把奖项推进到"学校审定中"
  75  |     await dean.page.getByRole('tab', { name: '奖项管理' }).click()
  76  |     await dean.page.getByPlaceholder('名称模糊').fill(itemName)
  77  |     await dean.page.getByRole('button', { name: '查询' }).click()
  78  |     await dean.page.locator('tr', { hasText: itemName }).getByRole('button', { name: '开始学校审定' }).click()
  79  |     await expect(dean.page.getByText('已进入学校审定阶段')).toBeVisible({ timeout: 10_000 })
  80  |     await dismissMessages(dean.page)
  81  | 
  82  |     const admin = await loginAs(browser, 'admin')
  83  |     await admin.page.goto('/#/award')
  84  |     await admin.page.getByRole('tab', { name: '审核' }).click()
  85  |     await admin.page.getByRole('button', { name: '查询' }).click()
  86  |     await admin.page.locator('tr', { hasText: itemName }).getByRole('button', { name: '学校通过' }).click()
  87  |     await admin.page.locator('.el-message-box__input input').fill('E2E 学校通过')
  88  |     await admin.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
  89  |     await expect(admin.page.getByText('已学校通过')).toBeVisible({ timeout: 10_000 })
  90  |     await dismissMessages(admin.page)
  91  | 
  92  |     // 定名单（dean，名额 1 → 张三获奖）
  93  |     await dean.page.goto('/#/award')
  94  |     await dean.page.getByPlaceholder('名称模糊').fill(itemName)
  95  |     await dean.page.getByRole('button', { name: '查询' }).click()
  96  |     await dean.page.locator('tr', { hasText: itemName }).getByRole('button', { name: '定名单' }).click()
  97  |     await dean.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
  98  |     await expect(dean.page.getByText('名单已确定')).toBeVisible({ timeout: 10_000 })
  99  |     await dismissMessages(dean.page)
  100 | 
  101 |     // 结果查询：张三 rank 1
  102 |     await admin.page.goto('/#/award')
  103 |     await admin.page.getByRole('tab', { name: '结果查询' }).click()
  104 |     const resultRow = admin.page.locator('tr', { hasText: itemName })
  105 |     await expect(resultRow).toBeVisible()
  106 |     await expect(resultRow).toContainText('张三')
  107 | 
  108 |     // 公示 + 发文
  109 |     await dean.page.goto('/#/award')
  110 |     await dean.page.getByPlaceholder('名称模糊').fill(itemName)
  111 |     await dean.page.getByRole('button', { name: '查询' }).click()
  112 |     await dean.page.locator('tr', { hasText: itemName }).getByRole('button', { name: '开始公示' }).click()
  113 |     await expect(dean.page.getByText('已开始公示')).toBeVisible({ timeout: 10_000 })
  114 |     await dismissMessages(dean.page)
  115 |     await dean.page.getByRole('button', { name: '查询' }).click()
  116 |     await dean.page.locator('tr', { hasText: itemName }).getByRole('button', { name: '发文结束' }).click()
  117 |     await dean.page.locator('.el-message-box__input input').fill('E2E学字〔2026〕1号')
  118 |     await dean.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
  119 |     await expect(dean.page.getByText('已发文结束')).toBeVisible({ timeout: 10_000 })
  120 | 
  121 |     // 终态校验（接口）
  122 |     const page = await api(dean.page, 'get', `/api-dev/award/item/page?keyword=${encodeURIComponent(itemName)}&pageNum=1&pageSize=5`)
  123 |     expect(page.data.records[0].status).toBe(5)   // 已结束
  124 |     expect(page.data.records[0].statusText).toBe('已结束')
  125 | 
  126 |     await dean.context.close()
  127 |     await student.context.close()
  128 |     await admin.context.close()
  129 |   })
  130 | 
  131 |   test('资格校验-学生重复申请被拦截（界面提示）', async ({ browser }) => {
  132 |     const student = await loginAs(browser, 'student')
  133 |     // 找任意"申报中"的奖项；没有就跳过（避免依赖上一条用例）
  134 |     const items = await api(student.page, 'get', '/api-dev/award/item/page?status=1&pageNum=1&pageSize=5')
  135 |     if (!items.data.records.length) {
  136 |       test.skip(true, '当前没有申报中的奖项')
  137 |     }
  138 |     await student.page.goto('/#/award')
  139 |     await student.page.getByRole('tab', { name: '申请推荐' }).click()
  140 |     await student.page.getByRole('button', { name: '申请 / 推荐' }).click()
  141 |     const dlg = student.page.locator('.el-dialog').filter({ hasText: '申请 / 推荐' })
  142 |     await dlg.locator('.el-select').first().click()
  143 |     await student.page.getByRole('option', { name: items.data.records[0].itemName }).click()
  144 |     await dlg.getByPlaceholder('简述符合的评选条件与主要事迹').fill('E2E 重复申请')
  145 |     await dlg.getByRole('button', { name: '提交' }).click()
  146 |     // 要么成功（首次），要么被拦（重复）——两者都说明接口与界面联动正常
  147 |     await expect(student.page.locator('.el-message').first()).toBeVisible({ timeout: 10_000 })
  148 |     await student.context.close()
  149 |   })
  150 | })
  151 | 
```