<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '@/components/AppIcon.vue'
import { useUserStore } from '@/stores/user'
import { canOpenStudentLeave, canOpenLeaveApproval } from '@/router/visibility'

withDefaults(defineProps<{
  title: string
  description: string
  current: 'apply' | 'approve'
  count?: number
  countLabel?: string
  loading?: boolean
}>(), { count: undefined, countLabel: '条记录', loading: false })
const user = useUserStore()
const links = computed(() => [
  { key: 'apply', label: '我的请假', to: '/leave', icon: 'leave' as const, visible: canOpenStudentLeave(user) },
  { key: 'approve', label: '请假审批', to: '/approve?todo=pending', icon: 'approve' as const, visible: canOpenLeaveApproval(user) },
].filter(item => item.visible))
</script>

<template>
  <header class="leave-header">
    <div class="leave-header__top">
      <div><p class="leave-header__eyebrow">日常事务 · 请假流程</p><h1>{{ title }}</h1><p class="leave-header__description">{{ description }}</p></div>
      <div class="leave-header__actions"><slot name="actions" /></div>
    </div>
    <div class="leave-header__bottom">
      <nav v-if="links.length > 1" aria-label="请假业务导航"><RouterLink v-for="item in links" :key="item.key" :to="item.to" :aria-current="current === item.key ? 'page' : undefined" :class="{ 'is-current': current === item.key }"><AppIcon :name="item.icon" :size="18" />{{ item.label }}</RouterLink></nav>
      <p v-if="count !== undefined" class="leave-header__count" aria-live="polite">{{ loading ? '正在更新…' : count.toLocaleString('zh-CN') + ' ' + countLabel }}</p>
    </div>
  </header>
</template>

<style scoped>
.leave-header { margin-bottom:var(--space-5); }
.leave-header__top { display:flex; justify-content:space-between; align-items:flex-end; gap:var(--space-4); flex-wrap:wrap; }
.leave-header__eyebrow { margin:0 0 var(--space-2); color:var(--color-brand); font-size:var(--font-size-xs); letter-spacing:.1em; }
.leave-header h1 { margin:0; font-size:var(--font-size-3xl); letter-spacing:-.03em; }
.leave-header__description { margin:var(--space-2) 0 0; max-width:50rem; color:var(--color-text-secondary); font-size:var(--font-size-s); }
.leave-header__actions { display:flex; align-items:center; gap:var(--space-2); }
.leave-header__bottom { display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:var(--space-3); margin-top:var(--space-5); padding-bottom:var(--space-3); border-bottom:1px solid var(--color-border-subtle); }
.leave-header nav { display:flex; flex-wrap:wrap; gap:var(--space-2); }
.leave-header nav a { display:flex; align-items:center; gap:var(--space-2); padding:var(--space-2) var(--space-3); border:1px solid transparent; border-radius:var(--radius-m); color:var(--color-text-secondary); transition:background-color var(--duration-short) var(--curve-standard),color var(--duration-short) var(--curve-standard); }
.leave-header nav a:hover { background:var(--color-bg-hover); }
.leave-header nav a.is-current { color:var(--color-brand); background:var(--color-brand-weak); border-color:var(--color-accent-border); font-weight:var(--font-weight-semibold); }
.leave-header__count { margin-left:auto; font-size:var(--font-size-s); color:var(--color-text-tertiary); }
@media(max-width:600px) { .leave-header__actions { width:100%; justify-content:space-between; } }
</style>
