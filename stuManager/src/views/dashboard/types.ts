/**
 * 仪表盘子组件的展示模型。
 *
 * 放在独立 .ts 而不是 SFC 内：`<script setup>` 不允许 ES 模块具名导出，
 * 而这些类型需要同时被子组件与 DashboardView 引用。
 */

/** 统计卡（数值为全校口径） */
export interface StatCardItem {
  key: string
  label: string
  value: number
  icon: import('@/components/icons').IconName
  /** 统计口径（来自后端 SQL 的真实定义，不含任何编造的同比/环比） */
  hint: string
}

/** 旧待办卡类型仍供独立组件使用；仪表盘当前不再渲染该组件。 */
export interface TodoCardItem {
  key: string
  label: string
  value: number
  icon: import('@/components/icons').IconName
  to: string
  matchNote: string
  limitNote?: string
}
