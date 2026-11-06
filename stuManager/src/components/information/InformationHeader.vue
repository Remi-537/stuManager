<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '@/components/AppIcon.vue'
import { useUserStore } from '@/stores/user'

withDefaults(defineProps<{
  title: string
  description: string
  current: 'notice' | 'message'
  count?: number
  countLabel?: string
  unread?: number
  loading?: boolean
}>(), { count: undefined, countLabel: '条记录', unread: undefined, loading: false })
const user = useUserStore()
const links = computed(() => [
  { key: 'notice', to: '/notice', label: '公告通知', icon: 'notice' as const, visible: user.hasPerm('notice:list') },
  { key: 'message', to: '/message', label: '我的消息', icon: 'message' as const, visible: true },
].filter(item => item.visible))
</script>

<template>
  <header class="information-header">
    <div class="information-header__top">
      <div><p class="information-header__eyebrow">信息中心 · 发布与接收</p><h1>{{ title }}</h1><p class="information-header__description">{{ description }}</p></div>
      <div v-if="$slots.actions" class="information-header__actions"><slot name="actions" /></div>
    </div>
    <div class="information-header__bottom">
      <nav v-if="links.length > 1" aria-label="公告和消息导航"><RouterLink v-for="link in links" :key="link.key" :to="link.to" :aria-current="current === link.key ? 'page' : undefined" :class="{ 'is-current': current === link.key }"><AppIcon :name="link.icon" :size="18" />{{ link.label }}</RouterLink></nav>
      <p v-if="count !== undefined" class="information-header__count" aria-live="polite">{{ loading ? '正在更新…' : count.toLocaleString('zh-CN') + ' ' + countLabel }}<span v-if="unread !== undefined && unread > 0 && !loading"> · 未读 {{ unread }}</span></p>
    </div>
  </header>
</template>

<style scoped>
.information-header { margin-bottom:var(--space-5); }
.information-header__top { display:flex; justify-content:space-between; align-items:flex-end; gap:var(--space-4); flex-wrap:wrap; }
.information-header__eyebrow { margin:0 0 var(--space-2); color:var(--color-brand); font-size:var(--font-size-xs); letter-spacing:.1em; }
h1 { margin:0; font-size:var(--font-size-3xl); letter-spacing:-.03em; }
.information-header__description { margin:var(--space-2) 0 0; max-width:50rem; color:var(--color-text-secondary); font-size:var(--font-size-s); }
.information-header__actions { display:flex; align-items:center; gap:var(--space-2); flex-wrap:wrap; }
.information-header__bottom { display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:var(--space-3); margin-top:var(--space-5); padding-bottom:var(--space-3); border-bottom:1px solid var(--color-border-subtle); }
nav { display:flex; flex-wrap:wrap; gap:var(--space-2); }
nav a { display:flex; align-items:center; gap:var(--space-2); padding:var(--space-2) var(--space-3); border:1px solid transparent; border-radius:var(--radius-m); color:var(--color-text-secondary); transition:color var(--duration-short) var(--curve-standard),background-color var(--duration-short) var(--curve-standard); }
nav a:hover { background:var(--color-bg-hover); }
nav a.is-current { color:var(--color-brand); background:var(--color-brand-weak); border-color:var(--color-accent-border); font-weight:var(--font-weight-semibold); }
.information-header__count { margin-left:auto; font-size:var(--font-size-s); color:var(--color-text-tertiary); }
@media(max-width:600px) { .information-header__actions { width:100%; } .information-header__actions :deep(.btn) { flex:1 1 auto; } }
</style>
