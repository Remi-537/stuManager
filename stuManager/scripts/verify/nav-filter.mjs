import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'

// 使用项目锁定的 TypeScript 转译导航源文件，避免依赖特定 Node 版本的 TS 加载能力。
const source = await readFile(new URL('../../src/router/nav.ts', import.meta.url), 'utf8')
const javascript = ts.transpileModule(source, {
  compilerOptions: { module: ts.ModuleKind.ESNext, target: ts.ScriptTarget.ES2022 },
}).outputText
const { allNavItems, flattenNavLabels, resolveNavSections } =
  await import('data:text/javascript;base64,' + Buffer.from(javascript).toString('base64'))

// 静态导航冒烟检查：不依赖登录服务；真实权限点仍需在集成环境验证。
const items = allNavItems()
assert.equal(new Set(items.map((item) => item.key)).size, items.length, '导航 key 不得重复')
const fullAccess = () => true
for (const [role, isStudent, isOrgManager] of [
  ['admin', false, true], ['dean', false, true], ['secretary', false, true],
  ['counselor', false, false], ['student', true, false],
  ['student_admin', true, true], ['club_leader', true, true],
]) {
  const ctx = { isStudent, isOrgManager, hasPerm: fullAccess }
  const visible = resolveNavSections(ctx).flatMap((section) => section.items)
  assert.deepEqual(flattenNavLabels(ctx), visible.map((item) => item.label(ctx)), role)
  const paths = visible.map((item) => item.to(ctx))
  assert.equal(new Set(paths).size, paths.length, role + ': visible paths must be unique')
  assert.ok(paths.includes('/dashboard'), role + ': dashboard missing')
  assert.ok(paths.includes('/recycle'), role + ': real recycle route missing')
  if (isStudent) {
    assert.ok(paths.includes('/my-assess'), role + ': student assessment missing')
    assert.ok(!paths.includes('/assess'), role + ': teacher assessment leaked')
  } else {
    assert.ok(paths.includes('/assess'), role + ': teacher assessment missing')
    assert.ok(!paths.includes('/my-assess'), role + ': student assessment leaked')
  }
}
const denied = resolveNavSections({ isStudent: true, isOrgManager: false, hasPerm: () => false })
  .flatMap((section) => section.items)
assert.ok(denied.every((item) => !item.perm), 'permission-filtered navigation exposed a protected item')
console.log('Navigation smoke checks passed (7 role shapes; full-access fixture).')
