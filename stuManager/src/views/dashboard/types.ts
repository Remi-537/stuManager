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
  /** 统计口径（来自后端 SQL 的真实定义，不含任何编造的同比/环比） */
  hint: string
}

/** 待办卡（点击进入列表页并携带相同筛选） */
export interface TodoCardItem {
  key: string
  label: string
  value: number
  icon: import('@/components/icons').IconName
  /** 跳转目标（含筛选参数） */
  to: string
  /** 与列表页 total 的一致性说明 */
  matchNote: string
  /** 已知的口径限制（后端限制导致对不上时，必须显示） */
  limitNote?: string
}
