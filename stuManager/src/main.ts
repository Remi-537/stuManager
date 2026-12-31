/**
 * 应用入口。
 *
 * 装配顺序有讲究：
 *   1. 先建 pinia 并 app.use —— 之后任何地方（含路由守卫）调用 useXxxStore() 才有活动实例；
 *   2. 注入 http 层的副作用（Toast / 401 处理）—— api/http.ts 刻意不反向依赖 store/router，
 *      由这里完成绑定，避免循环依赖；
 *   3. 注册权限指令与路由守卫，再挂载 router 与根组件。
 *
 * 登录态恢复不在这里主动调用：交给路由守卫在首次导航时执行（保证跳转前已有结论，
 * 不会先渲染出受保护页面再闪回登录页）。
 */
import { createApp } from 'vue'
import { createPinia } from 'pinia'

import App from './App.vue'
import { setPasswordChangeHandler, setToastHandler, setUnauthorizedHandler } from '@/api/http'
import { installHoverLift, installPressFeedback, installRipple } from '@/composables/motion'
import { useToast } from '@/composables/useToast'
import { useUnread } from '@/composables/useUnread'
import { useTodoCount } from '@/composables/useTodoCount'
import { registerDirectives } from '@/directives/permission'
import { router } from '@/router'
import { registerGuard } from '@/router/guard'
import { useUiStore } from '@/stores/ui'
import { useUserStore } from '@/stores/user'
// 样式加载顺序不可调换：Token（变量定义）→ reset（浏览器默认归零）→ base（排版与可访问性）
// 直接用 JS import 而非 CSS @import：由打包器合并，避免运行时多一次 CSS 请求链。
import '@/styles/pearl-glass.css'
import '@/styles/tokens.css'
import '@/styles/reset.css'
import '@/styles/base.css'
import '@/styles/crud.css'
import '@/styles/selects.css'
import '@/styles/admin-advanced.css'
import '@/styles/pearl-instruments.css'

const app = createApp(App)
const pinia = createPinia()
app.use(pinia)

// --- http 副作用注入 ---------------------------------------------------------
const toast = useToast()

setToastHandler((message, kind) => {
  toast.push(kind, message)
})

/**
 * 401 统一处理。
 *
 * 两种 401 语义不同（实测同码不同文案），必须分别提示：
 *   replaced —— 同账号在别处登录，旧会话被顶下线（is-concurrent=false）
 *   expired  —— 会话过期
 *
 * 单飞控制：页面并发多个请求同时 401 时，只跳转一次、只提示一次。
 */
let handlingUnauthorized = false

setUnauthorizedHandler((reason) => {
  const userStore = useUserStore(pinia)
  const uiStore = useUiStore(pinia)
  const unread = useUnread()
  const todo = useTodoCount()

  // 清本地状态（真实凭据在服务端，前端只清缓存）
  userStore.clear()
  uiStore.reset()
  unread.reset()
  todo.reset()

  const current = router.currentRoute.value
  const onLoginPage = current.path === '/login'

  if (!handlingUnauthorized) {
    if (reason === 'replaced') {
      toast.error('你的账号已在别处登录，如非本人操作请及时修改密码')
    } else if (!onLoginPage) {
      toast.warning('登录已过期，请重新登录')
    }
  }

  if (onLoginPage || handlingUnauthorized) return

  handlingUnauthorized = true
  void router
    .replace({ path: '/login', query: { redirect: current.fullPath } })
    .finally(() => {
      handlingUnauthorized = false
    })
})

// --- 首次登录强制改密 ---------------------------------------------------------
/**
 * 1002 统一处理（首次登录 / 管理员重置密码后）：把用户送到改密页，而不是清登录态。
 *
 * 守卫会在每次导航时兜底，但"人已停在页面上、管理员刚重置了密码"这种情况
 * 只有接口回来时的 1002 能感知，所以这里也要处理。
 */
let handlingPasswordChange = false

setPasswordChangeHandler(() => {
  const userStore = useUserStore(pinia)
  userStore.markPasswordChangeRequired()

  const current = router.currentRoute.value
  if (current.path === '/change-password' || handlingPasswordChange) return

  handlingPasswordChange = true
  toast.warning('请先修改初始密码')
  void router
    .replace({ path: '/change-password', query: { redirect: current.fullPath } })
    .finally(() => {
      handlingPasswordChange = false
    })
})

// --- 指令与守卫 --------------------------------------------------------------
registerDirectives(app)
registerGuard(router)

app.use(router)
app.mount('#app')
installPressFeedback()
installHoverLift()
installRipple()
