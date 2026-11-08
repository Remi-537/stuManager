<script setup lang="ts">
/**
 * 页头操作区。
 *
 * 顶栏已经展示页面标题与面包屑，内容区不再重复可见标题和说明；
 * 标题只保留给屏幕阅读器，维持每页唯一的 h1。
 */
withDefaults(
  defineProps<{
    title: string
    description?: string
  }>(),
  { description: undefined },
)
</script>

<template>
  <h1 class="visually-hidden">{{ title }}</h1>
  <header v-if="$slots.actions" class="page-header">
    <div class="page-header__actions">
      <slot name="actions" />
    </div>
  </header>
</template>

<style scoped>
.page-header {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: var(--space-4);
  flex-wrap: wrap;
  margin-bottom: var(--space-5);
}

.page-header__actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex-wrap: wrap;
}

@media (max-width: 767px) {
  .page-header {
    align-items: stretch;
  }

  .page-header__actions {
    justify-content: flex-end;
    width: 100%;
  }
}
</style>
