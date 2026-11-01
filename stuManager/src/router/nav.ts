/**
 * 侧边栏导航表 —— **单一来源**。
 *
 * 【为什么是前端静态表】
 *   `GET /system/menu/tree` 要求 `system:role:assign`，普通教师/学生无权限（实测 403），
 *   因此侧边栏**必须**由本表 + 登录返回的 perms/roles 过滤生成。
 *
 * 【本文件刻意零运行时依赖】
 *   只使用 `import type`（编译期擦除），使 scripts/verify/nav-filter.mjs 能用
 *   Node 原生类型擦除直接 import 本文件，对真实登录返回的 perms/roles 做回归断言。
 *   因此**不要**在此文件里引入 pinia / vue / 别名路径。
 *
 * 【文案口径】
 *   角色相关文案与旧前端 Layout.vue 完全一致（含"社团学生会/社团学生会管理"），
 *   以保证历史 E2E 的"七角色菜单集合相等"断言仍成立（已实测复现，见验证脚本）。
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
  /** 该页面计划在哪个模块交付（占位页文案用；不影响导航可见性） */
  module: string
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
    module: 'M1',
  },
  {
    key: 'leave-mine',
    label: () => '我的请假',
    to: () => '/leave',
    icon: 'leave',
    perm: 'leave:apply',
    when: (ctx) => ctx.isStudent,
    module: 'M4',
  },
  {
    key: 'leave-approve',
    label: () => '请假审批',
    to: () => '/approve',
    icon: 'approve',
    perm: 'leave:approve',
    when: (ctx) => !ctx.isStudent,
    module: 'M4',
  },
  {
    key: 'disc',
    label: (ctx) => (ctx.isStudent ? '我的违纪' : '违纪管理'),
    to: () => '/disc',
    icon: 'disc',
    perm: 'disc:case:list',
    module: 'M5',
  },
  {
    key: 'aid',
    label: (ctx) => (ctx.isStudent ? '我的奖助学金' : '奖助学金管理'),
    to: () => '/aid',
    icon: 'aid',
    perm: 'aid:fund:list',
    module: 'M6',
  },
  {
    key: 'party-member',
    label: () => '组织管理',
    to: () => '/party',
    icon: 'party',
    perm: 'party:profile:list',
    when: (ctx) => !ctx.isStudent,
    module: 'M9',
  },
  {
    key: 'my-party',
    label: () => '我的入党',
    to: () => '/my-party',
    icon: 'myParty',
    perm: 'party:my:develop',
    when: (ctx) => ctx.isStudent,
    module: 'M9',
  },
  {
    key: 'assess',
    label: (ctx) => (ctx.isStudent ? '我的综测' : '综合素质测评'),
    to: (ctx) => (ctx.isStudent ? '/my-assess' : '/assess'),
    icon: 'assess',
    perm: 'assess:result:list',
    module: 'M8',
  },
  {
    key: 'award',
    label: () => '评奖评优',
    to: () => '/award',
    icon: 'award',
    perm: 'award:item:list',
    when: (ctx) => !ctx.isStudent,
    module: 'M8',
  },
  {
    key: 'my-award',
    label: () => '我的评奖',
    to: () => '/my-award',
    icon: 'award',
    perm: 'award:my:list',
    when: (ctx) => ctx.isStudent,
    module: 'M8',
  },
  {
    key: 'crisis',
    label: () => '危机处理',
    to: () => '/crisis',
    icon: 'crisis',
    perm: 'crisis:incident:list',
    when: (ctx) => !ctx.isStudent,
    module: 'M12',
  },
  {
    key: 'my-activity',
    label: () => '我的活动',
    to: () => '/my-activity',
    icon: 'myActivity',
    perm: 'activity:signup',
    when: (ctx) => ctx.isStudent,
    module: 'M11',
  },
  {
    key: 'keyed',
    label: () => '重点建档',
    to: () => '/keyed',
    icon: 'keyed',
    perm: 'keyed:case:list',
    when: (ctx) => !ctx.isStudent,
    module: 'M12',
  },
  {
    key: 'my-enlist',
    label: () => '我的应征',
    to: () => '/enlist',
    icon: 'enlist',
    perm: 'enlist:apply',
    when: (ctx) => ctx.isStudent,
    module: 'M12',
  },
  {
    key: 'enlist-admin',
    label: () => '征兵管理',
    to: () => '/enlist-admin',
    icon: 'enlist',
    perm: 'enlist:record:list',
    when: (ctx) => !ctx.isStudent,
    module: 'M12',
  },
  {
    key: 'media',
    label: () => '媒体宣传',
    to: () => '/media',
    icon: 'media',
    perm: 'media:article:list',
    module: 'M13',
  },
  {
    key: 'my-employment',
    label: () => '就业升学填报',
    to: () => '/employment',
    icon: 'employment',
    perm: 'employment:fill',
    when: (ctx) => ctx.isStudent,
    module: 'M12',
  },
  {
    key: 'employment-admin',
    label: () => '就业升学管理',
    to: () => '/employment-admin',
    icon: 'employment',
    perm: 'employment:list',
    when: (ctx) => !ctx.isStudent,
    module: 'M12',
  },
  {
    key: 'notice',
    label: () => '公告通知',
    to: () => '/notice',
    icon: 'notice',
    perm: 'notice:list',
    module: 'M13',
  },
  {
    key: 'message',
    label: () => '我的消息',
    to: () => '/message',
    icon: 'message',
    module: 'M2',
  },
]

/** 社团学生会管理分组：组织架构 + 活动管理（"我的组织"已并入组织页签，不再单独占入口）。 */
const ORG_ITEMS: NavItem[] = [
  {
    key: 'org',
    label: (ctx) => (ctx.isOrgManager ? '组织架构' : '社团与学生会'),
    to: () => '/org',
    icon: 'org',
    perm: 'org:list',
    module: 'M10',
  },
  {
    key: 'activity',
    label: () => '活动管理',
    to: () => '/activity',
    icon: 'activity',
    perm: 'activity:list',
    // 纯学生走"我的活动"；持 activity:manage 的学生管理员也要管理页
    when: (ctx) => ctx.hasPerm('activity:manage') || !ctx.isStudent,
    module: 'M11',
  },
]

/** 人员管理分组：公寓、学生、教师统一收纳，按当前账号权限过滤子项。 */
const PEOPLE_ITEMS: NavItem[] = [
  {
    key: 'apartment',
    label: () => '公寓管理',
    to: () => '/apartment',
    icon: 'apartment',
    perm: 'apartment:list',
    when: (ctx) => !ctx.isStudent,
    module: 'M14',
  },
  {
    key: 'student',
    label: (ctx) => (ctx.isStudent ? '我的信息' : '学生管理'),
    to: () => '/student',
    icon: 'student',
    perm: 'system:student:list',
    module: 'M3',
  },
  {
    key: 'teacher',
    label: () => '教师管理',
    to: () => '/teacher',
    icon: 'teacher',
    perm: 'system:teacher:list',
    when: (ctx) => !ctx.isStudent,
    module: 'M3',
  },
]

/** 系统管理分组（钉在主导航最下方）。 */
const SYSTEM_ITEMS: NavItem[] = [
  {
    key: 'sys-user',
    label: () => '用户管理',
    to: () => '/user',
    icon: 'user',
    perm: 'system:user:list',
    module: 'M2',
  },
  {
    key: 'sys-role',
    label: () => '角色管理',
    to: () => '/role',
    icon: 'role',
    perm: 'system:role:list',
    module: 'M2',
  },
  {
    key: 'sys-menu',
    label: () => '菜单权限',
    to: () => '/menu',
    icon: 'menu',
    perm: 'system:role:assign',
    module: 'M2',
  },
  {
    key: 'sys-flow',
    label: () => '请假流程配置',
    to: () => '/flow-config',
    icon: 'branch',
    perm: 'system:config:update',
    module: 'M2',
  },
  {
    key: 'sys-college',
    label: () => '学院管理',
    to: () => '/college',
    icon: 'college',
    perm: 'system:college:list',
    module: 'M3',
  },
  {
    key: 'sys-major',
    label: () => '专业管理',
    to: () => '/major',
    icon: 'major',
    perm: 'system:major:list',
    module: 'M3',
  },
  {
    key: 'sys-class',
    label: () => '班级管理',
    to: () => '/class',
    icon: 'class',
    perm: 'system:class:list',
    module: 'M3',
  },
  {
    key: 'sys-org-import',
    label: () => '组织架构导入',
    to: () => '/org-import',
    icon: 'inbox',
    perm: 'system:college:add',
    module: 'M3',
  },
  {
    key: 'sys-pu-role',
    label: () => '活动PU档位',
    to: () => '/pu-role',
    icon: 'activity',
    perm: 'activity:pu:role',
    module: 'M2',
  },
  {
    key: 'sys-ai-model',
    label: () => '模型管理',
    to: () => '/ai-model',
    icon: 'aiModel',
    perm: 'ai:model:list',
    module: 'M15',
  },
  {
    key: 'sys-ai-knowledge',
    label: () => '知识库管理',
    to: () => '/ai-knowledge',
    icon: 'knowledge',
    perm: 'ai:knowledge:list',
    module: 'M15',
  },
  {
    key: 'sys-recycle',
    label: () => '回收站',
    to: () => '/recycle',
    icon: 'inbox',
    perm: 'system:user:list',
    module: 'M2',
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
  const main = MAIN_ITEMS.filter((item) => isItemVisible(item, ctx))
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
  if (people.length) {
    sections.push({ key: 'people', title: '人员管理', icon: 'user', items: people })
  }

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

/** 扁平化可见路由 + 元信息（供路由注册与占位页使用）。 */
export function flattenNavItems(ctx: NavContext): NavItem[] {
  return resolveNavSections(ctx).flatMap((section) => section.items)
}

/** 不受权限过滤的全部条目（供路由表生成：路由必须对所有角色都存在，只是侧栏不显示）。 */
export function allNavItems(): NavItem[] {
  return [...MAIN_ITEMS, ...ORG_ITEMS, ...PEOPLE_ITEMS, ...SYSTEM_ITEMS]
}

/** 底部导航（窄屏高频入口）：全员可见的三条。 */
export const BOTTOM_NAV_KEYS = ['dashboard', 'notice', 'message'] as const
