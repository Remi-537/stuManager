<script setup lang="ts">
import { ref } from 'vue'

import AppButton from './AppButton.vue'
import AppSegmented from './AppSegmented.vue'
import AppSheet from './AppSheet.vue'
import { useUiStore, type Density, type ThemePreference } from '@/stores/ui'

const uiStore = useUiStore()
const open = ref(false)
const themes: { label: string; value: ThemePreference }[] = [
  { label: '浅色', value: 'light' },
  { label: '深色', value: 'dark' },
  { label: '跟随系统', value: 'system' },
]
const densities: { label: string; value: Density }[] = [
  { label: '紧凑', value: 'compact' },
  { label: '标准', value: 'standard' },
  { label: '舒适', value: 'comfy' },
]
</script>

<template>
  <AppButton
    variant="ghost"
    icon-only
    :icon="uiStore.theme === 'dark' ? 'sun' : 'moon'"
    aria-label="外观设置"
    title="外观设置"
    @click="open = true"
  />
  <Teleport to="body">
    <AppSheet :open="open" title="外观设置" @close="open = false">
      <div class="appearance-row">
        <strong>主题</strong>
        <AppSegmented
          label="主题"
          :model-value="uiStore.themePreference"
          :options="themes"
          @update:model-value="uiStore.setTheme"
        />
      </div>
      <div class="appearance-row">
        <strong>界面密度</strong>
        <AppSegmented
          label="界面密度"
          :model-value="uiStore.density"
          :options="densities"
          @update:model-value="uiStore.setDensity"
        />
      </div>
    </AppSheet>
  </Teleport>
</template>

<style scoped>
.appearance-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 12px 0;
}

.appearance-row + .appearance-row { border-top: 1px solid var(--line); }
</style>
