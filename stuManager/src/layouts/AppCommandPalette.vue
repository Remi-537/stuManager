<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import AppIcon from '@/components/AppIcon.vue'
import AppSheet from '@/components/AppSheet.vue'
import { gsap, slideThumb } from '@/composables/motion'
import { resolveNavSections, type NavContext } from '@/router/nav'
import { useUserStore } from '@/stores/user'

const props = defineProps<{ open: boolean }>()
const emit = defineEmits<{ close: [] }>()
const router = useRouter()
const user = useUserStore()
const keyword = ref('')
const active = ref(0)
const results = ref<HTMLElement | null>(null)
const thumb = ref<HTMLElement | null>(null)
const query = ref<HTMLInputElement | null>(null)
const context = computed<NavContext>(() => ({
  isStudent: user.isStudent,
  isOrgManager: user.isOrgManager,
  hasPerm: user.hasPerm,
}))
const items = computed(() => resolveNavSections(context.value).flatMap(section => {
  return section.items.map(item => ({
    key: item.key,
    label: item.label(context.value),
    to: item.to(context.value),
    icon: item.icon,
    section: section.title,
  }))
}).filter(item => `${item.label} ${item.section ?? ''} ${item.to}`.toLowerCase().includes(keyword.value.trim().toLowerCase())))

function syncThumb(instant = false): void {
  if (!props.open) return
  const target = results.value?.querySelector<HTMLElement>(`[data-index="${active.value}"]`) ?? null
  slideThumb(thumb.value, target, 'y', instant)
}

watch(() => props.open, async (open) => {
  if (!open) {
    if (thumb.value) gsap.killTweensOf(thumb.value)
    return
  }
  keyword.value = ''
  active.value = 0
  await nextTick()
  query.value?.focus()
  syncThumb(true)
})
watch(keyword, async () => {
  active.value = 0
  await nextTick()
  syncThumb(true)
})

function choose(index: number): void {
  const item = items.value[index]
  if (!item) return
  emit('close')
  void router.push(item.to)
}

function navigate(event: KeyboardEvent): void {
  const step = event.key === 'ArrowDown' ? 1 : event.key === 'ArrowUp' ? -1 : 0
  if (!step || !items.value.length) return
  event.preventDefault()
  active.value = (active.value + step + items.value.length) % items.value.length
  results.value?.querySelector<HTMLElement>(`[data-index="${active.value}"]`)?.scrollIntoView({ block: 'nearest' })
  syncThumb()
}
</script>

<template>
  <Teleport to="body">
    <AppSheet :open="open" title="快速导航" @close="emit('close')">
      <div class="command" @keydown="navigate">
        <form class="command__form" @submit.prevent="choose(active)">
          <AppIcon name="search" :size="18" />
          <input
            ref="query"
            v-model="keyword"
            type="search"
            placeholder="搜索页面"
            aria-label="搜索页面"
            autocomplete="off"
          />
        </form>
        <div v-if="items.length" ref="results" class="command__results">
          <span ref="thumb" class="command__thumb m-pill" aria-hidden="true" />
          <button
            v-for="(item, index) in items"
            :key="item.key"
            type="button"
            class="command__item"
            :data-index="index"
            :class="{ 'command__item--active': index === active }"
            @pointerenter="active = index; syncThumb()"
            @focus="active = index; syncThumb()"
            @click="choose(index)"
          >
            <AppIcon :name="item.icon" :size="17" />
            <span>{{ item.label }}</span>
            <small v-if="item.section">{{ item.section }}</small>
          </button>
        </div>
        <p v-else class="command__empty" role="status">没有匹配的页面</p>
      </div>
    </AppSheet>
  </Teleport>
</template>

<style scoped>
.command { display: grid; gap: 12px; }

.command__form {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 12px;
  background: var(--input-bg);
  border: 1px solid var(--line-strong);
  border-radius: var(--r-sm);
}

.command__form input {
  flex: 1;
  min-width: 0;
  padding: 10px 0;
  border: 0;
  color: var(--ink);
  background: transparent;
}

.command__results {
  position: relative;
  max-height: min(360px, 48dvh);
  overflow: auto;
  padding: 4px;
}

.command__thumb {
  position: absolute;
  inset: 0 4px auto;
  pointer-events: none;
  border-radius: var(--r-xs);
}

.command__item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 10px;
  color: var(--ink-muted);
  text-align: start;
  cursor: pointer;
}

.command__item--active { color: var(--blue); }
.command__item small { margin-inline-start: auto; }
.command__empty { color: var(--ink-muted); }
</style>
