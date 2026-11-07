<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '@/components/AppIcon.vue'
import { useUserStore } from '@/stores/user'

export type AffairsHeaderKey = 'party' | 'my-party' | 'disc' | 'crisis' | 'keyed' | 'enlist' | 'my-enlist' | 'employment' | 'my-employment' | 'media'

const props = withDefaults(defineProps<{
  title: string
  description: string
  current: AffairsHeaderKey
  count?: number
  countLabel?: string
  loading?: boolean
}>(), { count: undefined, countLabel: '条记录', loading: false })

const user = useUserStore()
const links = computed(() => [
  { key: 'party' as const, to: '/party', label: '组织管理', icon: 'party' as const, visible: !user.isStudent && user.hasPerm('party:profile:list') },
  { key: 'my-party' as const, to: '/my-party', label: '我的入党', icon: 'myParty' as const, visible: user.isStudent && user.hasPerm('party:my:develop') },
  { key: 'disc' as const, to: '/disc', label: user.isStudent ? '我的违纪' : '违纪管理', icon: 'disc' as const, visible: user.hasPerm('disc:case:list') },
  { key: 'crisis' as const, to: '/crisis', label: '危机处理', icon: 'crisis' as const, visible: !user.isStudent && user.hasPerm('crisis:incident:list') },
  { key: 'keyed' as const, to: '/keyed', label: '重点建档', icon: 'keyed' as const, visible: !user.isStudent && user.hasPerm('keyed:case:list') },
  { key: 'enlist' as const, to: '/enlist-admin', label: '征兵管理', icon: 'enlist' as const, visible: !user.isStudent && user.hasPerm('enlist:record:list') },
  { key: 'my-enlist' as const, to: '/enlist', label: '我的应征', icon: 'enlist' as const, visible: user.isStudent && user.hasPerm('enlist:apply') },
  { key: 'employment' as const, to: '/employment-admin', label: '就业升学管理', icon: 'employment' as const, visible: !user.isStudent && user.hasPerm('employment:list') },
  { key: 'my-employment' as const, to: '/employment', label: '就业升学填报', icon: 'employment' as const, visible: user.isStudent && user.hasPerm('employment:fill') },
  { key: 'media' as const, to: '/media', label: '媒体宣传', icon: 'media' as const, visible: user.hasPerm('media:article:list') },
  ].filter(item => item.visible && (['party', 'my-party', 'disc', 'crisis', 'keyed'].includes(props.current) ? ['party', 'my-party', 'disc', 'crisis', 'keyed'].includes(item.key) : ['enlist', 'my-enlist', 'employment', 'my-employment', 'media'].includes(item.key))))
</script>

<template>
  <header class="affairs-header">
    <div class="affairs-header__top">
      <div>
        <p class="affairs-header__eyebrow">学工事务 · 成长与支持</p>
        <h1>{{ props.title }}</h1>
        <p class="affairs-header__description">{{ props.description }}</p>
      </div>
      <div v-if="$slots.actions" class="affairs-header__actions"><slot name="actions" /></div>
    </div>
    <div class="affairs-header__bottom">
      <nav v-if="links.length > 1" aria-label="学工业务导航">
        <RouterLink v-for="link in links" :key="link.key" :to="link.to" :aria-current="props.current === link.key ? 'page' : undefined" :class="{ 'is-current': props.current === link.key }">
          <AppIcon :name="link.icon" :size="18" />{{ link.label }}
        </RouterLink>
      </nav>
      <p v-if="props.count !== undefined" class="affairs-header__count" aria-live="polite">{{ props.loading ? '正在更新…' : props.count.toLocaleString('zh-CN') + ' ' + props.countLabel }}</p>
    </div>
  </header>
</template>

<style scoped>
.affairs-header { margin-bottom: var(--space-5); }
.affairs-header__top { display:flex; justify-content:space-between; align-items:flex-end; flex-wrap:wrap; gap:var(--space-4); }
.affairs-header__eyebrow { margin:0 0 var(--space-2); color:var(--color-brand); font-size:var(--font-size-xs); letter-spacing:.1em; }
.affairs-header h1 { margin:0; font-size:var(--font-size-3xl); letter-spacing:-.03em; }
.affairs-header__description { max-width:54rem; margin:var(--space-2) 0 0; color:var(--color-text-secondary); font-size:var(--font-size-s); }
.affairs-header__actions { display:flex; align-items:center; gap:var(--space-2); flex-wrap:wrap; }
.affairs-header__bottom { display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:var(--space-3); margin-top:var(--space-5); padding-bottom:var(--space-3); border-bottom:1px solid var(--color-border-subtle); }
.affairs-header nav { display:flex; flex-wrap:wrap; gap:var(--space-2); }
.affairs-header nav a { display:flex; align-items:center; gap:var(--space-2); padding:var(--space-2) var(--space-3); border:1px solid transparent; border-radius:var(--radius-m); color:var(--color-text-secondary); transition:color var(--duration-short) var(--curve-standard),background-color var(--duration-short) var(--curve-standard); }
.affairs-header nav a:hover { background:var(--color-bg-hover); }
.affairs-header nav a.is-current { color:var(--color-brand); background:var(--color-brand-weak); border-color:var(--color-accent-border); font-weight:var(--font-weight-semibold); }
.affairs-header__count { margin-left:auto; color:var(--color-text-tertiary); font-size:var(--font-size-s); }
@media(max-width:600px) { .affairs-header__actions { width:100%; justify-content:space-between; } .affairs-header nav a { padding:var(--space-2); } }
</style>
