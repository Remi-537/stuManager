/**
 * 权限指令：`v-perm` / `v-role`
 *
 * 用法：
 *   v-perm="'system:user:add'"                 单个权限
 *   v-perm="['system:user:add','system:user:update']"   默认要求**全部**满足
 *   v-perm.any="[...]"                          任一满足即可
 *   v-role="'admin'"
 *
 * 【重要】前端隐藏 ≠ 安全。指令只负责按钮级显隐（体验与误导防护），
 * 真正的越权拦截在后端：无功能权限 403，跨院/非本人与不存在同样 404。
 *
 * 实现选择：不满足时**移除元素**（而非 display:none）——
 * 这样不会被读屏遍历到，也不会进入 Tab 焦点顺序。
 * 权限在会话期内是稳定的（登录时一次性下发），因此只在 mounted 判定一次。
 */
import type { Directive } from 'vue'

import { useUserStore } from '@/stores/user'

function resolve(value: unknown, check: (list: string[]) => boolean): boolean {
  const list = (Array.isArray(value) ? value : [value]).filter(
    (v): v is string => typeof v === 'string' && v.length > 0,
  )
  if (list.length === 0) return true // 未提供权限点时不隐藏，避免误伤
  return check(list)
}

function removeIfDenied(el: HTMLElement, allowed: boolean): void {
  if (!allowed) el.remove()
}

export const vPerm: Directive<HTMLElement, string | string[]> = {
  mounted(el, binding) {
    const store = useUserStore()
    const any = binding.modifiers.any === true
    const allowed = resolve(binding.value, (list) =>
      any ? store.hasAnyPerm(list) : list.every((p) => store.hasPerm(p)),
    )
    removeIfDenied(el, allowed)
  },
}

export const vRole: Directive<HTMLElement, string | string[]> = {
  mounted(el, binding) {
    const store = useUserStore()
    const any = binding.modifiers.any === true
    const allowed = resolve(binding.value, (list) =>
      any ? list.some((r) => store.hasRole(r)) : list.every((r) => store.hasRole(r)),
    )
    removeIfDenied(el, allowed)
  },
}

/** 一次性注册全部权限指令。 */
export function registerDirectives(app: {
  directive: (name: string, directive: Directive<HTMLElement, string | string[]>) => void
}): void {
  app.directive('perm', vPerm)
  app.directive('role', vRole)
}
