<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '@/components/AppIcon.vue'
import { useUserStore } from '@/stores/user'
import { visibleAchievementLinks } from '@/router/visibility'

const props = defineProps<{
  title: string
  description: string
  current: 'assess' | 'my-assess' | 'award' | 'my-award' | 'aid'
}>()
const user = useUserStore()
/** 自助页必须同时满足学生身份与对应权限，教师页亦然。前端仅控制入口，后端复核业务数据范围。 */
const links = computed(() => visibleAchievementLinks(user))
const guidance = computed(() => ({
  assess: '按学年查看真实在读学生的五维成绩；学业成绩待接入时，请以页面口径说明为准。',
  'my-assess': '我的综测只计入已到账且已归类的活动 PU；待发放与已撤销的流水不计入。',
  award: '奖项配置、报名审核与资格校验按当前身份和业务状态展示，不预先假定评审结论。',
  'my-award': '先确认奖项条件与可申报资格，再查看自己的申报和审核进度。',
  aid: '项目申请、困难认定和评议依角色开放；提交后以服务端返回的状态为准。',
})[props.current])
</script>

<template>
  <header class="achievement-header">
    <div class="achievement-header__top">
      <div><p class="achievement-header__eyebrow">学工发展 · 成绩与评定</p><h1>{{ title }}</h1><p class="achievement-header__description">{{ description }}</p></div>
      <div v-if="$slots.actions" class="achievement-header__actions"><slot name="actions" /></div>
    </div>
    <nav v-if="links.length > 1" class="achievement-header__nav" aria-label="综测评奖资助导航">
      <RouterLink v-for="link in links" :key="link.key" :to="link.to" :aria-current="current === link.key ? 'page' : undefined" :class="{ 'is-current': current === link.key }"><AppIcon :name="link.icon" :size="18" />{{ link.label }}</RouterLink>
    </nav>
    <p class="achievement-header__note"><strong>业务口径</strong><span>{{ guidance }}</span></p>
  </header>
</template>

<style scoped>
.achievement-header { min-width:0; margin-bottom:var(--space-5); }
.achievement-header__top { display:flex; align-items:flex-end; justify-content:space-between; flex-wrap:wrap; gap:var(--space-4); }
.achievement-header__eyebrow { margin:0 0 var(--space-2); color:var(--color-brand); font-size:var(--font-size-xs); letter-spacing:.1em; }
.achievement-header h1 { margin:0; font-size:var(--font-size-3xl); letter-spacing:-.03em; }
.achievement-header__description { max-width:52rem; margin:var(--space-2) 0 0; color:var(--color-text-secondary); font-size:var(--font-size-s); }
.achievement-header__actions { display:flex; align-items:center; justify-content:flex-end; flex-wrap:wrap; gap:var(--space-2); }
.achievement-header__nav { display:flex; flex-wrap:wrap; gap:var(--space-2); margin-top:var(--space-5); padding-bottom:var(--space-3); border-bottom:1px solid var(--color-border-subtle); }
.achievement-header__nav a { display:inline-flex; align-items:center; gap:var(--space-2); padding:var(--space-2) var(--space-3); border:1px solid transparent; border-radius:var(--radius-m); color:var(--color-text-secondary); transition:color var(--duration-short) var(--curve-standard),background-color var(--duration-short) var(--curve-standard); }
.achievement-header__nav a:hover { background:var(--color-bg-hover); }
.achievement-header__nav a.is-current { color:var(--color-brand); background:var(--color-brand-weak); border-color:var(--color-accent-border); font-weight:var(--font-weight-semibold); }
.achievement-header__note { display:flex; align-items:flex-start; gap:var(--space-3); margin:var(--space-4) 0 0; padding:var(--space-3) var(--space-4); border:1px solid var(--color-accent-border); border-radius:var(--radius-m); background:var(--color-brand-weak); color:var(--color-text-secondary); font-size:var(--font-size-s); }
.achievement-header__note strong { flex:none; color:var(--color-brand); }
@media(max-width:600px) { .achievement-header__actions { justify-content:flex-start; width:100%; } .achievement-header__note { flex-direction:column; } }
</style>
