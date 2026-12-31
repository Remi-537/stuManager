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
import { computed, onMounted, onBeforeUnmount, ref, watch } from 'vue'
import { RouterView, useRoute } from 'vue-router'

import AppBottomNav from './AppBottomNav.vue'
import AppCommandPalette from './AppCommandPalette.vue'
import AppDrawer from './AppDrawer.vue'
import AppSidebar from './AppSidebar.vue'
import AppTopbar from './AppTopbar.vue'
import AiAssistant from './AiAssistant.vue'
import { cancelPageMotion, pageEnter, pageLeave, playShellEntrance } from '@/composables/motion'
import { useBreakpoint } from '@/composables/useBreakpoint'
import { useUnread } from '@/composables/useUnread'
import { useTodoCount } from '@/composables/useTodoCount'
import { useUiStore } from '@/stores/ui'

const route = useRoute()
const uiStore = useUiStore()
const unread = useUnread()
const todo = useTodoCount()
const { isDesktop, isTablet, isMobile } = useBreakpoint()
const frame = ref<HTMLElement | null>(null)
const content = ref<HTMLElement | null>(null)
const commandOpen = ref(false)
let shellEntrance: ReturnType<typeof playShellEntrance>

function onCommandKey(event: KeyboardEvent): void {
  if (!(event.ctrlKey || event.metaKey) || event.key.toLowerCase() !== 'k') return
  if (document.querySelector('dialog[open]') && !commandOpen.value) return
  event.preventDefault()
  commandOpen.value = true
}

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
  if (frame.value) shellEntrance = playShellEntrance(frame.value)
  window.addEventListener('keydown', onCommandKey)
  void unread.refresh()
  unread.bindVisibilityRefresh()
  void todo.refresh()
  todo.bindVisibilityRefresh()
})

// 外壳卸载（登出）时不留监听器
onBeforeUnmount(() => {
  shellEntrance?.kill()
  window.removeEventListener('keydown', onCommandKey)
  unread.reset()
  todo.reset()
})
</script>

<template>
  <div ref="frame" class="layout" :class="{ 'layout--collapsed': sidebarCollapsed }">
    <a class="skip-link" href="#main-content" @click.prevent="content?.focus()">跳到主内容</a>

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
        @open-command="commandOpen = true"
      />

      <main id="main-content" ref="content" class="layout__content" tabindex="-1">
        <RouterView v-slot="{ Component }">
          <Transition
            mode="out-in"
            :css="false"
            appear
            @enter="pageEnter"
            @leave="pageLeave"
            @enter-cancelled="cancelPageMotion"
            @after-leave="content?.scrollTo({ top: 0 })"
          >
            <component :is="Component" />
          </Transition>
        </RouterView>
      </main>

      <AppBottomNav v-if="isMobile" />
    </div>

    <!-- 右下角智能助手：固定在视口右上角层级，不随内容滚动 -->
    <AiAssistant />
    <AppCommandPalette :open="commandOpen" @close="commandOpen = false" />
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
  background-image:
    radial-gradient(ellipse at 18% 12%, var(--ambient-a), transparent 48%),
    radial-gradient(ellipse at 88% 70%, var(--ambient-b), transparent 55%);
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

@media (max-width: 767px) {
  .layout__content {
    padding: var(--space-4) var(--space-3) var(--space-6);
  }
}
</style>
