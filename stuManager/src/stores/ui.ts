/**
 * 应用外壳的界面状态（不涉及任何凭据）。
 *
 * 分组和抽屉状态仅保留在内存，外观偏好保存在浏览器中。
 */
import { onScopeDispose, ref } from 'vue'
import { defineStore } from 'pinia'

import { readFlag, readString, writeFlag, writeString, STORAGE_KEYS } from '@/utils/localStore'

export type ThemePreference = 'light' | 'dark' | 'system'
export type Density = 'compact' | 'standard' | 'comfy'

/** 默认展开的导航分组：社团学生会管理是日常高频入口，收起会让用户以为入口消失。 */
const DEFAULT_EXPANDED_GROUPS = new Set(['org'])

export const useUiStore = defineStore('ui', () => {
  const savedTheme = readString(STORAGE_KEYS.theme)
  const themePreference = ref<ThemePreference>(savedTheme === 'dark' || savedTheme === 'system' ? savedTheme : 'light')
  const theme = ref<'light' | 'dark'>('light')
  const systemTheme = window.matchMedia?.('(prefers-color-scheme: dark)')

  function applyTheme(): void {
    theme.value = themePreference.value === 'system'
      ? (systemTheme?.matches ? 'dark' : 'light')
      : themePreference.value
    document.documentElement.dataset.theme = theme.value
  }

  function setTheme(value: ThemePreference): void {
    themePreference.value = value
    writeString(STORAGE_KEYS.theme, value)
    applyTheme()
  }

  systemTheme?.addEventListener('change', applyTheme)
  onScopeDispose(() => systemTheme?.removeEventListener('change', applyTheme))
  applyTheme()

  const savedDensity = readString(STORAGE_KEYS.density)
  const density = ref<Density>(savedDensity === 'compact' || savedDensity === 'comfy' ? savedDensity : 'standard')
  document.documentElement.dataset.density = density.value

  function setDensity(value: Density): void {
    density.value = value
    document.documentElement.dataset.density = value
    writeString(STORAGE_KEYS.density, value)
  }

  /** 宽屏下用户主动收起的侧栏（窄屏走抽屉，不使用此值） */
  const sidebarCollapsedByUser = ref(readFlag(STORAGE_KEYS.sidebarCollapsed))
  /** 窄屏抽屉开关 */
  const drawerOpen = ref(false)
  /** 分组展开态，键为分组 key（如 'system'）；默认折叠（社团学生会管理除外，见 DEFAULT_EXPANDED_GROUPS） */
  const expandedGroups = ref<Record<string, boolean>>({})

  function toggleSidebar(): void {
    sidebarCollapsedByUser.value = !sidebarCollapsedByUser.value
    writeFlag(STORAGE_KEYS.sidebarCollapsed, sidebarCollapsedByUser.value)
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
    drawerOpen.value = false
    expandedGroups.value = {}
  }

  return {
    theme,
    themePreference,
    setTheme,
    density,
    setDensity,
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
