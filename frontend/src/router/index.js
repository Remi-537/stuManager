import { createRouter, createWebHashHistory } from 'vue-router'
import { useUserStore } from '../stores/user'

const routes = [
  { path: '/login', component: () => import('../views/Login.vue') },
  {
    path: '/',
    component: () => import('../views/Layout.vue'),
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', name: '仪表盘', component: () => import('../views/Dashboard.vue') },
      { path: 'user', name: '用户管理', component: () => import('../views/UserManage.vue'), meta: { perm: 'system:user:list' } },
      { path: 'role', name: '角色管理', component: () => import('../views/RoleManage.vue'), meta: { perm: 'system:role:list' } },
      { path: 'menu', name: '菜单权限', component: () => import('../views/MenuManage.vue'), meta: { perm: 'system:role:assign' } },
      { path: 'college', name: '学院管理', component: () => import('../views/CollegeManage.vue'), meta: { perm: 'system:college:list' } },
      { path: 'major', name: '专业管理', component: () => import('../views/MajorManage.vue'), meta: { perm: 'system:major:list' } },
      { path: 'class', name: '班级管理', component: () => import('../views/ClassManage.vue'), meta: { perm: 'system:class:list' } },
      { path: 'student', name: '学生管理', component: () => import('../views/StudentManage.vue'), meta: { perm: 'system:student:list' } },
      { path: 'leave', name: '我的请假', component: () => import('../views/LeaveManage.vue'), meta: { perm: 'leave:apply' } },
      { path: 'approve', name: '请假审批', component: () => import('../views/LeaveApprove.vue'), meta: { perm: 'leave:approve' } },
      { path: 'disc', name: '违纪管理', component: () => import('../views/DiscManage.vue'), meta: { perm: 'disc:case:list' } },
      { path: 'aid', name: '资助管理', component: () => import('../views/AidManage.vue'), meta: { perm: 'aid:fund:list' } },
      { path: 'party', name: '党员管理', component: () => import('../views/PartyMemberManage.vue'), meta: { perm: 'party:profile:list' } },
      { path: 'league', name: '团员管理', component: () => import('../views/LeagueManage.vue'), meta: { perm: 'party:league:list' } },
      { path: 'my-party', name: '我的入党', component: () => import('../views/MyParty.vue'), meta: { perm: 'party:my:develop' } },
      { path: 'my-league', name: '我的团员', component: () => import('../views/MyLeague.vue'), meta: { perm: 'party:my:league' } },
      { path: 'assess', name: '综合素质测评', component: () => import('../views/AssessManage.vue'), meta: { perm: 'assess:scheme:list' } },
      { path: 'my-assess', name: '我的综测', component: () => import('../views/MyAssess.vue'), meta: { perm: 'assess:result:list' } },
      { path: 'award', name: '评奖评优', component: () => import('../views/AwardManage.vue'), meta: { perm: 'award:item:list' } },
      { path: 'crisis', name: '危机处理', component: () => import('../views/CrisisManage.vue'), meta: { perm: 'crisis:incident:list' } },
      { path: 'activity', name: '活动管理', component: () => import('../views/ActivityManage.vue'), meta: { perm: 'activity:list' } },
      { path: 'my-activity', name: '我的活动', component: () => import('../views/MyActivity.vue'), meta: { perm: 'activity:signup' } },
      { path: 'org', name: '社团与学生会', component: () => import('../views/OrgManage.vue'), meta: { perm: 'org:list' } },
      { path: 'my-org', name: '我的组织', component: () => import('../views/MyOrg.vue'), meta: { perm: 'org:my' } },
      { path: 'keyed', name: '重点建档', component: () => import('../views/KeyedManage.vue'), meta: { perm: 'keyed:case:list' } },
      { path: 'enlist', name: '我的应征', component: () => import('../views/EnlistManage.vue'), meta: { perm: 'enlist:apply' } },
      { path: 'enlist-admin', name: '征兵管理', component: () => import('../views/EnlistManage.vue'), meta: { perm: 'enlist:record:list' } },
      { path: 'media', name: '媒体宣传', component: () => import('../views/MediaManage.vue'), meta: { perm: 'media:article:list' } },
      { path: 'employment', name: '就业升学填报', component: () => import('../views/EmploymentManage.vue'), meta: { perm: 'employment:fill' } },
      { path: 'employment-admin', name: '就业升学管理', component: () => import('../views/EmploymentManage.vue'), meta: { perm: 'employment:list' } },
      { path: 'notice', name: '公告通知', component: () => import('../views/NoticeManage.vue'), meta: { perm: 'notice:list' } },
      { path: 'message', name: '我的消息', component: () => import('../views/MessageCenter.vue') },
    ],
  },
]

const router = createRouter({ history: createWebHashHistory(), routes })

// 页面 → 所需权限（用于"没有权限时跳 到第一个能看的页面"）
const PAGES = [
  { path: '/user', perm: 'system:user:list' },
  { path: '/role', perm: 'system:role:list' },
  { path: '/menu', perm: 'system:role:assign' },
  { path: '/college', perm: 'system:college:list' },
  { path: '/major', perm: 'system:major:list' },
  { path: '/class', perm: 'system:class:list' },
  { path: '/student', perm: 'system:student:list' },
  { path: '/leave', perm: 'leave:apply' },
  { path: '/approve', perm: 'leave:approve' },
  { path: '/disc', perm: 'disc:case:list' },
  { path: '/aid', perm: 'aid:fund:list' },
  { path: '/party', perm: 'party:profile:list' },
  { path: '/league', perm: 'party:league:list' },
  { path: '/my-party', perm: 'party:my:develop' },
  { path: '/my-league', perm: 'party:my:league' },
  { path: '/assess', perm: 'assess:scheme:list' },
  { path: '/my-assess', perm: 'assess:result:list' },
  { path: '/award', perm: 'award:item:list' },
  { path: '/crisis', perm: 'crisis:incident:list' },
  { path: '/activity', perm: 'activity:list' },
  { path: '/my-activity', perm: 'activity:signup' },
  { path: '/org', perm: 'org:list' },
  { path: '/my-org', perm: 'org:my' },
  { path: '/keyed', perm: 'keyed:case:list' },
  { path: '/enlist', perm: 'enlist:apply' },
  { path: '/enlist-admin', perm: 'enlist:record:list' },
  { path: '/media', perm: 'media:article:list' },
  { path: '/employment', perm: 'employment:fill' },
  { path: '/employment-admin', perm: 'employment:list' },
]

// 路由守卫：没登录只能去 /login；没权限的页面不准进（真正的拦截还在后端注解）
// 规则：永远返回一个【路由地址】或 true，绝不返回 false（false=取消导航=白屏！）
router.beforeEach((to) => {
  const store = useUserStore()
  const firstAllowed = () => PAGES.find((p) => store.hasPerm(p.perm))?.path || null

  // 未登录：只放行登录页
  if (!store.isLogin) {
    return to.path === '/login' ? true : '/login'
  }
  // 已登录访问登录页：去第一个能看的页面；一个权限都没有 → 留在登录页（页面会提示重新登录）
  if (to.path === '/login') {
    return firstAllowed() || true
  }
  // 已登录但没权限访问该页：跳到第一个能看的页面；全无权限 → 回登录页
  if (to.meta?.perm && !store.hasPerm(to.meta.perm)) {
    return firstAllowed() || '/login'
  }
  return true
})

export default router
