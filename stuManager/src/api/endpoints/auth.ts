/**
 * 认证接口（AuthController，基础路径 /auth）。
 * 来源：docs/12-接口文档.md §认证 + 对运行中后端的实测。
 */
import { http } from '../http'
import type { CtxUser, LoginPayload } from '../types'

/**
 * 用户登录。成功时服务端下发 Set-Cookie（HttpOnly + SameSite=Lax）。
 *
 * username 支持 **用户名 或 学号/工号** 双通道（实测：zhangsan / 20230001 等价）。
 *
 * 注意：`authRedirect: false` —— 凭证错误的响应码也是 401，
 * 但语义是"账号或密码错误"，绝不能触发"清登录态 + 跳登录"。
 * `silent: true` —— 由登录表单内联展示错误，不弹全局 Toast（避免双提示）。
 */
export function login(payload: LoginPayload): Promise<CtxUser> {
  return http.post<CtxUser>('/auth/login', {
    data: payload,
    authRedirect: false,
    silent: true,
  })
}

/** 查询当前登录用户信息。用于刷新页面后恢复登录态；未登录时 code=401。 */
export function fetchMe(options?: { signal?: AbortSignal; silent?: boolean }): Promise<CtxUser> {
  return http.get<CtxUser>('/auth/me', {
    signal: options?.signal,
    // 应用启动时的探测失败不应弹 Toast，也不应再次跳转（守卫会处理）
    silent: options?.silent ?? true,
    authRedirect: false,
  })
}

/** 退出登录。data 恒为 null；服务端清会话，Cookie 由服务端置 Max-Age=0。 */
export function logout(): Promise<null> {
  return http.post<null>('/auth/logout', { silent: true })
}
