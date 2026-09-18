<script setup lang="ts">
/**
 * 卡片容器：内容区的基本承载单元。
 *
 * 层级表达不依赖单一阴影：底色（surface 与 canvas 的差）+ 1px 边界 + 海拔三者共同作用，
 * 因此在深色/高对比环境或打印时仍可辨识边界。
 */
withDefaults(
  defineProps<{
    /** 标题与内容之间的分隔线（长内容场景更清晰） */
    divided?: boolean
    /** 紧凑内边距（用于仪表盘小卡片） */
    compact?: boolean
    /** 作为可点击整体使用时（如待办卡）为 true，会补上按下反馈与键盘焦点 */
    interactive?: boolean
  }>(),
  { divided: false, compact: false, interactive: false },
)
</script>

<template>
  <section class="card" :class="{ 'card--compact': compact, 'card--interactive': interactive }">
    <header v-if="$slots.title || $slots.actions" class="card__header" :class="{ 'card__header--divided': divided }">
      <div class="card__titles">
        <h2 v-if="$slots.title" class="card__title"><slot name="title" /></h2>
        <p v-if="$slots.description" class="card__description"><slot name="description" /></p>
      </div>
      <div v-if="$slots.actions" class="card__actions"><slot name="actions" /></div>
    </header>
    <div class="card__body">
      <slot />
    </div>
  </section>
</template>

<style scoped>
.card {
  display: flex;
  flex-direction: column;
  min-width: 0;
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-m);
  box-shadow: var(--elevation-1);
}

.card--compact .card__body {
  padding: var(--space-4);
}

.card__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-4) var(--space-5);
  flex-wrap: wrap;
}

.card__header--divided {
  border-bottom: 1px solid var(--color-border-subtle);
}

.card__titles {
  min-width: 0;
}

.card__title {
  font-size: var(--font-size-l);
  font-weight: var(--font-weight-semibold);
  line-height: var(--line-height-tight);
  margin: 0;
}

.card__description {
  margin: var(--space-1) 0 0;
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
  line-height: var(--line-height-normal);
}

.card__actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex: none;
}

.card__body {
  padding: var(--space-5);
  min-width: 0;
}

/* 卡片头部存在时，body 不再重复上边距 */
.card__header + .card__body {
  padding-top: 0;
}

/* 可交互卡片：整体可点，需配合外层 <button>/<a> 或 @click + tabindex 使用 */
.card--interactive {
  transition:
    border-color var(--duration-instant) var(--curve-standard),
    box-shadow var(--duration-instant) var(--curve-standard),
    transform var(--duration-short) var(--curve-standard);
}

@media (hover: hover) {
  .card--interactive:hover {
    border-color: var(--color-border-control);
    box-shadow: var(--elevation-2);
  }
}

.card--interactive:active {
  transform: scale(var(--scale-press));
}
</style>
