<script setup lang="ts">
/**
 * 顶栏：页面标题 + 面包屑 + 未读消息入口 + 用户菜单。
 *
 * 导航可解释性（设计基线 §5）：
 *   - 标题与面包屑给出"我在哪"；
 *   - 未读入口直接跳消息中心，并带可读名称（不是只放一个红点）；
 *   - 侧栏收起/抽屉的开合按钮在窄屏与宽屏间**互换形式但保持同一位置**，
 *     避免用户在不同宽度下重新寻找。
 */
import { computed } from 'vue'
import { RouterLink, useRoute } from 'vue-router'

import AppBadge from '@/components/AppBadge.vue'
import AppButton from '@/components/AppButton.vue'
import AppBreadcrumb from '@/components/AppBreadcrumb.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppTopProgress from '@/components/AppTopProgress.vue'
import UserMenu from './UserMenu.vue'
import { useBreakpoint } from '@/composables/useBreakpoint'
import { useUnread } from '@/composables/useUnread'
import { useTodoCount } from '@/composables/useTodoCount'
import { useUserStore } from '@/stores/user'
import { canOpenStudentLeave, canOpenLeaveApproval } from '@/router/visibility'
import AppThemeToggle from '@/components/AppThemeToggle.vue'

defineProps<{
  /** 宽屏侧栏是否已收起（决定按钮图标方向与 aria-label） */
  sidebarCollapsed: boolean
  /** 是否显示为抽屉模式的汉堡按钮（<1024px） */
  drawerMode: boolean
}>()

const emit = defineEmits<{ toggleSidebar: []; openDrawer: [] }>()

const route = useRoute()
const { isNarrow } = useBreakpoint()
const unread = useUnread()
const todo = useTodoCount()
const userStore = useUserStore()

// 审批层级可配 ⇒ "待办"不再等于某个固定级别，统一进审批页的「待办」页签
// （该页签 = 当前级别配置了我的角色的申请；后端按角色算，前端不猜级别）
const canViewLeaveApply = computed(() => canOpenStudentLeave(userStore))
const canViewLeaveApprove = computed(() => canOpenLeaveApproval(userStore))
const canViewLeaveTodo = computed(() => canViewLeaveApply.value || canViewLeaveApprove.value)
const canViewOrgTodo = computed(() => userStore.hasPerm('org:approve') || userStore.hasPerm('org:member:manage'))
const leaveTodoRoute = computed(() => canViewLeaveApprove.value ? '/approve?todo=pending' : '/leave')

const title = computed(() => route.meta.title ?? '')
const breadcrumb = computed(() => route.meta.breadcrumb ?? [])
/** 窄屏（<768px）只留标题：面包屑折行会挤占有限高度 */
const showBreadcrumb = computed(() => isNarrow.value && breadcrumb.value.length > 1)
</script>

<template>
  <header class="topbar">
    <!-- 开合按钮：宽屏=收起侧栏，窄屏=打开抽屉 -->
    <AppButton
      v-if="drawerMode"
      variant="ghost"
      icon-only
      icon="hamburger"
      aria-label="打开导航菜单"
      @click="emit('openDrawer')"
    />
    <AppButton
      v-else
      variant="ghost"
      icon-only
      icon="sidebarToggle"
      :aria-label="sidebarCollapsed ? '展开侧边栏' : '收起侧边栏'"
      :aria-expanded="sidebarCollapsed ? 'false' : 'true'"
      @click="emit('toggleSidebar')"
    />

    <div class="topbar__titles">
      <p class="topbar__title">{{ title }}</p>
      <AppBreadcrumb v-if="showBreadcrumb" :items="breadcrumb" />
    </div>

    <div class="topbar__actions">
      <AppThemeToggle />
      <RouterLink class="topbar__bell" to="/message" aria-label="我的消息">
        <AppIcon name="bell" :size="20" />
        <AppBadge class="topbar__badge" :count="unread.count.value" />
      </RouterLink>

      <details v-if="canViewLeaveTodo || canViewOrgTodo" class="topbar__todo">
        <summary class="topbar__todo-trigger">
          <AppIcon name="check" :size="18" />
          <span class="topbar__todo-label">我的待办</span>
          <AppBadge :count="todo.counts.value.total" label-template="待办事项 {n} 条" tone="brand" />
        </summary>
        <div class="topbar__todo-panel">
          <p class="topbar__todo-title">我的待办</p>
          <RouterLink
            v-if="canViewLeaveTodo"
            class="topbar__todo-row"
            :to="leaveTodoRoute"
          >
            <span>请假待办</span>
            <strong>{{ todo.counts.value.leaveTodo }}</strong>
          </RouterLink>
          <RouterLink
            v-if="canViewOrgTodo"
            class="topbar__todo-row"
            to="/org?status=0"
          >
            <span>组织待办</span>
            <strong>{{ todo.counts.value.orgTodo }}</strong>
          </RouterLink>
          <p
            v-if="!canViewLeaveTodo && !canViewOrgTodo"
            class="topbar__todo-empty"
          >
            当前没有待办事项
          </p>
        </div>
      </details>

      <UserMenu />
    </div>

    <AppTopProgress />
  </header>
</template>

<style scoped>
.topbar {
  position: relative;
  display: flex;
  align-items: center;
  gap: var(--space-3);
  /* min-height 而非固定高度：200% 文本缩放下自动增高而不截断。
     刻意不加竖向 padding —— 高度由 40px 控件撑起，
     否则会变成 40+8+8+1=57px，与侧栏品牌区的 56px 差 1px，两条分隔线对不齐。 */
  min-height: var(--topbar-height);
  padding: 0 var(--space-4);
  background: var(--color-bg-surface);
  border-bottom: 1px solid var(--color-border-subtle);
  box-shadow: var(--elevation-1);
  flex: none;
}

.topbar__titles {
  flex: 1 1 auto;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.topbar__title {
  margin: 0;
  font-size: var(--font-size-l);
  font-weight: var(--font-weight-semibold);
  line-height: var(--line-height-tight);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.topbar__actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex: none;
}

.topbar__bell {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  /* 触摸目标 ≥40px */
  width: 40px;
  height: 40px;
  color: var(--color-text-secondary);
  border-radius: var(--radius-s);
  transition:
    background-color var(--duration-instant) var(--curve-standard),
    color var(--duration-instant) var(--curve-standard);
}

@media (hover: hover) {
  .topbar__bell:hover {
    background: var(--color-bg-hover);
    color: var(--color-text-primary);
  }
}

.topbar__bell:active {
  background: var(--color-bg-pressed);
}

.topbar__badge {
  position: absolute;
  top: 2px;
  right: 2px;
}

.topbar__todo {
  position: relative;
}

.topbar__todo-trigger {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  min-height: 40px;
  padding: 0 var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  border-radius: var(--radius-s);
  cursor: pointer;
  list-style: none;
  transition: background-color var(--duration-instant) var(--curve-standard);
}

.topbar__todo-trigger::-webkit-details-marker {
  display: none;
}

@media (hover: hover) {
  .topbar__todo-trigger:hover {
    color: var(--color-text-primary);
    background: var(--color-bg-hover);
  }
}

.topbar__todo[open] .topbar__todo-trigger {
  color: var(--color-brand);
  background: var(--color-bg-selected);
}

.topbar__todo-panel {
  position: absolute;
  z-index: var(--z-dropdown);
  top: calc(100% + var(--space-2));
  right: 0;
  width: min(18rem, calc(100vw - var(--space-6)));
  padding: var(--space-2);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
  box-shadow: var(--elevation-3);
}

.topbar__todo-title {
  margin: 0;
  padding: var(--space-2) var(--space-3);
  font-weight: var(--font-weight-semibold);
}

.topbar__todo-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  min-height: 40px;
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-primary);
  border-radius: var(--radius-s);
}

.topbar__todo-row strong {
  color: var(--color-brand);
  font-variant-numeric: tabular-nums;
}

@media (hover: hover) {
  .topbar__todo-row:hover {
    background: var(--color-bg-hover);
  }
}

.topbar__todo-empty {
  margin: 0;
  padding: var(--space-3);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

@media (max-width: 767px) {
  .topbar {
    flex-wrap: wrap;
    padding-inline: var(--space-3);
    column-gap: var(--space-2);
  }

  /* 独立标题行避免操作项在窄屏把页面名称压缩为零宽。 */
  .topbar__titles {
    order: 3;
    flex: 1 0 100%;
    padding-bottom: var(--space-2);
  }

  .topbar__actions { margin-left: auto; }
}

@media (max-width: 480px) {
  .topbar__todo-label { display: none; }
  .topbar__todo-trigger { padding-inline: var(--space-2); }
  .topbar__actions { gap: var(--space-1); }
}
</style>
