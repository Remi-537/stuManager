import { test, expect } from '@playwright/test'
import { loginAs, uniq, api } from './helpers'

/**
 * 03 违纪（第 44 课：按钮按身份显隐 + 事件状态"已解除"联动 + 查看详情聚合弹窗）
 * 说明：登记/决定/生效/申诉/解除全链路用接口准备（arrange，同 03-leave 的分工），
 * 界面负责"按钮显隐 + 状态文案 + 详情弹窗"断言（act + assert）。
 * 前置数据：counselor 带班绑定（lesson28-e2e-accounts.sql），zhangsan=张三在该班。
 */

/** 违纪发生时间：取 24 小时前的本地时间（后端校验"不能晚于当前"） */
const pastTs = () => {
  const d = new Date(Date.now() - 24 * 3600 * 1000)
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}:00`
}
const pastDate = () => pastTs().slice(0, 10)

/** 在事件分页里按"违纪事实"找到我们刚造的那一行（最新在前，翻一页足够） */
async function findCaseRow(page, desc) {
  for (let i = 0; i < 12; i++) {
    const res = await api(page, 'get', '/api-dev/disc/case/page?pageNum=1&pageSize=100')
    if (res.code === 200) {
      const row = res.data.records.find((r) => r.description === desc)
      if (row) return row
    }
    await new Promise((r) => setTimeout(r, 500))
  }
  return null
}

test.describe('03 违纪', () => {
  test('师生按钮显隐 + 已解除状态联动 + 查看详情聚合弹窗', async ({ browser }) => {
    const desc = uniq('E2E违纪事实')
    const decisionNo = uniq('校学字E2E')
    const appealReason = uniq('E2E申诉理由')
    const removeReason = uniq('E2E解除理由')

    // ── arrange ①：辅导员登记事件（数据范围=本班） ─────────────────
    const counselor = await loginAs(browser, 'counselor')
    const stuRes = await api(counselor.page, 'get', '/api-dev/student/page?pageNum=1&pageSize=100&keyword=张三')
    const studentRow = stuRes.code === 200 && stuRes.data.records.length ? stuRes.data.records[0] : null
    expect(studentRow, '辅导员范围内查不到张三：请重跑 lesson28-e2e-accounts.sql（辅导员带班绑定）').toBeTruthy()
    const created = await api(counselor.page, 'post', '/api-dev/disc/case', {
      studentId: studentRow.id, occurTime: pastTs(), location: 'E2E地点', description: desc,
    })
    expect(created.code, JSON.stringify(created)).toBe(200)

    // ── arrange ②：书记作出处分决定 + 告知生效 ─────────────────────
    const secretary = await loginAs(browser, 'secretary')
    const caseRow = await findCaseRow(secretary.page, desc)
    expect(caseRow, '书记侧事件列表找不到刚登记的事件').toBeTruthy()
    const decRes = await api(secretary.page, 'post', `/api-dev/disc/decision/${caseRow.id}`, {
      discLevel: 3, decisionNo, decisionDate: pastDate(), validPeriod: 12, remark: 'E2E',
    })
    expect(decRes.code, JSON.stringify(decRes)).toBe(200)
    const decisionId = decRes.data
    const effRes = await api(secretary.page, 'put', `/api-dev/disc/decision/${decisionId}/effect`)
    expect(effRes.code, JSON.stringify(effRes)).toBe(200)

    // ── assert ③：学生 UI——只见本人动作（申诉/申请解除/查看详情），不见教师审批动作 ──
    const student = await loginAs(browser, 'student')
    await student.page.goto('/#/disc')
    const stuRow = student.page.locator('tr', { hasText: desc })
    await expect(stuRow, '学生看不到本人事件：确认张三档案在辅导员带班内').toBeVisible({ timeout: 10_000 })
    await expect(stuRow.getByRole('button', { name: '申诉' })).toBeVisible()
    await expect(stuRow.getByRole('button', { name: '申请解除' })).toBeVisible()
    await expect(stuRow.getByRole('button', { name: '作出决定' })).toHaveCount(0)
    await expect(stuRow.getByRole('button', { name: '告知生效' })).toHaveCount(0)

    // 查看详情弹窗（聚合接口）：事件信息 + 决定（文号/级别/状态）+ 空记录占位
    await stuRow.getByRole('button', { name: '查看详情' }).click()
    const stuDlg = student.page.locator('.el-dialog:visible').filter({ hasText: '违纪事件详情' })
    await expect(stuDlg.getByRole('button', { name: '关闭' }).first()).toBeVisible()
    await expect(stuDlg).toContainText(decisionNo)
    await expect(stuDlg).toContainText('记过')
    await expect(stuDlg).toContainText('已生效')
    await expect(stuDlg).toContainText('暂无申诉记录')
    await expect(stuDlg).toContainText('暂无解除申请记录')
    await stuDlg.getByRole('button', { name: '关闭' }).first().click()

    // ── assert ④：dean 虽持有 disc:appeal:add / disc:remove:add 权限点（菜单 33~58 全量），
    //             教师身份也不显示学生动作按钮——第 44 课显隐规则的核心回归 ──
    const dean = await loginAs(browser, 'dean')
    await dean.page.goto('/#/disc')
    const deanRow = dean.page.locator('tr', { hasText: desc })
    await expect(deanRow).toBeVisible({ timeout: 10_000 })
    await expect(deanRow.getByRole('button', { name: '申诉' })).toHaveCount(0)
    await expect(deanRow.getByRole('button', { name: '申请解除' })).toHaveCount(0)
    await expect(deanRow.getByRole('button', { name: '查看详情' })).toBeVisible()
    await dean.context.close()

    // ── arrange ⑤：学生申诉 → 书记处理（维持）→ 学生申请解除 → 书记批准 ──
    const ap = await api(student.page, 'post', '/api-dev/disc/appeal', { decisionId, reason: appealReason })
    expect(ap.code, JSON.stringify(ap)).toBe(200)
    const h1 = await api(secretary.page, 'put', `/api-dev/disc/appeal/${ap.data}/handle`, { result: 1, remark: 'E2E维持' })
    expect(h1.code, JSON.stringify(h1)).toBe(200)
    const rm = await api(student.page, 'post', '/api-dev/disc/remove', { decisionId, reason: removeReason })
    expect(rm.code, JSON.stringify(rm)).toBe(200)
    const h2 = await api(secretary.page, 'put', `/api-dev/disc/remove/${rm.data}/approve`, { result: 1, remark: 'E2E批准解除' })
    expect(h2.code, JSON.stringify(h2)).toBe(200)

    // ── assert ⑥：决定=已解除 → 事件状态列显示"已解除"（不再显示"已处分"），
    //             学生侧审批动作按钮也随之消失；详情弹窗带出申诉/解除记录与状态文案 ──
    await student.page.reload()
    await expect(stuRow).toContainText('已解除')
    await expect(stuRow, '已解除的事件不应再显示"已处分"').not.toContainText('已处分')
    await expect(stuRow.getByRole('button', { name: '申诉' })).toHaveCount(0)
    await expect(stuRow.getByRole('button', { name: '申请解除' })).toHaveCount(0)

    await stuRow.getByRole('button', { name: '查看详情' }).click()
    const dlg2 = student.page.locator('.el-dialog:visible').filter({ hasText: '违纪事件详情' })
    await expect(dlg2.getByRole('button', { name: '关闭' }).first()).toBeVisible()
    await expect(dlg2).toContainText(appealReason)
    await expect(dlg2).toContainText('已处理')
    await expect(dlg2).toContainText(removeReason)
    await expect(dlg2).toContainText('已批准')
    await expect(dlg2).toContainText('已解除')

    await student.context.close()
    await secretary.context.close()
    await counselor.context.close()
  })

  test('学生页面空态可达（不弹权限错误）', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'student')
    await page.goto('/#/disc')
    await expect(page.locator('.main')).toBeVisible()
    await expect(page.locator('.el-message--error')).toHaveCount(0)
    await context.close()
  })
})
