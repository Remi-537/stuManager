/**
 * 侧边栏导航表 —— **单一来源**。
 *
 * 【为什么是前端静态表】
 *   `GET /system/menu/tree` 要求 `system:role:assign`，普通教师/学生无权限（实测 403），
 *   因此侧边栏**必须**由本表 + 登录返回的 perms/roles 过滤生成。
 *
 * 【本文件刻意零运行时依赖】
 *   仅依赖图标类型，便于独立测试导航权限与菜单顺序。
 *   因此**不要**在此文件里引入 pinia / vue / 别名路径。
 *
 * 【入口口径】人员与教学组织使用页面内导航承接子模块，侧栏不重复展示同一组入口。
 */
import type { IconName } from '../components/icons'

/** 过滤上下文：由 stores/user.ts 提供。 */
export interface NavContext {
  isStudent: boolean
  isOrgManager: boolean
  hasPerm: (perm: string) => boolean
}

export interface NavItem {
  key: string
  /** 可见文案；可按角色切换 */
  label: (ctx: NavContext) => string
  /** 目标路由；可按角色切换（如综测：学生看"我的综测"） */
  to: (ctx: NavContext) => string
  icon: IconName
  /** 需要的权限点；不填 = 登录即可 */
  perm?: string
  /** 额外条件（与 perm 同时满足才显示） */
  when?: (ctx: NavContext) => boolean
}

export interface NavSection {
  key: string
  /** 分组标题；undefined = 直接平铺在主导航区 */
  title?: string
  icon?: IconName
  items: NavItem[]
}

/** 系统管理分组包含的权限点（任一命中则显示分组，全无权限不渲染空壳）。 */
export const SYSTEM_GROUP_PERMS = [
  'system:user:list',
  'system:role:list',
  'system:role:assign',
  'system:college:list',
  'system:college:add',
  'system:major:list',
  'system:class:list',
  'ai:model:list',
  'ai:knowledge:list',
] as const

/** 主区条目（顺序沿用旧前端，保证用户肌肉记忆连续）。 */
const MAIN_ITEMS: NavItem[] = [
  {
    key: 'dashboard',
    label: () => '仪表盘',
    to: () => '/dashboard',
    icon: 'dashboard',
  },
  {
    key: 'leave-mine',
    label: () => '我的请假',
    to: () => '/leave',
    icon: 'leave',
    perm: 'leave:apply',
    when: (ctx) => ctx.isStudent,
  },
  {
    key: 'leave-approve',
    label: () => '请假审批',
    to: () => '/approve',
    icon: 'approve',
    perm: 'leave:approve',
    when: (ctx) => !ctx.isStudent,
  },
  {
    key: 'disc',
    label: (ctx) => (ctx.isStudent ? '我的违纪' : '违纪管理'),
    to: () => '/disc',
    icon: 'disc',
    perm: 'disc:case:list',
  },
  {
    key: 'aid',
    label: (ctx) => (ctx.isStudent ? '我的奖助学金' : '奖助学金管理'),
    to: () => '/aid',
    icon: 'aid',
    perm: 'aid:fund:list',
  },
  {
    key: 'party-member',
    label: () => '组织管理',
    to: () => '/party',
    icon: 'party',
    perm: 'party:profile:list',
    when: (ctx) => !ctx.isStudent,
  },
  {
    key: 'my-party',
    label: () => '我的入党',
    to: () => '/my-party',
    icon: 'myParty',
    perm: 'party:my:develop',
    when: (ctx) => ctx.isStudent,
  },
  {
    key: 'assess',
    label: (ctx) => (ctx.isStudent && !ctx.hasPerm('assess:culture:edit') ? '我的综测' : '综合素质测评'),
    to: (ctx) => (ctx.isStudent && !ctx.hasPerm('assess:culture:edit') ? '/my-assess' : '/assess'),
    icon: 'assess',
    perm: 'assess:result:list',
  },
  {
    key: 'award',
    label: () => '评奖评优',
    to: () => '/award',
    icon: 'award',
    perm: 'award:item:list',
    when: (ctx) => !ctx.isStudent,
  },
  {
    key: 'my-award',
    label: () => '我的评奖',
    to: () => '/my-award',
    icon: 'award',
    perm: 'award:my:list',
    when: (ctx) => ctx.isStudent,
  },
  {
    key: 'crisis',
    label: () => '危机处理',
    to: () => '/crisis',
    icon: 'crisis',
    perm: 'crisis:incident:list',
    when: (ctx) => !ctx.isStudent,
  },
  {
    key: 'keyed',
    label: () => '重点建档',
    to: () => '/keyed',
    icon: 'keyed',
    perm: 'keyed:case:list',
    when: (ctx) => !ctx.isStudent,
  },
  {
    key: 'my-enlist',
    label: () => '我的应征',
    to: () => '/enlist',
    icon: 'enlist',
    perm: 'enlist:apply',
    when: (ctx) => ctx.isStudent,
  },
  {
    key: 'enlist-admin',
    label: () => '征兵管理',
    to: () => '/enlist-admin',
    icon: 'enlist',
    perm: 'enlist:record:list',
    when: (ctx) => !ctx.isStudent,
  },
  {
    key: 'media',
    label: () => '媒体宣传',
    to: () => '/media',
    icon: 'media',
    perm: 'media:article:list',
  },
  {
    key: 'my-employment',
    label: () => '就业升学填报',
    to: () => '/employment',
    icon: 'employment',
    perm: 'employment:fill',
    when: (ctx) => ctx.isStudent,
  },
  {
    key: 'employment-admin',
    label: () => '就业升学管理',
    to: () => '/employment-admin',
    icon: 'employment',
    perm: 'employment:list',
    when: (ctx) => !ctx.isStudent,
  },
  {
    key: 'notice',
    label: () => '公告通知',
    to: () => '/notice',
    icon: 'notice',
    perm: 'notice:list',
  },
  {
    key: 'message',
    label: () => '我的消息',
    to: () => '/message',
    icon: 'message',
  },
]

/** 公告与消息共用信息中心页内导航；底部快捷导航仍保留两个高频独立入口。 */
const INFO_ITEM: NavItem = {
  key: 'information-hub',
  label: () => '信息中心',
  to: (ctx) => ctx.hasPerm('notice:list') ? '/notice' : '/message',
  icon: 'message',
}

/** 社团学生会管理分组：组织架构与成员管理（"我的组织"已并入组织页签，不再单独占入口）。 */
const ORG_ITEMS: NavItem[] = [
  {
    key: 'org',
    label: (ctx) => (ctx.isOrgManager ? '组织架构' : '社团与学生会'),
    to: () => '/org',
    icon: 'org',
    perm: 'org:list',
  },
]

/** 人员模块已有页面内导航：侧栏保留一个入口，落到当前账号有权访问的第一页。 */
const PEOPLE_ITEMS: NavItem[] = [{
  key: 'people-hub',
  label: (ctx) => ctx.isStudent ? '我的信息' : '人员管理',
  to: (ctx) => ctx.hasPerm('system:student:list') ? '/student'
    : ctx.hasPerm('apartment:list') ? '/apartment' : '/teacher',
  icon: 'user',
  when: (ctx) => ctx.hasPerm('system:student:list')
    || (!ctx.isStudent && (ctx.hasPerm('apartment:list') || ctx.hasPerm('system:teacher:list'))),
}]

/** 系统管理分组（钉在主导航最下方）。 */
const SYSTEM_ITEMS: NavItem[] = [
  {
    key: 'sys-user',
    label: () => '用户管理',
    to: () => '/user',
    icon: 'user',
    perm: 'system:user:list',
  },
  {
    key: 'sys-role',
    label: () => '角色管理',
    to: () => '/role',
    icon: 'role',
    perm: 'system:role:list',
  },
  {
    key: 'sys-menu',
    label: () => '菜单权限',
    to: () => '/menu',
    icon: 'menu',
    perm: 'system:role:assign',
  },
  {
    key: 'sys-flow',
    label: () => '请假流程配置',
    to: () => '/flow-config',
    icon: 'branch',
    perm: 'system:config:update',
  },
  {
    key: 'sys-education',
    label: () => '教学组织',
    to: (ctx) => ctx.hasPerm('system:college:list') ? '/college'
      : ctx.hasPerm('system:major:list') ? '/major'
        : ctx.hasPerm('system:class:list') ? '/class' : '/org-import',
    icon: 'college',
    when: (ctx) => ['system:college:list', 'system:major:list', 'system:class:list', 'system:college:add']
      .some((perm) => ctx.hasPerm(perm)),
  },
  {
    key: 'sys-dict',
    label: () => '字典管理',
    to: () => '/dict',
    icon: 'menu',
    perm: 'system:dict:list',
  },
  {
    key: 'sys-config',
    label: () => '参数管理',
    to: () => '/config',
    icon: 'sidebarToggle',
    perm: 'system:config:list',
  },
  {
    key: 'sys-audit',
    label: () => '操作日志',
    to: () => '/audit',
    icon: 'check',
    perm: 'system:operlog:list',
  },
  {
    key: 'sys-login-audit',
    label: () => '登录日志',
    to: () => '/login-audit',
    icon: 'user',
    perm: 'system:operlog:list',
  },
  {
    key: 'sys-ai-model',
    label: () => '模型管理',
    to: () => '/ai-model',
    icon: 'aiModel',
    perm: 'ai:model:list',
  },
  {
    key: 'sys-ai-knowledge',
    label: () => '知识库管理',
    to: () => '/ai-knowledge',
    icon: 'knowledge',
    perm: 'ai:knowledge:list',
  },
  {
    key: 'sys-recycle',
    label: () => '回收站',
    to: () => '/recycle',
    icon: 'inbox',
    perm: 'system:user:list',
  },
]

/** 单条目可见性判定：perm 与 when 同时成立。 */
export function isItemVisible(item: NavItem, ctx: NavContext): boolean {
  if (item.perm && !ctx.hasPerm(item.perm)) return false
  if (item.when && !item.when(ctx)) return false
  return true
}

/** 按 ctx 过滤后的可见分区（系统管理分组为空时整体不返回）。 */
export function resolveNavSections(ctx: NavContext): NavSection[] {
  const main = MAIN_ITEMS.filter((item) => isItemVisible(item, ctx)
    && item.key !== 'notice' && item.key !== 'message')
  main.push(INFO_ITEM)
  const sections: NavSection[] = []
  if (main.length) sections.push({ key: 'main', items: main })

  const org = ORG_ITEMS.filter((item) => isItemVisible(item, ctx))
  if (org.length) {
    sections.push({
      key: 'org',
      title: ctx.isStudent && !ctx.isOrgManager ? '社团学生会' : '社团学生会管理',
      icon: 'org',
      items: org,
    })
  }

  const people = PEOPLE_ITEMS.filter((item) => isItemVisible(item, ctx))
  if (people.length) sections.push({ key: 'people', items: people })

  const system = SYSTEM_ITEMS.filter((item) => isItemVisible(item, ctx))
  if (system.length) {
    sections.push({ key: 'system', title: '系统管理', icon: 'sidebarToggle', items: system })
  }
  return sections
}

/** 扁平化可见文案（主导航在前、系统管理在后）—— 供回归脚本断言"七角色菜单集合相等"。 */
export function flattenNavLabels(ctx: NavContext): string[] {
  return resolveNavSections(ctx).flatMap((section) => section.items.map((item) => item.label(ctx)))
}

/** 全部导航条目；底部导航仍需独立访问公告与消息入口。 */
export function allNavItems(): NavItem[] {
  return [...MAIN_ITEMS, INFO_ITEM, ...ORG_ITEMS, ...PEOPLE_ITEMS, ...SYSTEM_ITEMS]
}

/** 底部导航（窄屏高频入口）：全员可见的三条。 */
export const BOTTOM_NAV_KEYS = ['dashboard', 'notice', 'message'] as const
