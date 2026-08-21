import { defineStore } from 'pinia'

// 当前登录用户信息（本地持久化，刷新不丢）
export const useUserStore = defineStore('user', {
  state: () => {
    const saved = JSON.parse(localStorage.getItem('userInfo') || 'null')
    // 自愈：旧版本缓存没有 perms 字段。没有 perms 的"登录态"会让守卫误判，
    // 直接视为未登录，让用户重新登录（新登录响应一定带 perms）
    return { userInfo: saved && Array.isArray(saved.perms) ? saved : null }
  },
  getters: {
    isLogin: (s) => !!s.userInfo,
    roles: (s) => s.userInfo?.roles || [],
    perms: (s) => s.userInfo?.perms || [],
  },
  actions: {
    // 是否有某个权限标识（前端显隐用；真正拦截看后端 @SaCheckPermission）
    hasPerm(code) {
      return (this.userInfo?.perms || []).includes(code)
    },
    setUser(info) {
      this.userInfo = info
      localStorage.setItem('userInfo', JSON.stringify(info))
    },
    clear() {
      this.userInfo = null
      localStorage.removeItem('userInfo')
    },
  },
})
