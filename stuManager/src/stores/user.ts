/**
 * 登录态与权限。
 *
 * 【关键约定】
 *  - 登录态**不是前端状态**：真实凭据是服务端下发的 HttpOnly Cookie，前端读不到也存不了。
 *    本 store 只缓存 `/auth/me` 返回的用户信息（用于渲染与按钮级显隐）。
 *  - 因此**绝不写 localStorage / sessionStorage**，也不拼 Authorization 头。
 *  - 前端隐藏按钮 ≠ 安全：接口会二次校验，越权时 403，跨院/非本人时 404。
 */
import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

import * as authApi from '@/api/endpoints/auth'
import { BizError, classifyAuthMessage, type AuthFailureReason } from '@/api/http'
import type { CtxUser, LoginPayload } from '@/api/types'
import { STORAGE_KEYS, readFlag, writeFlag } from '@/utils/localStore'

/** 组织管理身份判定用的权限点（与旧前端 Layout 口径一致，已实测复现七角色菜单基线）。 */
const ORG_MANAGER_PERMS = ['org:manage', 'org:approve', 'org:member:manage'] as const

export const useUserStore = defineStore('user', () => {
  /** 当前用户信息；null = 未登录 */
  const user = ref<CtxUser | null>(null)
  /** 是否已至少完成一次登录态探测（避免守卫重复请求 /auth/me） */
  const initialized = ref(false)
  /**
   * 恢复登录态时发现的失效原因（一次性，读取即清除）。
   *
   * 为什么要区分：后端对"从未登录"与"会话过期"返回**同一句** `未登录或登录已过期`，
   * 若不加区分就会给首次访问的访客弹出"登录已过期"，属于状态不真实。
   * 这里用本地会话标记（非凭据）判断"此前是否登录过"。
   */
  const authFailure = ref<AuthFailureReason | null>(null)

  const isLoggedIn = computed(() => user.value !== null)
  const roles = computed<string[]>(() => user.value?.roles ?? [])
  const perms = computed<string[]>(() => user.value?.perms ?? [])

  /**
   * 学生视角（含学生管理员）。
   *
   * ⚠️ 必须按**角色**判断，不能用 userType：
   *    实测 stuadmin 的 userType=1，但角色是 student_admin（旧前端同口径）。
   */
  const isStudent = computed(
    () => roles.value.includes('student') || roles.value.includes('student_admin'),
  )

  /** 组织管理身份：决定侧栏"社团学生会管理"还是"社团学生会"。 */
  const isOrgManager = computed(() => ORG_MANAGER_PERMS.some((p) => perms.value.includes(p)))

  /** 优先展示真实姓名，回退登录账号。 */
  const displayName = computed(() => user.value?.realName || user.value?.username || '')

  function hasPerm(perm: string): boolean {
    return perms.value.includes(perm)
  }

  function hasRole(role: string): boolean {
    return roles.value.includes(role)
  }

  /** 任一权限命中（用于分组显隐：全无权限时不渲染空壳）。 */
  function hasAnyPerm(list: readonly string[]): boolean {
    return list.some((p) => perms.value.includes(p))
  }

  /** 登录。失败时抛 BizError，由登录表单内联展示（不做全局跳转）。 */
  async function login(payload: LoginPayload): Promise<void> {
    user.value = await authApi.login(payload)
    initialized.value = true
    authFailure.value = null
    writeFlag(STORAGE_KEYS.hadSession, true)
  }

  /** 用头像上传接口返回的新资料替换当前用户缓存。 */
  function replaceUser(nextUser: CtxUser): void {
    user.value = nextUser
  }

  /** 收到 1002 时把本地缓存标成「必须改密」，让守卫与改密页立即生效。 */
  function markPasswordChangeRequired(): void {
    if (user.value) user.value = { ...user.value, mustChangePassword: 1 }
  }

  /** 清空本地登录态。真正的凭据失效由服务端负责。 */
  function clear(): void {
    user.value = null
    initialized.value = true
  }

  /** 读取并清除一次性的登录失效原因。 */
  function consumeAuthFailure(): AuthFailureReason | null {
    const reason = authFailure.value
    authFailure.value = null
    return reason
  }

  let inflightRestore: Promise<void> | null = null

  /**
   * 恢复登录态（应用启动时调用一次）。
   * 失败（401 / 网络异常）一律视为"未登录"，由路由守卫决定去哪；
   * 但如果是**被顶下线**或**曾登录过而失效**，记下原因供守卫提示用户。
   */
  function restore(): Promise<void> {
    if (initialized.value) return Promise.resolve()
    if (inflightRestore) return inflightRestore
    inflightRestore = (async () => {
      try {
        user.value = await authApi.fetchMe()
        authFailure.value = null
      } catch (error) {
        user.value = null
        if (error instanceof BizError && error.code === 401) {
          const reason = classifyAuthMessage(error.message)
          if (reason === 'replaced') {
            // 被顶下线只会发生在"确实存在会话"的前提下，必须提示
            authFailure.value = 'replaced'
          } else if (readFlag(STORAGE_KEYS.hadSession)) {
            // 曾登录过 → 会话失效；从未登录 → 保持沉默，不误报
            authFailure.value = 'expired'
          }
        }
      } finally {
        initialized.value = true
        inflightRestore = null
      }
    })()
    return inflightRestore
  }

  /** 退出登录：即使接口失败也要清本地状态，避免卡在"已登录"假象。 */
  async function logout(): Promise<void> {
    try {
      await authApi.logout()
    } finally {
      clear()
      writeFlag(STORAGE_KEYS.hadSession, false)
    }
  }

  return {
    user,
    initialized,
    isLoggedIn,
    roles,
    perms,
    isStudent,
    isOrgManager,
    displayName,
    hasPerm,
    hasRole,
    hasAnyPerm,
    login,
    replaceUser,
    markPasswordChangeRequired,
    clear,
    restore,
    logout,
    consumeAuthFailure,
  }
})
