/**
 * 应用外壳的界面状态（不涉及任何凭据）。
 *
 * 刻意保持**内存态**：不落 localStorage。
 * （凭据本就不可存；界面临时状态也一并保持内存，避免"换账号后看到上一个账号的布局残留"。）
 */
import { ref } from 'vue'
import { defineStore } from 'pinia'

/** 默认展开的导航分组：社团学生会管理是日常高频入口，收起会让用户以为入口消失。 */
const DEFAULT_EXPANDED_GROUPS = new Set(['org'])

export const useUiStore = defineStore('ui', () => {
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
