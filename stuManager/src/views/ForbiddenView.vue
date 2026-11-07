<script setup lang="ts">
/**
 * 无访问权限（403）。
 *
 * 与"空数据"明确区分：这里说明**是权限问题**，而不是"没有数据"。
 * 与"未登录"也区分：用户已经登录（外壳仍在），只是这个功能点不可用。
 *
 * 若从守卫带入了 `from` 参数，则回显被拦截的地址，便于用户判断是否点错了入口。
 */
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppIcon from '@/components/AppIcon.vue'
import AdminWorkspaceHeader from '@/components/admin/AdminWorkspaceHeader.vue'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const blockedPath = computed(() => {
  const from = route.query.from
  return typeof from === 'string' ? from : ''
})

const roleText = computed(() => (userStore.roles.length ? userStore.roles.join('、') : '（未分配角色）'))
</script>

<template>
  <div class="forbidden">
    <AdminWorkspaceHeader title="无访问权限" description="你的账号已登录，但没有访问该功能的权限。" />

    <AppCard>
      <div class="forbidden__body">
        <span class="forbidden__icon" aria-hidden="true">
          <AppIcon name="forbidden" :size="32" />
        </span>
        <div class="forbidden__texts">
          <p class="forbidden__lead">这不是数据为空，而是权限不足。</p>
          <p class="forbidden__desc">
            当前账号角色：<strong>{{ roleText }}</strong>。
            系统按角色与数据范围控制可访问的功能（例如辅导员只能看本班、学生只能看本人）。
          </p>
          <p v-if="blockedPath" class="forbidden__path">
            被拒绝的地址：<code>{{ blockedPath }}</code>
          </p>
          <p class="forbidden__desc">
            如果你认为自己的权限配置有误，请联系学院管理员或系统管理员调整角色。
          </p>
        </div>
      </div>

      <template #actions>
        <AppButton variant="primary" icon="dashboard" @click="router.replace('/dashboard')">
          返回仪表盘
        </AppButton>
      </template>
    </AppCard>
  </div>
</template>

<style scoped>
.forbidden {
  max-width: 760px;
}

.forbidden__body {
  display: flex;
  gap: var(--space-4);
  align-items: flex-start;
}

.forbidden__icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  flex: none;
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
  border-radius: var(--radius-m);
}

.forbidden__texts {
  min-width: 0;
}

.forbidden__lead {
  margin: 0;
  font-size: var(--font-size-l);
  font-weight: var(--font-weight-medium);
  color: var(--color-text-primary);
}

.forbidden__desc {
  margin: var(--space-2) 0 0;
  font-size: var(--font-size-m);
  color: var(--color-text-secondary);
  line-height: var(--line-height-relaxed);
}

.forbidden__path {
  margin: var(--space-3) 0 0;
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
}

.forbidden__path code {
  padding: 1px var(--space-1);
  font-family: var(--font-family-mono);
  font-size: var(--font-size-xs);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-xs);
  overflow-wrap: anywhere;
}
</style>
