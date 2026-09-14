import { test, expect } from '@playwright/test'
import { loginAs, uniq, api, dismissMessages } from './helpers'

/**
 * 09 社团与学生会（第 35 课）
 *
 * 覆盖链路：
 *   ① 学生申请加入组织（可选部门）→ 审批 → 我的组织可见（带审批进度条）
 *   ② 在册成员申请任职（副职）→ 审批 → 身份变更
 *   ③ 学生申请成立组织 → 院团委审批 → 组织建档（树里出现）
 *   ④ 权限反例：辅导员无审批权、学生不能管成员；院长与书记同权
 *
 * 数据全部用 E2E 前缀命名，由 frontend/e2e/cleanup.sql 统一清理，用例可反复执行。
 */
const ORG = '/api-dev/org'

/** 建一个 E2E 组织（院级管理者操作），返回 unitId */
async function createE2eUnit(page, name, unitType = 1) {
  const res = await api(page, 'post', `${ORG}/unit`, { unitName: name, unitType })
  expect(res.code, JSON.stringify(res)).toBe(200)
  return res.data
}

/** 给组织加成员 */
async function addE2eMember(page, unitId, studentId, role) {
  const res = await api(page, 'post', `${ORG}/unit/${unitId}/member`, { studentId, memberRole: role })
  expect(res.code, JSON.stringify(res)).toBe(200)
  return res.data
}

/** 按姓名取学生档案 ID（张三 = E2E 学生账号） */
async function studentIdOf(page, keyword) {
  const res = await api(page, 'get', `/api-dev/student/page?keyword=${encodeURIComponent(keyword)}&pageNum=1&pageSize=5`)
  expect(res.code, JSON.stringify(res)).toBe(200)
  return res.data.records[0].id
}

/** 在待审列表里按组织名找申请并审批通过 */
async function approveByUnitName(page, unitName) {
  const audit = await api(page, 'get', `${ORG}/apply/member/audit/page?status=0&pageNum=1&pageSize=50`)
  expect(audit.code, JSON.stringify(audit)).toBe(200)
  const target = audit.data.records.find((r) => r.unitName === unitName)
  expect(target, `待审列表应包含 ${unitName} 的申请`).toBeTruthy()
  const ok = await api(page, 'put', `${ORG}/apply/member/${target.id}/approve`)
  expect(ok.code, JSON.stringify(ok)).toBe(200)
}

test.describe('09 社团与学生会', () => {
  test('入社链路-学生申请加入 → 院级审批 → 我的组织可见（带进度）', async ({ browser }) => {
    const secretary = await loginAs(browser, 'secretary')
    const unitName = uniq('E2E社团')
    await createE2eUnit(secretary.page, unitName)

    // 学生在界面上选中该组织 → 申请加入
    const student = await loginAs(browser, 'student')
    await student.page.goto('/#/org')
    // 第 47 课改版：树面板 → 入口中心下钻（hub 卡片→社团列表卡片→详情）
    await student.page.locator('.hub-card').filter({ has: student.page.locator('.hub-name', { hasText: '社团' }) }).click()
    await student.page.locator('.org-card', { hasText: unitName }).first().click()
    await student.page.getByRole('button', { name: '申请加入' }).click()
    const dlg = student.page.getByRole('dialog', { name: '申请加入组织' })
    await dlg.getByPlaceholder('申请理由（必填）').fill('E2E 想加入这个组织')
    await dlg.getByRole('button', { name: '提交申请' }).click()
    await expect(student.page.getByText(/申请已提交/)).toBeVisible({ timeout: 10_000 })
    await dismissMessages(student.page)

    // 院团委（书记）审批通过
    await approveByUnitName(secretary.page, unitName)

    // 学生端"我的组织"：出现该组织，身份=成员
    await student.page.goto('/#/my-org')
    const card = student.page.locator('.org-card', { hasText: unitName })
    await expect(card).toBeVisible({ timeout: 10_000 })
    await expect(card).toContainText('成员')
    // 申请记录的进度条走到"结果"，状态已通过
    await expect(student.page.locator('.el-table:visible', { hasText: unitName })).toContainText('已通过')

    await student.context.close()
    await secretary.context.close()
  })

  test('任职链路-成员申请副职 → 审批 → 我的组织身份变更', async ({ browser }) => {
    const secretary = await loginAs(browser, 'secretary')
    const unitName = uniq('E2E任职社团')
    const unitId = await createE2eUnit(secretary.page, unitName)
    const zhangSanId = await studentIdOf(secretary.page, '张三')
    await addE2eMember(secretary.page, unitId, zhangSanId, 5)      // 先以"成员"入册

    const student = await loginAs(browser, 'student')
    await student.page.goto('/#/my-org')
    const card = student.page.locator('.org-card', { hasText: unitName })
    await expect(card).toBeVisible({ timeout: 10_000 })
    await card.getByRole('button', { name: '申请任职' }).click()
    const dlg = student.page.getByRole('dialog', { name: '申请任职' })
    await dlg.locator('.el-select').click()
    await student.page.getByRole('option', { name: /副职/ }).click()
    await dlg.locator('textarea').fill('E2E 申请担任副职')
    await dlg.getByRole('button', { name: '提交申请' }).click()
    await expect(student.page.getByText(/任职申请已提交/)).toBeVisible({ timeout: 10_000 })
    await dismissMessages(student.page)

    await approveByUnitName(secretary.page, unitName)

    await student.page.reload()
    await expect(student.page.locator('.org-card', { hasText: unitName })).toContainText('副职')

    await student.context.close()
    await secretary.context.close()
  })

  test('成立链路-学生申请成立社团 → 院团委审批 → 组织建档', async ({ browser }) => {
    const student = await loginAs(browser, 'student')
    const orgName = uniq('E2E成立社团')

    await student.page.goto('/#/my-org')
    await student.page.getByRole('button', { name: '发起成立/解散申请' }).click()
    const dlg = student.page.getByRole('dialog', { name: '发起组织申请' })
    // 注意：弹窗里第一个 input 是"申请类型"的 radio（不能 fill），要按角色取 textbox
    await dlg.getByRole('textbox').first().fill(orgName)
    await dlg.locator('textarea').fill('E2E 申请成立社团，用于自动化测试')
    await dlg.getByRole('button', { name: '提交申请' }).click()
    await expect(student.page.getByText(/申请已提交/)).toBeVisible({ timeout: 10_000 })
    await dismissMessages(student.page)

    // 院团委审批该成立申请
    const secretary = await loginAs(browser, 'secretary')
    const audit = await api(secretary.page, 'get', `${ORG}/apply/audit/page?status=0&pageNum=1&pageSize=50`)
    const target = audit.data.records.find((r) => r.unitName === orgName)
    expect(target, '待审列表应包含该成立申请').toBeTruthy()
    const ok = await api(secretary.page, 'put', `${ORG}/apply/${target.id}/approve`)
    expect(ok.code, JSON.stringify(ok)).toBe(200)

    // 组织已建档（接口校验：树里能查到）
    const tree = await api(secretary.page, 'get', `${ORG}/unit/tree`)
    const flat = []
    const walk = (nodes) => nodes.forEach((n) => { flat.push(n); if (n.children?.length) walk(n.children) })
    walk(tree.data)
    expect(flat.some((n) => n.unitName === orgName), '审批通过后组织应出现在树里').toBe(true)

    // 学生端：切到"组织成立/解散申请"tab，进度显示已通过
    // （el-tabs 未激活面板仍在 DOM 里 → 必须切 tab + 用 :visible 限定，见 docs/10 用例规范）
    await student.page.reload()
    await student.page.getByRole('tab', { name: '组织成立/解散申请' }).click()
    await expect(student.page.locator('.el-tab-pane:visible .el-table', { hasText: orgName })).toContainText('已通过')

    await student.context.close()
    await secretary.context.close()
  })

  test('权限反例-辅导员无审批权/不能管成员；学生管不到别的组织；院长与书记同权', async ({ browser }) => {
    const student = await loginAs(browser, 'student')
    const orgName = uniq('E2E权限社团')
    const submit = await api(student.page, 'post', `${ORG}/apply`, {
      applyType: 1, unitType: 1, unitName: orgName, reason: 'E2E 权限用例',
    })
    expect(submit.code, JSON.stringify(submit)).toBe(200)
    const applyId = submit.data

    const dean = await loginAs(browser, 'dean')
    // 院长先建一个"别人的组织"，用于验证学生的数据范围闸
    const otherUnitId = await createE2eUnit(dean.page, uniq('E2E他人社团'))
    const zhangSanId = await studentIdOf(dean.page, '张三')

    // ① 辅导员：能看组织（org:list），但既无审批权、也无成员维护权（功能权限闸）
    const counselor = await loginAs(browser, 'counselor')
    const counselorApprove = await api(counselor.page, 'put', `${ORG}/apply/${applyId}/approve`)
    expect(counselorApprove.code, '辅导员不应有组织审批权').toBe(403)
    const counselorMember = await api(counselor.page, 'post', `${ORG}/unit/${otherUnitId}/member`, {
      studentId: zhangSanId, memberRole: 5,
    })
    expect(counselorMember.code, '辅导员不应有成员维护权限').toBe(403)

    // ② 学生：张三虽是自己组织（计算机协会/学生会）的正职，也管不到别的组织（数据范围闸）
    const studentCross = await api(student.page, 'post', `${ORG}/unit/${otherUnitId}/member`, {
      studentId: zhangSanId, memberRole: 5,
    })
    expect(studentCross.code, '学生不应能管理其他组织').toBe(403)

    // ③ 院长与书记同权：可以审批组织申请
    const approved = await api(dean.page, 'put', `${ORG}/apply/${applyId}/approve`)
    expect(approved.code, JSON.stringify(approved)).toBe(200)

    await counselor.context.close()
    await dean.context.close()
    await student.context.close()
  })
})
