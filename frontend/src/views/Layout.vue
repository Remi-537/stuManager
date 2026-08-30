<template>
  <el-container class="layout">
    <el-aside width="210px" class="aside">
      <div class="logo">学工管理系统</div>
      <el-menu :default-active="$route.path" router class="menu">
        <el-menu-item v-if="store.hasPerm('system:user:list')" index="/user">👤 用户管理</el-menu-item>
        <el-menu-item v-if="store.hasPerm('system:role:list')" index="/role">🛡️ 角色管理</el-menu-item>
        <el-menu-item v-if="store.hasPerm('system:role:assign')" index="/menu">📚 菜单权限</el-menu-item>
        <el-menu-item v-if="store.hasPerm('system:college:list')" index="/college">🏛️ 学院管理</el-menu-item>
        <el-menu-item v-if="store.hasPerm('system:major:list')" index="/major">🎓 专业管理</el-menu-item>
        <el-menu-item v-if="store.hasPerm('system:class:list')" index="/class">🏫 班级管理</el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <span class="page-title">{{ $route.name }}</span>
        <div class="user-box">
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
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { logout } from '../api/auth'
import { useUserStore } from '../stores/user'

const router = useRouter()
const store = useUserStore()

async function handleLogout() {
  await logout()          // 对接 POST /api/auth/logout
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
.nickname { font-weight: 500; }
.main { background: #f5f7fa; }
</style>
