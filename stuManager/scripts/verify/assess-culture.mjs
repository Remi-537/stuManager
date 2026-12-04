/** B 维度录入接口与基于权限的导航回归，不连接真实后台。 */
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import ts from 'typescript'
function load(path, dependencies = {}) {
  const module = { exports: {} }
  const output = ts.transpileModule(readFileSync(new URL(path,import.meta.url),'utf8'),{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText
  new Function('require','module','exports',output)(name => dependencies[name] ?? {},module,module.exports)
  return module.exports
}
const api = load('../../src/api/endpoints/assess.ts',{'../http':{http:{put:async (url,options) => {
  assert.equal(url,'/assess/culture-score'); assert.deepEqual(options.data,{studentId:1,academicYear:'2026-2027',score:0})
}}}})
await api.saveCultureScore({studentId:1,academicYear:'2026-2027',score:0})
const nav = load('../../src/router/nav.ts'), visibility = load('../../src/router/visibility.ts')
function context(edit) { return { isStudent:true,isOrgManager:false,hasPerm:perm => perm === 'assess:result:list' || edit && perm === 'assess:culture:edit' } }
// 不依赖具体角色：授权学生走管理入口，未授权学生保持本人入口。
assert(visibility.visibleAchievementLinks(context(true)).some(item => item.to === '/assess'))
assert(visibility.visibleAchievementLinks(context(true)).some(item => item.to === '/my-assess'))
assert(!visibility.visibleAchievementLinks(context(false)).some(item => item.to === '/assess'))
const assess = nav.allNavItems().find(item => item.key === 'assess')
assert.equal(assess.to(context(true)), '/assess')
assert.equal(assess.to(context(false)), '/my-assess')
console.log('通过：最终 B 成绩与具体学年提交、0 分保存、授权学生导航、普通学生本人入口保持不变。')

const view = readFileSync(new URL('../../src/views/assess/AssessManageView.vue', import.meta.url), 'utf8')
const table = view.slice(view.indexOf('<template #title>学生成绩</template>'), view.indexOf('<dialog ref="cultureDialog"'))
assert(!table.includes('openCultureEditor('))
assert(table.includes('<th>学业成绩</th>'))
const detail = view.slice(view.indexOf('<dialog ref="detailDialog"'), view.indexOf('<dialog ref="puDialog"'))
assert(detail.includes("dimension.dimensionCode === 'CULTURE' && canEditCulture"))
assert(detail.includes('aria-label="编辑学业成绩"'))
assert(detail.includes('openCultureEditor(detail)'))
console.log('通过：列表无录入按钮，学业成绩明细行按权限显示编辑入口。')
