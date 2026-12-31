<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSegmented from '@/components/AppSegmented.vue'
import AppSheet from '@/components/AppSheet.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { createConfig, fetchConfigPage, removeConfig, updateConfig, type SystemConfigVO } from '@/api/endpoints/config'
import { floatBarEnter, floatBarLeave, revealCascade, revealRows } from '@/composables/motion'
import { useConfirm } from '@/composables/useConfirm'
import { usePagedList } from '@/composables/usePagedList'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'

const user = useUserStore()
const confirm = useConfirm()
const toast = useToast()
const view = ref<'panel' | 'table'>('panel')
const views = [{ value: 'panel', label: '面板' }, { value: 'table', label: '表格' }] as const
const keyword = ref('')
const editor = ref(false)
const saving = ref(false)
const committing = ref(false)
const body = ref<HTMLElement | null>(null)
const table = ref<HTMLTableSectionElement | null>(null)
const drafts = reactive(new Map<number, { row: SystemConfigVO; value: string }>())
const failed = reactive(new Set<number>())
const form = reactive({ id: undefined as number | undefined, configKey: '', configValue: '', remark: '' })
const canEdit = computed(() => user.hasPerm('system:config:update'))
const { rows, total, pageNum, pageSize, loading, settled, error, load, search, go, resize } = usePagedList(
  (pageNum, pageSize) => fetchConfigPage({ pageNum, pageSize, keyword: keyword.value.trim() || undefined }),
)
const groups = computed(() => {
  const group = new Map<string, SystemConfigVO[]>()
  for (const row of rows.value) {
    const name = row.configKey.includes('.') ? row.configKey.split('.')[0] : '通用'
    const items = group.get(name) ?? []
    items.push(row)
    group.set(name, items)
  }
  return [...group.entries()]
})
const secret = (key: string) => /pass(word)?|secret|token|api[-_.]?key|private[-_.]?key/i.test(key)
const displayValue = (row: SystemConfigVO) => secret(row.configKey) ? '••••••' : row.configValue

function openEditor(row?: SystemConfigVO): void {
  Object.assign(form, {
    id: row?.id,
    configKey: row?.configKey ?? '',
    configValue: row?.configValue ?? '',
    remark: row?.remark ?? '',
  })
  editor.value = true
}

async function save(): Promise<void> {
  if (saving.value) return
  saving.value = true
  try {
    const data = { configKey: form.configKey.trim(), configValue: form.configValue, remark: form.remark.trim() }
    if (form.id !== undefined) {
      await updateConfig(form.id, data)
      drafts.delete(form.id)
    } else {
      await createConfig(data)
    }
    toast.success('参数已保存')
    editor.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function remove(row: SystemConfigVO): Promise<void> {
  if (!await confirm.ask({
    title: '删除参数', message: `确认删除「${row.configKey}」？`, tone: 'danger', confirmText: '删除',
  })) return
  await removeConfig(row.id)
  drafts.delete(row.id)
  await load()
}

function change(row: SystemConfigVO, event: Event): void {
  const value = (event.target as HTMLInputElement).value
  if (value === row.configValue) drafts.delete(row.id)
  else drafts.set(row.id, { row, value })
  failed.delete(row.id)
}

async function saveDrafts(): Promise<void> {
  if (committing.value || !drafts.size) return
  if ([...drafts.values()].some(draft => !draft.value.trim())) {
    toast.error('参数值不能为空')
    return
  }
  committing.value = true
  try {
    for (const [id, { row, value }] of drafts) {
      try {
        await updateConfig(id, { configKey: row.configKey, configValue: value, remark: row.remark ?? '' })
        drafts.delete(id)
        failed.delete(id)
      } catch {
        failed.add(id)
      }
    }
    if (!drafts.size) toast.success('参数已保存')
    await load()
  } finally {
    committing.value = false
  }
}

onMounted(load)
watch([view, rows], async () => {
  await nextTick()
  if (view.value === 'panel') revealCascade(body.value, '.settings-group', 0.08)
  else revealRows(table.value?.rows ?? [])
})
</script>

<template>
  <div class="advanced-page">
    <h1 class="reveal">参数管理</h1>
    <section class="advanced-panel m-surface reveal" aria-label="系统参数" :aria-busy="loading">
      <form class="advanced-toolbar config-toolbar filter-bar filter-bar--wrap filter-bar--surface" role="search" @submit.prevent="search">
        <AppSegmented v-model="view" label="参数视图" :options="[...views]" />
        <label class="advanced-filter filter-bar__search"><span class="visually-hidden">参数关键词</span><input v-model="keyword" type="search" placeholder="参数键或备注" /></label>
        <AppButton type="submit" variant="primary">查询</AppButton>
        <div class="advanced-toolbar__spacer" />
        <AppButton v-if="user.hasPerm('system:config:add')" icon="plus" @click="openEditor()">新增参数</AppButton>
      </form>
      <AppErrorState v-if="error" compact :error="error" @retry="load" />
      <AppSkeleton v-else-if="loading && !settled" />
      <AppEmptyState v-else-if="!rows.length" compact title="暂无参数" />
      <div v-else-if="view === 'panel'" ref="body" class="settings-main">
        <section v-for="[name, parameters] in groups" :key="name" class="settings-group m-surface">
          <header class="settings-head"><h2>{{ name }}</h2></header>
          <div v-for="row in parameters" :key="row.id" class="settings-row" :class="{ 'is-dirty': drafts.has(row.id), 'is-failed': failed.has(row.id) }">
            <div><strong>{{ row.configKey }}</strong><p v-if="row.remark">{{ row.remark }}</p></div>
            <div class="settings-control advanced-filter">
              <input
                :aria-label="row.configKey"
                :type="secret(row.configKey) ? 'password' : 'text'"
                :value="drafts.get(row.id)?.value ?? row.configValue"
                :disabled="!canEdit || committing"
                :aria-invalid="failed.has(row.id)"
                autocomplete="off"
                @input="change(row, $event)"
              />
            </div>
          </div>
        </section>
      </div>
      <div v-else class="advanced-scroll">
        <table class="advanced-table">
          <thead><tr><th scope="col">参数键</th><th scope="col">值</th><th scope="col">备注</th><th scope="col">操作</th></tr></thead>
          <tbody ref="table">
            <tr v-for="row in rows" :key="row.id">
              <td>{{ row.configKey }}</td><td>{{ displayValue(row) }}</td><td>{{ row.remark || '—' }}</td>
              <td>
                <AppButton v-if="canEdit" variant="ghost" size="s" :disabled="committing" @click="openEditor(row)">编辑</AppButton>
                <AppButton v-if="user.hasPerm('system:config:delete')" variant="ghost" size="s" :disabled="committing" @click="remove(row)">删除</AppButton>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <AppPagination v-if="total" :page-num="pageNum" :page-size="pageSize" :total="total" :disabled="loading" @update:page-num="go" @update:page-size="resize" />
    </section>
    <Transition :css="false" @enter="floatBarEnter" @leave="floatBarLeave">
      <div v-if="drafts.size" class="advanced-commit">
        <strong>{{ drafts.size }} 项待保存</strong>
        <span v-if="failed.size" role="status">{{ failed.size }} 项保存失败</span>
        <AppButton size="s" :disabled="committing" @click="drafts.clear(); failed.clear()">撤销</AppButton>
        <AppButton size="s" variant="primary" :loading="committing" @click="saveDrafts">保存</AppButton>
      </div>
    </Transition>
    <AppSheet :open="editor" :title="form.id === undefined ? '新增参数' : '编辑参数'" :busy="saving" @close="editor = false">
      <form class="advanced-editor" @submit.prevent="save">
        <label>参数键<input v-model="form.configKey" required minlength="2" maxlength="50" :readonly="form.id !== undefined" /></label>
        <label>参数值<input v-model="form.configValue" required maxlength="500" :type="secret(form.configKey) ? 'password' : 'text'" autocomplete="off" /></label>
        <label>备注<textarea v-model="form.remark" maxlength="255" rows="3" /></label>
        <AppButton type="submit" variant="primary" :loading="saving">保存</AppButton>
      </form>
    </AppSheet>
  </div>
</template>

<style scoped>
.config-toolbar { margin-bottom: 14px; }
.settings-head h2 { margin: 0; font-size: 15px; }
.settings-row p { margin: 4px 0 0; color: var(--ink-muted); font-size: 12px; }
.settings-control input { width: 100%; }
</style>
