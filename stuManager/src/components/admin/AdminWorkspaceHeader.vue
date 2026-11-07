<script setup lang="ts">
withDefaults(defineProps<{ title: string; description?: string }>(), { description: undefined })
</script>
<template>
  <header class="admin-header">
    <div>
      <p class="admin-header__eyebrow">系统工作台 · 配置与治理</p>
      <h1>{{ title }}</h1>
      <p v-if="description" class="admin-header__description">{{ description }}</p>
    </div>
    <div v-if="$slots.actions" class="admin-header__actions"><slot name="actions" /></div>
  </header>
</template>
<style scoped>
.admin-header { display:flex; align-items:flex-end; justify-content:space-between; gap:var(--space-4); flex-wrap:wrap; margin-bottom:var(--space-5); padding-bottom:var(--space-4); border-bottom:1px solid var(--color-border-subtle); }
.admin-header__eyebrow { margin:0 0 var(--space-2); color:var(--color-brand); font-size:var(--font-size-xs); letter-spacing:.1em; }
.admin-header h1 { margin:0; font-size:var(--font-size-3xl); letter-spacing:-.03em; }
.admin-header__description { max-width:56rem; margin:var(--space-2) 0 0; color:var(--color-text-secondary); font-size:var(--font-size-s); }
.admin-header__actions { display:flex; align-items:center; gap:var(--space-2); flex-wrap:wrap; }
@media(max-width:600px) { .admin-header__actions { width:100%; } .admin-header__actions :deep(.btn) { flex:1 1 auto; } }
</style>
