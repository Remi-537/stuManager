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
import DictItems from '@/components/admin/DictItems.vue'
import {
  fetchDictDataPage, fetchDictTypePage, removeDictItem, removeDictType,
  saveDictItem, saveDictType, type DictOption, type DictType,
} from '@/api/endpoints/dict'
import { motionSkipped } from '@/composables/motion'
import { useConfirm } from '@/composables/useConfirm'
import { usePagedList } from '@/composables/usePagedList'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'

const user = useUserStore()
const confirm = useConfirm()
const toast = useToast()
const keyword = ref('')
const view = ref<'book' | 'table'>('book')
const book = ref<HTMLElement | null>(null)
const selected = shallowRef<DictType | null>(null)
const displayedTypeId = ref<number | null>(null)
const sheetOpen = ref(false)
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

  const previous = selected.value?.id
  const next = previous === row.id ? null : row
  const cards = motionSkipped() ? [] : Array.from(book.value?.querySelectorAll<HTMLElement>('.swatch') ?? [])
  // 先读取当前屏幕位置。快速切换时从上次动画实际停留的位置接续。
  const neighbors = cards.filter(card => card.dataset.dictId !== String(previous) && card.dataset.dictId !== String(row.id))
  const first = neighbors.map(card => card.getBoundingClientRect())
  for (const card of cards) {
    for (const animation of card.getAnimations()) {
      if (animation.id === 'dict-flip') animation.cancel()
    }
  }
  selected.value = next
  if (next) items.search()
  await nextTick()
  if (selected.value !== next || !book.value) return

  // 展开区预留尺寸，只给相邻卡片做位移，异步回包不会再次触发网格重排。
  const last = neighbors.map(card => card.getBoundingClientRect())
  neighbors.forEach((card, index) => {
    const x = first[index].left - last[index].left
    const y = first[index].top - last[index].top
    if (Math.abs(x) < 1 && Math.abs(y) < 1) return
    card.animate(
      [{ transform: `translate(${x}px, ${y}px)` }, { transform: 'none' }],
      { id: 'dict-flip', duration: 220, easing: 'cubic-bezier(.2,.75,.25,1)' },
    )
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
watch(items.rows, () => { displayedTypeId.value = selected.value?.id ?? null })
</script>

<template>
  <div class="advanced-page">
    <h1 class="reveal">字典管理</h1>
    <section class="advanced-panel m-surface reveal" aria-label="数据字典" :aria-busy="types.loading.value">
      <form class="advanced-toolbar dict-toolbar filter-bar filter-bar--wrap filter-bar--surface" role="search" @submit.prevent="resetSelection(); types.search()">
        <AppSegmented
          v-model="view"
          label="字典视图"
          :options="[{ value: 'book', label: '样本册' }, { value: 'table', label: '表格' }]"
        />
        <label class="advanced-filter filter-bar__search"><span class="visually-hidden">字典关键词</span><input v-model="keyword" type="search" placeholder="字典名称或编码" /></label>
        <AppButton type="submit" variant="primary">查询</AppButton>
        <div class="advanced-toolbar__spacer" />
        <AppButton v-if="user.hasPerm('system:dict:add')" icon="plus" @click="editType()">新增字典</AppButton>
      </form>
      <AppErrorState v-if="types.error.value" :error="types.error.value" compact @retry="types.load" />
      <AppSkeleton v-else-if="types.loading.value && !types.settled.value" />
      <AppEmptyState v-else-if="!types.rows.value.length" compact title="暂无字典" />
      <div v-else-if="view === 'book'" ref="book" class="swatchbook">
        <article
          v-for="row in types.rows.value"
          :key="row.id"
          class="swatch m-surface"
          :class="{ 'is-open': selected?.id === row.id, 'is-off': row.status === 1 }"
          :data-dict-id="row.id"
        >
          <button type="button" class="swatch-head" :aria-expanded="selected?.id === row.id" :aria-controls="selected?.id === row.id ? 'dict-items-' + row.id : undefined" @click="selectType(row)">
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
          <section v-if="selected?.id === row.id" :id="'dict-items-' + row.id" class="swatch-items" :aria-label="row.dictName + '字典项'">
            <header class="swatch-items__head">
              <h2>字典项</h2>
              <AppButton v-if="user.hasPerm('system:dict:add')" icon="plus" size="s" @click="editItem()">新增字典项</AppButton>
            </header>
            <DictItems :items="items" :ready="displayedTypeId === row.id" @edit="editItem" @remove="remove" />
          </section>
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

    <AppSheet :open="sheetOpen" :title="selected?.dictName ?? '字典项'" drawer @close="sheetOpen = false">
      <p v-if="selected" class="dict-sheet-code"><code>{{ selected.dictCode }}</code></p>
      <DictItems v-if="view === 'table' && selected" :items="items" :ready="displayedTypeId === selected.id" @edit="editItem" @remove="remove" />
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
.swatch.is-open {
  grid-column: 1 / -1;
  border-color: color-mix(in srgb, var(--blue) 28%, var(--line));
}
.swatch-items {
  display: grid;
  grid-template-rows: auto minmax(0, 1fr);
  gap: 10px;
  min-inline-size: 0;
  block-size: clamp(12rem, 38dvh, 20rem);
  padding-block-start: 12px;
  border-top: 1px solid var(--line);
}
.swatch-items__head { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 8px; }
.swatch-items__head h2 { margin: 0; font-size: 14px; }
.dict-sheet-code { margin: 0 0 12px; color: var(--ink-muted); }
</style>
