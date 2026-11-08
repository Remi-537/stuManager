<script setup lang="ts">
withDefaults(defineProps<{ title: string; description?: string }>(), { description: undefined })
</script>
<template>
  <h1 class="visually-hidden">{{ title }}</h1>
  <header v-if="$slots.actions" class="admin-header">
    <div v-if="$slots.actions" class="admin-header__actions"><slot name="actions" /></div>
  </header>
</template>
<style scoped>
.admin-header { display:flex; align-items:flex-end; justify-content:space-between; gap:var(--space-4); flex-wrap:wrap; margin-bottom:var(--space-5); padding-bottom:var(--space-4); border-bottom:1px solid var(--color-border-subtle); }
.admin-header__actions { display:flex; align-items:center; gap:var(--space-2); flex-wrap:wrap; }
@media(max-width:600px) { .admin-header__actions { width:100%; } .admin-header__actions :deep(.btn) { flex:1 1 auto; } }
</style>
