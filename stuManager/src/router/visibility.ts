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
