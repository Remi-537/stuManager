import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const source = (file) => readFileSync(new URL('../../' + file, import.meta.url), 'utf8')
const headerFiles = [
  'AppPageHeader.vue', 'achievement/AchievementHeader.vue', 'admin/AdminWorkspaceHeader.vue',
  'affairs/StudentAffairsHeader.vue', 'campus/CampusHeader.vue',
  'education/EducationHeader.vue', 'information/InformationHeader.vue',
  'leave/LeaveHeader.vue', 'people/PeopleHeader.vue',
]
for (const file of headerFiles) {
  const css = source('src/components/' + file)
  const row = file === 'AppPageHeader.vue' ? 'page-header {'
    : file.startsWith('people/') ? 'people-header__main {'
      : file.startsWith('education/') ? 'edu-header__top {'
        : file.split('/')[0] + '-header' + (file.startsWith('admin/') ? ' {' : '__top {')
  const rule = css.slice(css.indexOf('.' + row)).split('}')[0]
  assert.match(rule, /justify-content:\s*flex-end;/, `${file} 顶部操作区应靠右`)
  const actionName = file === 'AppPageHeader.vue' ? 'page-header__actions'
    : file.startsWith('education/') ? 'edu-header__actions'
      : file.split('/')[0] + '-header__actions'
  const responsive = css.slice(css.lastIndexOf('@media'))
  const actionRule = responsive.slice(responsive.indexOf('.' + actionName + ' {')).split('}')[0]
  assert.match(actionRule, /justify-content:\s*flex-end;/, `${file} 窄屏操作区应靠右`)
}
const modelView = source('src/views/AiModelManageView.vue')
assert.match(modelView, /<div class="model-heading__actions">\s*<AppRefreshButton[^>]*>[\s\S]*?<AppButton/)
assert.match(modelView, /\.model-heading__actions \{[^}]*justify-content: flex-end;[^}]*margin-inline-start: auto;/)
assert.match(source('src/views/DashboardView.vue'), /\.dashboard__welcome \{[^}]*justify-content: space-between;/)
assert.match(source('src/views/DashboardView.vue'), /\.dashboard__welcome > :last-child \{ margin-inline-start:auto; \}/)
const refresh = source('src/components/AppRefreshButton.vue')
assert.match(refresh, /variant="ghost"[^>]*icon="refresh"[^>]*icon-only/)
assert.match(refresh, /:aria-label="label"/)
assert.match(refresh, /:loading="loading"/)
assert.match(refresh, /\$emit\('click'\)/)
for (const file of [
  'DashboardView.vue', 'LeaveManageView.vue', 'LeaveApproveView.vue', 'MyPartyView.vue',
  'PartyMemberManageView.vue', 'SystemLeaveFlowView.vue', 'enlist/MyEnlistView.vue',
  'employment/EmploymentAdminView.vue', 'assess/MyAssessView.vue', 'assess/AssessManageView.vue',
  'org/OrgManageView.vue',
  'media/MediaManageView.vue',
  'AiModelManageView.vue', 'RecycleBinView.vue',
]) {
  const view = source('src/views/' + file)
  assert.match(view, /<AppRefreshButton\b[^>]*label="刷新[^>]*@click=/, `${file} 应保留刷新行为与可读名称`)
  assert.doesNotMatch(view, /<AppButton\b[^>]*>刷新(?:统计|数据)?<\/AppButton>/, `${file} 不应重新使用不统一的刷新按钮`)
}
console.log('Header action alignment and refresh button conventions PASS')
