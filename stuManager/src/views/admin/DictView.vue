<script setup lang="ts">
import { nextTick, onMounted, reactive, ref, shallowRef, watch } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSegmented from '@/components/AppSegmented.vue'
import AppSheet from '@/components/AppSheet.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  fetchDictDataPage, fetchDictTypePage, removeDictItem, removeDictType,
  saveDictItem, saveDictType, type DictOption, type DictType,
} from '@/api/endpoints/dict'
import { flipLayout, revealCascade } from '@/composables/motion'
import { useConfirm } from '@/composables/useConfirm'
import { usePagedList } from '@/composables/usePagedList'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'

const user = useUserStore()
const confirm = useConfirm()
const toast = useToast()
const keyword = ref('')
const view = ref<'book' | 'table'>('book')
const selected = shallowRef<DictType | null>(null)
const sheetOpen = ref(false)
const book = ref<HTMLElement | null>(null)
const editor = ref<'type' | 'item' | null>(null)
const saving = ref(false)
const typeForm = reactive({ id: undefined as number | undefined, dictCode: '', dictName: '', status: 0, remark: '' })
const itemForm = reactive({ id: undefined as number | undefined, dictCode: '', dictValue: '', dictLabel: '', sort: 0, status: 0, remark: '' })
const types = usePagedList((pageNum, pageSize) => fetchDictTypePage({ pageNum, pageSize, keyword: keyword.value.trim() || undefined }))
const items = usePagedList((pageNum, pageSize) => selected.value
  ? fetchDictDataPage({ pageNum, pageSize, dictCode: selected.value.dictCode })
  : Promise.resolve({ total: 0, records: [] as DictOption[] }))

async function selectType(row: DictType): Promise<void> {
  if (view.value === 'table') {
    selected.value = row
    sheetOpen.value = true
    items.search()
    return
  }
  const cards = Array.from(book.value?.querySelectorAll('.swatch') ?? [])
  await flipLayout(cards, async () => {
    selected.value = selected.value?.id === row.id ? null : row
    if (selected.value) items.search()
    await nextTick()
  })
}

function editType(row?: DictType): void {
  Object.assign(typeForm, {
    id: row?.id,
    dictCode: row?.dictCode ?? '',
    dictName: row?.dictName ?? '',
    status: row?.status ?? 0,
    remark: row?.remark ?? '',
  })
  editor.value = 'type'
}

function editItem(row?: DictOption): void {
  if (!selected.value) return
  Object.assign(itemForm, {
    id: row?.id,
    dictCode: selected.value.dictCode,
    dictValue: row?.dictValue ?? '',
    dictLabel: row?.dictLabel ?? '',
    sort: row?.sort ?? 0,
    status: row?.status ?? 0,
    remark: row?.remark ?? '',
  })
  editor.value = 'item'
}

async function save(): Promise<void> {
  if (saving.value) return
  saving.value = true
  try {
    if (editor.value === 'type') {
      const { id, ...data } = typeForm
      await saveDictType(data, id)
      if (selected.value && selected.value.id === id) selected.value = { id, ...data }
      await types.load()
    } else if (editor.value === 'item') {
      const { id, ...data } = itemForm
      await saveDictItem(data, id)
      await items.load()
    }
    editor.value = null
    toast.success('字典已保存')
  } finally {
    saving.value = false
  }
}

async function remove(row: DictType | DictOption): Promise<void> {
  const isType = 'dictName' in row
  const label = isType ? row.dictName : row.dictLabel
  if (!await confirm.ask({ title: '删除字典', message: `确认删除「${label}」？`, tone: 'danger', confirmText: '删除' })) return
  if (isType) {
    await removeDictType(row.id)
    if (selected.value?.id === row.id) selected.value = null
    await types.load()
  } else {
    await removeDictItem(row.id)
    await items.load()
  }
}

function resetSelection(): void {
  sheetOpen.value = false
  selected.value = null
}

onMounted(types.load)
watch([view, types.pageNum], resetSelection)
watch([view, types.rows], () => nextTick(() => revealCascade(book.value, '.swatch', 0.05)))
</script>

<template>
  <div class="advanced-page">
    <h1 class="reveal">字典管理</h1>
    <section class="advanced-panel m-surface reveal" aria-label="数据字典">
      <form class="advanced-toolbar dict-toolbar" @submit.prevent="resetSelection(); types.search()">
        <AppSegmented
          v-model="view"
          label="字典视图"
          :options="[{ value: 'book', label: '样本册' }, { value: 'table', label: '表格' }]"
        />
        <label class="advanced-filter"><span class="visually-hidden">字典关键词</span><input v-model="keyword" type="search" placeholder="字典名称或编码" /></label>
        <AppButton type="submit" variant="primary">查询</AppButton>
        <div class="advanced-toolbar__spacer" />
        <AppButton v-if="user.hasPerm('system:dict:add')" icon="plus" @click="editType()">新增字典</AppButton>
      </form>
      <AppErrorState v-if="types.error.value" :error="types.error.value" compact @retry="types.load" />
      <AppSkeleton v-else-if="types.loading.value" />
      <AppEmptyState v-else-if="!types.rows.value.length" compact title="暂无字典" />
      <div v-else-if="view === 'book'" ref="book" class="swatchbook">
        <article
          v-for="row in types.rows.value"
          :key="row.id"
          class="swatch m-surface"
          :class="{ 'is-open': selected?.id === row.id, 'is-off': row.status === 1 }"
        >
          <button type="button" class="swatch-head" :aria-expanded="selected?.id === row.id" @click="selectType(row)">
            <span class="swatch-title"><b>{{ row.dictName }}</b><code>{{ row.dictCode }}</code></span>
            <AppIcon :name="selected?.id === row.id ? 'chevronDown' : 'chevronRight'" :size="16" />
          </button>
          <div class="swatch-bar"><i :class="row.status === 1 ? 'tone-neutral' : 'tone-ok'" /></div>
          <div class="swatch-foot">
            <span>{{ row.status === 1 ? '停用' : '正常' }}</span>
            <span v-if="row.remark">{{ row.remark }}</span>
            <div class="advanced-toolbar__spacer" />
            <AppButton v-if="user.hasPerm('system:dict:update')" variant="ghost" size="s" @click="editType(row)">编辑</AppButton>
            <AppButton v-if="user.hasPerm('system:dict:delete')" variant="ghost" size="s" @click="remove(row)">删除</AppButton>
          </div>
          <div v-if="selected?.id === row.id" class="swatch-editor">
            <AppErrorState v-if="items.error.value" :error="items.error.value" compact @retry="items.load" />
            <AppSkeleton v-else-if="items.loading.value" />
            <AppEmptyState v-else-if="!items.rows.value.length" compact title="暂无字典项" />
            <div v-for="item in items.loading.value || items.error.value ? [] : items.rows.value" :key="item.id" class="swatch-row">
              <strong>{{ item.dictLabel }}</strong><code>{{ item.dictValue }}</code><span>{{ item.status === 1 ? '停用' : '正常' }}</span><span>{{ item.sort }}</span>
              <AppButton v-if="user.hasPerm('system:dict:update')" variant="ghost" size="s" @click="editItem(item)">编辑</AppButton>
              <AppButton v-if="user.hasPerm('system:dict:delete')" variant="ghost" size="s" @click="remove(item)">删除</AppButton>
            </div>
            <AppPagination v-if="items.total.value" :page-num="items.pageNum.value" :page-size="items.pageSize.value" :total="items.total.value" :disabled="items.loading.value" @update:page-num="items.go" @update:page-size="items.resize" />
            <div class="swatch-actions"><AppButton v-if="user.hasPerm('system:dict:add')" size="s" icon="plus" @click="editItem()">新增字典项</AppButton></div>
          </div>
        </article>
      </div>
      <div v-else class="advanced-scroll">
        <table class="advanced-table">
          <thead><tr><th scope="col">名称</th><th scope="col">字典编码</th><th scope="col">状态</th><th scope="col">备注</th><th scope="col">操作</th></tr></thead>
          <tbody>
            <tr v-for="row in types.rows.value" :key="row.id">
              <td>{{ row.dictName }}</td><td>{{ row.dictCode }}</td><td>{{ row.status === 1 ? '停用' : '正常' }}</td><td>{{ row.remark || '—' }}</td>
              <td>
                <AppButton variant="ghost" size="s" @click="selectType(row)">字典项</AppButton>
                <AppButton v-if="user.hasPerm('system:dict:update')" variant="ghost" size="s" @click="editType(row)">编辑</AppButton>
                <AppButton v-if="user.hasPerm('system:dict:delete')" variant="ghost" size="s" @click="remove(row)">删除</AppButton>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <AppPagination v-if="types.total.value" :page-num="types.pageNum.value" :page-size="types.pageSize.value" :total="types.total.value" :disabled="types.loading.value" @update:page-num="types.go" @update:page-size="types.resize" />
    </section>

    <AppSheet v-if="view === 'table'" :open="sheetOpen" :title="selected?.dictName ?? '字典项'" drawer @close="sheetOpen = false">
      <AppErrorState v-if="items.error.value" compact :error="items.error.value" @retry="items.load" />
      <AppSkeleton v-else-if="items.loading.value" />
      <AppEmptyState v-else-if="!items.rows.value.length" compact title="暂无字典项" />
      <div v-else class="advanced-scroll">
        <table class="advanced-table">
          <thead><tr><th scope="col">标签</th><th scope="col">值</th><th scope="col">状态</th><th scope="col">操作</th></tr></thead>
          <tbody>
            <tr v-for="item in items.rows.value" :key="item.id">
              <td>{{ item.dictLabel }}</td><td>{{ item.dictValue }}</td><td>{{ item.status === 1 ? '停用' : '正常' }}</td>
              <td>
                <AppButton v-if="user.hasPerm('system:dict:update')" variant="ghost" size="s" @click="editItem(item)">编辑</AppButton>
                <AppButton v-if="user.hasPerm('system:dict:delete')" variant="ghost" size="s" @click="remove(item)">删除</AppButton>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <AppPagination v-if="items.total.value" :page-num="items.pageNum.value" :page-size="items.pageSize.value" :total="items.total.value" :disabled="items.loading.value" @update:page-num="items.go" @update:page-size="items.resize" />
      <template #footer><AppButton v-if="user.hasPerm('system:dict:add')" icon="plus" @click="editItem()">新增字典项</AppButton></template>
    </AppSheet>

    <AppSheet :open="Boolean(editor)" :title="editor === 'type' ? '维护字典' : '维护字典项'" :busy="saving" @close="editor = null">
      <form v-if="editor" class="advanced-editor" @submit.prevent="save">
        <template v-if="editor === 'type'">
          <label>名称<input v-model="typeForm.dictName" required maxlength="100" /></label>
          <label>编码<input v-model="typeForm.dictCode" required minlength="2" maxlength="50" :readonly="typeForm.id !== undefined" /></label>
          <label>状态<select v-model.number="typeForm.status"><option :value="0">正常</option><option :value="1">停用</option></select></label>
          <label>备注<textarea v-model="typeForm.remark" maxlength="255" rows="3" /></label>
        </template>
        <template v-else>
          <label>标签<input v-model="itemForm.dictLabel" required maxlength="100" /></label>
          <label>值<input v-model="itemForm.dictValue" required maxlength="100" :readonly="itemForm.id !== undefined" /></label>
          <label>排序<input v-model.number="itemForm.sort" required type="number" /></label>
          <label>状态<select v-model.number="itemForm.status"><option :value="0">正常</option><option :value="1">停用</option></select></label>
          <label>备注<textarea v-model="itemForm.remark" maxlength="255" rows="3" /></label>
        </template>
        <AppButton type="submit" variant="primary" :loading="saving">保存</AppButton>
      </form>
    </AppSheet>
  </div>
</template>

<style scoped>
.dict-toolbar { margin-bottom: 14px; }
.swatch-bar i { flex: 1; }
</style>
