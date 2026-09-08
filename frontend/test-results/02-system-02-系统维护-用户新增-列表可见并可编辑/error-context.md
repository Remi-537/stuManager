# Instructions

- Following Playwright test failed.
- Explain why, be concise, respect Playwright best practices.
- Provide a snippet of code with the fix, if possible.

# Test info

- Name: 02-system.spec.js >> 02 系统维护 >> 用户新增-列表可见并可编辑
- Location: e2e\02-system.spec.js:9:3

# Error details

```
Error: locator.fill: Error: strict mode violation: getByPlaceholder('请输入姓名') resolved to 2 elements:
    1) <input type="text" tabindex="0" autocomplete="off" id="el-id-7521-89" placeholder="请输入姓名" class="el-input__inner"/> aka getByRole('textbox', { name: '姓名' })
    2) <input type="text" tabindex="0" autocomplete="off" id="el-id-7521-66" placeholder="请输入姓名" class="el-input__inner"/> aka getByLabel('新增用户', { exact: true }).getByPlaceholder('请输入姓名')

Call log:
  - waiting for getByPlaceholder('请输入姓名')

```

# Page snapshot

```yaml
- generic [ref=e3]:
  - complementary [ref=e4]:
    - generic [ref=e5]: 学工管理系统
    - menubar [ref=e6]:
      - menuitem "👤 用户管理" [ref=e7] [cursor=pointer]
      - menuitem "🛡️ 角色管理" [ref=e8] [cursor=pointer]
      - menuitem "📚 菜单权限" [ref=e9] [cursor=pointer]
      - menuitem "🏛️ 学院管理" [ref=e10] [cursor=pointer]
      - menuitem "🎓 专业管理" [ref=e11] [cursor=pointer]
      - menuitem "🏫 班级管理" [ref=e12] [cursor=pointer]
      - menuitem "🎒 学生管理" [ref=e13] [cursor=pointer]
      - menuitem "✅ 请假审批" [ref=e14] [cursor=pointer]
      - menuitem "⚠️ 违纪管理" [ref=e15] [cursor=pointer]
      - menuitem "💰 资助管理" [ref=e16] [cursor=pointer]
      - menuitem "🚩 党团管理" [ref=e17] [cursor=pointer]
      - menuitem "📊 综合素质测评" [ref=e18] [cursor=pointer]
      - menuitem "🏆 评奖评优" [ref=e19] [cursor=pointer]
      - menuitem "🚨 危机处理" [ref=e20] [cursor=pointer]
      - menuitem "🔔 我的消息" [ref=e21] [cursor=pointer]
  - generic [ref=e22]:
    - generic [ref=e23]:
      - generic [ref=e24]: 用户管理
      - generic [ref=e25]:
        - button "🔔" [ref=e27] [cursor=pointer]
        - generic [ref=e29]: 系统管理员
        - generic [ref=e30]: admin
        - button "退出登录" [ref=e32] [cursor=pointer]
    - main [ref=e34]:
      - generic [ref=e36]:
        - generic [ref=e37]:
          - generic [ref=e38]:
            - generic [ref=e39]: 关键字
            - textbox "关键字" [ref=e43]:
              - /placeholder: 账号/姓名/学号工号
              - text: e2euser82321461
          - generic [ref=e45]:
            - generic [ref=e46]: 类型
            - generic [ref=e49] [cursor=pointer]:
              - generic:
                - combobox "类型" [ref=e51]
                - generic [ref=e52]: 全部
          - generic [ref=e57]:
            - generic [ref=e58]: 删除状态
            - generic [ref=e61] [cursor=pointer]:
              - generic:
                - combobox "删除状态" [ref=e63]
                - generic [ref=e64]: 正常
          - generic [ref=e70]:
            - button "查询" [ref=e71] [cursor=pointer]
            - button "重置" [ref=e73] [cursor=pointer]
          - generic [ref=e76]:
            - button "新增用户" [ref=e77] [cursor=pointer]
            - button "批量删除" [disabled] [ref=e79]
            - button "批量彻底删除" [disabled] [ref=e81]
        - generic [ref=e84]:
          - table [ref=e86]:
            - rowgroup [ref=e97]:
              - row [ref=e98]:
                - columnheader [ref=e99]:
                  - generic "选择所有行" [ref=e101] [cursor=pointer]:
                    - generic [ref=e102]:
                      - checkbox "选择所有行"
                - columnheader "学号/工号" [ref=e104]
                - columnheader "登录账号" [ref=e106]
                - columnheader "姓名" [ref=e108]
                - columnheader "类型" [ref=e110]
                - columnheader "归属学院" [ref=e112]
                - columnheader "角色" [ref=e114]
                - columnheader "状态" [ref=e116]
                - columnheader "操作" [ref=e118]
          - table [ref=e124]:
            - rowgroup [ref=e135]:
              - row [ref=e136]:
                - cell [ref=e137]:
                  - generic "选择当前行" [ref=e139] [cursor=pointer]:
                    - generic [ref=e140]:
                      - checkbox "选择当前行"
                - cell "-" [ref=e142]
                - cell "e2euser82321461" [ref=e144]
                - cell "E2E新增用户" [ref=e146]
                - cell "教师" [ref=e148]
                - cell "-" [ref=e152]
                - cell "未分配" [ref=e154]
                - cell "正常" [ref=e156]
                - cell [ref=e160]:
                  - generic [ref=e161]:
                    - button "详情" [ref=e162] [cursor=pointer]
                    - button "编辑" [ref=e164] [cursor=pointer]
                    - button "分配角色" [ref=e166] [cursor=pointer]
                    - button "删除" [ref=e168] [cursor=pointer]
                    - button "彻底删除" [ref=e170] [cursor=pointer]
        - generic [ref=e173]:
          - generic [ref=e174]: 共 1 条
          - generic [ref=e177] [cursor=pointer]:
            - generic:
              - combobox [ref=e179]
              - generic [ref=e180]: 10条/页
          - button "上一页" [disabled] [ref=e185]
          - list [ref=e186]:
            - listitem "第 1 页" [ref=e187]: "1"
          - button "下一页" [disabled] [ref=e188]
          - generic [ref=e189]:
            - generic [ref=e190]: 前往
            - spinbutton "页" [ref=e193]: "1"
            - generic [ref=e194]: 页
        - dialog "编辑用户 - E2E新增用户" [ref=e196]:
          - generic [active] [ref=e197]:
            - generic [ref=e198]:
              - heading "编辑用户 - E2E新增用户" [level=2] [ref=e199]
              - button "关闭此对话框" [ref=e200] [cursor=pointer]
            - generic [ref=e205]:
              - generic [ref=e206]:
                - generic [ref=e207]: 姓名
                - textbox "姓名" [ref=e211]:
                  - /placeholder: 请输入姓名
                  - text: E2E新增用户
              - generic [ref=e212]:
                - generic [ref=e213]: 用户类型
                - radiogroup "用户类型" [ref=e215]:
                  - generic [ref=e216] [cursor=pointer]:
                    - radio "教师" [checked] [ref=e218]
                    - generic [ref=e220]: 教师
                  - generic [ref=e221] [cursor=pointer]:
                    - radio "学生" [ref=e223]
                    - generic [ref=e225]: 学生
              - generic [ref=e226]:
                - generic [ref=e227]: 学号/工号
                - textbox "学号/工号" [ref=e231]:
                  - /placeholder: 学生填学号，教师填工号
              - generic [ref=e232]:
                - generic [ref=e233]: 归属学院（教师数据范围依赖此字段）
                - generic [ref=e236] [cursor=pointer]:
                  - generic:
                    - combobox "归属学院（教师数据范围依赖此字段）" [ref=e238]
                    - generic [ref=e239]: 可不选
              - generic [ref=e244]:
                - generic [ref=e245]: 联系电话
                - textbox "联系电话" [ref=e249]:
                  - /placeholder: 请输入联系电话
              - generic [ref=e250]:
                - generic [ref=e251]: 邮箱
                - textbox "邮箱" [ref=e255]:
                  - /placeholder: 请输入邮箱
              - generic [ref=e256]:
                - generic [ref=e257]: 状态
                - radiogroup "状态" [ref=e259]:
                  - generic [ref=e260] [cursor=pointer]:
                    - radio "正常" [checked] [ref=e262]
                    - generic [ref=e264]: 正常
                  - generic [ref=e265] [cursor=pointer]:
                    - radio "停用" [ref=e267]
                    - generic [ref=e269]: 停用
            - generic [ref=e270]:
              - button "取消" [ref=e271] [cursor=pointer]
              - button "保存" [ref=e273] [cursor=pointer]
        - text: "* *"
```

# Test source

```ts
  1  | import { test, expect } from '@playwright/test'
  2  | import { loginAs, uniq, dismissMessages } from './helpers'
  3  | 
  4  | /**
  5  |  * 02 系统维护模块（admin）
  6  |  * 覆盖第 27 课补齐的功能：用户新增、角色编辑、菜单树、分配菜单。
  7  |  */
  8  | test.describe('02 系统维护', () => {
  9  |   test('用户新增-列表可见并可编辑', async ({ browser }) => {
  10 |     const { context, page } = await loginAs(browser, 'admin')
  11 |     const username = uniq('e2euser').replace(/-/g, '')
  12 |     await page.goto('/#/user')
  13 |     await page.getByRole('button', { name: '新增用户' }).click()
  14 |     await page.getByPlaceholder('3~50 位，唯一').fill(username)
  15 |     await page.getByPlaceholder('6~100 位').fill('123456')
  16 |     await page.getByPlaceholder('请输入姓名').fill('E2E新增用户')
  17 |     await page.getByRole('button', { name: '创建' }).click()
  18 |     await expect(page.getByText('新增用户成功')).toBeVisible({ timeout: 10_000 })
  19 |     await dismissMessages(page)
  20 | 
  21 |     // 查询该账号，列表应出现
  22 |     await page.getByPlaceholder('账号/姓名/学号工号').fill(username)
  23 |     await page.getByRole('button', { name: '查询' }).click()
  24 |     await expect(page.locator('.el-table__body')).toContainText(username)
  25 | 
  26 |     // 编辑：改姓名
  27 |     await page.getByRole('button', { name: '编辑' }).first().click()
> 28 |     await page.getByPlaceholder('请输入姓名').fill('E2E改名')
     |                                          ^ Error: locator.fill: Error: strict mode violation: getByPlaceholder('请输入姓名') resolved to 2 elements:
  29 |     await page.getByRole('button', { name: '保存' }).click()
  30 |     await expect(page.getByText('保存成功')).toBeVisible({ timeout: 10_000 })
  31 |     await dismissMessages(page)
  32 | 
  33 |     // 清理：彻底删除刚建的用户
  34 |     const res = await page.request.get(`/api-dev/system/user/list?pageNum=1&pageSize=10&keyword=${username}`)
  35 |     const body = await res.json()
  36 |     const id = body.data.records[0].id
  37 |     await page.request.delete(`/api-dev/system/user/${id}/hard`)
  38 |     await context.close()
  39 |   })
  40 | 
  41 |   test('角色-新增、编辑（第 27 课修复的 403 路径）', async ({ browser }) => {
  42 |     const { context, page } = await loginAs(browser, 'admin')
  43 |     const code = uniq('E2EROLE').replace(/-/g, '')
  44 |     await page.goto('/#/role')
  45 |     await page.getByRole('button', { name: '新增角色' }).click()
  46 |     await page.getByPlaceholder('如 counselor').fill(code)
  47 |     await page.getByPlaceholder('如 辅导员').fill('E2E角色')
  48 |     await page.getByRole('button', { name: '保存' }).click()
  49 |     await expect(page.getByText('新增成功')).toBeVisible({ timeout: 10_000 })
  50 |     await dismissMessages(page)
  51 | 
  52 |     // 找到新角色行 → 编辑 → 改名（此前该按钮不可见 / 接口 403）
  53 |     const row = page.locator('tr', { hasText: code })
  54 |     await expect(row).toBeVisible()
  55 |     await row.getByRole('button', { name: '编辑' }).click()
  56 |     await page.getByPlaceholder('如 辅导员').fill('E2E角色改名')
  57 |     await page.getByRole('button', { name: '保存' }).click()
  58 |     await expect(page.getByText('修改成功')).toBeVisible({ timeout: 10_000 })
  59 |     await dismissMessages(page)
  60 | 
  61 |     // 分配菜单对话框能打开（system:role:assign 权限点修复的验证）
  62 |     await page.locator('tr', { hasText: code }).getByRole('button', { name: '分配菜单' }).click()
  63 |     await expect(page.locator('.el-dialog').getByText('分配菜单 -')).toBeVisible()
  64 |     await expect(page.locator('.el-tree')).toBeVisible()
  65 |     await page.getByRole('button', { name: '取消' }).click()
  66 | 
  67 |     // 清理
  68 |     const roles = await (await page.request.get('/api-dev/system/role/list')).json()
  69 |     const id = roles.data.find((r) => r.roleCode === code)?.id
  70 |     if (id) await page.request.delete(`/api-dev/system/role/${id}/hard`)
  71 |     await context.close()
  72 |   })
  73 | 
  74 |   test('菜单权限页-菜单树可加载', async ({ browser }) => {
  75 |     const { context, page } = await loginAs(browser, 'admin')
  76 |     await page.goto('/#/menu')
  77 |     await expect(page.locator('.menu-tree')).toBeVisible({ timeout: 10_000 })
  78 |     await expect(page.locator('.menu-tree')).toContainText('用户管理')
  79 |     await expect(page.locator('.menu-tree')).toContainText('危机处理')
  80 |     await context.close()
  81 |   })
  82 | })
  83 | 
```