<script setup lang="ts">
import { computed, ref, watch } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import RelationGraph, { type GraphLink, type GraphNode } from '@/components/charts/RelationGraph.vue'
import type { MenuNode } from '@/api/endpoints/menu'
import type { RoleVO } from '@/api/endpoints/role'
import type { SysUserVO } from '@/api/endpoints/user'

const props = defineProps<{
  tree: MenuNode[]
  roles: RoleVO[]
  grants: Record<number, number[]>
  account?: SysUserVO | null
  trace?: boolean
}>()
const selectedId = ref<number | null>(null)
const size = ref({ w: 0, h: 0 })
const byId = computed(() => {
  const out = new Map<number, MenuNode>()
  function walk(nodes: MenuNode[]): void {
    for (const node of nodes) {
      out.set(node.id, node)
      if (node.children?.length) walk(node.children)
    }
  }
  walk(props.tree)
  return out
})
const selected = computed(() => selectedId.value === null ? undefined : byId.value.get(selectedId.value))
const authorized = computed(() => props.roles.filter(role => {
  if (!selected.value || !props.grants[role.id]?.includes(selected.value.id)) return false
  return !props.trace || (role.status === 0 && props.account?.roles?.includes(role.roleCode))
}))
const scene = computed(() => {
  const width = Math.max(480, size.value.w)
  const height = Math.max(400, size.value.h)
  const cx = width * 0.5
  const cy = height * 0.48
  const nodes: GraphNode[] = []
  const links: GraphLink[] = []
  if (!selected.value) {
    nodes.push({
      id: 'root', x: cx, y: cy, size: 72, label: props.trace ? props.account?.username ?? '权限' : '导航',
      count: byId.value.size, kind: 'core', interactive: false, float: true,
    })
    const roots = props.trace
      ? props.tree.filter(menu => subtreeGrants(menu).some(id => accountGrants.value.has(id)))
      : props.tree
    roots.forEach((node, index) => {
      const angle = index * 2 * Math.PI / Math.max(roots.length, 1) - Math.PI / 2
      const id = `m:${node.id}`
      const cat = index % 5 + 1
      nodes.push({
        id, kind: 'hub', x: cx + Math.cos(angle) * width * 0.32, y: cy + Math.sin(angle) * height * 0.32,
        cat, icon: 'menu', size: 66, label: node.menuName, count: node.children?.length,
        from: 'root', delay: Math.min(index * 0.06, 0.5), float: true,
      })
      links.push({ a: 'root', b: id, cat, flow: 'forward' })
    })
    return { nodes, links }
  }
  const current = selected.value
  const from = `m:${current.id}`
  const descendants = (current.children ?? []).filter(menu => !props.trace || subtreeGrants(menu).some(id => accountGrants.value.has(id)))
  nodes.push({
    id: from, kind: 'hub', x: cx, y: cy, size: 74, label: current.menuName,
    sub: current.perms ?? current.path ?? undefined, icon: 'menu', interactive: false,
  })
  descendants.forEach((node, index) => {
    const id = `m:${node.id}`
    nodes.push({
      id, kind: 'item', align: 'left', x: width * 0.68,
      y: 90 + index * 38, label: node.menuName, cat: index % 5 + 1, from, delay: Math.min(index * 0.035, 0.6),
    })
    links.push({ a: from, b: id, flow: 'forward' })
  })
  authorized.value.forEach((role, index) => {
    const id = `r:${role.id}`
    nodes.push({
      id, kind: 'item', align: 'right', x: width * 0.31, y: 100 + index * 44,
      label: role.roleName, sub: role.roleCode, from, icon: 'role', interactive: false,
      tone: role.status === 1 ? 'off' : undefined,
    })
    links.push({ a: id, b: from, flow: 'forward' })
  })
  return { nodes, links }
})

const accountGrants = computed(() => new Set(props.account?.status === 1 ? [] : props.roles
  .filter(role => role.status === 0 && props.account?.roles?.includes(role.roleCode))
  .flatMap(role => props.grants[role.id] ?? [])))

function subtreeGrants(node: MenuNode): number[] {
  return [node.id, ...(node.children ?? []).flatMap(subtreeGrants)]
}

function select(node: GraphNode): void {
  if (node.id.startsWith('m:')) selectedId.value = Number(node.id.slice(2))
}

function back(): void {
  const parentId = selected.value?.parentId
  selectedId.value = parentId && byId.value.has(parentId) ? parentId : null
}

watch(() => [props.account?.id, props.trace], () => { selectedId.value = null })
</script>

<template>
  <AppEmptyState v-if="!tree.length" title="暂无菜单" />
  <AppEmptyState v-else-if="trace && !account" title="请选择要溯源的账号" icon="user" />
  <AppEmptyState v-else-if="trace && !accountGrants.size" title="该账号暂无菜单授权" icon="role" />
  <div v-else class="menu-graph">
    <RelationGraph
      v-model:size="size"
      class="menu-graph__stage"
      variant="stage"
      :label="trace ? '权限溯源' : '菜单星图'"
      :nodes="scene.nodes"
      :links="scene.links"
      pannable
      @select="select"
      @back="back"
    >
      <template #tl>
        <AppButton v-if="selected" size="s" @click="back">上一级</AppButton>
      </template>
    </RelationGraph>
    <aside v-if="selected" class="advanced-panel m-surface">
      <strong>{{ selected.menuName }}</strong>
      <p v-if="selected.perms"><code>{{ selected.perms }}</code></p>
      <div class="advanced-toolbar">
        <span v-for="role in authorized" :key="role.id">{{ role.roleName }}{{ role.status === 1 ? '（停用）' : '' }}</span>
        <span v-if="!authorized.length">无角色授权</span>
      </div>
    </aside>
  </div>
</template>

<style scoped>
.menu-graph { display: grid; gap: 12px; min-width: 0; }
.menu-graph__stage { height: clamp(400px, 66dvh, 700px); }
</style>
