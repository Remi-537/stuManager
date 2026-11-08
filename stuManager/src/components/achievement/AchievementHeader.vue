<script setup lang="ts">
defineProps<{
  title: string
  description: string
  current: 'assess' | 'my-assess' | 'award' | 'my-award' | 'aid'
}>()
</script>

<template>
  <h1 class="visually-hidden">{{ title }}</h1>
  <header v-if="$slots.actions" class="achievement-header">
    <div class="achievement-header__top">
      <div class="achievement-header__actions"><slot name="actions" /></div>
    </div>
  </header>
</template>

<style scoped>
.achievement-header { min-width:0; margin-bottom:var(--space-5); }
.achievement-header__top { display:flex; align-items:flex-end; justify-content:space-between; flex-wrap:wrap; gap:var(--space-4); }
.achievement-header__actions { display:flex; align-items:center; justify-content:flex-end; flex-wrap:wrap; gap:var(--space-2); }
@media(max-width:600px) { .achievement-header__actions { justify-content:flex-start; width:100%; } }
</style>
