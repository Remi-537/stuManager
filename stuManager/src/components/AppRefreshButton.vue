<script setup lang="ts">
import AppButton from './AppButton.vue'

withDefaults(defineProps<{
  label?: string
  loading?: boolean
  size?: 's' | 'm' | 'l'
}>(), { label: '刷新当前数据', loading: false, size: 'm' })

defineEmits<{ click: [] }>()
</script>

<template>
  <AppButton variant="ghost" icon="refresh" icon-only :size="size" :aria-label="label" :title="label" :loading="loading" @click="$emit('click')" />
</template>
