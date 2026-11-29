import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'

const source = await readFile(new URL('../../src/router/nav.ts', import.meta.url), 'utf8')
const javascript = ts.transpileModule(source, {
  compilerOptions: { module: ts.ModuleKind.ESNext, target: ts.ScriptTarget.ES2022 },
}).outputText
const { resolveNavSections } = await import('data:text/javascript;base64,' + Buffer.from(javascript).toString('base64'))
function items(perms, isStudent = false) {
  const ctx = { isStudent, isOrgManager: false, hasPerm: p => perms.includes(p) }
  return { ctx, sections: resolveNavSections(ctx) }
}
const full = items(['system:student:list', 'system:teacher:list', 'apartment:list', 'system:college:list', 'system:major:list', 'system:class:list', 'system:college:add'])
assert.deepEqual(full.sections.find(s => s.key === 'people').items.map(i => i.key), ['people-hub'])
const sys = full.sections.find(s => s.key === 'system').items
assert.deepEqual(sys.filter(i => i.key === 'sys-education').map(i => i.to(full.ctx)), ['/college'])
for (const old of ['apartment', 'student', 'teacher', 'sys-college', 'sys-major', 'sys-class', 'sys-org-import']) {
  assert.ok(!full.sections.flatMap(s => s.items).some(i => i.key === old), old + ' must not repeat in the sidebar')
}
for (const [perm, path] of [['system:teacher:list', '/teacher'], ['apartment:list', '/apartment'], ['system:major:list', '/major'], ['system:class:list', '/class'], ['system:college:add', '/org-import']]) {
  const {ctx,sections}=items([perm]);const nav=sections.flatMap(s => s.items)
  const key=path === '/teacher' || path === '/apartment' ? 'people-hub' : 'sys-education'
  assert.equal(nav.find(i => i.key === key)?.to(ctx), path, perm)
}
const student = items(['system:student:list'],true)
assert.equal(student.sections.find(s=>s.key==='people').items[0].to(student.ctx), '/student')
assert.ok(!items(['apartment:list'],true).sections.some(s=>s.key==='people'),'student view should not expose apartment')
assert.ok(!items([]).sections.some(s=>s.key==='people'||s.key==='system'),'no empty groups')
assert.equal(items([]).sections.find(s=>s.key==='main').items.find(i=>i.key==='information-hub').to(items([]).ctx),'/message')
const info=items(['notice:list']);assert.equal(info.sections.find(s=>s.key==='main').items.find(i=>i.key==='information-hub').to(info.ctx),'/notice')
for(const key of ['notice','message']) assert.ok(!full.sections.flatMap(s=>s.items).some(i=>i.key===key),'sidebar must not duplicate information pages')
console.log('Merged navigation: people, education and information landing pages PASS')

for (const isStudent of [false, true]) {
  const retired = items(['activity:list', 'activity:signup', 'activity:manage', 'activity:pu:role'], isStudent)
  assert.ok(!retired.sections.flatMap(s => s.items).some(i => ['/activity', '/my-activity', '/pu-role'].includes(i.to(retired.ctx))))
}
