<script setup lang="ts">
/**
 * 内联 SVG 图标。
 *
 * 可访问性：
 *   - 默认装饰性（aria-hidden="true"），可读名称由相邻可见文案提供；
 *   - 传入 `label` 时转为 role="img" + aria-label + <title>，供无语境图标使用。
 */
import { computed } from 'vue'

import { icons, type IconDef, type IconName } from './icons'

const props = withDefaults(
  defineProps<{
    name: IconName
    /** 边长（px）。默认 20，与正文行高协调 */
    size?: number
    /** 有意义的图标必须给可读名称；纯装饰留空 */
    label?: string
  }>(),
  { size: 20, label: undefined },
)

// 显式标注为 IconDef：`as const satisfies` 保留了每个图标的字面量形状，
// 直接取用时联合类型上并非每个成员都有 dots。
const def = computed<IconDef>(() => icons[props.name])
</script>

<template>
  <svg
    class="app-icon"
    :width="size"
    :height="size"
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    stroke-width="1.6"
    stroke-linecap="round"
    stroke-linejoin="round"
    focusable="false"
    :role="label ? 'img' : undefined"
    :aria-label="label"
    :aria-hidden="label ? undefined : 'true'"
  >
    <path v-for="(d, index) in def.d" :key="index" :d="d" />
    <circle
      v-for="(dot, index) in def.dots ?? []"
      :key="`dot-${index}`"
      :cx="dot[0]"
      :cy="dot[1]"
      :r="dot[2]"
      fill="currentColor"
      stroke="none"
    />
  </svg>
</template>

<style scoped>
.app-icon {
  display: block;
  flex: none;
}
</style>
