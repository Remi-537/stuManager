<script setup lang="ts">
import { computed } from 'vue'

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

const eyebrow = computed(() => {
  const labels: Record<AffairsHeaderKey, string> = {
    party: '组织管理 · 党员发展',
    'my-party': '我的入党 · 党员发展',
    disc: '违纪管理 · 学生事务',
    crisis: '危机处理 · 学生支持',
    keyed: '重点建档 · 学生支持',
    enlist: '征兵管理 · 国防教育',
    'my-enlist': '我的应征 · 国防教育',
    employment: '就业升学 · 生涯发展',
    'my-employment': '就业升学 · 生涯发展',
    media: '媒体宣传 · 校园文化',
  }
  return labels[props.current]
})
</script>

<template>
  <header class="affairs-header">
    <div class="affairs-header__top">
      <div>
        <p class="affairs-header__eyebrow">{{ eyebrow }}</p>
        <h1>{{ props.title }}</h1>
        <p class="affairs-header__description">{{ props.description }}</p>
      </div>
      <div v-if="$slots.actions" class="affairs-header__actions"><slot name="actions" /></div>
    </div>
    <div v-if="props.count !== undefined" class="affairs-header__bottom">
      <p class="affairs-header__count" aria-live="polite">{{ props.loading ? '正在更新…' : props.count.toLocaleString('zh-CN') + ' ' + props.countLabel }}</p>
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
.affairs-header__bottom { display:flex; justify-content:flex-end; align-items:center; margin-top:var(--space-5); padding-bottom:var(--space-3); border-bottom:1px solid var(--color-border-subtle); }
.affairs-header__count { margin:0; color:var(--color-text-tertiary); font-size:var(--font-size-s); }
@media(max-width:600px) { .affairs-header__actions { width:100%; justify-content:space-between; } }
</style>
