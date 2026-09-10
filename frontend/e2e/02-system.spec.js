import { test, expect } from '@playwright/test'
import { loginAs, uniq, dismissMessages } from './helpers'

/**
 * 02 系统维护模块（admin）
 * 覆盖第 27 课补齐的功能：用户新增、角色编辑、菜单树、分配菜单。
 */
test.describe('02 系统维护', () => {
  test('用户新增-列表可见并可编辑', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'admin')
    const username = uniq('e2euser').replace(/-/g, '')
    await page.goto('/#/user')
    await page.getByRole('button', { name: '新增用户' }).click()
    // ⚠️ 弹窗关闭后 DOM 仍在页面里（Element Plus 默认不销毁）→ 同名 placeholder 会匹配到多个，
    //    因此表单元素必须限定在「当前可见的弹窗」内（strict mode 是 E2E 最常见的报错，见 docs/10 规范）
    const createDlg = page.locator('.el-dialog:visible')
    await createDlg.getByPlaceholder('3~50 位，唯一').fill(username)
    await createDlg.getByPlaceholder('6~100 位').fill('123456')
    await createDlg.getByPlaceholder('请输入姓名').fill('E2E新增用户')
    await createDlg.getByRole('button', { name: '创建' }).click()
    await expect(page.getByText('新增用户成功')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(page)

    // 查询该账号，列表应出现
    await page.getByPlaceholder('账号/姓名/学号工号').fill(username)
    await page.getByRole('button', { name: '查询' }).click()
    await expect(page.locator('.el-table__body')).toContainText(username)

    // 编辑：改姓名
    await page.getByRole('button', { name: '编辑' }).first().click()
    await page.locator('.el-dialog:visible').getByPlaceholder('请输入姓名').fill('E2E改名')
    await page.locator('.el-dialog:visible').getByRole('button', { name: '保存' }).click()
    await expect(page.getByText('保存成功')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(page)

    // 清理：彻底删除刚建的用户
    const res = await page.request.get(`/api-dev/system/user/list?pageNum=1&pageSize=10&keyword=${username}`)
    const body = await res.json()
    const id = body.data.records[0].id
    await page.request.delete(`/api-dev/system/user/${id}/hard`)
    await context.close()
  })

  test('角色-新增、编辑（第 27 课修复的 403 路径）', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'admin')
    const code = uniq('E2EROLE').replace(/-/g, '')
    await page.goto('/#/role')
    await page.getByRole('button', { name: '新增角色' }).click()
    await page.getByPlaceholder('如 counselor').fill(code)
    await page.getByPlaceholder('如 辅导员').fill('E2E角色')
    await page.getByRole('button', { name: '保存' }).click()
    await expect(page.getByText('新增成功')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(page)

    // 找到新角色行 → 编辑 → 改名（此前该按钮不可见 / 接口 403）
    const row = page.locator('tr', { hasText: code })
    await expect(row).toBeVisible()
    await row.getByRole('button', { name: '编辑' }).click()
    await page.getByPlaceholder('如 辅导员').fill('E2E角色改名')
    await page.getByRole('button', { name: '保存' }).click()
    await expect(page.getByText('修改成功')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(page)

    // 分配菜单对话框能打开（system:role:assign 权限点修复的验证）
    await page.locator('tr', { hasText: code }).getByRole('button', { name: '分配菜单' }).click()
    await expect(page.locator('.el-dialog:visible').getByText('分配菜单 -')).toBeVisible()
    await expect(page.locator('.el-tree')).toBeVisible()
    await page.getByRole('button', { name: '取消' }).click()

    // 清理
    const roles = await (await page.request.get('/api-dev/system/role/list')).json()
    const id = roles.data.find((r) => r.roleCode === code)?.id
    if (id) await page.request.delete(`/api-dev/system/role/${id}/hard`)
    await context.close()
  })

  test('菜单权限页-菜单树可加载', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'admin')
    await page.goto('/#/menu')
    await expect(page.locator('.menu-tree')).toBeVisible({ timeout: 10_000 })
    await expect(page.locator('.menu-tree')).toContainText('用户管理')
    await expect(page.locator('.menu-tree')).toContainText('危机处理')
    await context.close()
  })
})
