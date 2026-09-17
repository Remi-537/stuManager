import { expect } from '@playwright/test'

/** 所有 E2E 账号统一密码 */
export const PASSWORD = '123456'

/** 七个角色 → 登录账号（第 35 课新增 clubleader：社团负责人） */
export const ACCOUNTS = {
  admin: 'admin',
  dean: 'dean',
  secretary: 'secretary',
  counselor: 'counselor',
  stuadmin: 'stuadmin',
  student: 'zhangsan',
  clubleader: 'clubleader',
}

/** 菜单文案（与 Layout.vue 的 el-menu-item 一一对应；第 49 课：党团管理拆党员/团员/我的入党/我的团员） */
export const MENUS = {
  user: '用户管理',
  role: '角色管理',
  menu: '菜单权限',
  college: '学院管理',
  major: '专业管理',
  class: '班级管理',
  student: '学生管理',
  leave: '我的请假',
  approve: '请假审批',
  disc: '违纪管理',
  aid: '资助管理',
  party: '党员管理',
  league: '团员管理',
  myParty: '我的入党',
  myLeague: '我的团员',
  assess: '综合素质测评',
  award: '评奖评优',
  crisis: '危机处理',
  activity: '活动管理',
  myActivity: '我的活动',
  org: '社团学生会管理',
  orgView: '社团学生会',
  myOrg: '我的组织',
  message: '我的消息',
}

/** 第 49 课群众链路专用账号：李四（学生角色、无党团档案，不入 ACCOUNTS 以免 01-rbac 拿它跑菜单矩阵） */
// （第 49 课注：群众线 E2E 不再复用既有账号——lisi 在开发库是辅导员角色；10-party.spec.js 每次自建 EM 学号新生）

/** 每个角色"应该看到"的菜单集合（与 docs/10 第 4.1 节矩阵一致；
 *  第 44 课：全员+仪表盘(顶)/公告通知(消息前)；组织菜单管理侧叫"社团学生会管理"；
 *  第 49 课：党团管理拆分——教师侧"党员管理 + 团员管理"两列相邻，学生侧"我的入党 + 我的团员"两列相邻） */
export const EXPECTED_MENUS = {
  admin: ['仪表盘', '用户管理', '角色管理', '菜单权限', '学院管理', '专业管理', '班级管理', '学生管理',
    '请假审批', '违纪管理', '资助管理', '党员管理', '团员管理', '综合素质测评', '评奖评优', '危机处理',
    '活动管理', '社团学生会管理', '我的组织', '重点建档', '征兵管理', '媒体宣传', '就业升学管理', '公告通知', '我的消息'],
  dean: ['仪表盘', '学生管理', '请假审批', '违纪管理', '资助管理', '党员管理', '团员管理', '综合素质测评', '评奖评优', '危机处理',
    '活动管理', '社团学生会管理', '重点建档', '征兵管理', '媒体宣传', '就业升学管理', '公告通知', '我的消息'],
  secretary: ['仪表盘', '学生管理', '请假审批', '违纪管理', '资助管理', '党员管理', '团员管理', '综合素质测评', '评奖评优', '危机处理',
    '活动管理', '社团学生会管理', '重点建档', '征兵管理', '媒体宣传', '就业升学管理', '公告通知', '我的消息'],
  counselor: ['仪表盘', '学生管理', '请假审批', '违纪管理', '资助管理', '党员管理', '团员管理', '综合素质测评', '评奖评优', '危机处理',
    '活动管理', '社团学生会', '重点建档', '征兵管理', '媒体宣传', '就业升学管理', '公告通知', '我的消息'],
  // 学生管理员 = 学生（第 29 课口径）+ 活动管理权（第 32 课）+ 本院组织管理权（第 35 课）
  stuadmin: ['仪表盘', '我的信息', '我的请假', '我的违纪', '资助管理', '我的入党', '我的团员', '我的综测', '评奖评优',
    '活动管理', '我的活动', '社团学生会管理', '我的组织', '我的应征', '就业升学填报', '公告通知', '我的消息'],
  student: ['仪表盘', '我的信息', '我的请假', '我的违纪', '资助管理', '我的入党', '我的团员', '我的综测', '评奖评优',
    '我的活动', '社团学生会管理', '我的组织', '我的应征', '就业升学填报', '公告通知', '我的消息'], // 张三档案兼 club_leader（seed 角色绑定），管理文案
  // 社团负责人（第 35 课新增角色）：组织管理权（本组织）+ 我的组织 + 公告 + 消息
  clubleader: ['仪表盘', '社团学生会管理', '我的组织', '公告通知', '我的消息'],
}

/** 唯一后缀（避免与人工/历史数据冲突，保证用例可重跑） */
export const uniq = (prefix) => `${prefix}-${Date.now().toString().slice(-8)}`

/** UI 登录（同一个 page 复用） */
export async function login(page, username) {
  await page.goto('/#/login')
  await page.getByPlaceholder('学生=学号').fill(username)   // 第 44 课：占位符改"学生=学号/教师=工号/管理员=账号"，账号仍走用户名通道
  await page.getByPlaceholder('请输入密码').fill(PASSWORD)
  await page.getByRole('button', { name: /登\s*录/ }).click()
  await expect(page.locator('.menu')).toBeVisible({ timeout: 20_000 })
  await expect(page.locator('.menu .el-menu-item').first()).toBeVisible()
}

/** 独立上下文登录：多角色用例互不污染 Cookie（Sa-Token 是 Cookie 模式） */
export async function loginAs(browser, role) {
  const context = await browser.newContext()
  const page = await context.newPage()
  await login(page, ACCOUNTS[role])
  return { context, page }
}

/**
 * 当前页面左侧菜单文案（去掉 emoji，只留中文）。
 * 第 42 课：侧栏出现「系统管理」折叠子菜单——子项要等展开才挂载进 DOM，
 * 所以采集前把未展开的折叠组点开（textContent 本身不受可见性影响，无需等动画）。
 */
export async function menuLabels(page) {
  const groups = page.locator('.menu .el-sub-menu')
  const n = await groups.count()
  for (let i = 0; i < n; i++) {
    const inner = groups.nth(i).locator('> .el-menu')
    if (!(await inner.isVisible().catch(() => false))) {
      await groups.nth(i).locator('> .el-sub-menu__title').click()
    }
  }
  const raw = await page.locator('.menu .el-menu-item').allTextContents()
  return raw.map((t) => t.replace(/[^\u4e00-\u9fa5]/g, '')).filter(Boolean)
}

/** 断言某个菜单是否可见 */
export async function expectMenu(page, label, visible = true) {
  const labels = await menuLabels(page)
  expect(labels.includes(label), `菜单「${label}」应${visible ? '可见' : '不可见'}，实际：${labels.join('、')}`)
    .toBe(visible)
}

/** 调接口并返回 body（page.request 自动带当前上下文 Cookie） */
export async function api(page, method, url, data) {
  const res = await page.request[method](url, data ? { data } : undefined)
  return res.json()
}

/** 关闭页面上的所有 Element Plus 提示（避免遮挡点击）——失败也不报错 */
export async function dismissMessages(page) {
  await page.evaluate(() => {
    document.querySelectorAll('.el-message').forEach((el) => el.remove())
  }).catch(() => {})
}
