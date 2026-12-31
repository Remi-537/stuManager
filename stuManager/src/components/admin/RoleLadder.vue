<script setup lang="ts">
import { computed, ref, watch } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import RelationGraph, { type GraphNode } from '@/components/charts/RelationGraph.vue'
import type { RoleVO } from '@/api/endpoints/role'
import { fetchUserPage, type SysUserVO } from '@/api/endpoints/user'
import { usePagedList } from '@/composables/usePagedList'
import { useUserStore } from '@/stores/user'

const props = defineProps<{ roles: RoleVO[]; canAssign: boolean }>()
const emit = defineEmits<{ members: [role: RoleVO]; assign: [role: RoleVO] }>()
const user = useUserStore()
const size = ref({ w: 0, h: 0 })
const selection = ref<number | null>(null)
const displayedRole = ref<number | null>(null)
const ordered = computed(() => [...props.roles].sort((a, b) => (a.sort ?? 0) - (b.sort ?? 0) || a.id - b.id))
const selected = computed(() => ordered.value.find(role => role.id === selection.value) ?? ordered.value[0])
const canViewMembers = computed(() => user.hasPerm('system:user:list'))
const nodes = computed<GraphNode[]>(() => {
  const width = Math.max(size.value.w, ordered.value.length * 132 + 52)
  return ordered.value.map((role, index, all) => {
    const p = all.length < 2 ? 0.5 : index / (all.length - 1)
    return {
      id: String(role.id), label: role.roleName, sub: role.roleCode, kind: 'slab', size: 124,
      cat: index % 5 + 1, x: 80 + p * (width - 160), y: 120 + p * (Math.max(360, size.value.h) - 200),
      tone: role.status === 1 ? 'off' : undefined, delay: Math.min(index * 0.07, 0.8),
    }
  })
})
const { rows, total, pageNum, pageSize, loading, error, load, search, go, resize } = usePagedList(
  (pageNum, pageSize) => selected.value && canViewMembers.value
    ? fetchUserPage({ roleCode: selected.value.roleCode, pageNum, pageSize }, { silent: true })
    : Promise.resolve({ total: 0, records: [] as SysUserVO[] }),
)
watch(() => selected.value?.id, search, { immediate: true })
watch(rows, () => { displayedRole.value = selected.value?.id ?? null })
</script>

<template>
  <div v-if="selected" class="role-ladder">
    <RelationGraph
      v-model:size="size"
      class="role-ladder__stage"
      variant="stage"
      label="角色阶梯"
      pannable
      :nodes="nodes"
      :links="[]"
      :active-id="String(selected.id)"
      @select="selection = Number($event.id)"
    />
    <section class="advanced-panel m-surface" :aria-busy="loading">
      <div class="advanced-toolbar">
        <h3>{{ selected.roleName }}</h3>
        <code>{{ selected.roleCode }}</code>
        <div class="advanced-toolbar__spacer" />
        <AppButton v-if="canAssign" size="s" @click="emit('assign', selected)">菜单权限</AppButton>
        <AppButton v-if="canViewMembers" size="s" @click="emit('members', selected)">用户列表</AppButton>
      </div>
      <AppErrorState v-if="error" compact :error="error" @retry="load" />
      <AppSkeleton v-else-if="loading && selected.id !== displayedRole" />
      <AppEmptyState v-else-if="canViewMembers && !rows.length" title="暂无成员" compact />
      <ul v-else-if="canViewMembers" class="role-ladder__people">
        <li v-for="member in rows" :key="member.id"><strong>{{ member.realName || member.username }}</strong><small>{{ member.username }}</small></li>
      </ul>
      <AppPagination v-if="total" :page-num="pageNum" :page-size="pageSize" :total="total" :disabled="loading" @update:page-num="go" @update:page-size="resize" />
    </section>
  </div>
</template>

<style scoped>
.role-ladder { display: grid; gap: 14px; }
.role-ladder__stage { height: clamp(380px, 61dvh, 640px); }
.role-ladder h3 { margin: 0; }
.role-ladder__people { display: flex; flex-wrap: wrap; gap: 8px; margin: 12px 0; padding: 0; list-style: none; }
.role-ladder__people li { display: grid; padding: 6px 12px; border-radius: var(--r-sm); background: var(--groove-bg); }
.role-ladder__people small { color: var(--ink-muted); }
</style>
