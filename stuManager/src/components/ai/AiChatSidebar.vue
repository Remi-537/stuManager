<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'

import AiChatIcon from './AiChatIcon.vue'
import type { AiHistorySummary } from '@/api/endpoints/ai'

const props = defineProps<{ sessions: AiHistorySummary[]; activeId: string | null }>()
const emit = defineEmits<{
  newChat: []; toggle: []; settings: []; select: [id: string]
  rename: [id: string, title: string]; remove: [id: string]
}>()
const menu = ref<string | null>(null)
const editing = ref<string | null>(null)
const editText = ref('')
const editor = ref<HTMLInputElement | null>(null)
const setEditor = (element: unknown): void => {
  if (element instanceof HTMLInputElement) editor.value = element
}

const groups = computed(() => {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const yesterday = new Date(today)
  yesterday.setDate(today.getDate() - 1)
  const week = new Date(today)
  week.setDate(today.getDate() - 7)
  const sections = new Map<string, AiHistorySummary[]>()
  for (const session of props.sessions) {
    const group = session.updatedAt >= +today ? '今天'
      : session.updatedAt >= +yesterday ? '昨天' : session.updatedAt >= +week ? '最近 7 天' : '更早'
    const items = sections.get(group) ?? []
    items.push(session)
    sections.set(group, items)
  }
  return sections
})

async function edit(session: AiHistorySummary): Promise<void> {
  menu.value = null
  editing.value = session.id
  editText.value = session.title
  await nextTick()
  editor.value?.select()
}

function save(id: string): void {
  if (editing.value !== id) return
  editing.value = null
  if (editText.value.trim()) emit('rename', id, editText.value.trim())
}
</script>

<template>
  <aside class="reference-sider" aria-label="对话历史" @keydown.esc.stop="menu = null">
    <div class="reference-sider__top">
      <div class="reference-sider__name">聊天记录</div>
      <button type="button" class="reference-icon-button" aria-label="关闭聊天记录" title="关闭聊天记录" @click="emit('toggle')">
        <AiChatIcon name="close" />
      </button>
    </div>
    <button type="button" class="reference-sider__new" @click="menu = null; emit('newChat')">
      <AiChatIcon name="newChat" />开启新对话
    </button>
    <div class="reference-sider__list">
      <section v-for="[title, items] in groups" :key="title">
        <div class="reference-sider__date">{{ title }}</div>
        <div v-for="session in items" :key="session.id" class="reference-sider__item" :class="{ active: activeId === session.id }">
          <input
            v-if="editing === session.id" :ref="setEditor" v-model="editText" aria-label="重命名对话" maxlength="96"
            @blur="save(session.id)" @keydown.enter.prevent="!$event.isComposing && save(session.id)" @keydown.esc.stop="editing = null"
          />
          <template v-else>
            <button type="button" class="reference-sider__session" @click="menu = null; emit('select', session.id)">
              {{ session.title || '未命名对话' }}
            </button>
            <button
              type="button" class="reference-icon-button reference-sider__more"
              aria-label="更多" :aria-expanded="menu === session.id"
              @click="menu = menu === session.id ? null : session.id"
            ><AiChatIcon name="more" /></button>
            <div v-if="menu === session.id" class="reference-sider__menu">
              <button type="button" @click="edit(session)"><AiChatIcon name="edit" />重命名</button>
              <button type="button" class="danger" @click="menu = null; emit('remove', session.id)"><AiChatIcon name="trash" />删除</button>
            </div>
          </template>
        </div>
      </section>
    </div>
    <div class="reference-sider__bottom">
      <button type="button" @click="menu = null; emit('settings')"><AiChatIcon name="settings" />设置</button>
    </div>
  </aside>
</template>

<style scoped>
.reference-sider {
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
  box-sizing: border-box;
  width: 261px;
  height: 100%;
  padding: 6px 12px 0;
  border-right: 1px solid var(--dsw-alias-border-l1);
  background: var(--dsw-specific-sidebar-fill);
}
.reference-sider__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  height: 48px;
  padding: 15px 0 10px 4px;
  margin-bottom: 16px;
  flex-shrink: 0;
}
.reference-sider__name {
  padding-left: 4px;
  color: var(--dsw-alias-brand-primary);
  font-size: 20px;
  line-height: 22px;
  font-weight: 600;
}
.reference-sider__new {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  flex-shrink: 0;
  width: 100%;
  height: 40px;
  border-radius: 100px;
  border: 1px solid transparent;
  background: var(--dsw-alias-button-elevated-fill);
  color: var(--dsw-alias-label-primary);
  font-weight: 500;
  box-shadow: 0 -2px 2px #4868b20a, 0 2px 2px #6a6f7517, 0 1px 2px #4868b214;
}
.reference-sider__new :deep(svg) { width: 16px; height: 16px; }
.reference-sider__list { flex: 1; min-height: 0; overflow-y: auto; margin-top: 24px; }
.reference-sider__list section { padding-top: 4px; }
.reference-sider__list section + section { margin-top: 16px; }
.reference-sider__date {
  position: sticky;
  top: 0;
  padding: 2px 10px;
  background: var(--dsw-specific-sidebar-fill);
  color: var(--dsw-alias-label-tertiary);
  font-size: 12px;
  line-height: 18px;
}
.reference-sider__item { position: relative; display: flex; align-items: center; height: 40px; border-radius: 12px; }
.reference-sider__item:hover { background: var(--dsw-specific-sidebar-nav-item-hover); }
.reference-sider__item.active { background: var(--dsw-specific-sidebar-nav-item-active-accent); color: var(--dsw-alias-brand-text); }
.reference-sider__session { flex: 1; min-width: 0; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; text-align: left; padding: 0 10px; height: 100%; color: inherit; border: 0; background: transparent; }
.reference-sider__more { margin-right: 6px; opacity: 0; }
.reference-sider__item:hover .reference-sider__more, .active .reference-sider__more, .reference-sider__more:focus-visible { opacity: 1; }
.reference-sider__item input { min-width: 0; width: 100%; margin: 0 8px; }
.reference-sider__menu { position: absolute; top: 35px; right: 4px; z-index: 2; padding: 4px; min-width: 110px; border-radius: 10px; border: 1px solid var(--dsw-alias-border-l2); background: var(--dsw-alias-bg-base); box-shadow: 0 4px 16px #0002; }
.reference-sider__menu button { display: flex; align-items: center; gap: 8px; width: 100%; border: 0; background: transparent; border-radius: 6px; padding: 7px; text-align: left; }
.reference-sider__menu button:hover { background: var(--dsw-alias-interactive-bg-hover); }
.reference-sider__menu .danger { color: var(--dsw-alias-state-error-primary); }
.reference-sider__bottom { display: flex; height: 64px; flex-shrink: 0; }
.reference-sider__bottom > button { display: flex; align-items: center; gap: 12px; width: 100%; border: 0; padding: 10px 14px; margin: auto 0; border-radius: 12px; background: transparent; text-align: left; }
.reference-sider__bottom > button:hover { background: var(--dsw-specific-sidebar-nav-item-hover); }
@media (max-width: 767px) {
  .reference-sider { width: 300px; max-width: calc(100vw - 48px); }
  .reference-sider__list { margin-top: 16px; }
  .reference-sider__date { padding: 4px 10px 3px; font-size: 14px; line-height: 22px; }
}
</style>
