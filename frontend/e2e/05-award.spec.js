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
    const deanRow = dean.page.locator('tr:visible', { hasText: itemName })
    await expect(deanRow).toBeVisible()
    await deanRow.getByRole('button', { name: '发布申报' }).click()
    await expect(dean.page.getByText('已发布申报')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)

    // 学生界面：申请推荐 → 申请（选奖项 + 填理由）
    const student = await loginAs(browser, 'student')
    await student.page.goto('/#/award')
    await student.page.getByRole('tab', { name: '申请推荐' }).click()
    await student.page.getByRole('button', { name: '申请 / 推荐' }).click()
    const applyDlg = student.page.locator('.el-dialog:visible').filter({ hasText: '申请 / 推荐' })
    await applyDlg.locator('.el-select').first().click()
    await student.page.getByRole('option', { name: itemName }).click()
    await applyDlg.getByPlaceholder('简述符合的评选条件与主要事迹').fill('E2E 自荐理由')
    await applyDlg.getByRole('button', { name: '提交' }).click()
    await expect(student.page.getByText('提交成功')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(student.page)
    // 学生端有两个标签页（申请 / 结果），el-tabs 未激活的页仍在 DOM 里 → 用 :visible 限定，
    // 否则 .el-table__body 会匹配到多个表格而触发 strict mode 报错
    await expect(student.page.locator('.el-tab-pane:visible .el-table__body')).toContainText(itemName)

    // 学院审核（dean）：先把奖项推进到"学院审核中"
    await dean.page.goto('/#/award')
    await dean.page.getByPlaceholder('名称模糊').fill(itemName)
    await dean.page.getByRole('button', { name: '查询' }).click()
    await dean.page.locator('tr:visible', { hasText: itemName }).getByRole('button', { name: '开始学院审核' }).click()
    await expect(dean.page.getByText('已进入学院审核阶段')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)

    await dean.page.getByRole('tab', { name: '审核' }).click()
    await dean.page.locator('.el-tab-pane:visible').getByPlaceholder('姓名模糊').fill('张三')
    await dean.page.getByRole('button', { name: '查询' }).click()
    await dean.page.locator('tr:visible', { hasText: itemName }).getByRole('button', { name: '学院通过' }).click()
    await dean.page.locator('.el-message-box__input input').fill('E2E 学院通过')
    await dean.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
    await expect(dean.page.getByText('已学院通过')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)

    // 学校审定（admin）：先把奖项推进到"学校审定中"
    await dean.page.getByRole('tab', { name: '奖项管理' }).click()
    await dean.page.getByPlaceholder('名称模糊').fill(itemName)
    await dean.page.getByRole('button', { name: '查询' }).click()
    await dean.page.locator('tr:visible', { hasText: itemName }).getByRole('button', { name: '开始学校审定' }).click()
    await expect(dean.page.getByText('已进入学校审定阶段')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)

    const admin = await loginAs(browser, 'admin')
    await admin.page.goto('/#/award')
    await admin.page.getByRole('tab', { name: '审核' }).click()
    await admin.page.getByRole('button', { name: '查询' }).click()
    await admin.page.locator('tr:visible', { hasText: itemName }).getByRole('button', { name: '学校通过' }).click()
    await admin.page.locator('.el-message-box__input input').fill('E2E 学校通过')
    await admin.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
    await expect(admin.page.getByText('已学校通过')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(admin.page)

    // 定名单（dean，名额 1 → 张三获奖）
    await dean.page.goto('/#/award')
    await dean.page.getByPlaceholder('名称模糊').fill(itemName)
    await dean.page.getByRole('button', { name: '查询' }).click()
    await dean.page.locator('tr:visible', { hasText: itemName }).getByRole('button', { name: '定名单' }).click()
    await dean.page.locator('.el-message-box').getByRole('button', { name: '确定' }).click()
    await expect(dean.page.getByText('名单已确定')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)

    // 结果查询：张三 rank 1
    // 【用例规范】先按"唯一关键字"过滤查询，再断言——原因有两条，都踩过坑：
    //   ① 结果表默认查全量且 ORDER BY item_id ASC + LIMIT 10，历史数据堆积后新记录会被挤到第 2 页（偶发红）；
    //   ② admin 的页面在第 85 行就打开过，这里 goto 同一 URL 属于同文档跳转，不会重新挂载组件，
    //      表格里还是"定名单之前"的旧数据 → 必须触发一次查询把数据重新拉回来。
    await admin.page.goto('/#/award')
    await admin.page.getByRole('tab', { name: '结果查询' }).click()
    const resultPane = admin.page.locator('.el-tab-pane:visible')
    // 注意：可见面板里有两个 el-select——查询表单的"奖项" + 分页的"10 条/页"，
    // 所以限定在查询表单 .toolbar 内部取；直接点 role=combobox 会点到 Element Plus 内部只读 input 上（点不动）。
    await resultPane.locator('.toolbar .el-select').click()
    await admin.page.getByRole('option', { name: itemName }).click()    // @change 已自动查询一次
    await resultPane.getByRole('button', { name: '查询' }).click()      // 再点一次，保证是"当前"数据
    const resultRow = resultPane.locator('tr:visible', { hasText: itemName })
    await expect(resultRow).toBeVisible()
    await expect(resultRow).toContainText('张三')

    // 公示 + 发文
    await dean.page.goto('/#/award')
    await dean.page.getByPlaceholder('名称模糊').fill(itemName)
    await dean.page.getByRole('button', { name: '查询' }).click()
    await dean.page.locator('tr:visible', { hasText: itemName }).getByRole('button', { name: '开始公示' }).click()
    await expect(dean.page.getByText('已开始公示')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(dean.page)
    await dean.page.getByRole('button', { name: '查询' }).click()
    await dean.page.locator('tr:visible', { hasText: itemName }).getByRole('button', { name: '发文结束' }).click()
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

  test('资格校验-同一奖项重复申请被后端拦截（界面提示 + 接口复核）', async ({ browser }) => {
    const dean = await loginAs(browser, 'dean')
    const itemName = uniq('E2E去重奖项')

    // Arrange：自己造一条"申报中"的奖项再测重复申请。
    // 【为什么不能"随便找一个申报中的奖项，没有就跳过"】
    // 这种写法让用例的覆盖强度随库里的存量数据浮动——库一清空它就静默 skip，回归网破了个洞还不知道。
    // 用例要自给自足：自己造前置、自己断言、自己收尾。
    const create = await api(dean.page, 'post', '/api-dev/award/item', {
      itemName,
      itemType: 1,
      awardLevel: 3,
      amount: 500.0,
      quota: 5,
      academicYear: '2025-2026',
      applyStart: '2026-09-01',
      applyEnd: '2026-09-30',
      requireNoDiscipline: 1,
      requireDifficulty: 0,
      remark: 'E2E 重复申请用例专用',
    })
    expect(create.code, JSON.stringify(create)).toBe(200)
    const publish = await api(dean.page, 'put', `/api-dev/award/item/${create.data}/publish`)
    expect(publish.code, JSON.stringify(publish)).toBe(200)

    const student = await loginAs(browser, 'student')
    await student.page.goto('/#/award')
    // 这条用例每一步都很轻，15 秒还出不来就是真卡住了——直接报"卡在哪个元素"，
    // 好过干等 120 秒再给一句没有信息量的超时（第 34 课排障经验）
    student.page.setDefaultTimeout(15_000)

    const applyOnce = async (reason) => {
      // 每次都先 reload，而不是 goto('/#/award')：
      // goto 到"当前已经是这个"的 URL 属于同文档跳转，Vue 组件不会重新挂载；
      // 第二次提交被后端拦下时前端不会关弹窗，残留的遮罩层会把「申请 / 推荐」按钮挡住，点击一直等不到（卡死）。
      // reload 强制重挂载，把"上一次操作留下的界面状态"清零——这才是用例该有的确定性。
      await student.page.reload()
      await student.page.getByRole('tab', { name: '申请推荐' }).click()
      await student.page.getByRole('button', { name: '申请 / 推荐' }).click()
      const dlg = student.page.locator('.el-dialog:visible').filter({ hasText: '申请 / 推荐' })
      await expect(dlg).toBeVisible()
      await dlg.locator('.el-select').first().click()
      await student.page.getByRole('option', { name: itemName }).click()
      await dlg.getByPlaceholder('简述符合的评选条件与主要事迹').fill(reason)
      await dlg.getByRole('button', { name: '提交' }).click()
    }

    // 第一次：正常提交
    await applyOnce('E2E 首次申请')
    await expect(student.page.getByText('提交成功')).toBeVisible({ timeout: 10_000 })
    await dismissMessages(student.page)

    // 第二次：后端拦截（业务异常 → 前端把 message 原样弹出）
    await applyOnce('E2E 重复申请')
    await expect(student.page.getByText(/已申请此奖项|不能重复申请/)).toBeVisible({ timeout: 10_000 })
    await dismissMessages(student.page)

    // 接口复核：重复提交没有落库，该奖项下本人只有 1 条申请
    const list = await api(student.page, 'get',
      `/api-dev/award/application/page?itemId=${create.data}&pageNum=1&pageSize=10`)
    expect(list.code, JSON.stringify(list)).toBe(200)
    expect(list.data.records.length, '重复申请不应落库').toBe(1)

    await dean.context.close()
    await student.context.close()
  })
})
