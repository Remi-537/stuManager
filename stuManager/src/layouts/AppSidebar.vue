<script setup lang="ts">
/**
 * 侧边栏（≥1024px 常驻）。
 *
 * - 导航项由 `router/nav.ts` 静态表 + perms/roles 过滤生成（**不调** /system/menu/tree）；
 * - 收起态（64px）只留图标：用 `title` 提供悬停提示，用视觉隐藏文本提供读屏名称；
 * - 当前项：精确页面标记 `aria-current="page"`，合并入口中的子页面标记 `location`；
 *   同时用高亮条与字重识别位置，颜色不是唯一信号；
 * - 导航区独立滚动（`overflow-y: auto`），不带动内容区滚动。
 */
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'

import AppIcon from '@/components/AppIcon.vue'
import { gsap, slideThumb } from '@/composables/motion'
import { resolveNavSections, type NavContext, type NavItem } from '@/router/nav'
import { useUiStore } from '@/stores/ui'
import { useUserStore } from '@/stores/user'

const props = defineProps<{ collapsed: boolean }>()

const emit = defineEmits<{ navigate: [] }>()

const route = useRoute()
const userStore = useUserStore()
const uiStore = useUiStore()
const nav = ref<HTMLElement | null>(null)
const thumb = ref<HTMLElement | null>(null)
let observer: ResizeObserver | undefined

const ctx = computed<NavContext>(() => ({
  isStudent: userStore.isStudent,
  isOrgManager: userStore.isOrgManager,
  hasPerm: (perm: string) => userStore.hasPerm(perm),
}))

const sections = computed(() => resolveNavSections(ctx.value))

function target(item: NavItem): string {
  return item.to(ctx.value)
}

function label(item: NavItem): string {
  return item.label(ctx.value)
}

/** 当前项判定：完全相等，或处于其子路径下（为后续详情页嵌套预留）。 */
function isActive(item: NavItem): boolean {
  if (item.key === 'people-hub') return ['/student', '/teacher', '/apartment'].includes(route.path)
  if (item.key === 'sys-education') return ['/college', '/major', '/class', '/org-import', '/education-map'].includes(route.path)
  if (item.key === 'information-hub') return ['/notice', '/message'].includes(route.path)
  const path = target(item)
  return route.path === path || route.path.startsWith(`${path}/`)
}

function syncThumb(instant = false): void {
  const active = nav.value?.querySelector<HTMLElement>('a.nav-link--active')
  const visible = active?.offsetHeight ? active : nav.value?.querySelector<HTMLElement>('.sidebar__group-toggle.nav-link--active')
  if (thumb.value) thumb.value.hidden = !visible
  slideThumb(thumb.value, visible ?? null, 'y', instant)
}

onMounted(() => {
  if (!nav.value) return
  observer = new ResizeObserver(() => syncThumb(true))
  observer.observe(nav.value)
  syncThumb(true)
})
watch(() => route.path, () => nextTick(() => syncThumb()))
watch(() => [props.collapsed, sections.value, Object.values(uiStore.expandedGroups)], () => nextTick(() => syncThumb(true)))
onBeforeUnmount(() => {
  observer?.disconnect()
  if (thumb.value) gsap.killTweensOf(thumb.value)
})
</script>

<template>
  <aside class="sidebar" :class="{ 'sidebar--collapsed': collapsed }">
    <div class="sidebar__brand">
      <span class="sidebar__brand-mark" aria-hidden="true">
        <AppIcon name="student" :size="22" />
      </span>
      <span v-if="!collapsed" class="sidebar__brand-text">学工管理系统</span>
    </div>

    <nav ref="nav" class="sidebar__nav" aria-label="主导航">
      <span ref="thumb" class="sidebar__thumb m-pill" aria-hidden="true" hidden />
      <div v-for="section in sections" :key="section.key" class="sidebar__section">
        <!-- 分组：可折叠。收起态下不渲染分组标题，避免只剩一个无意义的小点 -->
        <template v-if="section.title">
          <button
            v-if="!collapsed"
            class="sidebar__group-toggle nav-link"
            :class="{ 'nav-link--active': section.items.some(isActive) }"
            type="button"
            :aria-expanded="uiStore.isGroupExpanded(section.key) ? 'true' : 'false'"
            :aria-controls="`nav-group-${section.key}`"
            @click="uiStore.toggleGroup(section.key)"
          >
            <span class="nav-link__icon" aria-hidden="true">
              <AppIcon :name="section.icon ?? 'menu'" :size="20" />
            </span>
            <span class="sidebar__group-label">{{ section.title }}</span>
            <AppIcon
              class="sidebar__group-chevron"
              :name="uiStore.isGroupExpanded(section.key) ? 'chevronDown' : 'chevronRight'"
              :size="16"
            />
          </button>
          <ul
            v-show="collapsed || uiStore.isGroupExpanded(section.key)"
            :id="`nav-group-${section.key}`"
            class="sidebar__list"
          >
            <li v-for="item in section.items" :key="item.key">
              <RouterLink
                class="nav-link"
                :class="{ 'nav-link--active': isActive(item) }"
                :to="target(item)"
                :aria-current="isActive(item) ? (route.path === target(item) ? 'page' : 'location') : undefined"
                :title="collapsed ? label(item) : undefined"
                @click="emit('navigate')"
              >
                <span class="nav-link__icon" aria-hidden="true">
                  <AppIcon :name="item.icon" :size="20" />
                </span>
                <span :class="collapsed ? 'visually-hidden' : 'nav-link__label'">
                  {{ label(item) }}
                </span>
              </RouterLink>
            </li>
          </ul>
        </template>

        <ul v-else class="sidebar__list">
          <li v-for="item in section.items" :key="item.key">
            <RouterLink
              class="nav-link"
              :class="{ 'nav-link--active': isActive(item) }"
              :to="target(item)"
                :aria-current="isActive(item) ? (route.path === target(item) ? 'page' : 'location') : undefined"
              :title="collapsed ? label(item) : undefined"
              @click="emit('navigate')"
            >
              <span class="nav-link__icon" aria-hidden="true">
                <AppIcon :name="item.icon" :size="20" />
              </span>
              <span :class="collapsed ? 'visually-hidden' : 'nav-link__label'">
                {{ label(item) }}
              </span>
            </RouterLink>
          </li>
        </ul>
      </div>
    </nav>
  </aside>
</template>

<style scoped>
.sidebar {
  display: flex;
  flex-direction: column;
  width: var(--sidebar-width-expanded);
  height: 100%;
  min-height: 0;
  flex: none;
  overflow: hidden;
  background: var(--rail-bg);
  border-right: 1px solid var(--color-border-subtle);
  transition: width var(--duration-move) var(--curve-standard);
}

.sidebar--collapsed {
  width: var(--sidebar-width-collapsed);
}

.sidebar__brand {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  /* 与顶栏等高且同样只靠 min-height + 1px 下边框定位，
     两条分隔线才能连成一条直线（不要在这里加竖向 padding）。 */
  min-height: var(--topbar-height);
  flex: none;
  padding: 0 var(--space-3);
  border-bottom: 1px solid var(--color-border-subtle);
  color: var(--color-brand);
  font-weight: var(--font-weight-semibold);
}

.sidebar--collapsed .sidebar__brand {
  justify-content: center;
  padding: 0;
}

.sidebar__brand-text {
  font-size: var(--font-size-l);
  white-space: nowrap;
  overflow: hidden;
}

.sidebar__nav {
  position: relative;
  flex: 1 1 auto;
  min-height: 0;
  /* 独立滚动：侧栏滚动不带动内容区 */
  overflow-x: hidden;
  overflow-y: auto;
  overscroll-behavior: contain;
  /* 展开分组时滚动条始终占用侧栏内部槽位，避免菜单宽度来回跳动。 */
  scrollbar-gutter: stable;
  scrollbar-width: thin;
  scrollbar-color: var(--color-border-control) transparent;
  padding: var(--space-3) var(--space-2) var(--space-6);
}

.sidebar__thumb {
  position: absolute;
  inset: 0 var(--space-2) auto;
  border-radius: var(--r-sm);
  pointer-events: none;
}

.sidebar__nav::-webkit-scrollbar {
  width: 6px;
}

.sidebar__nav::-webkit-scrollbar-track {
  background: transparent;
}

.sidebar__nav::-webkit-scrollbar-thumb {
  background: var(--color-border-control);
  border-radius: var(--radius-pill);
}

.sidebar__nav::-webkit-scrollbar-thumb:hover {
  background: var(--color-text-tertiary);
}

.sidebar__section + .sidebar__section {
  margin-top: var(--space-4);
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-border-subtle);
}

.sidebar__group-toggle {
  width: 100%;
  margin-bottom: var(--space-1);
  text-align: left;
}

.sidebar__group-label {
  flex: 1 1 auto;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sidebar__group-chevron {
  flex: none;
  color: var(--color-text-tertiary);
}

.sidebar__list {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 0;
  padding: 0;
  list-style: none;
}

/* ---- 导航项 ---- */
.nav-link {
  position: relative;
  display: flex;
  align-items: center;
  gap: var(--space-3);
  /* ≥40px 触摸目标 */
  min-height: 2.375rem;
  padding: var(--space-2) var(--space-3);
  font-size: var(--font-size-m);
  color: var(--color-text-secondary);
  border-radius: var(--radius-m);
  transition:
    background-color var(--duration-instant) var(--curve-standard),
    color var(--duration-instant) var(--curve-standard);
}

@media (hover: hover) {
  .nav-link:hover {
    background: var(--color-bg-hover);
    color: var(--color-text-primary);
  }
}

.nav-link:active {
  background: var(--color-bg-pressed);
}

.nav-link__icon {
  display: flex;
  flex: none;
}

.nav-link__label {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 选中底块由侧栏滑块统一定位。 */
.nav-link--active {
  color: var(--color-brand);
  font-weight: var(--font-weight-semibold);
}

.sidebar--collapsed .nav-link {
  justify-content: center;
  padding: var(--space-2);
}
</style>
