import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'
import { createPinia, setActivePinia } from 'pinia'

const source = (path) => readFile(new URL('../../' + path, import.meta.url), 'utf8')
const values = new Map()
let onSystemTheme
const systemTheme = {
  matches: false,
  addEventListener: (_name, cb) => { onSystemTheme = cb },
  removeEventListener: () => {},
}
globalThis.window = {
  matchMedia: () => systemTheme,
  localStorage: {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, value),
    removeItem: (key) => values.delete(key),
  },
}
globalThis.document = { documentElement: { dataset: {} } }
const transpile = (text) => ts.transpileModule(text, {
  compilerOptions: { module: ts.ModuleKind.ESNext, target: ts.ScriptTarget.ES2022 },
}).outputText
const moduleUrl = (text) => 'data:text/javascript;base64,' + Buffer.from(text).toString('base64')
const storage = moduleUrl(transpile(await source('src/utils/localStore.ts')))
const store = transpile(await source('src/stores/ui.ts'))
  .replace("'@/utils/localStore'", JSON.stringify(storage))
  .replace("'vue'", JSON.stringify(import.meta.resolve('vue')))
  .replace("'pinia'", JSON.stringify(import.meta.resolve('pinia')))
const { useUiStore } = await import(moduleUrl(store))
setActivePinia(createPinia())
let ui = useUiStore()
assert.equal(ui.theme, 'light')
assert.equal(document.documentElement.dataset.theme, 'light')
ui.setTheme('dark')
assert.equal(ui.theme, 'dark')
assert.equal(document.documentElement.dataset.theme, 'dark')
assert.equal(values.get('stu-manager:theme'), 'dark')
ui.setDensity('compact')
ui.toggleSidebar()
ui.openDrawer()
ui.reset()
assert.equal(ui.drawerOpen, false)
assert.equal(ui.theme, 'dark', '退出登录不能重置个人主题偏好')
setActivePinia(createPinia())
ui = useUiStore()
assert.equal(ui.theme, 'dark', '新实例恢复已保存主题')
assert.equal(ui.density, 'compact')
assert.equal(document.documentElement.dataset.density, 'compact')
assert.equal(ui.sidebarCollapsedByUser, true)
ui.setTheme('system')
assert.equal(ui.theme, 'light')
systemTheme.matches = true
onSystemTheme()
assert.equal(ui.theme, 'dark')
assert.equal(values.get('stu-manager:theme'), 'system')
values.set('stu-manager:theme', 'invalid')
setActivePinia(createPinia())
assert.equal(useUiStore().theme, 'light', '非法主题值必须退回浅色')
window.localStorage.getItem = () => { throw new Error('storage blocked') }
window.localStorage.setItem = () => { throw new Error('storage blocked') }
setActivePinia(createPinia())
ui = useUiStore()
ui.setTheme('dark')
assert.equal(ui.theme, 'dark', '隐私模式下仍可在内存切换主题')
const assess = await source('src/views/assess/AssessManageView.vue')
assert.match(assess, /\.assess-page\s*\{[^}]*width: 100%;/)
assert.doesNotMatch(assess, /max-width: 1280px/)
const css = await source('src/styles/tokens.css')
const light = css.match(/:root\[data-theme='light'\]\s*\{([^}]+)\}/)?.[1]
assert.ok(light, '必须提供浅色语义变量覆盖')
for (const name of ['--color-bg-canvas', '--color-bg-surface', '--color-text-primary', '--color-hero-ink', '--color-danger-inverse']) {
  assert.ok(light.includes(name + ':'), '浅色缺少 ' + name)
}
console.log('Theme persistence/reset/storage fallback and assessment layout checks passed.')
