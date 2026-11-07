<script setup lang="ts">
/**
 * 菜单权限（M2）：选角色 → 勾选菜单树 → 覆盖式授权。
 *
 * 【为什么不用它生成侧边栏】\`/system/menu/tree\` 要求 \`system:role:assign\`，
 *   业务角色没有该权限，因此侧边栏由 router/nav.ts 静态表生成；本页只服务"给角色授权"。
 * 【父子联动】勾父节点 = 勾全部后代；取消子节点后若父节点已无任何已选后代，父节点自动取消，
 *   避免提交出"有菜单无父目录"的半套授权（后端不会替我们补父级）。
 * 【覆盖式】保存即整表替换，空列表会被后端 400 拒绝（防误清空），因此前端也先拦一次。
 */
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AdminWorkspaceHeader from '@/components/admin/AdminWorkspaceHeader.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { fetchMenuTree, fetchRoleMenuIds, saveRoleMenuIds, type MenuNode } from '@/api/endpoints/menu'
import { fetchRoles, type RoleVO } from '@/api/endpoints/role'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'

const route = useRoute()
const toast = useToast()
const { pending: saving, guard } = useSubmitGuard()

const roles = ref<RoleVO[]>([])
const activeRoleId = ref<number | null>(null)
const tree = ref<MenuNode[]>([])
const selected = ref<number[]>([])
const loading = ref(false)
const error = ref<Error | null>(null)

/** 扁平行：便于用一层 v-for 渲染缩进树，同时记录层级与是否有子节点。 */
interface FlatRow {
  id: number
  name: string
  level: number
  type: string
  perms: string | null
  hasChildren: boolean
}

const flatRows = computed<FlatRow[]>(() => {
  const rows: FlatRow[] = []
  const walk = (nodes: MenuNode[], level: number): void => {
    for (const node of nodes) {
      rows.push({
        id: node.id,
        name: node.menuName,
        level,
        type: node.menuType,
        perms: node.perms,
        hasChildren: (node.children?.length ?? 0) > 0,
      })
      if (node.children?.length) walk(node.children, level + 1)
    }
  }
  walk(tree.value, 0)
  return rows
})

/** id → 直接子节点 id 列表（由整棵树推导，避免每次 toggle 重新遍历原树）。 */
const childMap = computed(() => {
  const map = new Map<number, number[]>()
  const walk = (nodes: MenuNode[]): void => {
    for (const node of nodes) {
      map.set(node.id, (node.children ?? []).map((child) => child.id))
      if (node.children?.length) walk(node.children)
    }
  }
  walk(tree.value)
  return map
})

/** 收集全部后代 id（不含自身）。 */
function collectDescendants(id: number): number[] {
  const result: number[] = []
  const stack = [...(childMap.value.get(id) ?? [])]
  while (stack.length > 0) {
    const current = stack.pop() as number
    result.push(current)
    stack.push(...(childMap.value.get(current) ?? []))
  }
  return result
}

/** 父节点若没有任何已选后代则自动取消，保证提交的集合在树上是连通的。 */
function normalize(set: Set<number>): void {
  const rows = [...flatRows.value].reverse()
  for (const row of rows) {
    if (!row.hasChildren) continue
    const descendants = collectDescendants(row.id)
    if (descendants.every((id) => !set.has(id))) set.delete(row.id)
  }
}

function toggle(row: FlatRow, checked: boolean): void {
  const set = new Set(selected.value)
  const affected = [row.id, ...collectDescendants(row.id)]
  for (const id of affected) {
    if (checked) set.add(id)
    else set.delete(id)
  }
  normalize(set)
  selected.value = [...set]
}

function isChecked(id: number): boolean {
  return selected.value.includes(id)
}

function checkedDescCount(row: FlatRow): number {
  return collectDescendants(row.id).filter((id) => selected.value.includes(id)).length
}

function descTotal(row: FlatRow): number {
  return collectDescendants(row.id).length
}

function typeText(type: string): string {
  if (type === 'D') return '目录'
  if (type === 'C') return '菜单'
  if (type === 'F') return '按钮'
  return type
}

async function loadTree(): Promise<void> {
  tree.value = (await fetchMenuTree()) ?? []
}

async function loadChecked(roleId: number): Promise<void> {
  selected.value = (await fetchRoleMenuIds(roleId)) ?? []
}

async function selectRole(roleId: number): Promise<void> {
  if (activeRoleId.value === roleId) return
  activeRoleId.value = roleId
  try {
    await loadChecked(roleId)
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('角色菜单加载失败')
  }
}

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const [roleList] = await Promise.all([fetchRoles(), loadTree()])
    roles.value = roleList ?? []
    // 支持从「角色管理」带 ?roleId= 深链进来直接选中
    const queryRoleId = Number(route.query.roleId)
    const preferred = roles.value.find((role) => role.id === queryRoleId)?.id ?? roles.value[0]?.id ?? null
    if (preferred !== null) {
      activeRoleId.value = preferred
      await loadChecked(preferred)
    }
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('菜单权限加载失败')
  } finally {
    loading.value = false
  }
}

async function save(): Promise<void> {
  await guard(async () => {
    if (activeRoleId.value === null) {
      toast.warning('请先选择角色')
      return
    }
    if (selected.value.length === 0) {
      toast.warning('至少勾选一个菜单，后端会拒绝空授权')
      return
    }
    await saveRoleMenuIds(activeRoleId.value, selected.value)
    toast.success('菜单权限已保存')
  })
}

function levelPad(level: number): string {
  return level === 0 ? '0' : `${level * 1.25}rem`
}

const activeRoleName = computed(
  () => roles.value.find((role) => role.id === activeRoleId.value)?.roleName ?? '未选择角色',
)

const allIds = computed(() => flatRows.value.map((row) => row.id))

function checkAll(): void {
  selected.value = [...allIds.value]
}

function clearAll(): void {
  selected.value = []
}

onMounted(load)
</script>

<template>
  <div class="crud-page">
    <AdminWorkspaceHeader title="菜单权限" description="选择角色后勾选该角色可见的菜单与按钮权限；保存为覆盖式写入。">
      <template #actions>
        <AppButton :loading="saving" :disabled="activeRoleId === null" variant="primary" @click="save">
          保存授权
        </AppButton>
      </template>
    </AdminWorkspaceHeader>

    <AppSkeleton v-if="loading" :lines="6" height="3rem" />
    <AppErrorState v-else-if="error" :error="error" title="菜单权限加载失败" @retry="load" />
    <AppEmptyState v-else-if="!roles.length" icon="role" title="暂无可分配的角色"
      description="请先在「角色管理」创建角色。" />
    <div v-else class="menu-layout">
      <AppCard divided class="menu-roles">
        <template #title>角色</template>
        <ul class="menu-roles__list">
          <li v-for="role in roles" :key="role.id">
            <button type="button" class="menu-roles__item"
              :class="{ 'is-active': role.id === activeRoleId }"
              :aria-current="role.id === activeRoleId ? 'true' : undefined"
              @click="selectRole(role.id)">
              <span>{{ role.roleName }}</span>
              <small>{{ role.roleCode }}</small>
            </button>
          </li>
        </ul>
      </AppCard>

      <AppCard divided class="menu-trees">
        <template #title>菜单树 · {{ activeRoleName }}</template>
        <template #description>已选 {{ selected.length }} 项。父节点勾选会连带全部后代。</template>

        <div class="menu-trees__tools">
          <AppButton size="s" @click="checkAll">全选</AppButton>
          <AppButton size="s" variant="ghost" @click="clearAll">清空</AppButton>
        </div>

        <ul class="menu-tree">
          <li v-for="row in flatRows" :key="row.id" class="menu-tree__row"
            :style="{ paddingLeft: levelPad(row.level) }">
            <label class="crud-check">
              <input type="checkbox" :checked="isChecked(row.id)"
                @change="toggle(row, ($event.target as HTMLInputElement).checked)" />
              <span class="menu-tree__name">{{ row.name }}</span>
              <small class="menu-tree__type">{{ typeText(row.type) }}</small>
              <code v-if="row.perms" class="menu-tree__perms">{{ row.perms }}</code>
              <small v-if="row.hasChildren" class="menu-tree__count">
                已选 {{ checkedDescCount(row) }}/{{ descTotal(row) }}
              </small>
            </label>
          </li>
        </ul>
      </AppCard>
    </div>
  </div>
</template>


<style scoped>
.menu-layout {
  display: grid;
  grid-template-columns: minmax(12rem, 16rem) minmax(0, 1fr);
  gap: var(--space-4);
  align-items: start;
}

@media (max-width: 900px) {
  .menu-layout {
    grid-template-columns: 1fr;
  }
}

.menu-roles__list {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
  padding: 0;
  margin: 0;
  list-style: none;
}

.menu-roles__item {
  display: flex;
  flex-direction: column;
  gap: 2px;
  width: 100%;
  min-height: 2.75rem;
  padding: var(--space-2) var(--space-3);
  text-align: left;
  border-radius: var(--radius-s);
}

.menu-roles__item.is-active {
  color: var(--color-brand);
  font-weight: var(--font-weight-semibold);
  background: var(--color-bg-selected);
}

.menu-roles__item small {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-regular);
}

.menu-trees__tools {
  display: flex;
  gap: var(--space-2);
  margin-bottom: var(--space-3);
}

.menu-tree {
  padding: 0;
  margin: 0;
  list-style: none;
  max-height: 32rem;
  overflow: auto;
}

.menu-tree__row {
  padding-block: 2px;
}

.menu-tree__name {
  font-weight: var(--font-weight-medium);
}

.menu-tree__type {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.menu-tree__perms {
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
  padding: 1px var(--space-1);
  border-radius: var(--radius-xs);
}

.menu-tree__count {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}
</style>
