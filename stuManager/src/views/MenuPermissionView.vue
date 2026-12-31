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
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AdminWorkspaceHeader from '@/components/admin/AdminWorkspaceHeader.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import AppSegmented from '@/components/AppSegmented.vue'
import MenuGraph from '@/components/admin/MenuGraph.vue'
import { fetchMenuTree, fetchRoleMenuIds, saveRoleMenuIds, type MenuNode } from '@/api/endpoints/menu'
import { fetchRoles, type RoleVO } from '@/api/endpoints/role'
import { fetchUserPage, type SysUserVO } from '@/api/endpoints/user'
import { revealRows } from '@/composables/motion'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const toast = useToast()
const user = useUserStore()
const { pending: saving, guard } = useSubmitGuard()

const roles = ref<RoleVO[]>([])
const activeRoleId = ref<number | null>(null)
const tree = ref<MenuNode[]>([])
const selected = ref<number[]>([])
const loading = ref(false)
const pendingRoleId = ref<number | null>(null)
const error = ref<Error | null>(null)
const view = ref<'tree' | 'matrix' | 'star' | 'trace'>(route.query.view === 'matrix' ? 'matrix' : 'tree')
const grants = ref<Record<number, number[]>>({})
const draft = ref<Record<number, number[]>>({})
const graphLoading = ref(false)
const graphError = ref<unknown>(null)
const matrixBody = ref<HTMLTableSectionElement | null>(null)
const accountQuery = ref('')
const accounts = ref<SysUserVO[]>([])
const account = ref<SysUserVO | null>(null)
const accountLoading = ref(false)
const views = computed<{ value: typeof view.value; label: string }[]>(() => [
  { value: 'tree', label: '菜单树' },
  { value: 'matrix', label: '权限矩阵' },
  { value: 'star', label: '菜单星图' },
  ...(user.hasPerm('system:user:list') ? [{ value: 'trace' as const, label: '权限溯源' }] : []),
])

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
  storeDraft()
}

function storeDraft(): void {
  if (activeRoleId.value !== null) draft.value[activeRoleId.value] = selected.value
}

function matrixChecked(roleId: number, menuId: number): boolean {
  return (draft.value[roleId] ?? grants.value[roleId] ?? []).includes(menuId)
}

async function matrixToggle(roleId: number, row: FlatRow, event: Event): Promise<void> {
  const checked = (event.target as HTMLInputElement).checked
  if (roleId !== activeRoleId.value) await selectRole(roleId)
  if (activeRoleId.value === roleId && !error.value) toggle(row, checked)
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
  const ids = grants.value[roleId] ?? (await fetchRoleMenuIds(roleId)) ?? []
  grants.value[roleId] = ids
  activeRoleId.value = roleId
  selected.value = draft.value[roleId] ?? ids
}

async function selectRole(roleId: number): Promise<void> {
  if (activeRoleId.value === roleId || saving.value || loading.value) return
  error.value = null
  pendingRoleId.value = roleId
  loading.value = true
  try {
    await loadChecked(roleId)
    pendingRoleId.value = null
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('角色菜单加载失败')
  } finally {
    loading.value = false
  }
}

async function loadGraph(): Promise<void> {
  if (graphLoading.value || !roles.value.length) return
  graphError.value = null
  const missing = roles.value.filter(role => !grants.value[role.id])
  if (!missing.length) return
  graphLoading.value = true
  try {
    const data = await Promise.all(missing.map(async role => [role.id, await fetchRoleMenuIds(role.id)] as const))
    Object.assign(grants.value, Object.fromEntries(data))
  } catch (cause) {
    graphError.value = cause
  } finally {
    graphLoading.value = false
    await nextTick()
    revealRows(matrixBody.value?.rows ?? [])
  }
}

async function searchAccounts(): Promise<void> {
  if (!accountQuery.value.trim() || accountLoading.value) return
  accountLoading.value = true
  try {
    const page = await fetchUserPage({ keyword: accountQuery.value.trim(), pageSize: 20, pageNum: 1 })
    accounts.value = page.records
    account.value = page.records.length === 1 ? page.records[0] : null
  } catch {
    accounts.value = []
    account.value = null
  } finally {
    accountLoading.value = false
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
      pendingRoleId.value = preferred
      await loadChecked(preferred)
      pendingRoleId.value = null
    }
    if (view.value !== 'tree') await loadGraph()
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('菜单权限加载失败')
  } finally {
    loading.value = false
  }
}

function retry(): void {
  if (pendingRoleId.value === null) void load()
  else void selectRole(pendingRoleId.value)
}

async function save(): Promise<void> {
  if (loading.value || graphLoading.value || error.value) return
  await guard(async () => {
    if (activeRoleId.value === null) {
      toast.warning('请先选择角色')
      return
    }
    if (selected.value.length === 0) {
      toast.warning('至少勾选一个菜单，后端会拒绝空授权')
      return
    }
    const roleId = activeRoleId.value
    await saveRoleMenuIds(roleId, selected.value)
    grants.value[roleId] = selected.value
    delete draft.value[roleId]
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
  storeDraft()
}

function clearAll(): void {
  selected.value = []
  storeDraft()
}

onMounted(load)
watch(view, (value) => { if (value !== 'tree') void loadGraph() })
watch(() => route.query.roleId, value => {
  const id = Number(value)
  if (roles.value.some(role => role.id === id)) void selectRole(id)
})
</script>

<template>
  <div class="crud-page">
    <AdminWorkspaceHeader title="菜单权限" description="选择角色后勾选该角色可见的菜单与按钮权限；保存为覆盖式写入。">
      <template #actions>
        <AppSegmented v-model="view" label="权限视图" :options="views" />
        <AppButton
          v-if="view === 'tree' || view === 'matrix'"
          :loading="saving"
          :disabled="activeRoleId === null || loading || graphLoading || Boolean(error)"
          variant="primary"
          @click="save"
        >
          保存授权
        </AppButton>
      </template>
    </AdminWorkspaceHeader>

    <AppErrorState v-if="error" :error="error" title="菜单权限加载失败" :compact="roles.length > 0" @retry="retry" />
    <AppErrorState v-if="view !== 'tree' && graphError" :error="graphError" compact @retry="loadGraph" />
    <AppSkeleton v-if="loading && !roles.length" :lines="6" height="3rem" />
    <AppEmptyState v-else-if="!roles.length && !error" icon="role" title="暂无可分配的角色" />
    <div v-else-if="roles.length && view === 'tree'" class="menu-layout" :aria-busy="loading">
      <AppCard divided class="menu-roles">
        <template #title>角色</template>
        <ul class="menu-roles__list">
          <li v-for="role in roles" :key="role.id">
            <button type="button" class="menu-roles__item"
              :class="{ 'is-active': role.id === activeRoleId }"
              :aria-current="role.id === activeRoleId ? 'true' : undefined"
              :aria-busy="loading && role.id === pendingRoleId"
              :disabled="loading || saving"
              @click="selectRole(role.id)">
              <span>{{ role.roleName }}</span>
              <small>{{ role.roleCode }}</small>
            </button>
          </li>
        </ul>
      </AppCard>

      <AppCard divided class="menu-trees">
        <template #title>菜单树 · {{ activeRoleName }}</template>
        <template v-if="activeRoleId !== null" #description>已选 {{ selected.length }} 项</template>

        <div class="menu-trees__tools">
          <AppButton size="s" :disabled="loading || saving || activeRoleId === null" @click="checkAll">全选</AppButton>
          <AppButton size="s" variant="ghost" :disabled="loading || saving || activeRoleId === null" @click="clearAll">清空</AppButton>
        </div>

        <ul class="menu-tree">
          <li v-for="row in flatRows" :key="row.id" class="menu-tree__row"
            :style="{ paddingLeft: levelPad(row.level) }">
            <label class="crud-check">
              <input type="checkbox" :checked="isChecked(row.id)"
                :disabled="loading || saving || activeRoleId === null"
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
    <section v-else-if="roles.length && view === 'matrix'" class="advanced-panel m-surface" aria-label="权限矩阵" :aria-busy="loading || graphLoading">
      <div class="advanced-toolbar">
        <strong>{{ activeRoleName }}</strong>
        <span>已选 {{ selected.length }} 项</span>
        <div class="advanced-toolbar__spacer" />
        <AppButton size="s" :disabled="loading || saving || activeRoleId === null" @click="checkAll">全选</AppButton>
        <AppButton size="s" :disabled="loading || saving || activeRoleId === null" variant="ghost" @click="clearAll">清空</AppButton>
      </div>
      <div class="advanced-scroll">
        <table class="advanced-table permission-matrix">
          <thead><tr><th scope="col">菜单与权限</th><th v-for="role in roles" :key="role.id" scope="col">
            <AppButton size="s" :variant="role.id === activeRoleId ? 'primary' : 'ghost'" :disabled="loading || saving || graphLoading" @click="selectRole(role.id)">
              {{ role.roleName }}{{ draft[role.id] ? ' *' : '' }}
            </AppButton>
          </th></tr></thead>
          <tbody ref="matrixBody">
            <tr v-for="row in flatRows" :key="row.id" class="mx-row">
              <th scope="row"><span :style="{ paddingLeft: levelPad(row.level) }">{{ row.name }}</span></th>
              <td v-for="role in roles" :key="role.id" :class="{ 'matrix-active': role.id === activeRoleId }">
                <input
                  v-if="grants[role.id]"
                  type="checkbox"
                  :aria-label="`${role.roleName} · ${row.name}`"
                  :checked="matrixChecked(role.id, row.id)"
                  :disabled="loading || saving || graphLoading"
                  @change="matrixToggle(role.id, row, $event)"
                />
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
    <div v-else-if="roles.length" class="advanced-page" :aria-busy="loading || graphLoading">
      <form v-if="view === 'trace'" class="advanced-toolbar" @submit.prevent="searchAccounts">
        <label class="advanced-filter"><span class="visually-hidden">账号关键词</span><input v-model="accountQuery" required type="search" placeholder="账号、姓名或学工号" /></label>
        <AppButton type="submit" variant="primary" :loading="accountLoading">查询账号</AppButton>
        <div class="advanced-toolbar">
          <AppButton
            v-for="candidate in accounts"
            :key="candidate.id"
            size="s"
            :variant="candidate.id === account?.id ? 'primary' : 'secondary'"
            @click="account = candidate"
          >{{ candidate.realName || candidate.username }} · {{ candidate.username }}</AppButton>
        </div>
      </form>
      <MenuGraph :tree="tree" :roles="roles" :grants="grants" :account="account" :trace="view === 'trace'" />
    </div>
  </div>
</template>


<style scoped>
.permission-matrix :is(th, td):not(:first-child) { text-align: center; }
.permission-matrix :is(th, td):first-child { position: sticky; inset-inline-start: 0; background: var(--surface-solid); }
.permission-matrix .matrix-active { background: var(--blue-soft); }
.permission-matrix input { width: 17px; height: 17px; accent-color: var(--blue); }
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
