<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '@/components/AppIcon.vue'
import { useUserStore } from '@/stores/user'

withDefaults(defineProps<{
  title: string
  description: string
  current: 'activity' | 'mine' | 'org' | 'pu'
  count?: number
  loading?: boolean
}>(), { count: undefined, loading: false })
const user = useUserStore()
const links = computed(() => [
  { key: 'org', to: '/org', label: user.isStudent && !user.isOrgManager ? '社团与学生会' : '组织架构', icon: 'org' as const, visible: user.hasPerm('org:list') },
  { key: 'activity', to: '/activity', label: '活动管理', icon: 'activity' as const, visible: user.hasPerm('activity:list') && (!user.isStudent || user.hasPerm('activity:manage')) },
  { key: 'mine', to: '/my-activity', label: '我的活动 / PU', icon: 'myActivity' as const, visible: user.hasPerm('activity:signup') && user.isStudent },
  { key: 'pu', to: '/pu-role', label: 'PU 身份模板', icon: 'award' as const, visible: user.hasPerm('activity:pu:role') },
].filter(item => item.visible))
</script>

<template>
  <header class="campus-header">
    <div class="campus-header__top">
      <div><p class="campus-header__eyebrow">校园参与 · 组织与成长</p><h1>{{ title }}</h1><p class="campus-header__description">{{ description }}</p></div>
      <div v-if="$slots.actions" class="campus-header__actions"><slot name="actions" /></div>
    </div>
    <div class="campus-header__bottom">
      <nav v-if="links.length > 1" aria-label="活动与社团导航"><RouterLink v-for="link in links" :key="link.key" :to="link.to" :aria-current="current === link.key ? 'page' : undefined" :class="{ 'is-current': current === link.key }"><AppIcon :name="link.icon" :size="18" />{{ link.label }}</RouterLink></nav>
      <span v-if="count !== undefined" class="campus-header__count" aria-live="polite">{{ loading ? '正在更新…' : '当前查询 ' + count.toLocaleString('zh-CN') + ' 条' }}</span>
    </div>
  </header>
</template>

<style scoped>
.campus-header { margin-bottom:var(--space-5); }
.campus-header__top { display:flex; justify-content:space-between; align-items:flex-end; flex-wrap:wrap; gap:var(--space-4); }
.campus-header__eyebrow { margin:0 0 var(--space-2); color:var(--color-brand); font-size:var(--font-size-xs); letter-spacing:.1em; }
h1 { margin:0; font-size:var(--font-size-3xl); letter-spacing:-.03em; }
.campus-header__description { max-width:50rem; margin:var(--space-2) 0 0; color:var(--color-text-secondary); font-size:var(--font-size-s); }
.campus-header__actions { display:flex; gap:var(--space-2); align-items:center; flex-wrap:wrap; }
.campus-header__bottom { display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:var(--space-3); margin-top:var(--space-5); padding-bottom:var(--space-3); border-bottom:1px solid var(--color-border-subtle); }
nav { display:flex; flex-wrap:wrap; gap:var(--space-2); }
nav a { display:flex; gap:var(--space-2); align-items:center; padding:var(--space-2) var(--space-3); border:1px solid transparent; border-radius:var(--radius-m); color:var(--color-text-secondary); transition:color var(--duration-short) var(--curve-standard),background-color var(--duration-short) var(--curve-standard); }
nav a:hover { background:var(--color-bg-hover); }
nav a.is-current { color:var(--color-brand); background:var(--color-brand-weak); border-color:var(--color-accent-border); font-weight:var(--font-weight-semibold); }
.campus-header__count { margin-left:auto; color:var(--color-text-tertiary); font-size:var(--font-size-s); }
@media(max-width:600px) { .campus-header__actions { width:100%; justify-content:space-between; } nav a { padding:var(--space-2); } }
</style>
