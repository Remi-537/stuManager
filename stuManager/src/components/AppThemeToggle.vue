<script setup lang="ts">
import AppButton from './AppButton.vue'
import { useUiStore } from '@/stores/ui'

const uiStore = useUiStore()
</script>

<template>
  <AppButton
    variant="ghost"
    icon-only
    :icon="uiStore.theme === 'dark' ? 'sun' : 'moon'"
    :aria-label="uiStore.theme === 'dark' ? '切换为浅色主题' : '切换为深色主题'"
    :title="uiStore.theme === 'dark' ? '切换为浅色主题' : '切换为深色主题'"
    @click="uiStore.toggleTheme()"
  />
</template>
