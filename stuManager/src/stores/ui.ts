/**
 * 应用外壳的界面状态（不涉及任何凭据）。
 *
 * 导航临时状态仅保留在内存；主题作为不含凭据的浏览器偏好持久保存。
 */
import { ref } from 'vue'
import { readString, writeString, STORAGE_KEYS } from '@/utils/localStore'
import { defineStore } from 'pinia'

/** 默认展开的导航分组：社团学生会管理是日常高频入口，收起会让用户以为入口消失。 */
const DEFAULT_EXPANDED_GROUPS = new Set(['org'])

export const useUiStore = defineStore('ui', () => {
  /** 默认深色；仅接受受支持的主题值，不把浏览器偏好当成登录状态。 */
  const theme = ref<'light' | 'dark'>(readString(STORAGE_KEYS.theme) === 'light' ? 'light' : 'dark')

  function setTheme(value: 'light' | 'dark'): void {
    theme.value = value
    document.documentElement.dataset.theme = value
    writeString(STORAGE_KEYS.theme, value)
  }

  function toggleTheme(): void {
    setTheme(theme.value === 'dark' ? 'light' : 'dark')
  }

  setTheme(theme.value)

  /** 宽屏下用户主动收起的侧栏（窄屏走抽屉，不使用此值） */
  const sidebarCollapsedByUser = ref(false)
  /** 窄屏抽屉开关 */
  const drawerOpen = ref(false)
  /** 分组展开态，键为分组 key（如 'system'）；默认折叠（社团学生会管理除外，见 DEFAULT_EXPANDED_GROUPS） */
  const expandedGroups = ref<Record<string, boolean>>({})

  function toggleSidebar(): void {
    sidebarCollapsedByUser.value = !sidebarCollapsedByUser.value
  }

  function openDrawer(): void {
    drawerOpen.value = true
  }

  function closeDrawer(): void {
    drawerOpen.value = false
  }

  function isGroupExpanded(key: string): boolean {
    return expandedGroups.value[key] ?? DEFAULT_EXPANDED_GROUPS.has(key)
  }

  function toggleGroup(key: string): void {
    expandedGroups.value[key] = !isGroupExpanded(key)
  }

  /** 退出登录 / 被顶下线时复位，避免把上一个账号的布局状态带给下一个账号。 */
  function reset(): void {
    sidebarCollapsedByUser.value = false
    drawerOpen.value = false
    expandedGroups.value = {}
  }

  return {
    theme,
    setTheme,
    toggleTheme,
    sidebarCollapsedByUser,
    drawerOpen,
    expandedGroups,
    toggleSidebar,
    openDrawer,
    closeDrawer,
    isGroupExpanded,
    toggleGroup,
    reset,
  }
})
