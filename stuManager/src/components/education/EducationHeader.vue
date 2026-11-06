<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '@/components/AppIcon.vue'
import { useUserStore } from '@/stores/user'

withDefaults(defineProps<{
  title: string
  description: string
  current: 'college' | 'major' | 'class' | 'import'
  total?: number
  visibleCount?: number
  loading?: boolean
}>(), { total: undefined, visibleCount: undefined, loading: false })
const user = useUserStore()
const tabs = computed(() => [
  { key: 'college', title: '学院', to: '/college', perm: 'system:college:list', icon: 'college' as const },
  { key: 'major', title: '专业', to: '/major', perm: 'system:major:list', icon: 'major' as const },
  { key: 'class', title: '班级', to: '/class', perm: 'system:class:list', icon: 'class' as const },
  { key: 'import', title: '架构导入', to: '/org-import', perm: 'system:college:add', icon: 'inbox' as const },
].filter(tab => user.hasPerm(tab.perm)))
</script>

<template>
  <header class="edu-header">
    <div class="edu-header__top">
      <div><p class="edu-header__label">教学组织 · 基础资料</p><h1>{{ title }}</h1><p class="edu-header__description">{{ description }}</p></div>
      <div class="edu-header__actions"><slot name="actions" /></div>
    </div>
    <div class="edu-header__bottom">
      <nav aria-label="教学组织管理"><RouterLink v-for="tab in tabs" :key="tab.key" :to="tab.to" :aria-current="current === tab.key ? 'page' : undefined" :class="{ 'is-current': current === tab.key }"><AppIcon :name="tab.icon" :size="18" />{{ tab.title }}</RouterLink></nav>
      <p v-if="total !== undefined" class="edu-header__count" aria-live="polite">{{ loading ? '正在更新…' : '当前查询' }} <strong>{{ loading ? '—' : total.toLocaleString('zh-CN') }}</strong> 条<span v-if="visibleCount !== undefined && !loading"> · 本页 {{ visibleCount }} 条</span></p>
    </div>
  </header>
</template>

<style scoped>
.edu-header { margin-bottom: var(--space-5); }
.edu-header__top { display:flex; align-items:center; justify-content:space-between; flex-wrap:wrap; gap:var(--space-4); margin-bottom:var(--space-5); }
h1 { font-size:var(--font-size-3xl); letter-spacing:-.03em; margin:0; }
.edu-header__label { margin:0 0 var(--space-2); color:var(--color-brand); font-size:var(--font-size-xs); }
.edu-header__description { margin:var(--space-2) 0 0; max-width:48rem; color:var(--color-text-secondary); font-size:var(--font-size-s); }
.edu-header__actions { display:flex; flex-wrap:wrap; gap:var(--space-2); }
.edu-header__bottom { display:flex; align-items:center; justify-content:space-between; flex-wrap:wrap; gap:var(--space-3); padding-bottom:var(--space-3); border-bottom:1px solid var(--color-border-subtle); }
nav { display:flex; flex-wrap:wrap; gap:var(--space-2); }
nav a { display:flex; align-items:center; gap:var(--space-2); padding:var(--space-2) var(--space-3); border-radius:var(--radius-m); color:var(--color-text-secondary); border:1px solid transparent; transition:background-color var(--duration-short) var(--curve-standard), color var(--duration-short) var(--curve-standard); }
nav a:hover { background:var(--color-bg-hover); }
nav a.is-current { color:var(--color-brand); background:var(--color-brand-weak); border-color:var(--color-accent-border); font-weight:var(--font-weight-semibold); }
.edu-header__count { color:var(--color-text-secondary); font-size:var(--font-size-s); }
.edu-header__count strong { font-size:var(--font-size-xl); color:var(--color-text-primary); font-variant-numeric:tabular-nums; }
@media(max-width:600px) { .edu-header__actions { width:100%; } .edu-header__actions :deep(.btn) { flex:1 1 auto; } nav { width:100%; } nav a { padding:var(--space-2); } }
</style>
