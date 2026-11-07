<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '@/components/AppIcon.vue'
import { useUserStore } from '@/stores/user'
import { canOpenPeoplePage } from '@/router/visibility'

withDefaults(defineProps<{
  title: string
  description: string
  current: 'student' | 'teacher' | 'apartment'
  count?: number
  countLabel?: string
  loading?: boolean
}>(), { count: undefined, countLabel: '条记录', loading: false })
const user = useUserStore()
const links = computed(() => [
  { key: 'student', label: user.isStudent ? '我的信息' : '学生档案', to: '/student', icon: 'student' as const, visible: canOpenPeoplePage(user, 'student') },
  { key: 'teacher', label: '教师档案', to: '/teacher', icon: 'teacher' as const, visible: canOpenPeoplePage(user, 'teacher') },
  { key: 'apartment', label: '公寓床位', to: '/apartment', icon: 'apartment' as const, visible: canOpenPeoplePage(user, 'apartment') },
].filter(item => item.visible))
</script>

<template>
  <header class="people-header">
    <div class="people-header__main">
      <div>
        <p class="people-header__eyebrow">人员与住宿 · 学工档案</p>
        <h1>{{ title }}</h1>
        <p class="people-header__description">{{ description }}</p>
      </div>
      <div v-if="$slots.actions" class="people-header__actions"><slot name="actions" /></div>
    </div>
    <div class="people-header__bottom">
      <nav v-if="links.length > 1" aria-label="人员与住宿管理">
        <RouterLink v-for="link in links" :key="link.key" :to="link.to" :aria-current="current === link.key ? 'page' : undefined" :class="{ 'is-current': current === link.key }"><AppIcon :name="link.icon" :size="18" />{{ link.label }}</RouterLink>
      </nav>
      <span v-if="count !== undefined" class="people-header__count" aria-live="polite">{{ loading ? '正在更新…' : count.toLocaleString('zh-CN') + ' ' + countLabel }}</span>
    </div>
  </header>
</template>

<style scoped>
.people-header { margin-bottom:var(--space-5); min-width:0; }
.people-header__main { display:flex; justify-content:space-between; align-items:flex-end; flex-wrap:wrap; gap:var(--space-4); }
.people-header__eyebrow { margin:0 0 var(--space-2); color:var(--color-brand); font-size:var(--font-size-xs); letter-spacing:.1em; }
h1 { margin:0; font-size:var(--font-size-3xl); letter-spacing:-.03em; }
.people-header__description { max-width:52rem; margin:var(--space-2) 0 0; color:var(--color-text-secondary); font-size:var(--font-size-s); }
.people-header__actions { display:flex; justify-content:flex-end; flex-wrap:wrap; gap:var(--space-2); }
.people-header__bottom { display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:var(--space-3); margin-top:var(--space-5); padding-bottom:var(--space-3); border-bottom:1px solid var(--color-border-subtle); }
nav { display:flex; flex-wrap:wrap; gap:var(--space-2); }
nav a { display:inline-flex; align-items:center; gap:var(--space-2); padding:var(--space-2) var(--space-3); border-radius:var(--radius-m); color:var(--color-text-secondary); border:1px solid transparent; transition:color var(--duration-short) var(--curve-standard),background-color var(--duration-short) var(--curve-standard); }
nav a:hover { background:var(--color-bg-hover); }
nav a.is-current { color:var(--color-brand); background:var(--color-brand-weak); border-color:var(--color-accent-border); font-weight:var(--font-weight-semibold); }
.people-header__count { margin-inline-start:auto; color:var(--color-text-tertiary); font-size:var(--font-size-s); }
@media(max-width:700px) { .people-header__actions { justify-content:flex-start; width:100%; } .people-header__actions :deep(.btn) { flex:1 1 auto; } }
</style>
