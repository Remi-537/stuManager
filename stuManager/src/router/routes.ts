/** 应用路由表。每个导航入口由已交付的实际页面承接；导航权限仍需后端再次校验。 */
import type { RouteRecordRaw } from 'vue-router'


declare module 'vue-router' {
  interface RouteMeta {
    /** 页面标题（顶栏 + document.title） */
    title?: string
    /** true = 无需登录（仅登录页） */
    public?: boolean
    /** 需要的权限点；不满足则进入 403（前端只是体验，后端仍二次校验） */
    perm?: string
    /** 需要的角色之一 */
    roles?: string[]    /** 对应的导航条目 key（用于侧栏高亮与底部导航） */
    navKey?: string
    /** 面包屑：层级与返回关系一致；一级页面只有单节点 */
    breadcrumb?: Array<{ label: string; to?: string }>
  }
}

export const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { title: '登录', public: true, breadcrumb: [] },
  },
  {
    // 首次登录强制改密页：不挂管理外壳（外壳会拉取待办/消息，1002 期间必然失败）
    path: '/change-password',
    name: 'change-password',
    component: () => import('@/views/ChangePasswordView.vue'),
    meta: { title: '修改密码', breadcrumb: [] },
  },
  {
    path: '/',
    component: () => import('@/layouts/AppLayout.vue'),
    children: [
      { path: '', redirect: '/dashboard' },
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('@/views/DashboardView.vue'),
        meta: {
          title: '仪表盘',          navKey: 'dashboard',
          // 一级页面：单节点，不伪造层级
          breadcrumb: [{ label: '仪表盘' }],
        },
      },
      {
        // 违纪管理：教师登记/决定/生效/申诉处理/解除审批；学生「我的违纪」本人视图
        path: 'disc',
        name: 'disc',
        component: () => import('@/views/DiscManageView.vue'),
        meta: {
          title: '违纪管理',
          perm: 'disc:case:list',          navKey: 'disc',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '违纪管理' }],
        },
      },
      {
        // 危机处理：突发事件上报 / 处置时间线 / 标记已处置 / 总结复盘 / 统计
        path: 'crisis',
        name: 'crisis',
        component: () => import('@/views/crisis/CrisisManageView.vue'),
        meta: {
          title: '危机处理',
          perm: 'crisis:incident:list',          navKey: 'crisis',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '危机处理' }],
        },
      },
      {
        // 重点建档：长期关注档案（建档 → 跟踪帮扶时间线 → 解除）；学生不可见
        path: 'keyed',
        name: 'keyed',
        component: () => import('@/views/keyed/KeyedManageView.vue'),
        meta: {
          title: '重点建档',
          perm: 'keyed:case:list',          navKey: 'keyed',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '重点建档' }],
        },
      },
      {
        // 学生端：登记应征、查看本人花名册/资助信息、上传材料
        path: 'enlist',
        name: 'my-enlist',
        component: () => import('@/views/enlist/MyEnlistView.vue'),
        meta: {
          title: '我的应征',
          perm: 'enlist:apply',          navKey: 'my-enlist',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '我的应征' }],
        },
      },
      {
        // 教师端：花名册 / 学费资助汇总、导入导出、审核
        path: 'enlist-admin',
        name: 'enlist-admin',
        component: () => import('@/views/enlist/EnlistManageView.vue'),
        meta: {
          title: '征兵管理',
          perm: 'enlist:record:list',          navKey: 'enlist-admin',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '征兵管理' }],
        },
      },
      {
        // 教师端：政审统计（从征兵管理页「政审统计」按钮进入，不占侧边栏菜单）
        path: 'enlist-admin/political',
        name: 'enlist-political',
        component: () => import('@/views/enlist/EnlistPoliticalView.vue'),
        meta: {
          title: '政审统计',
          perm: 'enlist:record:list',          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '征兵管理', to: '/enlist-admin' },
            { label: '政审统计' },
          ],
        },
      },
      {
        // 学生端：填报本人的毕业去向与就业协议（一人一年可多条）
        path: 'employment',
        name: 'my-employment',
        component: () => import('@/views/employment/MyEmploymentView.vue'),
        meta: {
          title: '就业升学填报',
          perm: 'employment:fill',          navKey: 'my-employment',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '就业升学填报' }],
        },
      },
      {
        // 教师端：班级总览 / 协议明细 / 去向统计 + 导入导出
        path: 'employment-admin',
        name: 'employment-admin',
        component: () => import('@/views/employment/EmploymentAdminView.vue'),
        meta: {
          title: '就业升学管理',
          perm: 'employment:list',          navKey: 'employment-admin',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '就业升学管理' }],
        },
      },
      {
        // 媒体宣传：作品台账 + 平台字典 + 统计分析三页签；教师本院范围，学生无入口
        path: 'media',
        name: 'media',
        component: () => import('@/views/media/MediaManageView.vue'),
        meta: {
          title: '媒体宣传',
          perm: 'media:article:list',          navKey: 'media',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '媒体宣传' }],
        },
      },
      {
        // 奖助学金管理：教师发布项目/审核；学生申请项目/困难认定、查看进度
        path: 'aid',
        name: 'aid',
        component: () => import('@/views/aid/AidManageView.vue'),
        meta: {
          title: '奖助学金管理',
          perm: 'aid:fund:list',          navKey: 'aid',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '奖助学金管理' }],
        },
      },
      {
        // 评奖评优：侧边栏「评奖评优」（教师）
        path: 'award',
        name: 'award',
        component: () => import('@/views/award/AwardManageView.vue'),
        meta: {
          title: '评奖评优',
          perm: 'award:item:list',          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '评奖评优' },
          ],
        },
      },
      {
        // 学生端：我的评奖（侧边栏「我的评奖」）
        path: 'my-award',
        name: 'my-award',
        component: () => import('@/views/award/MyAwardView.vue'),
        meta: {
          title: '我的评奖',
          perm: 'award:my:list',          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '我的评奖' },
          ],
        },
      },
      {
        // 活动管理：列表 / 发布 / 报名名单 / PU 发放
        path: 'activity',
        name: 'activity',
        component: () => import('@/views/activity/ActivityManageView.vue'),
        meta: {
          title: '活动管理',
          perm: 'activity:list',          navKey: 'activity',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '社团学生会管理' },
            { label: '活动管理' },
          ],
        },
      },
      {
        // 社团 / 学生会：组织架构、成员、成立/解散与入社/任职申请审批
        path: 'org',
        name: 'org',
        component: () => import('@/views/org/OrgManageView.vue'),
        meta: {
          title: '社团与学生会',
          perm: 'org:list',          navKey: 'org',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '社团学生会管理' },
            { label: '社团与学生会' },
          ],
        },
      },
      {
        // 旧入口兼容：我的组织已并入 /org 的「我的组织」页签
        path: 'my-org',
        name: 'my-org',
        redirect: { path: '/org', query: { tab: 'my' } },
      },
      {
        // 学生端：浏览本院活动、选择 PU 档位报名、查看/取消我的报名
        path: 'my-activity',
        name: 'my-activity',
        component: () => import('@/views/activity/MyActivityView.vue'),
        meta: {
          title: '我的活动',
          perm: 'activity:signup',          navKey: 'my-activity',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '我的活动' }],
        },
      },
      {
        // 活动PU档位：全局参与身份模板与默认分值（仅 admin）
        path: 'pu-role',
        name: 'pu-role',
        component: () => import('@/views/PuRoleManageView.vue'),
        meta: {
          title: '活动PU档位',
          perm: 'activity:pu:role',          navKey: 'sys-pu-role',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '系统管理' },
            { label: '活动PU档位' },
          ],
        },
      },
      {
        path: 'recycle',
        name: 'recycle',
        component: () => import('@/views/RecycleBinView.vue'),
        meta: {
          title: '回收站',
          perm: 'system:user:list',          navKey: 'sys-recycle',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '系统管理' }, { label: '回收站' }],
        },
      },
      {
        // 管理员配置请假审批流程：一级/二级审批角色 + 二级审批阈值
        path: 'flow-config',
        name: 'flow-config',
        component: () => import('@/views/SystemLeaveFlowView.vue'),
        meta: {
          title: '请假流程配置',
          perm: 'system:config:update',          navKey: 'sys-flow',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '系统管理' },
            { label: '请假流程配置' },
          ],
        },
      },
      {
        path: 'student',
        name: 'student',
        component: () => import('@/views/StudentManageView.vue'),
        meta: {
          title: '学生管理',
          perm: 'system:student:list',          navKey: 'student',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '人员管理' },
            { label: '学生管理' },
          ],
        },
      },
      {
        // 学生端：提交申请、查看本人记录、撤回未审批完成的申请
        path: 'leave',
        name: 'leave',
        component: () => import('@/views/LeaveManageView.vue'),
        meta: {
          title: '我的请假',
          perm: 'leave:apply',
          roles: ['student', 'student_admin'],          navKey: 'leave-mine',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '我的请假' }],
        },
      },
      {
        // 审批端：一级辅导员 / 二级学工书记；支持 ?status=1|2 与 ?todo=pending 深链
        path: 'approve',
        name: 'approve',
        component: () => import('@/views/LeaveApproveView.vue'),
        meta: {
          title: '请假审批',
          perm: 'leave:approve',          navKey: 'leave-approve',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '请假审批' }],
        },
      },
      {
        // 党员管理：入党流程档案（五阶段三十九步材料审核 + 阶段推进）
        path: 'party',
        name: 'party',
        component: () => import('@/views/PartyMemberManageView.vue'),
        meta: {
          title: '组织管理',
          perm: 'party:profile:list',          navKey: 'party-member',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '组织管理' }],
        },
      },
      {
        // 学生端：我的入党（递交申请书 + 分阶段上传材料 + 提交审核）
        path: 'my-party',
        name: 'my-party',
        component: () => import('@/views/MyPartyView.vue'),
        meta: {
          title: '我的入党',
          perm: 'party:my:develop',          navKey: 'my-party',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '我的入党' }],
        },
      },
      {
        // 教师端：综合素质测评（实时五维成绩查询）
        path: 'assess',
        name: 'assess',
        component: () => import('@/views/assess/AssessManageView.vue'),
        meta: {
          title: '综合素质测评',
          perm: 'assess:result:list',          navKey: 'assess',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '综合素质测评' }],
        },
      },
      {
        // 学生端：我的综测（本人实时成绩与 PU 构成）
        path: 'my-assess',
        name: 'my-assess',
        component: () => import('@/views/assess/MyAssessView.vue'),
        meta: {
          title: '我的综测',
          perm: 'assess:result:list',          navKey: 'assess',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '我的综测' }],
        },
      },
      {
        path: 'apartment',
        name: 'apartment',
        component: () => import('@/views/ApartmentManageView.vue'),
        meta: {
          title: '公寓管理',
          perm: 'apartment:list',          navKey: 'apartment',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '人员管理' },
            { label: '公寓管理' },
          ],
        },
      },
      {
        // 晚归登记台账：从小程序匿名提交，教师按权限查看
        path: 'apartment/late-return',
        name: 'apartment-late-return',
        component: () => import('@/views/apartment/LateReturnView.vue'),
        meta: {
          title: '晚归登记',
          perm: 'apartment:late:list',
          navKey: 'apartment',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '人员管理' },
            { label: '公寓管理', to: '/apartment' },
            { label: '晚归登记' },
          ],
        },
      },
      {
        path: 'teacher',
        name: 'teacher',
        component: () => import('@/views/TeacherManageView.vue'),
        meta: {
          title: '教师管理',
          perm: 'system:teacher:list',          navKey: 'teacher',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '人员管理' },
            { label: '教师管理' },
          ],
        },
      },
      {
        // 学院管理：学院编码/名称维护（学院下存在专业时不可删除）
        path: 'college',
        name: 'college',
        component: () => import('@/views/CollegeManageView.vue'),
        meta: {
          title: '学院管理',
          perm: 'system:college:list',          navKey: 'sys-college',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '系统管理' },
            { label: '学院管理' },
          ],
        },
      },
      {
        // 专业管理：专业必须归属于一个学院（专业下存在班级时不可删除）
        path: 'major',
        name: 'major',
        component: () => import('@/views/MajorManageView.vue'),
        meta: {
          title: '专业管理',
          perm: 'system:major:list',          navKey: 'sys-major',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '系统管理' },
            { label: '专业管理' },
          ],
        },
      },
      {
        // 班级管理：班级归属"学院 + 专业"，可绑定辅导员（班级下存在学生时不可删除）
        path: 'class',
        name: 'class',
        component: () => import('@/views/ClassManageView.vue'),
        meta: {
          title: '班级管理',
          perm: 'system:class:list',          navKey: 'sys-class',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '系统管理' },
            { label: '班级管理' },
          ],
        },
      },
      {
        // 三合一架构导入：学院 / 专业 / 班级
        path: 'org-import',
        name: 'org-import',
        component: () => import('@/views/student/OrgImportView.vue'),
        meta: {
          title: '架构导入',
          perm: 'system:college:add',          navKey: 'sys-org-import',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '系统管理' },
            { label: '架构导入' },
          ],
        },
      },
      {
        // 公告通知：全员可读（学生仅已发布）；管理角色可新建/发布/撤回/删除
        path: 'notice',
        name: 'notice',
        component: () => import('@/views/NoticeManageView.vue'),
        meta: {
          title: '公告通知',
          perm: 'notice:list',          navKey: 'notice',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '公告通知' }],
        },
      },
      {
        // 消息中心：本人站内信（未读/已读筛选、标记已读），登录即可访问
        path: 'message',
        name: 'message',
        component: () => import('@/views/MessageCenterView.vue'),
        meta: {
          title: '我的消息',          navKey: 'message',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '我的消息' }],
        },
      },
      {
        // 用户管理：账号、身份、归属学院与角色分配
        path: 'user',
        name: 'user',
        component: () => import('@/views/UserManageView.vue'),
        meta: {
          title: '用户管理',
          perm: 'system:user:list',          navKey: 'sys-user',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '系统管理' },
            { label: '用户管理' },
          ],
        },
      },
      {
        // 角色管理：角色编码/名称维护；分配菜单权限在「菜单权限」页
        path: 'role',
        name: 'role',
        component: () => import('@/views/RoleManageView.vue'),
        meta: {
          title: '角色管理',
          perm: 'system:role:list',          navKey: 'sys-role',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '系统管理' },
            { label: '角色管理' },
          ],
        },
      },
      {
        // 菜单权限：选角色 → 勾选菜单树 → 覆盖式授权
        path: 'menu',
        name: 'menu',
        component: () => import('@/views/MenuPermissionView.vue'),
        meta: {
          title: '菜单权限',
          perm: 'system:role:assign',          navKey: 'sys-menu',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '系统管理' },
            { label: '菜单权限' },
          ],
        },
      },
      {
        // 模型管理：三类协议 + 思考等级 + 对话/向量两条链路
        path: 'ai-model',
        name: 'ai-model',
        component: () => import('@/views/AiModelManageView.vue'),
        meta: {
          title: '模型管理',
          perm: 'ai:model:list',          navKey: 'sys-ai-model',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '系统管理' },
            { label: '模型管理' },
          ],
        },
      },
      {
        // 知识库管理：上传（含进度与解析状态动画）、列表、检索测试
        path: 'ai-knowledge',
        name: 'ai-knowledge',
        component: () => import('@/views/AiKnowledgeManageView.vue'),
        meta: {
          title: '知识库管理',
          perm: 'ai:knowledge:list',          navKey: 'sys-ai-knowledge',
          breadcrumb: [
            { label: '仪表盘', to: '/dashboard' },
            { label: '系统管理' },
            { label: '知识库管理' },
          ],
        },
      },      // 仅开发环境注册：组件与 http 层自测台（生产构建不含此入口，也没有该 chunk）
      ...(import.meta.env.DEV
        ? [
            {
              path: 'dev/api-probe',
              name: 'dev-api-probe',
              component: () => import('@/views/dev/ApiProbeView.vue'),
              meta: {
                title: '自测台（仅开发）',
                breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '自测台（仅开发）' }],
              },
            } satisfies RouteRecordRaw,
          ]
        : []),
      {
        path: '403',
        name: 'forbidden',
        component: () => import('@/views/ForbiddenView.vue'),
        meta: {
          title: '无访问权限',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '无访问权限' }],
        },
      },
      {
        path: '404',
        name: 'not-found',
        component: () => import('@/views/NotFoundView.vue'),
        meta: {
          title: '页面不存在',
          breadcrumb: [{ label: '仪表盘', to: '/dashboard' }, { label: '页面不存在' }],
        },
      },
    ],
  },
  // 未匹配路径：进外壳内的 404（而不是留在空白页）
  { path: '/:pathMatch(.*)*', redirect: '/404' },
]
