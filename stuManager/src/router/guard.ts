/**
 * 全局路由守卫。
 *
 * 职责顺序：
 *   1. 首次进入先恢复登录态（GET /auth/me，store 内单飞，避免并发重复请求）；
 *   2. 公开页（/login）已登录则不再展示，转到 redirect 或 /dashboard；
 *   3. 受保护页未登录 → /login 并带上 redirect（登录后回到原处）；
 *   4. 权限/角色不足 → /403（**不**跳登录：已登录但无权限是两个不同的事实）。
 *
 * 注意：前端守卫只是体验层，接口会二次校验（越权 403、跨院/非本人 404）。
 */
import type { Router } from 'vue-router'

import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'

/** 只允许跳回站内相对路径，避免开放重定向。 */
export function sanitizeRedirect(raw: unknown): string | null {
  if (typeof raw !== 'string' || raw.length === 0) return null
  if (!raw.startsWith('/')) return null
  if (raw.startsWith('//')) return null
  return raw
}

/**
 * 登录态恢复失败时的一次性提示。
 *
 * 「被顶下线」与「登录已过期」必须分开说：
 *   - 顶下线说明有人用同一账号在别处登录，用户需要知道可能是账号泄露；
 *   - 过期只是时间到了，属于正常现象。
 * 不做区分会让用户误判安全状况。
 */
function notifyAuthFailure(reason: 'replaced' | 'expired'): void {
  const toast = useToast()
  if (reason === 'replaced') {
    toast.error('你的账号已在别处登录，如非本人操作请及时修改密码')
  } else {
    toast.warning('登录已过期，请重新登录')
  }
}

export function registerGuard(router: Router): void {
  router.beforeEach(async (to) => {
    const userStore = useUserStore()

    // 1. 恢复登录态（仅首次，store 内部保证单飞）
    await userStore.restore()

    // 恢复失败的原因只提示一次，且不在登录页自身重复打扰
    const authFailure = userStore.consumeAuthFailure()
    if (authFailure && to.path !== '/login') notifyAuthFailure(authFailure)

    const isPublic = to.meta.public === true

    // 2. 公开页
    if (isPublic) {
      if (userStore.isLoggedIn) {
        // 必须改密的账号不能回仪表盘：先改密，再按 redirect 回到原目标
        if (userStore.user?.mustChangePassword === 1) {
          return { path: '/change-password', query: { redirect: sanitizeRedirect(to.query.redirect) ?? undefined } }
        }
        return sanitizeRedirect(to.query.redirect) ?? '/dashboard'
      }
      // 带着失效原因跳登录页时，把原因补一次提示（用户需要知道为什么被退回）
      if (authFailure) notifyAuthFailure(authFailure)
      return true
    }

    // 3. 未登录
    if (!userStore.isLoggedIn) {
      return { path: '/login', query: { redirect: to.fullPath } }
    }

    // 4. 首次登录 / 管理员重置密码后：只能待在改密页（后端其余接口一律 1002）
    if (userStore.user?.mustChangePassword === 1 && to.path !== '/change-password') {
      return { path: '/change-password', query: { redirect: to.fullPath } }
    }

    // 5. 权限 / 角色
    if (to.meta.perm && !userStore.hasPerm(to.meta.perm)) {
      return { path: '/403', query: { from: to.fullPath } }
    }
    if (to.meta.roles && !to.meta.roles.some((role) => userStore.hasRole(role))) {
      return { path: '/403', query: { from: to.fullPath } }
    }

    return true
  })

  router.afterEach((to) => {
    const base = '学工管理系统'
    document.title = to.meta.title ? `${to.meta.title} · ${base}` : base
  })
}
