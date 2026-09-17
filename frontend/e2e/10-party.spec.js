import { test, expect } from '@playwright/test'
import { login, loginAs, api, uniq, expectMenu, dismissMessages } from './helpers'

/**
 * 10 党团发展流程（第 49 课）全链路
 *
 * 覆盖：群众递交申请书（API 线）/ 学生端材料上传 → 提交审核 → 打回 → 重传 → 全通过 →
 *       书记推进 → 阶段2"非团员免交"；重复图 400；缺必答材料 submit 400；教师/学生四页拆分与菜单。
 *
 * 对种子的前置假设（测试库需满足，主线程核对；src/main/resources/db/lesson49-party-steps.sql）：
 *   P1 张三（zhangsan）有入党流程档案：party_profile.profile_type=1 + party_process 当前 stage=1、
 *      stage_status=0（进行中），且【无任何已推进过的历史】——本 spec 自适应"当前阶段"，
 *      每完整跑一遍链条推进一格；跑到 stage=5 完成后再跑会红（失败信息含复位提示）。
 *   P2 张三【没有】团员档案（party_profile 一人一行 UNIQUE → 入党档案占位）→ 阶段2 步骤110
 *      "团组织推荐表"(onlyLeague) 对张三 notApplicable=true → UI 显示"非团员免交"。
 *   P3 群众线【不依赖既有账号】（开发库 lisi 是辅导员角色，会 400/403）：admin 每次自建
 *      新生（POST /student，EM+时间戳学号，后端自动开账号=学号/密码123456/挂 student 角色），
 *      新上下文用该学号登录 → my/develop 恒 null → 递交/重复递交断言 → 结尾 admin 软删入党档案自清理。
 *   P4 secretary 数据范围覆盖张三（同学院1）；secretary 有 party:material:audit / party:process:advance。
 *   P5 步骤字典 39 条已种（阶段1 = 101入党申请书/102谈话/103入党申请人公示 三步全必答）。
 *
 * 材料图片：内置 1x1 PNG base64 Buffer 直传 /file/upload（不建外部文件；每次上传返回新 url）。
 * workers=1（playwright.config.js 全局串行），本 spec 内部用例也按声明顺序执行。
 */

/** 1x1 透明 PNG（base64） */
const PNG_1X1 = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==',
  'base64',
)

/** 上传一张材料图（走第 44 课文件服务；文件名带唯一后缀）→ 返回 {url,name,size} */
async function uploadImg(page, name = 'material') {
  const res = await page.request.post('/api-dev/file/upload', {
    multipart: { file: { name: `${uniq(name)}.png`, mimeType: 'image/png', buffer: PNG_1X1 } },
  })
  const body = await res.json()
  expect(body.code, '文件服务上传应成功（前置：后端在线且 FILE_STORAGE 可用）').toBe(200)
  expect(body.data.url, '上传返回 url').toBeTruthy()
  return body.data
}

/** 读取本人发展详情（契约 GET /party/my/develop；无档案 data=null） */
async function myDevelop(page) {
  const body = await api(page, 'get', '/api-dev/party/my/develop')
  expect(body.code).toBe(200)
  return body.data
}

/** 教师端读取指定档案详情（契约 GET /party/develop/{profileId}，结构同上） */
async function developDetail(page, profileId) {
  const body = await api(page, 'get', `/api-dev/party/develop/${profileId}`)
  expect(body.code, '书记应能查看张三的发展详情').toBe(200)
  return body.data
}

/** 当前阶段对象（stages 里 stage === currentStage 的那一项） */
const curStageOf = (d) => (d.stages || []).find((s) => s.stage === d.currentStage) || null
/** 前端缺项口径（与后端一致）：required=1 且非 notApplicable 的步骤需 ≥1 材料 */
const missingOf = (st) => (st?.steps || []).filter((x) => x.required === 1 && x.notApplicable !== true && !(x.materials || []).length)
/** 某阶段全部待审（auditStatus=0）材料 */
const pendingOf = (d, stageNo) => (d.stages || []).find((s) => s.stage === stageNo)?.steps?.flatMap((x) => x.materials || []).filter((m) => m.auditStatus === 0) || []

/** 打开某阶段卡片 dialog（stageNo 1~5；data-stage 锚定，不依赖 DOM 次序；返回可见 dialog 的 locator） */
async function openStageDialog(page, stageNo, isCurrent) {
  const card = page.locator(`.stage-card[data-stage="${stageNo}"]`)
  await card.getByRole('button', { name: isCurrent ? '上传材料' : '查看步骤' }).click()
  const dlg = page.locator('.el-dialog:visible')
  await expect(dlg).toBeVisible()
  return dlg
}
/** 在打开的 dialog 里给某步骤传一张图。
 *  "上传图片"按钮 @click 内部会 programmatic 调用隐藏 input.click() 打开原生选择器，
 *  故用 waitForEvent('filechooser') 接管，直喂内置 Buffer。 */
async function uiUploadToStep(page, stepName) {
  // 精确锚定 .step-name 文本：filter hasText 子串会误伤——"入党申请书"同时命中
  // "谈话"步的 timeHint"递交入党申请书后一个月内完成谈话"，两行两个"上传图片"strict 爆
  const row = page.locator('.el-dialog:visible .step-row')
    .filter({ has: page.locator(`.step-name:text-is("${stepName}")`) })
  const [chooser] = await Promise.all([
    page.waitForEvent('filechooser'),
    row.getByRole('button', { name: '上传图片' }).click(),
  ])
  await chooser.setFiles({ name: `${uniq('img')}.png`, mimeType: 'image/png', buffer: PNG_1X1 })
  await expect(page.locator('.el-message--success', { hasText: '已上传' })).toBeVisible({ timeout: 20_000 })
  await dismissMessages(page)
}

test.describe('10 党团发展流程（第 49 课）', () => {
  test('群众线（每次自建新生）：my/develop=null → 递交申请书建档入步骤101 → 重复递交400 → my/league=null → 自清档', async ({ browser }) => {
    // 不依赖 lisi 等既有账号（开发库 lisi=辅导员角色）；admin 自建 EM 学号新生，跑完自清入党档案
    const admin = await loginAs(browser, 'admin')
    admin.page.setDefaultTimeout(20_000)

    const stuNo = `EM${Date.now().toString().slice(-8)}`
    const created = await api(admin.page, 'post', '/api-dev/student', {
      studentNo: stuNo, name: uniq('E2E群众'), gender: 1, classId: 1, enrollYear: '2025',
    })
    expect(created.code, `自建新生应 200，实际 msg=${created.msg}`).toBe(200)

    // 新上下文用该学号登录（Sa-Token Cookie 隔离，不与 admin 串号）
    const context = await browser.newContext()
    const page = await context.newPage()
    await login(page, stuNo)

    let d = await myDevelop(page)
    expect(d, '前置P3：新生应无入党流程档案（my/develop 返回 null）').toBeNull()

    // 递交申请书 → 建档（data=profileId）+ 申请书自动入阶段1步骤101
    const img = await uploadImg(page, 'apply')
    const r = await api(page, 'post', '/api-dev/party/apply', { imageUrl: img.url, title: 'E2E入党申请书' })
    expect(r.code, `递交申请书应 200，实际 msg=${r.msg}`).toBe(200)
    expect(typeof r.data, 'apply 返回 profileId').toBe('number')
    const profileId = r.data

    d = await myDevelop(page)
    expect(d, '递交后应有档案').not.toBeNull()
    expect(d.currentStage, '新生递交后停在阶段1').toBe(1)
    const s101 = (curStageOf(d).steps || []).find((s) => s.stepId === 101)
    expect(s101, '阶段1应包含步骤101入党申请书').toBeTruthy()
    expect((s101.materials || []).length, '申请书应已作为步骤101材料').toBeGreaterThanOrEqual(1)

    // 已有档案再递交 → 400（契约未锁定"重复递交"文案，只断 400；后端 msg 由拦截器直接 toast）
    const img2 = await uploadImg(page, 'apply2')
    const dup = await api(page, 'post', '/api-dev/party/apply', { imageUrl: img2.url })
    expect(dup.code, `重复递交应 400，实际 msg=${dup.msg}`).toBe(400)

    // 新生无团员档案 → my/league null
    const lg = await api(page, 'get', '/api-dev/party/my/league')
    expect(lg.code).toBe(200)
    expect(lg.data, '新生不应有团员档案').toBeNull()

    await dismissMessages(page)
    await context.close()

    // 自清档：admin 软删本次新建的入党流程档案（学生档案本身按 E2E 前缀由 cleanup.sql 兜底）
    const del = await api(admin.page, 'delete', `/api-dev/party/profile/${profileId}`)
    expect(del.code, `自清入党档案应 200，实际 msg=${del.msg}`).toBe(200)
    await admin.context.close()
  })

  test('学生四页拆分：菜单可见性 + 我的入党流程视图 + 我的团员空态', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'student')
    page.setDefaultTimeout(20_000)
    // 学生侧新菜单；旧"我的党团/党员管理/团员管理"对学生不可见
    await expectMenu(page, '我的入党')
    await expectMenu(page, '我的团员')
    await expectMenu(page, '党员管理', false)

    const d = await myDevelop(page)
    expect(d, '前置假设P1：张三应有入党流程档案（种子阶段1）').not.toBeNull()
    await page.goto('/#/my-party')
    // 有档案 → 不再出现群众引导卡；六节点步骤条 + 五张阶段卡
    await expect(page.locator('.dev-steps')).toBeVisible()
    await expect(page.getByRole('button', { name: '递交入党申请书' })).toHaveCount(0)
    await expect(page.locator('.stage-card')).toHaveCount(5)
    // 未到/历史阶段可点开只读预览（无"提交审核"按钮）；已到最后阶段则回看阶段1
    const roStage = d.currentStage < 5 ? d.currentStage + 1 : 1
    const dlg = await openStageDialog(page, roStage, false)
    await expect(dlg.getByRole('button', { name: '提交审核' })).toHaveCount(0)
    await dlg.locator('.el-dialog__footer').getByRole('button', { name: '关闭' }).click()

    // 张三无团员档案 → 我的团员空态（前置假设P2）
    await page.goto('/#/my-league')
    await expect(page.locator('.main')).toContainText('团员档案由各学院团委统一建档')
    const lg = await api(page, 'get', '/api-dev/party/my/league')
    expect(lg.data, '前置假设P2：张三不应有团员档案').toBeNull()
    await context.close()
  })

  test('重复上传同一图片 → 400（API，张三当前阶段）+ 删除未审材料 200', async ({ browser }) => {
    const { context, page } = await loginAs(browser, 'student')
    const d = await myDevelop(page)
    expect(d, '前置假设P1').not.toBeNull()
    expect(d.currentStageStatus, '前置：张三当前阶段应为"进行中"（若上次跑到一半停在待审，请让书记审核推进或复位库）').toBe(0)
    const cur = curStageOf(d)
    // 选一个"非免交"的必答步骤做重复实验（做完即删，不污染后续缺项口径）
    const step = cur.steps.find((s) => !(s.onlyLeague && s.notApplicable))
    const img = await uploadImg(page, 'dup')
    const add = await api(page, 'post', '/api-dev/party/material', { profileId: d.profileId, stepId: step.stepId, imageUrl: img.url })
    expect(add.code, `材料登记应 200，实际 msg=${add.msg}`).toBe(200)
    expect(typeof add.data, '应返回 materialId').toBe('number')
    const dup = await api(page, 'post', '/api-dev/party/material', { profileId: d.profileId, stepId: step.stepId, imageUrl: img.url })
    expect(dup.code, '同图重复登记应 400').toBe(400)
    expect(dup.msg, `重复图消息应含"重复/已上传"，实际=${dup.msg}`).toMatch(/重复|已上传/)
    const del = await api(page, 'delete', `/api-dev/party/material/${add.data}`)
    expect(del.code, '删除待审材料应 200').toBe(200)
    await context.close()
  })

  test('全链路：张三传齐→提交→书记打回→重传重提→全通过→推进→阶段2免交断言', async ({ browser }) => {
    test.setTimeout(180_000)
    const stu = await loginAs(browser, 'student')
    stu.page.setDefaultTimeout(20_000)

    // ===== 0. 前置与自适应基线（种子=阶段1三步；复跑从上次推进到的阶段继续） =====
    let d = await myDevelop(stu.page)
    expect(d, '前置假设P1：张三入党流程档案存在').not.toBeNull()
    expect(d.finished, '前置假设P1：张三流程未到终态（若已跑满5轮请复位测试库张三流程）').toBe(false)
    expect(d.currentStageStatus, '前置假设P1：当前阶段进行中（若停在待审，请复位或先走一遍审核推进）').toBe(0)
    const startStage = d.currentStage
    const cur = curStageOf(d)
    if (startStage === 1) {
      expect(cur.steps.length, '种子阶段1应有 3 个步骤（101申请书/102谈话/103公示）').toBe(3)
    }

    // ===== 1. 学生端：打开当前阶段 dialog，给所有缺必答步骤各传 1 图 =====
    await stu.page.goto('/#/my-party')
    await expect(stu.page.locator('.stage-card')).toHaveCount(5)
    let dlg = await openStageDialog(stu.page, startStage, true)
    for (const step of missingOf(cur)) {
      await uiUploadToStep(stu.page, step.stepName)
    }
    d = await myDevelop(stu.page)
    expect(missingOf(curStageOf(d)).length, '上传后不应再有缺项').toBe(0)

    // ===== 2. 缺项验证：API 清空第一个必答步骤的全部材料 → UI 红字 + 提交审核 disabled → API submit 400 =====
    const probeStep = d.stages.find((s) => s.stage === startStage).steps.find((x) => x.required === 1 && x.notApplicable !== true)
    expect(probeStep.materials.length, '探测步骤在步骤1上传后应至少有一张材料').toBeGreaterThan(0)
    for (const m of probeStep.materials) {
      const del = await api(stu.page, 'delete', `/api-dev/party/material/${m.id}`)
      expect(del.code, `删除材料${m.id}应200`).toBe(200)
    }
    await stu.page.reload() // 同 URL 不重挂载 → 必须 reload 让页面重拉
    dlg = await openStageDialog(stu.page, startStage, true)
    await expect(dlg.locator('.missing-tip')).toBeVisible()
    await expect(dlg.locator('.missing-tip')).toContainText(probeStep.stepName)
    await expect(dlg.getByRole('button', { name: '提交审核' })).toBeDisabled()
    const badSubmit = await api(stu.page, 'put', `/api-dev/party/process/${d.profileId}/submit`)
    expect(badSubmit.code, '缺必答材料提交应 400').toBe(400)
    expect(badSubmit.msg, `提交缺项应含"材料未齐全"，实际=${badSubmit.msg}`).toContain('材料未齐全')
    expect(badSubmit.msg).toContain(probeStep.stepName)

    // ===== 3. 补传该步 → UI「提交审核」→ 阶段转待审 + 锁定 =====
    await uiUploadToStep(stu.page, probeStep.stepName)
    await dlg.getByRole('button', { name: '提交审核' }).click()
    await expect(stu.page.locator('.el-message--success', { hasText: '已提交' })).toBeVisible()
    await dismissMessages(stu.page)
    await stu.page.reload()
    await expect(stu.page.locator('.banner')).toContainText('已提交，等待党组织审核')
    d = await myDevelop(stu.page)
    expect(d.currentStageStatus, '提交后应转"待审"').toBe(1)
    // 待审锁定：dialog 内不再有任何上传/删除入口
    dlg = await openStageDialog(stu.page, startStage, true)
    await expect(dlg.getByRole('button', { name: '上传图片' })).toHaveCount(0)
    await dlg.locator('.el-dialog__footer').getByRole('button', { name: '关闭' }).click()

    // ===== 4. 书记：党员管理 → 查询张三 → 查看详情（材料审查dialog）→ 打回1条（意见必填）+ 通过其余 =====
    const sec = await loginAs(browser, 'secretary')
    sec.page.setDefaultTimeout(20_000)
    await expectMenu(sec.page, '党员管理')
    await expectMenu(sec.page, '团员管理')
    await sec.page.goto('/#/party')
    await sec.page.getByPlaceholder('姓名/学号模糊').fill('张三')
    await sec.page.getByRole('button', { name: '查询' }).click()
    // 库里有重名"张三"（历史 E2E 学员 20240001 同名）——用学号 20230001 精确锁定 zhangsan 行
    const row = sec.page.locator('tr:visible', { hasText: '20230001' }).first()
    await expect(row, '书记党员管理列表应能查到张三（前置P4 数据范围）').toBeVisible()
    await row.getByRole('button', { name: '查看详情' }).click()
    const adlg = sec.page.locator('.el-dialog:visible')
    await expect(adlg).toContainText('材料审查')

    // 4a 空意见打回被前端必填校验拦下（message-box 仍在）——打回走 UI，验证审核通路 + 必填意见
    //     不依赖后端 auditStatusText 文案：在当前阶段分区(.audit-stage[data-stage])里，
    //     用"卡片是否含打回按钮"定位待审卡片（auditStatus 0/2 才出按钮）
    const stageSec = adlg.locator(`.audit-stage[data-stage="${startStage}"]`)
    await expect(stageSec.locator('.mat-card').first()).toBeVisible()
    await stageSec.locator('.mat-card').filter({ has: sec.page.getByRole('button', { name: '打回' }) }).first()
      .getByRole('button', { name: '打回' }).click()
    const mbox = sec.page.locator('.el-message-box:visible')
    await expect(mbox).toBeVisible()
    await mbox.locator('.el-message-box__btns button.el-button--primary').click()
    await expect(mbox, '打回意见必填：空意见确认应被拦下').toBeVisible()
    await mbox.locator('input').fill(`图片看不清（E2E意见-${uniq('r')}）`)
    await mbox.locator('.el-message-box__btns button.el-button--primary').click()
    await expect(sec.page.locator('.el-message--success', { hasText: '已打回' })).toBeVisible()
    await dismissMessages(sec.page)

    // 4b 其余待审材料逐条通过（走接口，按数值 auditStatus=0 命中，绕开文案耦合；张三阶段1应有 ≥1 条通过）
    let detail = await developDetail(sec.page, d.profileId)
    const pend = pendingOf(detail, startStage)
    expect(pend.length, '提交后当前阶段应有待审材料').toBeGreaterThanOrEqual(1)
    for (const m of pend) {
      const r = await api(sec.page, 'put', `/api-dev/party/material/${m.id}/audit`, { pass: true })
      expect(r.code, `书记通过材料${m.id}应200，msg=${r.msg}`).toBe(200)
    }
    await adlg.locator('.el-dialog__headerbtn').click()

    // ===== 5. 学生端：红色打回横幅 + 解除锁定；删除打回材料 → 重传 → 再提交 =====
    await stu.page.reload()
    await expect(stu.page.locator('.banner')).toContainText('条材料被打回，请修改后重新提交')
    d = await myDevelop(stu.page)
    expect(d.currentStageStatus, '打回后后端应已自动回到"进行中"(0)').toBe(0)
    const rejected = curStageOf(d).steps.flatMap((x) => x.materials || []).filter((m) => m.auditStatus === 2)
    expect(rejected.length, '应有打回材料').toBeGreaterThanOrEqual(1)
    const rejectedStepName = rejected[0].stepName
    dlg = await openStageDialog(stu.page, startStage, true)
    await expect(dlg.locator('.badge', { hasText: '打回' }).first()).toBeVisible()
    await dlg.locator('.mat-thumb', { hasText: '打回' }).first().getByRole('button', { name: '删除' }).click()
    await stu.page.locator('.el-message-box:visible .el-message-box__btns button.el-button--primary').click()
    await expect(stu.page.locator('.el-message--success', { hasText: '已删除' })).toBeVisible()
    await dismissMessages(stu.page)
    await uiUploadToStep(stu.page, rejectedStepName)
    await dlg.getByRole('button', { name: '提交审核' }).click()
    await expect(stu.page.locator('.el-message--success', { hasText: '已提交' })).toBeVisible()
    await dismissMessages(stu.page)

    // ===== 6. 书记把补传的新材料通过 → 学生端绿色"全部通过，等待推进"横幅 =====
    let waitNew = null
    for (let i = 0; i < 10; i++) { // 最多轮询 10 次等学生端提交落库（一般第 1 次就命中）
      detail = await developDetail(sec.page, d.profileId)
      waitNew = pendingOf(detail, startStage)
      if (curStageOf(detail).status === 1 || waitNew.length) break
      await sec.page.waitForTimeout(500)
    }
    for (const m of waitNew || []) {
      const r = await api(sec.page, 'put', `/api-dev/party/material/${m.id}/audit`, { pass: true })
      expect(r.code, `通过补传材料应200，msg=${r.msg}`).toBe(200)
    }
    await stu.page.reload()
    await expect(stu.page.locator('.banner')).toContainText('本阶段材料已全部通过，等待党组织推进下一阶段')

    // ===== 7. 书记列表"推进"（UI）→ 学生进入下一阶段 =====
    await sec.page.reload()
    await sec.page.getByPlaceholder('姓名/学号模糊').fill('张三')
    await sec.page.getByRole('button', { name: '查询' }).click()
    const row2 = sec.page.locator('tr:visible', { hasText: '张三' }).first()
    await expect(row2).toContainText('待审核') // 列表"当前阶段"列 tag（需求4：身份与阶段由流程同源推导）
    await row2.getByRole('button', { name: '推进' }).click()
    await sec.page.locator('.el-message-box:visible .el-message-box__btns button.el-button--primary').click()
    await expect(sec.page.locator('.el-message--success', { hasText: '已推进' })).toBeVisible()
    await dismissMessages(sec.page)

    d = await myDevelop(stu.page)
    expect(d.currentStage, '推进后应进入下一阶段').toBe(startStage + 1)
    expect(d.currentStageStatus).toBe(0)

    // ===== 8. 阶段2：团组织推荐表（onlyLeague）对非团员张三 = "非团员免交" =====
    if (d.currentStage === 2) {
      await stu.page.reload()
      dlg = await openStageDialog(stu.page, 2, true)
      const recRow = dlg.locator('.step-row').filter({ hasText: '团组织推荐表' })
      await expect(recRow).toBeVisible()
      await expect(recRow.locator('.skip-tag')).toHaveText('非团员免交') // 前置P2：张三无团员档案
      // 缺项红字不应把免交步算进去（必答但免交 ≠ 缺）
      const missTip = dlg.locator('.missing-tip')
      if (await missTip.count()) {
        expect(await missTip.innerText()).not.toContain('团组织推荐表')
      }
      await dlg.locator('.el-dialog__footer').getByRole('button', { name: '关闭' }).click()
    } else {
      // 复跑推进到中后段：当前阶段 dialog 可开、必答/可选 tag 渲染即可（幂等口径）
      await stu.page.reload()
      dlg = await openStageDialog(stu.page, d.currentStage, true)
      await expect(dlg.locator('.step-row').first()).toBeVisible()
      await dlg.locator('.el-dialog__footer').getByRole('button', { name: '关闭' }).click()
    }

    await stu.context.close()
    await sec.context.close()
  })

  test('教师页拆分：党员管理建档"类别"单选（团员禁选阶段）+ 团员管理页 tip 与无阶段字段', async ({ browser }) => {
    const admin = await loginAs(browser, 'admin')
    admin.page.setDefaultTimeout(15_000)
    await admin.page.goto('/#/party')
    await admin.page.getByRole('button', { name: '建党团档案' }).click()
    const dlg = admin.page.locator('.el-dialog:visible')
    // 类别单选：入党流程档案 / 团员档案（旧"党员/预备党员"身份手选已废除）
    await expect(dlg.locator('.el-radio').filter({ hasText: /^入党流程档案$/ })).toBeVisible()
    await expect(dlg.getByText('党员', { exact: true })).toHaveCount(0)
    await dlg.locator('.el-radio').filter({ hasText: /^团员档案$/ }).click()
    await expect(dlg.locator('.el-form-item').filter({ hasText: '当前阶段' }).locator('.el-select__wrapper')).toHaveClass(/is-disabled/) // EP2.9：disabled 类在 wrapper 上
    await expect(dlg.getByText('团员档案请在「团员管理」页维护')).toBeVisible()
    await dlg.getByRole('button', { name: '去团员管理页' }).click()
    await expect(admin.page).toHaveURL(/#\/league/)
    // 团员管理：顶部 tip + 表单无阶段字段
    await expect(admin.page.locator('.main')).toContainText('团员档案与入党流程相互独立；团员递交入党申请书在学生端完成')
    await admin.page.getByRole('button', { name: '建团员档案' }).click()
    const ldlg = admin.page.locator('.el-dialog:visible')
    await expect(ldlg.getByText('当前阶段')).toHaveCount(0)
    await expect(ldlg.getByText('团支部', { exact: true })).toBeVisible()   // exact：placeholder"选择或输入团支部名称"也含子串
    await ldlg.locator('.el-dialog__footer').getByRole('button', { name: '取消' }).click()
    await admin.context.close()
  })
})
