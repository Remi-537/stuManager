<script setup lang="ts">
/**
 * 占位页：承接"尚未交付"的业务模块路由。
 *
 * 为什么需要：模块 1 交付的侧边栏包含全部已授权入口（约 5~25 条，随角色变化）。
 * 若这些入口指向 404，用户会以为系统坏了或自己没权限。占位页如实说明
 * "该模块计划在 Mx 交付"，并给出返回路径 —— 不伪造功能，也不制造错误印象。
 *
 * 本组件**不实现任何业务功能**，符合模块化闸门约束。
 */
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'

const route = useRoute()
const router = useRouter()

const title = computed(() => route.meta.title ?? '功能页')
const module = computed(() => route.meta.module ?? '后续版本')
/** 保留原始查询串（如 ?status=0），交付后页面可直接接管同一筛选 */
const query = computed(() => route.query)
const queryText = computed(() => {
  const entries = Object.entries(query.value)
  if (entries.length === 0) return ''
  return entries.map(([key, value]) => `${key}=${String(value)}`).join(' & ')
})

function goDashboard(): void {
  void router.push('/dashboard')
}
</script>

<template>
  <div class="placeholder">
    <AppPageHeader :title="title" description="该页面尚未交付，当前为导航占位。" />

    <AppCard>
      <div class="placeholder__body">
        <span class="placeholder__icon" aria-hidden="true">
          <AppIcon name="clock" :size="32" />
        </span>
        <div class="placeholder__texts">
          <p class="placeholder__lead">「{{ title }}」计划在 <strong>{{ module }}</strong> 交付。</p>
          <p class="placeholder__desc">
            模块 1 只交付登录页、应用外壳与仪表盘。侧边栏已按你的权限完整呈现，
            点进来可以看到这条入口确实存在、需要哪些权限，但业务功能要等对应模块实现。
          </p>
          <dl v-if="queryText" class="placeholder__params">
            <dt>已保留的筛选参数</dt>
            <dd><code>{{ queryText }}</code></dd>
          </dl>
          <p v-if="route.meta.perm" class="placeholder__perm">
            该页面需要权限点 <code>{{ route.meta.perm }}</code>（你已具备，否则会被拦到「无访问权限」）。
          </p>
        </div>
      </div>

      <template #actions>
        <AppButton variant="primary" icon="dashboard" @click="goDashboard">返回仪表盘</AppButton>
      </template>
    </AppCard>
  </div>
</template>

<style scoped>
.placeholder {
  max-width: 900px;
}

.placeholder__body {
  display: flex;
  gap: var(--space-4);
  align-items: flex-start;
}

.placeholder__icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  flex: none;
  color: var(--color-text-tertiary);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-m);
}

.placeholder__texts {
  min-width: 0;
}

.placeholder__lead {
  margin: 0;
  font-size: var(--font-size-l);
  font-weight: var(--font-weight-medium);
  color: var(--color-text-primary);
}

.placeholder__desc {
  margin: var(--space-2) 0 0;
  font-size: var(--font-size-m);
  color: var(--color-text-secondary);
  line-height: var(--line-height-relaxed);
}

.placeholder__params {
  margin: var(--space-4) 0 0;
  font-size: var(--font-size-s);
}

.placeholder__params dt {
  color: var(--color-text-tertiary);
}

.placeholder__params dd {
  margin: var(--space-1) 0 0;
}

.placeholder__params code,
.placeholder__perm code {
  padding: 1px var(--space-1);
  font-family: var(--font-family-mono);
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-xs);
  overflow-wrap: anywhere;
}

.placeholder__perm {
  margin: var(--space-4) 0 0;
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
  line-height: var(--line-height-normal);
}
</style>
