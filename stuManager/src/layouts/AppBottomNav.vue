<script setup lang="ts">
/**
 * 底部导航（仅 <768px）。
 *
 * 只放**全员可见**的高频入口（仪表盘 / 公告通知 / 我的消息），
 * 且同样经过 perms 过滤——不因为"在手机上"就绕过权限。
 *
 * 可访问性：`<nav aria-label="快捷导航">`，当前项 `aria-current="page"`，
 * 触摸目标 ≥48px（底部导航拇指区），文字标签常驻（不靠图标猜）。
 */
import { computed } from 'vue'
import { RouterLink, useRoute } from 'vue-router'

import AppIcon from '@/components/AppIcon.vue'
import AppBadge from '@/components/AppBadge.vue'
import { BOTTOM_NAV_KEYS, allNavItems, type NavContext } from '@/router/nav'
import { useUnread } from '@/composables/useUnread'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const userStore = useUserStore()
const unread = useUnread()

const ctx = computed<NavContext>(() => ({
  isStudent: userStore.isStudent,
  isOrgManager: userStore.isOrgManager,
  hasPerm: (perm: string) => userStore.hasPerm(perm),
}))

const items = computed(() => {
  const byKey = new Map(allNavItems().map((item) => [item.key, item]))
  return BOTTOM_NAV_KEYS.map((key) => byKey.get(key))
    .filter((item): item is NonNullable<typeof item> => !!item)
    .filter((item) => !item.perm || userStore.hasPerm(item.perm))
    .map((item) => ({ key: item.key, icon: item.icon, label: item.label(ctx.value), to: item.to(ctx.value) }))
})

function isActive(to: string): boolean {
  return route.path === to || route.path.startsWith(`${to}/`)
}
</script>

<template>
  <nav class="bottom-nav" aria-label="快捷导航">
    <RouterLink
      v-for="item in items"
      :key="item.key"
      class="bottom-nav__item"
      :class="{ 'bottom-nav__item--active': isActive(item.to) }"
      :to="item.to"
    >
      <span class="bottom-nav__icon" aria-hidden="true">
        <AppIcon :name="item.icon" :size="22" />
        <AppBadge
          v-if="item.key === 'message'"
          class="bottom-nav__badge"
          :count="unread.count.value"
        />
      </span>
      <span class="bottom-nav__label">{{ item.label }}</span>
    </RouterLink>
  </nav>
</template>

<style scoped>
.bottom-nav {
  display: flex;
  align-items: stretch;
  flex: none;
  background: var(--color-bg-surface);
  border-top: 1px solid var(--color-border-subtle);
  /* 安全区：iPhone 底部横条不遮挡可点区域 */
  padding-bottom: env(safe-area-inset-bottom, 0);
}

.bottom-nav__item {
  flex: 1 1 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  min-height: var(--bottom-nav-height);
  padding: var(--space-1);
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
  transition: color var(--duration-instant) var(--curve-standard);
}

.bottom-nav__item:active {
  background: var(--color-bg-pressed);
}

/* 当前项：颜色 + 字重（非唯一信号） */
.bottom-nav__item--active {
  color: var(--color-brand);
  font-weight: var(--font-weight-semibold);
}

.bottom-nav__icon {
  position: relative;
  display: flex;
}

.bottom-nav__badge {
  position: absolute;
  top: -6px;
  right: -10px;
}

.bottom-nav__label {
  white-space: nowrap;
}
</style>
