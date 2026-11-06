<script setup lang="ts">
import { enabledStatusText } from '@/utils/format'
defineProps<{ status: number | null }>()
</script>
<template><span class="edu-status" :class="{ 'is-disabled': status === 1 }"><span aria-hidden="true" />{{ enabledStatusText(status) }}</span></template>
<style scoped>
.edu-status { display:inline-flex; align-items:center; gap:var(--space-2); padding:var(--space-1) var(--space-3); border:1px solid var(--color-success-border); border-radius:var(--radius-pill); color:var(--color-success-text); background:var(--color-success-weak); font-size:var(--font-size-xs); white-space:nowrap; }
.edu-status > span { width:.375rem; height:.375rem; border-radius:50%; background:currentColor; }
.edu-status.is-disabled { color:var(--color-text-secondary); background:var(--color-bg-sunken); border-color:var(--color-border-subtle); }
</style>
