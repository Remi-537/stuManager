/** 页面内入口只反映路由可访问条件，业务写操作仍由后端授权。 */
export interface VisibilityContext {
  isStudent: boolean
  hasPerm: (perm: string) => boolean
}

export function canOpenStudentLeave(user: VisibilityContext): boolean {
  return user.isStudent && user.hasPerm('leave:apply')
}

export function canOpenLeaveApproval(user: VisibilityContext): boolean {
  return !user.isStudent && user.hasPerm('leave:approve')
}

export function canOpenPeoplePage(user: VisibilityContext, page: 'student' | 'teacher' | 'apartment'): boolean {
  if (page === 'student') return user.hasPerm('system:student:list')
  if (user.isStudent) return false
  return user.hasPerm(page === 'teacher' ? 'system:teacher:list' : 'apartment:list')
}

import type { IconName } from '@/components/icons'

export type AchievementPageKey = 'assess' | 'my-assess' | 'award' | 'my-award' | 'aid'
export interface AchievementLink {
  key: AchievementPageKey
  to: string
  label: string
  icon: IconName
}

/** 个人页按学生身份显示；获得独立 B 录入权限的学生另外开放综测管理入口。 */
export function visibleAchievementLinks(user: VisibilityContext): AchievementLink[] {
  const links: AchievementLink[] = []
  if ((!user.isStudent || user.hasPerm('assess:culture:edit')) && user.hasPerm('assess:result:list')) links.push({ key: 'assess', to: '/assess', label: '综合素质测评', icon: 'assess' })
  if (user.isStudent && user.hasPerm('assess:result:list')) links.push({ key: 'my-assess', to: '/my-assess', label: '我的综测', icon: 'assess' })
  if (!user.isStudent && user.hasPerm('award:item:list')) links.push({ key: 'award', to: '/award', label: '评奖评优', icon: 'award' })
  if (user.isStudent && user.hasPerm('award:my:list')) links.push({ key: 'my-award', to: '/my-award', label: '我的评奖', icon: 'award' })
  if (user.hasPerm('aid:fund:list')) links.push({ key: 'aid', to: '/aid', label: user.isStudent ? '我的奖助学金' : '奖助学金管理', icon: 'aid' })
  return links
}