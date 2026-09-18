<script setup lang="ts">
/**
 * 页头：内容区统一的"标题 + 说明 + 操作区"。
 *
 * 顶栏已经展示页面标题与面包屑；页头展示的是**任务级**的标题与操作，
 * 因此这里用 h1（每页唯一的最高级标题），顶栏标题用普通文本，避免一个页面出现两个 h1。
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
  <header class="page-header">
    <div class="page-header__texts">
      <h1 class="page-header__title">{{ title }}</h1>
      <p v-if="description" class="page-header__description">{{ description }}</p>
    </div>
    <div v-if="$slots.actions" class="page-header__actions">
      <slot name="actions" />
    </div>
  </header>
</template>

<style scoped>
.page-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-4);
  flex-wrap: wrap;
  margin-bottom: var(--space-5);
}

.page-header__texts {
  min-width: 0;
}

.page-header__title {
  margin: 0;
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-semibold);
  line-height: var(--line-height-tight);
  color: var(--color-text-primary);
}

.page-header__description {
  margin: var(--space-2) 0 0;
  font-size: var(--font-size-m);
  color: var(--color-text-secondary);
  line-height: var(--line-height-normal);
  max-width: 60em;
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
    width: 100%;
  }
}
</style>
