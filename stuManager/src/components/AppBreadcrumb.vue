<script setup lang="ts">
/**
 * 面包屑。
 *
 * 规则（与设计基线 §5 一致）：
 *   - 一级页面只有单节点（不伪造层级）；
 *   - 系统管理组内页面为三级：仪表盘 / 系统管理 / 页面；
 *   - 当前页是文本而非链接，带 `aria-current="page"`；
 *   - 层级与"返回"一致：上一级是可点链接，浏览器后退也能回到同一处。
 */
import { RouterLink } from 'vue-router'

defineProps<{
  items: Array<{ label: string; to?: string }>
}>()
</script>

<template>
  <nav v-if="items.length" class="breadcrumb" aria-label="面包屑">
    <ol class="breadcrumb__list">
      <li v-for="(item, index) in items" :key="`${item.label}-${index}`" class="breadcrumb__item">
        <RouterLink v-if="item.to && index !== items.length - 1" class="breadcrumb__link" :to="item.to">
          {{ item.label }}
        </RouterLink>
        <span v-else class="breadcrumb__current" aria-current="page">{{ item.label }}</span>
        <span v-if="index !== items.length - 1" class="breadcrumb__sep" aria-hidden="true">/</span>
      </li>
    </ol>
  </nav>
</template>

<style scoped>
.breadcrumb {
  min-width: 0;
}

.breadcrumb__list {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--space-1);
  margin: 0;
  padding: 0;
  list-style: none;
  font-size: var(--font-size-s);
  color: var(--color-text-tertiary);
}

.breadcrumb__item {
  display: inline-flex;
  align-items: center;
  gap: var(--space-1);
  min-width: 0;
}

.breadcrumb__link {
  color: var(--color-text-secondary);
  border-radius: var(--radius-xs);
  padding: 0 var(--space-1);
  transition: color var(--duration-instant) var(--curve-standard);
}

@media (hover: hover) {
  .breadcrumb__link:hover {
    color: var(--color-brand);
  }
}

.breadcrumb__current {
  color: var(--color-text-secondary);
  font-weight: var(--font-weight-medium);
  padding: 0 var(--space-1);
  /* 长标题在窄屏截断而不换行撑破顶栏 */
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 16em;
}

.breadcrumb__sep {
  color: var(--color-text-tertiary);
}
</style>
