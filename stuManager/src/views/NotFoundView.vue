<script setup lang="ts">
/**
 * 页面不存在（404）。
 *
 * 注意后端语义：接口的 404 是"资源不存在"，且**跨院、非本人与真正不存在返回同样的 404 文案**
 * （防探测设计）。因此这里只说"地址不存在"，不暗示"记录被删除"，也不建议用户反复重试。
 */
import { computed } from 'vue'
import { useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'

const router = useRouter()

const currentUrl = computed(() => (typeof window === 'undefined' ? '' : window.location.hash.slice(1)))
</script>

<template>
  <div class="notfound">
    <AppPageHeader title="页面不存在" description="该地址没有对应的页面或记录。" />

    <AppCard>
      <div class="notfound__body">
        <span class="notfound__icon" aria-hidden="true">
          <AppIcon name="compass" :size="32" />
        </span>
        <div class="notfound__texts">
          <p class="notfound__lead">请检查地址是否完整。</p>
          <p class="notfound__desc">
            可能的原因：链接被手工截断、书签已过期，或该记录不在你的数据范围内。
            系统对"跨院 / 非本人"与"确实不存在"返回相同提示，因此无法从此处判断具体原因。
          </p>
          <p v-if="currentUrl" class="notfound__path">
            当前地址：<code>{{ currentUrl }}</code>
          </p>
        </div>
      </div>

      <template #actions>
        <AppButton variant="primary" icon="dashboard" @click="router.replace('/dashboard')">
          返回仪表盘
        </AppButton>
        <AppButton icon="chevronLeft" @click="router.back()">返回上一页</AppButton>
      </template>
    </AppCard>
  </div>
</template>

<style scoped>
.notfound {
  max-width: 760px;
}

.notfound__body {
  display: flex;
  gap: var(--space-4);
  align-items: flex-start;
}

.notfound__icon {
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

.notfound__texts {
  min-width: 0;
}

.notfound__lead {
  margin: 0;
  font-size: var(--font-size-l);
  font-weight: var(--font-weight-medium);
  color: var(--color-text-primary);
}

.notfound__desc {
  margin: var(--space-2) 0 0;
  font-size: var(--font-size-m);
  color: var(--color-text-secondary);
  line-height: var(--line-height-relaxed);
}

.notfound__path {
  margin: var(--space-3) 0 0;
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
}

.notfound__path code {
  padding: 1px var(--space-1);
  font-family: var(--font-family-mono);
  font-size: var(--font-size-xs);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-xs);
  overflow-wrap: anywhere;
}
</style>
