import http from './http'

/** 首页仪表盘汇总（仅需登录；数字按登录人角色口径） */
export const dashboardSummary = () => http.get('/dashboard/summary')
