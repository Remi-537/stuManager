<template>
  <el-container class="layout">
    <el-aside width="210px" class="aside">
      <div class="logo">学工管理系统</div>
      <el-menu :default-active="$route.path" router class="menu">
        <el-menu-item index="/dashboard">🏠 仪表盘</el-menu-item>
        <el-menu-item v-if="store.hasPerm('system:student:list')" index="/student">🎒 {{ isStudent ? '我的信息' : '学生管理' }}</el-menu-item>
        <!-- isStudent 已包含 student_admin（学生管理员 = 学生，第 29 课口径）；不要写 roles.includes('student')，那会漏掉学生管理员 -->
        <el-menu-item v-if="store.hasPerm('leave:apply') && isStudent" index="/leave">📝 我的请假</el-menu-item>
        <el-menu-item v-if="store.hasPerm('leave:approve') && !isStudent" index="/approve">✅ 请假审批</el-menu-item>
        <el-menu-item v-if="store.hasPerm('disc:case:list')" index="/disc">⚠️ {{ isStudent ? '我的违纪' : '违纪管理' }}</el-menu-item>
        <el-menu-item v-if="store.hasPerm('aid:fund:list')" index="/aid">💰 资助管理</el-menu-item>
        <!-- 第 49 课：党团拆分——教师🚩党员管理/🟢团员管理，学生🚩我的入党/🟢我的团员 -->
        <el-menu-item v-if="store.hasPerm('party:profile:list') && !isStudent" index="/party">🚩 党员管理</el-menu-item>
        <el-menu-item v-if="store.hasPerm('party:league:list') && !isStudent" index="/league">🟢 团员管理</el-menu-item>
        <el-menu-item v-if="store.hasPerm('party:my:develop') && isStudent" index="/my-party">🚩 我的入党</el-menu-item>
        <el-menu-item v-if="store.hasPerm('party:my:league') && isStudent" index="/my-league">🟢 我的团员</el-menu-item>
        <el-menu-item v-if="store.hasPerm('assess:scheme:list')" :index="isStudent ? '/my-assess' : '/assess'">📊 {{ isStudent ? '我的综测' : '综合素质测评' }}</el-menu-item>
        <el-menu-item v-if="store.hasPerm('award:item:list')" index="/award">🏆 评奖评优</el-menu-item>
        <el-menu-item v-if="store.hasPerm('crisis:incident:list')" index="/crisis">🚨 危机处理</el-menu-item>
        <!-- 活动：能管理的（学生管理员/管理员）与管理岗走管理页；学生走"我的活动"（浏览+报名+我的报名） -->
        <el-menu-item v-if="store.hasPerm('activity:list') && (store.hasPerm('activity:manage') || !isStudent)" index="/activity">🎪 活动管理</el-menu-item>
        <el-menu-item v-if="isStudent && store.hasPerm('activity:signup')" index="/my-activity">🎫 我的活动</el-menu-item>
        <!-- 组织：管理端看"社团与学生会"（树+成员+审批），学生端在"我的组织"看身份与申请 -->
        <!-- 组织（第 44 课④）：有管理身份（本院组织管理/审批/成员管理）→"社团学生会管理"；
             纯学生/辅导员 → "社团学生会"（浏览各组织介绍 + 申请加入）；"我的组织"独立入口不变 -->
        <el-menu-item v-if="store.hasPerm('org:list')" index="/org">🎭 {{ isOrgManager ? '社团学生会管理' : '社团学生会' }}</el-menu-item>
        <el-menu-item v-if="store.hasPerm('org:my')" index="/my-org">👥 我的组织</el-menu-item>
        <el-menu-item v-if="store.hasPerm('keyed:case:list') && !isStudent" index="/keyed">📌 重点建档</el-menu-item>
        <el-menu-item v-if="store.hasPerm('enlist:apply') && isStudent" index="/enlist">🎖️ 我的应征</el-menu-item>
        <el-menu-item v-if="store.hasPerm('enlist:record:list') && !isStudent" index="/enlist-admin">🎖️ 征兵管理</el-menu-item>
        <el-menu-item v-if="store.hasPerm('media:article:list')" index="/media">📣 媒体宣传</el-menu-item>
        <el-menu-item v-if="store.hasPerm('employment:fill') && isStudent" index="/employment">💼 就业升学填报</el-menu-item>
        <el-menu-item v-if="store.hasPerm('employment:list') && !isStudent" index="/employment-admin">💼 就业升学管理</el-menu-item>
        <el-menu-item v-if="store.hasPerm('notice:list')" index="/notice">📢 公告通知</el-menu-item>
        <el-menu-item index="/message">🔔 我的消息</el-menu-item>
        <!--
          系统管理折叠组（第 42 课）：钉在所有入口最下方，点击展开。
          子项与 sys_menu 里 id=1「系统管理」的 C 类子菜单对齐（用户/角色/菜单权限/学院/专业/班级）。
          字典/参数/日志的独立管理页已下线（内容用不到），后端接口与权限点原样保留。
        -->
        <el-sub-menu v-if="showSysGroup" index="sys-manage">
          <template #title>🔧 系统管理</template>
          <el-menu-item v-if="store.hasPerm('system:user:list')" index="/user">👤 用户管理</el-menu-item>
          <el-menu-item v-if="store.hasPerm('system:role:list')" index="/role">🛡️ 角色管理</el-menu-item>
          <el-menu-item v-if="store.hasPerm('system:role:assign')" index="/menu">📚 菜单权限</el-menu-item>
          <el-menu-item v-if="store.hasPerm('system:college:list')" index="/college">🏛️ 学院管理</el-menu-item>
          <el-menu-item v-if="store.hasPerm('system:major:list')" index="/major">🎓 专业管理</el-menu-item>
          <el-menu-item v-if="store.hasPerm('system:class:list')" index="/class">🏫 班级管理</el-menu-item>
        </el-sub-menu>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <span class="page-title">{{ $route.name }}</span>
        <div class="user-box">
          <el-badge :value="unread" :hidden="unread === 0" :max="99" class="msg-badge">
            <el-button link @click="goMessages" title="我的消息">🔔</el-button>
          </el-badge>
          <span class="nickname">{{ store.userInfo?.realName || store.userInfo?.username }}</span>
          <el-tag v-for="r in store.roles" :key="r" size="small" type="info">{{ r }}</el-tag>
          <el-button link type="danger" @click="handleLogout">退出登录</el-button>
        </div>
      </el-header>
      <el-main class="main"><router-view /></el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { logout } from '../api/auth'
import { getUnreadCount } from '../api/message'
import { useUserStore } from '../stores/user'

const router = useRouter()
const store = useUserStore()

// 学生视角（含学生管理员，第 29 课口径：学生管理员 = 学生）：菜单文案切换为"我的信息/我的违纪/我的入党/我的团员/我的综测"
const isStudent = computed(() => store.roles.includes('student') || store.roles.includes('student_admin'))

// 系统管理折叠组的显隐：只要持有任意一个子项权限就显示（一个都没有时不留空壳）
const showSysGroup = computed(() =>
  ['system:user:list', 'system:role:list', 'system:role:assign',
    'system:college:list', 'system:major:list', 'system:class:list'].some((p) => store.hasPerm(p)))

// 组织管理身份（第 44 课④）：管组织/管成员/能审批 任一 → 管理文案
const isOrgManager = computed(() =>
  store.hasPerm('org:manage') || store.hasPerm('org:approve') || store.hasPerm('org:member:manage'))

// ===== 未读消息角标：进入布局拉一次 + 每 30 秒轮询（轻量方案，足够教学场景） =====
const unread = ref(0)
let timer = null

async function loadUnread() {
  try {
    unread.value = await getUnreadCount()
  } catch (e) {
    unread.value = 0
  }
}

function goMessages() {
  router.push('/message')
}

onMounted(() => {
  loadUnread()
  timer = setInterval(loadUnread, 30000)
})

onUnmounted(() => {
  if (timer) clearInterval(timer)
})

async function handleLogout() {
  await logout()          // 对接 POST /auth/logout
  store.clear()
  ElMessage.success('已退出登录')
  router.push('/login')
}
</script>

<style scoped>
.layout { height: 100%; }
.aside { background: #1f2d3d; }
.logo { color: #fff; font-size: 18px; font-weight: bold; line-height: 60px; text-align: center; }
.menu { border-right: none; background: #1f2d3d; }
.menu .el-menu-item { color: #cfd8e3; }
.menu .el-menu-item.is-active { color: #409eff; background: #16202d; }
.header {
  display: flex; align-items: center; justify-content: space-between;
  background: #fff; border-bottom: 1px solid #e4e7ed;
}
.page-title { font-size: 16px; font-weight: 600; }
.user-box { display: flex; align-items: center; gap: 8px; }
.msg-badge { margin-right: 4px; }
.nickname { font-weight: 500; }
.main { background: #f5f7fa; }
</style>
