<script setup lang="ts">
/**
 * 应用根组件。
 *
 * 只做三件事：渲染当前路由 + 挂载全局 Toast 宿主 + 挂载全局确认弹窗宿主。
 * 两者都是全应用唯一实例（放在根组件而非布局内，登录页也能用）。
 */
import { RouterView } from 'vue-router'

import AppConfirmHost from '@/components/AppConfirmHost.vue'
import AppToastHost from '@/components/AppToastHost.vue'
import { useUiStore } from '@/stores/ui'

// 登录页与 Teleport 浮层也通过 html 根节点继承主题。
useUiStore()
</script>

<template>
  <RouterView />
  <AppToastHost />
  <AppConfirmHost />
</template>
