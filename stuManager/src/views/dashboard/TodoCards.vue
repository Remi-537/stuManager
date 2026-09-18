<script setup lang="ts">
/**
 * 仪表盘待办卡。
 *
 * 【"数字要能对上列表 total"的诚实处理】
 * 后端 `/dashboard/summary` 的待办口径与列表接口口径**并非处处一致**（已实测），
 * 因此每张卡都带 `matchNote`，明确告诉用户"点进去后列表条数与这里是否一致、
 * 不一致的原因是什么"。绝不静默地把对不上的数字摆在那里。
 *
 * 每张卡点击后进入对应列表页并**携带相同筛选**：
 *   辅导员   → /approve?status=1（待辅导员审批）
 *   院长/书记 → /approve?status=2（待书记审批）
 *   管理员   → /approve?todo=pending（= status 1 与 2 两个列表之和）
 *   学生     → /leave（我的请假；该接口无 status 过滤参数，故条数会更多）
 *
 * 卡整体是 `<RouterLink>`（原生链接语义：可中键新标签打开、可复制地址）。
 */
import { RouterLink } from 'vue-router'

import AppCard from '@/components/AppCard.vue'
import AppIcon from '@/components/AppIcon.vue'
import type { TodoCardItem } from './types'

defineProps<{ cards: TodoCardItem[] }>()
</script>

<template>
  <ul class="todos">
    <li v-for="card in cards" :key="card.key" class="todos__item">
      <RouterLink class="todos__link" :to="card.to">
        <AppCard interactive>
          <div class="todos__head">
            <span class="todos__icon" aria-hidden="true">
              <AppIcon :name="card.icon" :size="20" />
            </span>
            <span class="todos__label">{{ card.label }}</span>
            <AppIcon class="todos__chevron" name="chevronRight" :size="18" />
          </div>
          <p class="todos__value">{{ card.value }}</p>
          <p class="todos__note">{{ card.matchNote }}</p>
          <p v-if="card.limitNote" class="todos__limit">{{ card.limitNote }}</p>
        </AppCard>
      </RouterLink>
    </li>
  </ul>
</template>

<style scoped>
.todos {
  display: grid;
  /* 下限用 rem：随"默认字号"放大而变大，200% 文本缩放下自动降列 */
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 16rem), 1fr));
  gap: var(--space-4);
  margin: 0;
  padding: 0;
  list-style: none;
}

.todos__item {
  min-width: 0;
}

.todos__link {
  display: block;
  height: 100%;
  border-radius: var(--radius-m);
}

/* 链接获得键盘焦点时，焦点环画在卡片外沿，界面上能看清"整卡可点" */
.todos__link:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
}

.todos__head {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.todos__icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  flex: none;
  color: var(--color-brand);
  background: var(--color-brand-weak);
  border-radius: var(--radius-s);
}

.todos__label {
  flex: 1 1 auto;
  min-width: 0;
  font-size: var(--font-size-m);
  font-weight: var(--font-weight-medium);
  color: var(--color-text-primary);
}

.todos__chevron {
  flex: none;
  color: var(--color-text-tertiary);
}

.todos__value {
  margin: var(--space-3) 0 0;
  font-size: var(--font-size-2xl);
  font-weight: var(--font-weight-semibold);
  line-height: var(--line-height-tight);
  color: var(--color-text-primary);
  font-variant-numeric: tabular-nums;
}

.todos__note {
  margin: var(--space-2) 0 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
  line-height: var(--line-height-normal);
  overflow-wrap: anywhere;
}

.todos__limit {
  margin: var(--space-2) 0 0;
  padding: var(--space-2);
  font-size: var(--font-size-xs);
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
  border-radius: var(--radius-xs);
  line-height: var(--line-height-normal);
  overflow-wrap: anywhere;
}
</style>
