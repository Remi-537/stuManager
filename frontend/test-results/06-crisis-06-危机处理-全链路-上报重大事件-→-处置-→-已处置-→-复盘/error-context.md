# Instructions

- Following Playwright test failed.
- Explain why, be concise, respect Playwright best practices.
- Provide a snippet of code with the fix, if possible.

# Test info

- Name: 06-crisis.spec.js >> 06 危机处理 >> 全链路-上报重大事件 → 处置 → 已处置 → 复盘
- Location: e2e\06-crisis.spec.js:9:3

# Error details

```
Error: locator.click: Error: strict mode violation: locator('.el-dialog').filter({ hasText: '上报突发事件' }).getByRole('radio', { name: '重大' }) resolved to 2 elements:
    1) <input value="3" type="radio" name="el-id-7307-97" class="el-radio__original"/> aka getByRole('radio', { name: '重大', exact: true })
    2) <input value="4" type="radio" name="el-id-7307-97" class="el-radio__original"/> aka getByRole('radio', { name: '特别重大' })

Call log:
  - waiting for locator('.el-dialog').filter({ hasText: '上报突发事件' }).getByRole('radio', { name: '重大' })

```

# Page snapshot

```yaml
- generic [ref=e1]:
  - generic [ref=e3]:
    - complementary [ref=e4]:
      - generic [ref=e5]: 学工管理系统
      - menubar [ref=e6]:
        - menuitem "🎒 学生管理" [ref=e7] [cursor=pointer]
        - menuitem "✅ 请假审批" [ref=e8] [cursor=pointer]
        - menuitem "⚠️ 违纪管理" [ref=e9] [cursor=pointer]
        - menuitem "💰 资助管理" [ref=e10] [cursor=pointer]
        - menuitem "🚩 党团管理" [ref=e11] [cursor=pointer]
        - menuitem "📊 综合素质测评" [ref=e12] [cursor=pointer]
        - menuitem "🏆 评奖评优" [ref=e13] [cursor=pointer]
        - menuitem "🚨 危机处理" [ref=e14] [cursor=pointer]
        - menuitem "🔔 我的消息" [ref=e15] [cursor=pointer]
    - generic [ref=e16]:
      - generic [ref=e17]:
        - generic [ref=e18]: 危机处理
        - generic [ref=e19]:
          - button "🔔" [ref=e21] [cursor=pointer]
          - generic [ref=e23]: 院长
          - generic [ref=e24]: dean
          - button "退出登录" [ref=e26] [cursor=pointer]
      - main [ref=e28]:
        - generic [ref=e30]:
          - generic [ref=e31]:
            - tablist [ref=e35]:
              - tab "事件列表" [selected] [ref=e37]
              - tab "统计分析" [ref=e38]
            - tabpanel "事件列表" [ref=e40]:
              - generic [ref=e41]:
                - generic [ref=e42]:
                  - generic [ref=e43]: 关键字
                  - textbox "关键字" [ref=e47]:
                    - /placeholder: 标题/编号/学生
                - generic [ref=e49]:
                  - generic [ref=e50]: 类型
                  - generic [ref=e53] [cursor=pointer]:
                    - generic:
                      - combobox "类型" [ref=e55]
                      - generic [ref=e56]: 全部
                - generic [ref=e61]:
                  - generic [ref=e62]: 等级
                  - generic [ref=e65] [cursor=pointer]:
                    - generic:
                      - combobox "等级" [ref=e67]
                      - generic [ref=e68]: 全部
                - generic [ref=e73]:
                  - generic [ref=e74]: 状态
                  - generic [ref=e77] [cursor=pointer]:
                    - generic:
                      - combobox "状态" [ref=e79]
                      - generic [ref=e80]: 全部
                - generic [ref=e85]:
                  - generic [ref=e86]: 发生时间
                  - generic [ref=e88]:
                    - combobox "发生时间" [ref=e92]
                    - generic [ref=e93]: "-"
                    - combobox "止" [ref=e94]
                - generic [ref=e96]:
                  - button "查询" [ref=e97] [cursor=pointer]
                  - button "重置" [ref=e99] [cursor=pointer]
                - button "上报事件" [ref=e103] [cursor=pointer]
              - generic [ref=e106]:
                - table [ref=e108]:
                  - rowgroup [ref=e122]:
                    - row [ref=e123]:
                      - columnheader "事件编号" [ref=e124]
                      - columnheader "标题" [ref=e126]
                      - columnheader "类型" [ref=e128]
                      - columnheader "等级" [ref=e130]
                      - columnheader "发生时间" [ref=e132]
                      - columnheader "地点" [ref=e134]
                      - columnheader "主责学生" [ref=e136]
                      - columnheader "班级" [ref=e138]
                      - columnheader "上报人" [ref=e140]
                      - columnheader "处置记录" [ref=e142]
                      - columnheader "状态" [ref=e144]
                      - columnheader "操作" [ref=e146]
                - table [ref=e152]:
                  - rowgroup [ref=e166]:
                    - row [ref=e167]:
                      - cell "CJ20260903001" [ref=e168]
                      - cell "班级群内出现不实信息传播" [ref=e170]
                      - cell "舆情" [ref=e172]
                      - cell "一般" [ref=e174]
                      - cell "2026-09-03T09:40:00" [ref=e178]
                      - cell "线上（班级群）" [ref=e180]
                      - cell [ref=e182]
                      - cell "2024级软件工程1班" [ref=e183]
                      - cell "张三" [ref=e185]
                      - cell "1" [ref=e187]
                      - cell "已处置" [ref=e189]
                      - cell [ref=e193]:
                        - generic [ref=e194]:
                          - button "详情" [ref=e195] [cursor=pointer]
                          - button "总结复盘" [ref=e197] [cursor=pointer]
                    - row [ref=e199]:
                      - cell "CJ20260901001" [ref=e200]
                      - cell "某生情绪异常需心理干预" [ref=e202]
                      - cell "心理危机" [ref=e204]
                      - cell "较大" [ref=e206]
                      - cell "2026-09-01T14:20:00" [ref=e210]
                      - cell "学生宿舍 3 号楼" [ref=e212]
                      - cell "张三" [ref=e214]
                      - cell "2024级软件工程1班" [ref=e216]
                      - cell "张三" [ref=e218]
                      - cell "2" [ref=e220]
                      - cell "处置中" [ref=e222]
                      - cell [ref=e226]:
                        - generic [ref=e227]:
                          - button "详情" [ref=e228] [cursor=pointer]
                          - button "处置记录" [ref=e230] [cursor=pointer]
                          - button "标记已处置" [ref=e232] [cursor=pointer]
              - generic [ref=e235]:
                - generic [ref=e236]: 共 2 条
                - generic [ref=e239] [cursor=pointer]:
                  - generic:
                    - combobox [ref=e241]
                    - generic [ref=e242]: 10条/页
                - button "上一页" [disabled] [ref=e247]
                - list [ref=e248]:
                  - listitem "第 1 页" [ref=e249]: "1"
                - button "下一页" [disabled] [ref=e250]
                - generic [ref=e251]:
                  - generic [ref=e252]: 前往
                  - spinbutton "页" [ref=e255]: "1"
                  - generic [ref=e256]: 页
          - dialog "上报突发事件" [ref=e258]:
            - generic [ref=e259]:
              - generic [ref=e260]:
                - heading "上报突发事件" [level=2] [ref=e261]
                - button "关闭此对话框" [ref=e262] [cursor=pointer]
              - generic [ref=e267]:
                - generic [ref=e268]:
                  - generic [ref=e269]: 事件标题
                  - textbox "事件标题" [active] [ref=e273]:
                    - /placeholder: 一句话概括
                    - text: E2E危机事件-82432156
                - generic [ref=e274]:
                  - generic [ref=e275]: 类型
                  - generic [ref=e278] [cursor=pointer]:
                    - generic:
                      - combobox "类型" [ref=e280]
                      - generic [ref=e281]: 心理危机
                - generic [ref=e286]:
                  - generic [ref=e287]: 等级
                  - generic [ref=e288]:
                    - radiogroup "等级" [ref=e289]:
                      - generic [ref=e290] [cursor=pointer]:
                        - radio "一般" [checked] [ref=e292]
                        - generic [ref=e294]: 一般
                      - generic [ref=e295] [cursor=pointer]:
                        - radio "较大" [ref=e297]
                        - generic [ref=e299]: 较大
                      - generic [ref=e300] [cursor=pointer]:
                        - radio "重大" [ref=e302]
                        - generic [ref=e304]: 重大
                      - generic [ref=e305] [cursor=pointer]:
                        - radio "特别重大" [ref=e307]
                        - generic [ref=e309]: 特别重大
                    - generic [ref=e310]: 等级为"重大/特别重大"时，系统会自动通知书记与管理员
                - generic [ref=e311]:
                  - generic [ref=e312]: 发生时间
                  - combobox "发生时间" [ref=e322]: 2026-09-08 23:47:00
                - generic [ref=e323]:
                  - generic [ref=e324]: 发生地点
                  - textbox "发生地点" [ref=e328]
                - generic [ref=e329]:
                  - generic [ref=e330]: 主责学生
                  - generic [ref=e334]:
                    - combobox "主责学生" [ref=e336]
                    - generic [ref=e337]: 输入姓名搜索（可空）
                - generic [ref=e338]:
                  - generic [ref=e339]: 涉及学生ID
                  - textbox "涉及学生ID" [ref=e343]:
                    - /placeholder: 逗号分隔（可选）
                - generic [ref=e344]:
                  - generic [ref=e345]: 事件描述
                  - textbox "事件描述" [ref=e348]:
                    - /placeholder: 发生了什么、目前状况、已采取的措施
              - generic [ref=e349]:
                - button "取消" [ref=e350] [cursor=pointer]
                - button "立即上报" [ref=e352] [cursor=pointer]
  - alert [ref=e354]:
    - paragraph [ref=e358]: 登录成功
  - alert [ref=e359]:
    - paragraph [ref=e363]: 你暂时没有这个权限，请联系管理员！
  - alert [ref=e364]:
    - paragraph [ref=e368]: 你暂时没有这个权限，请联系管理员！
```

# Test source

```ts
  1  | import { test, expect } from '@playwright/test'
  2  | import { loginAs, uniq, api, dismissMessages } from './helpers'
  3  | 
  4  | /**
  5  |  * 06 危机处理（上报即存 → 处置记录 → 标记已处置 → 总结复盘）
  6  |  * 全流程走界面；学生不可见性在 01-rbac 里已覆盖（菜单 + 接口 403）。
  7  |  */
  8  | test.describe('06 危机处理', () => {
  9  |   test('全链路-上报重大事件 → 处置 → 已处置 → 复盘', async ({ browser }) => {
  10 |     const dean = await loginAs(browser, 'dean')
  11 |     const title = uniq('E2E危机事件')
  12 | 
  13 |     // 上报（界面）
  14 |     await dean.page.goto('/#/crisis')
  15 |     await dean.page.getByRole('button', { name: '上报事件' }).click()
  16 |     const reportDlg = dean.page.locator('.el-dialog').filter({ hasText: '上报突发事件' })
  17 |     await reportDlg.getByPlaceholder('一句话概括').fill(title)
> 18 |     await reportDlg.getByRole('radio', { name: '重大' }).click()
     |                                                        ^ Error: locator.click: Error: strict mode violation: locator('.el-dialog').filter({ hasText: '上报突发事件' }).getByRole('radio', { name: '重大' }) resolved to 2 elements:
  19 |     await reportDlg.getByPlaceholder('发生了什么、目前状况、已采取的措施').fill('E2E 自动化上报的事件描述')
  20 |     await reportDlg.getByRole('button', { name: '立即上报' }).click()
  21 |     await expect(dean.page.getByText(/上报成功/)).toBeVisible({ timeout: 10_000 })
  22 |     await dismissMessages(dean.page)
  23 | 
  24 |     // 列表出现 + 状态"待处置"
  25 |     await dean.page.getByPlaceholder('标题/编号/学生').fill(title)
  26 |     await dean.page.getByRole('button', { name: '查询' }).click()
  27 |     const row = dean.page.locator('tr', { hasText: title })
  28 |     await expect(row).toBeVisible()
  29 |     await expect(row).toContainText('待处置')
  30 | 
  31 |     // 添加处置记录（首次自动转"处置中"）
  32 |     await row.getByRole('button', { name: '处置记录' }).click()
  33 |     const actionDlg = dean.page.locator('.el-dialog').filter({ hasText: '添加处置记录' })
  34 |     await actionDlg.getByPlaceholder('做了什么、谁做的').fill('E2E 第一时间到场处置')
  35 |     await actionDlg.getByPlaceholder('当前效果/后续安排').fill('现场稳定')
  36 |     await actionDlg.getByRole('button', { name: '保存' }).click()
  37 |     await expect(dean.page.getByText(/处置记录已保存/)).toBeVisible({ timeout: 10_000 })
  38 |     await dismissMessages(dean.page)
  39 |     await dean.page.getByRole('button', { name: '查询' }).click()
  40 |     await expect(dean.page.locator('tr', { hasText: title })).toContainText('处置中')
  41 | 
  42 |     // 标记已处置（ElMessageBox.prompt 输入结论）
  43 |     await dean.page.locator('tr', { hasText: title }).getByRole('button', { name: '标记已处置' }).click()
  44 |     await dean.page.locator('.el-message-box__input input').fill('E2E 处置完成，情况稳定')
  45 |     await dean.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
  46 |     await expect(dean.page.getByText('已标记处置完成')).toBeVisible({ timeout: 10_000 })
  47 |     await dismissMessages(dean.page)
  48 |     await dean.page.getByRole('button', { name: '查询' }).click()
  49 |     await expect(dean.page.locator('tr', { hasText: title })).toContainText('已处置')
  50 | 
  51 |     // 总结复盘（四个文本框按顺序填）
  52 |     await dean.page.locator('tr', { hasText: title }).getByRole('button', { name: '总结复盘' }).click()
  53 |     const sumDlg = dean.page.locator('.el-dialog').filter({ hasText: '总结复盘' })
  54 |     const areas = sumDlg.locator('textarea')
  55 |     await areas.nth(0).fill('E2E 原因分析')
  56 |     await areas.nth(1).fill('E2E 处置经过')
  57 |     await areas.nth(2).fill('E2E 经验教训')
  58 |     await areas.nth(3).fill('E2E 改进措施')
  59 |     await sumDlg.getByRole('button', { name: /提交/ }).click()
  60 |     await expect(dean.page.getByText(/复盘已提交/)).toBeVisible({ timeout: 10_000 })
  61 |     await dismissMessages(dean.page)
  62 |     await dean.page.getByRole('button', { name: '查询' }).click()
  63 |     await expect(dean.page.locator('tr', { hasText: title })).toContainText('已复盘')
  64 | 
  65 |     // 详情：时间线 + 复盘内容
  66 |     await dean.page.locator('tr', { hasText: title }).getByRole('button', { name: '详情' }).click()
  67 |     const detailDlg = dean.page.locator('.el-dialog').filter({ hasText: '事件详情' })
  68 |     await expect(detailDlg).toContainText('E2E 第一时间到场处置')
  69 |     await expect(detailDlg).toContainText('E2E 原因分析')
  70 |     await dean.page.locator('.el-dialog__headerbtn').last().click()
  71 | 
  72 |     // 统计页：总数与分组
  73 |     await dean.page.getByRole('tab', { name: '统计分析' }).click()
  74 |     await expect(dean.page.getByText('事件总数')).toBeVisible()
  75 |     await expect(dean.page.getByText('按类型分布')).toBeVisible()
  76 | 
  77 |     // 清理：删除本次事件（含处置/总结）
  78 |     const page = await api(dean.page, 'get', `/api-dev/crisis/incident/page?keyword=${encodeURIComponent(title)}&pageNum=1&pageSize=5`)
  79 |     const incidentId = page.data.records[0]?.id
  80 |     expect(incidentId).toBeTruthy()
  81 |     // 危机事件无删除接口（审计数据），交给 e2e/cleanup.sql 统一清理
  82 |     await dean.context.close()
  83 |   })
  84 | 
  85 |   test('学生端-危机菜单不可见且接口 403（双保险）', async ({ browser }) => {
  86 |     const { context, page } = await loginAs(browser, 'student')
  87 |     const labels = await page.locator('.menu .el-menu-item').allTextContents()
  88 |     expect(labels.join('')).not.toContain('危机处理')
  89 |     const res = await api(page, 'get', '/api-dev/crisis/incident/page?pageNum=1&pageSize=10')
  90 |     expect(res.code).toBe(403)
  91 |     await context.close()
  92 |   })
  93 | })
  94 | 
```