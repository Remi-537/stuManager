<script setup lang="ts">
export type AffairsHeaderKey = 'party' | 'my-party' | 'disc' | 'crisis' | 'keyed' | 'enlist' | 'my-enlist' | 'employment' | 'my-employment' | 'media'

const props = withDefaults(defineProps<{
  title: string
  description: string
  /** 保留业务页契约；不同业务页不再共享横向导航。 */
  current: AffairsHeaderKey
  count?: number
  countLabel?: string
  loading?: boolean
}>(), { count: undefined, countLabel: '条记录', loading: false })
</script>

<template>
  <h1 class="visually-hidden">{{ title }}</h1>
  <header v-if="$slots.actions || props.count !== undefined" class="affairs-header">
    <div v-if="$slots.actions" class="affairs-header__top">
      <div class="affairs-header__actions"><slot name="actions" /></div>
    </div>
    <div v-if="props.count !== undefined" class="affairs-header__bottom">
      <p class="affairs-header__count" aria-live="polite">{{ props.loading ? '正在更新…' : props.count.toLocaleString('zh-CN') + ' ' + props.countLabel }}</p>
    </div>
  </header>
</template>

<style scoped>
.affairs-header { margin-bottom: var(--space-5); }
.affairs-header__top { display:flex; justify-content:flex-end; align-items:flex-end; flex-wrap:wrap; gap:var(--space-4); }
.affairs-header__actions { display:flex; justify-content:flex-end; align-items:center; gap:var(--space-2); flex-wrap:wrap; }
.affairs-header__top + .affairs-header__bottom { margin-top:var(--space-3); }
.affairs-header__bottom { display:flex; justify-content:flex-end; align-items:center; padding-bottom:var(--space-3); border-bottom:1px solid var(--color-border-subtle); }
.affairs-header__count { margin:0; color:var(--color-text-tertiary); font-size:var(--font-size-s); }
@media(max-width:600px) { .affairs-header__actions { width:100%; justify-content:flex-end; } }
</style>
