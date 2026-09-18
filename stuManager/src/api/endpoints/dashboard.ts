/**
 * 仪表盘接口（DashboardController，基础路径 /dashboard）。
 */
import { http } from '../http'
import type { DashboardVO, TodoCountVO } from '../types'

/**
 * 首页汇总：统计卡 + 待办 + 未读消息数 + 最新 5 条公告，一次请求给齐。
 * 权限：仅需登录。数字口径见 DashboardVO 注释（4 个统计卡为全局口径，待办按登录角色）。
 */
export function fetchDashboardSummary(options?: { signal?: AbortSignal }): Promise<DashboardVO> {
  return http.get<DashboardVO>('/dashboard/summary', {
    signal: options?.signal,
    // 失败由页面的分区错误态内联展示并支持重试，不弹全局 Toast
    silent: true,
  })
}

/** 顶栏常驻的待办数量；按当前登录人的角色与数据范围统计。 */
export function fetchTodoCount(options?: { signal?: AbortSignal }): Promise<TodoCountVO> {
  return http.get<TodoCountVO>('/dashboard/todo-count', {
    signal: options?.signal,
    silent: true,
  })
}
