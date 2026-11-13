<script setup lang="ts">
/**
 * 应用外壳：侧边栏 + 顶栏 + 内容区（+ 窄屏底部导航）。
 *
 * 断点行为（设计基线 §6）：
 *   ≥1280px  侧栏常驻展开（可手动收起为图标栏）
 *   1024–1279px 侧栏自动收起为图标栏
 *   <1024px  侧栏变抽屉（原生 dialog：焦点陷阱 + Esc + 遮罩）
 *   <768px   额外显示底部导航
 */
import { computed, onMounted, onBeforeUnmount, watch } from 'vue'
import { RouterView, useRoute } from 'vue-router'

import AppBottomNav from './AppBottomNav.vue'
import AppDrawer from './AppDrawer.vue'
import AppSidebar from './AppSidebar.vue'
import AppTopbar from './AppTopbar.vue'
import AiAssistant from './AiAssistant.vue'
import { useBreakpoint } from '@/composables/useBreakpoint'
import { useUnread } from '@/composables/useUnread'
import { useTodoCount } from '@/composables/useTodoCount'
import { useUiStore } from '@/stores/ui'

const route = useRoute()
const uiStore = useUiStore()
const unread = useUnread()
const todo = useTodoCount()
const { isDesktop, isTablet, isMobile } = useBreakpoint()

/** ≥1024px 用常驻侧栏，否则用抽屉 */
const useStaticSidebar = isTablet

/** 平板区间自动收起；宽屏尊重用户手动选择 */
const sidebarCollapsed = computed(
  () => uiStore.sidebarCollapsedByUser || (isTablet.value && !isDesktop.value),
)

function onToggleSidebar(): void {
  uiStore.toggleSidebar()
}

// 路由变化后关闭抽屉：否则点完导航仍被遮罩挡住
watch(
  () => route.fullPath,
  () => {
    if (uiStore.drawerOpen) uiStore.closeDrawer()
  },
)

// 视口变宽到常驻侧栏区间时，抽屉必须收起（避免 dialog 浮在常驻侧栏之上）
watch(
  () => isTablet.value,
  (tablet) => {
    if (tablet && uiStore.drawerOpen) uiStore.closeDrawer()
  },
)

onMounted(() => {
  void unread.refresh()
  unread.bindVisibilityRefresh()
  void todo.refresh()
  todo.bindVisibilityRefresh()
})

// 外壳卸载（登出）时不留监听器
onBeforeUnmount(() => {
  unread.reset()
  todo.reset()
})
</script>

<template>
  <div class="layout" :class="{ 'layout--collapsed': sidebarCollapsed }">
    <a class="skip-link" href="#main-content">跳到主内容</a>

    <AppSidebar
      v-if="useStaticSidebar"
      :collapsed="sidebarCollapsed"
    />
    <AppDrawer v-else :open="uiStore.drawerOpen" @close="uiStore.closeDrawer()" />

    <div class="layout__main">
      <AppTopbar
        :sidebar-collapsed="sidebarCollapsed"
        :drawer-mode="!useStaticSidebar"
        @toggle-sidebar="onToggleSidebar"
        @open-drawer="uiStore.openDrawer()"
      />

      <main id="main-content" class="layout__content" tabindex="-1">
        <RouterView v-slot="{ Component }">
          <Transition name="page" mode="out-in" appear>
            <component :is="Component" />
          </Transition>
        </RouterView>
      </main>

      <AppBottomNav v-if="isMobile" />
    </div>

    <!-- 右下角智能助手：固定在视口右上角层级，不随内容滚动 -->
    <AiAssistant />
  </div>
</template>

<style scoped>
.layout {
  display: flex;
  align-items: stretch;
  /* 外壳固定在视口内，页面内容与侧栏分别管理自己的滚动区域。 */
  height: 100dvh;
  min-height: 0;
  overflow: hidden;
  background: var(--color-bg-canvas);
  background-image: radial-gradient(var(--color-grid-dot) 1px, transparent 1px);
  background-size: 1.5rem 1.5rem;
}

.layout__main {
  flex: 1 1 auto;
  display: flex;
  flex-direction: column;
  min-width: 0;
  /* 内容区独立滚动，侧栏与顶栏固定 */
  height: 100dvh;
  overflow: hidden;
}

.layout__content {
  flex: 1 1 auto;
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: var(--space-5) var(--space-6) var(--space-8);
}

/* main 获得焦点时（跳转链接）不画焦点环：它是程序化落点，不是可操作控件 */
.layout__content:focus {
  outline: none;
}

/* 页面转场：轻微淡入 + 短位移。低运动下位移归零（tokens.css），保留不透明度 */
.page-enter-active,
.page-leave-active {
  transition:
    opacity var(--duration-local) var(--curve-decelerate),
    transform var(--duration-local) var(--curve-decelerate);
}

.page-enter-from {
  opacity: 0;
  transform: translateY(var(--distance-s));
}

.page-leave-to {
  opacity: 0;
  transition:
    opacity var(--duration-short) var(--curve-accelerate),
    transform var(--duration-short) var(--curve-accelerate);
}

@media (max-width: 767px) {
  .layout__content {
    padding: var(--space-4) var(--space-3) var(--space-6);
  }
}
</style>
