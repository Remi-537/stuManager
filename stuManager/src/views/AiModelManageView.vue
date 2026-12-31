<script setup lang="ts">
/**
 * 系统管理 → 模型管理（聊天模型 / 向量模型 分开配置）。
 *
 * 【为什么分两类】
 * 聊天模型决定回答风格与思考强度，向量模型决定知识库检索质量；
 * 两者接口、密钥、参数完全不同，混在一行会导致"换聊天模型把检索也换了"。
 *
 * 密钥只写不读：列表只显示掩码；编辑时留空表示沿用原值。
 */
import { computed, onMounted, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppSegmented from '@/components/AppSegmented.vue'
import AppSheet from '@/components/AppSheet.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { useAsync } from '@/composables/useAsync'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import {
  createProvider,
  deleteProvider,
  listProviders,
  updateProvider,
  type AiApiType,
  type AiProviderKind,
  type AiProviderSavePayload,
  type AiProviderVO,
  type AiThinkingCode,
} from '@/api/endpoints/ai'

const KINDS: Array<{ value: AiProviderKind; label: string }> = [
  { value: 'CHAT', label: '聊天模型' },
  { value: 'EMBEDDING', label: '向量模型' },
]

const API_TYPES: Array<{ value: AiApiType; label: string }> = [
  { value: 'CHAT_COMPLETIONS', label: 'Chat Completions' },
  { value: 'RESPONSES', label: 'Responses' },
  { value: 'DASHSCOPE', label: 'DashScope' },
]

const THINKING: Array<{ value: AiThinkingCode; label: string }> = [
  { value: 'none', label: '关闭思考' },
  { value: 'low', label: '低强度' },
  { value: 'high', label: '高强度' },
  { value: 'max', label: '极高' },
]

const toast = useToast()
const confirm = useConfirm()
const user = useUserStore()

const activeKind = ref<AiProviderKind>('CHAT')
const filter = ref('')
const { data, error, loading, settled, run: reload } = useAsync(signal => listProviders(activeKind.value, signal))
const recordsLocked = computed(() => loading.value || Boolean(error.value))
const rows = computed(() => data.value ?? [])
const visibleRows = computed(() => {
  const term = filter.value.trim().toLowerCase()
  return rows.value.filter(row => [row.providerName, row.providerCode, row.chatModel, row.embeddingModel]
    .some(value => value?.toLowerCase().includes(term)))
})
const enabledCount = computed(() => rows.value.filter(row => row.enabled === 1).length)
const deleting = ref<number | null>(null)
const saving = ref(false)
const formError = ref('')
const editorOpen = ref(false)
const editingId = ref<number | null>(null)

const form = ref<AiProviderSavePayload>(emptyForm('CHAT'))

function emptyForm(kind: AiProviderKind): AiProviderSavePayload {
  return kind === 'EMBEDDING'
    ? {
        providerCode: '',
        providerName: '',
        providerKind: 'EMBEDDING',
        embeddingBaseUrl: 'https://dashscope.aliyuncs.com/compatible-mode/v1',
        embeddingApiKey: '',
        embeddingModel: 'text-embedding-v4',
        embeddingDim: 1024,
        defaultThinking: 'none',
        enabled: 1,
        isDefault: 0,
        sort: 10,
        remark: '',
      }
    : {
        providerCode: '',
        providerName: '',
        providerKind: 'CHAT',
        apiType: 'CHAT_COMPLETIONS',
        baseUrl: 'https://api.deepseek.com',
        apiKey: '',
        chatModel: 'deepseek-v4-flash',
        visionModel: '',
        defaultThinking: 'high',
        enabled: 1,
        isDefault: 0,
        sort: 0,
        remark: '',
      }
}

function switchKind(kind: AiProviderKind): void {
  if (activeKind.value === kind) return
  activeKind.value = kind
  filter.value = ''
  void reload()
}

function openCreate(): void {
  editingId.value = null
  form.value = emptyForm(activeKind.value)
  formError.value = ''
  editorOpen.value = true
}

function openEdit(row: AiProviderVO): void {
  editingId.value = row.id
  form.value = {
    providerCode: row.providerCode,
    providerName: row.providerName,
    providerKind: row.providerKind,
    apiType: row.apiType,
    baseUrl: row.baseUrl,
    apiKey: '',
    chatModel: row.chatModel ?? '',
    visionModel: row.visionModel ?? '',
    embeddingBaseUrl: row.embeddingBaseUrl ?? '',
    embeddingApiKey: '',
    embeddingModel: row.embeddingModel ?? '',
    embeddingDim: row.embeddingDim ?? 1024,
    defaultThinking: row.defaultThinking,
    enabled: row.enabled,
    isDefault: row.isDefault,
    sort: row.sort,
    remark: row.remark ?? '',
  }
  formError.value = ''
  editorOpen.value = true
}

function closeDialog(): void {
  editorOpen.value = false
  form.value.apiKey = ''
  form.value.embeddingApiKey = ''
}

function validate(): string {
  const draft = form.value
  if (!draft.providerCode.trim()) return '请填写调用标识'
  if (!draft.providerName.trim()) return '请填写显示名称'
  if (draft.providerKind === 'EMBEDDING') {
    if (!draft.embeddingBaseUrl?.trim()) return '请填写 Embedding 接口基址'
    if (!draft.embeddingModel?.trim()) return '请填写向量模型名（如 text-embedding-v4）'
    if (draft.embeddingDim != null && (draft.embeddingDim < 64 || draft.embeddingDim > 4096)) {
      return '向量维度需在 64 ~ 4096 之间'
    }
    return ''
  }
  if (!draft.baseUrl?.trim()) return '请填写对话接口基址'
  if (!draft.chatModel?.trim()) return '请填写对话模型名'
  return ''
}

async function save(): Promise<void> {
  if (saving.value) return
  const draft = form.value
  formError.value = validate()
  if (formError.value) return

  saving.value = true
  try {
    const payload: AiProviderSavePayload = {
      ...draft,
      providerCode: draft.providerCode.trim(),
      providerName: draft.providerName.trim(),
      baseUrl: draft.baseUrl?.trim(),
      chatModel: draft.chatModel?.trim(),
      visionModel: draft.visionModel?.trim() ?? '',
      embeddingBaseUrl: draft.embeddingBaseUrl?.trim(),
      embeddingModel: draft.embeddingModel?.trim(),
      apiKey: draft.apiKey?.trim(),
      embeddingApiKey: draft.embeddingApiKey?.trim(),
    }
    if (editingId.value == null) {
      await createProvider(payload)
      toast.success('已新增')
    } else {
      await updateProvider(editingId.value, payload)
      toast.success('已更新')
    }
    closeDialog()
    await reload()
  } catch (error) {
    formError.value = error instanceof Error ? error.message : '保存失败'
  } finally {
    saving.value = false
  }
}

async function remove(row: AiProviderVO): Promise<void> {
  if (deleting.value !== null) return
  deleting.value = row.id
  try {
    const confirmed = await confirm.ask({
      title: '删除模型',
      message: `确定删除「${row.providerName}」吗？`,
      tone: 'danger',
      confirmText: '删除',
    })
    if (!confirmed) return
    await deleteProvider(row.id)
    toast.success('已删除')
    await reload()
  } catch {
    // 接口错误由全局提示反馈。
  } finally {
    deleting.value = null
  }
}

onMounted(reload)
</script>

<template>
  <div class="advanced-page model-page">
    <header class="advanced-toolbar model-heading reveal">
      <h1>模型管理</h1>
      <div class="model-heading__actions">
        <AppRefreshButton label="刷新模型" :loading="loading" @click="reload" />
        <AppButton v-if="user.hasPerm('ai:model:add')" variant="primary" icon="plus" @click="openCreate">
          {{ activeKind === 'CHAT' ? '新增聊天模型' : '新增向量模型' }}
        </AppButton>
      </div>
    </header>

    <section class="advanced-panel m-surface" aria-label="模型列表" :aria-busy="loading">
      <div class="advanced-toolbar model-toolbar filter-bar" role="search">
        <AppSegmented :model-value="activeKind" :options="KINDS" label="模型类型" @update:model-value="switchKind" />
        <div class="advanced-toolbar__spacer" />
        <label class="advanced-filter">
          <span class="visually-hidden">搜索模型</span>
          <input v-model="filter" type="search" placeholder="名称、调用标识或模型名" />
        </label>
      </div>
      <AppErrorState v-if="error" :error="error" compact @retry="reload" />
      <AppSkeleton v-if="loading && !settled" :lines="3" height="5rem" />
      <template v-else-if="settled">
        <p class="model-counts" aria-live="polite">{{ rows.length }} 个模型 · {{ enabledCount }} 个已启用</p>
        <AppEmptyState v-if="!visibleRows.length" compact icon="aiModel" :title="filter.trim() ? '没有匹配的模型' : '暂无模型'" />
        <div v-else class="model-grid">
          <article v-for="row in visibleRows" :key="row.id" class="model-card m-surface">
            <header class="model-card__head">
              <span class="model-card__icon"><AppIcon :name="row.providerKind === 'CHAT' ? 'aiModel' : 'knowledge'" :size="20" /></span>
              <div><h2>{{ row.providerName }}</h2><code>{{ row.providerCode }}</code></div>
              <div class="model-card__states">
                <span class="pill" :class="row.enabled === 1 ? 'pill--ok' : 'pill--off'">{{ row.enabled === 1 ? '启用' : '停用' }}</span>
                <span v-if="row.isDefault === 1" class="pill pill--brand">默认</span>
              </div>
            </header>
            <dl class="model-card__details">
              <template v-if="row.providerKind === 'CHAT'">
                <div><dt>接口协议</dt><dd>{{ row.apiTypeLabel || '—' }}</dd></div>
                <div><dt>对话模型</dt><dd>{{ row.chatModel || '—' }}</dd></div>
                <div><dt>默认思考强度</dt><dd>{{ row.defaultThinkingLabel || '—' }}</dd></div>
                <div><dt>视觉模型</dt><dd>{{ row.visionModel || '未配置' }}</dd></div>
                <div><dt>密钥</dt><dd>{{ row.apiKeySet ? row.apiKeyMask || '已配置' : '未配置' }}</dd></div>
              </template>
              <template v-else>
                <div><dt>向量模型</dt><dd>{{ row.embeddingModel || '—' }}</dd></div>
                <div><dt>向量维度</dt><dd>{{ row.embeddingDim ?? '—' }}</dd></div>
                <div><dt>密钥</dt><dd>{{ row.embeddingKeySet ? row.embeddingKeyMask || '已配置' : '未配置' }}</dd></div>
              </template>
            </dl>
            <footer class="model-card__actions" v-if="user.hasPerm('ai:model:update') || user.hasPerm('ai:model:delete')">
              <AppButton v-if="user.hasPerm('ai:model:delete')" size="s" variant="ghost" :disabled="recordsLocked || deleting !== null" @click="remove(row)">删除</AppButton>
              <AppButton v-if="user.hasPerm('ai:model:update')" size="s" :disabled="recordsLocked || deleting === row.id" @click="openEdit(row)">编辑</AppButton>
            </footer>
          </article>
        </div>
      </template>
    </section>

    <AppSheet
      :open="editorOpen"
      :title="(editingId == null ? '新增' : '编辑') + (form.providerKind === 'CHAT' ? '聊天模型' : '向量模型')"
      :busy="saving"
      drawer
      @close="closeDialog"
    >
      <form class="crud-form model-editor" @submit.prevent="save">
        <fieldset class="model-form-lock" :disabled="saving">
          <fieldset class="model-fields">
            <legend>基本信息</legend>
            <div class="grid-2">
              <label class="crud-field">
                <span>调用标识 *</span>
                <input v-model="form.providerCode" class="field-input" maxlength="50" placeholder="deepseek-v4-flash" />
              </label>
              <label class="crud-field">
                <span>显示名称 *</span>
                <input v-model="form.providerName" class="field-input" maxlength="50" placeholder="DeepSeek V4 Flash" />
              </label>
            </div>
          </fieldset>

          <fieldset class="model-fields">
            <legend>模型连接</legend>
            <template v-if="form.providerKind === 'CHAT'">
              <label class="crud-field">
                <span>接口协议 *</span>
                <select v-model="form.apiType">
                  <option v-for="item in API_TYPES" :key="item.value" :value="item.value">{{ item.label }}</option>
                </select>
              </label>

              <label class="crud-field">
                <span>接口基址 *</span>
                <input v-model="form.baseUrl" class="field-input" maxlength="200" placeholder="https://api.deepseek.com" />
              </label>

              <div class="grid-2">
                <label class="crud-field">
                  <span>对话模型名 *</span>
                  <input v-model="form.chatModel" class="field-input" maxlength="100" placeholder="deepseek-v4-flash" />
                </label>
                <label class="crud-field">
                  <span>默认思考强度</span>
                  <select v-model="form.defaultThinking">
                    <option v-for="item in THINKING" :key="item.value" :value="item.value">{{ item.label }}</option>
                  </select>
                </label>
              </div>

              <label class="crud-field">
                <span>视觉模型名</span>
                <input
                  v-model="form.visionModel"
                  class="field-input"
                  maxlength="100"
                  placeholder="deepseek-flash"
                />
              </label>

              <label class="crud-field">
                <span>API Key</span>
                <input
                  v-model="form.apiKey"
                  class="field-input"
                  type="password"
                  autocomplete="off"
                  maxlength="500"
                  :placeholder="editingId == null ? 'sk-...' : '留空 = 沿用原密钥'"
                />
              </label>
            </template>

            <template v-else>
              <label class="crud-field">
                <span>Embedding 接口基址 *</span>
                <input
                  v-model="form.embeddingBaseUrl"
                  class="field-input"
                  maxlength="200"
                  placeholder="https://dashscope.aliyuncs.com/compatible-mode/v1"
                />
              </label>

              <div class="grid-2">
                <label class="crud-field">
                  <span>向量模型名 *</span>
                  <input v-model="form.embeddingModel" class="field-input" maxlength="100" placeholder="text-embedding-v4" />
                </label>
                <label class="crud-field">
                  <span>向量维度 *</span>
                  <input v-model.number="form.embeddingDim" class="field-input" type="number" min="64" max="4096" />
                </label>
              </div>

              <label class="crud-field">
                <span>API Key</span>
                <input
                  v-model="form.embeddingApiKey"
                  class="field-input"
                  type="password"
                  autocomplete="off"
                  maxlength="500"
                  :placeholder="editingId == null ? '百炼 API Key' : '留空 = 沿用原密钥'"
                />
              </label>
              <p v-if="editingId !== null" class="crud-hint">更换向量模型或维度后，已入库文档需重新上传才能检索。</p>
            </template>
          </fieldset>

          <fieldset class="model-fields">
            <legend>使用设置</legend>
            <div class="grid-3">
              <label class="crud-field">
                <span>排序</span>
                <input v-model.number="form.sort" class="field-input" type="number" />
              </label>
              <label class="crud-check">
                <input v-model="form.enabled" type="checkbox" :true-value="1" :false-value="0" />
                <span>启用</span>
              </label>
              <label class="crud-check">
                <input v-model="form.isDefault" type="checkbox" :true-value="1" :false-value="0" />
                <span>设为默认</span>
              </label>
            </div>

            <label class="crud-field">
              <span>备注</span>
              <input v-model="form.remark" class="field-input" maxlength="500" placeholder="用途说明（可选）" />
            </label>
          </fieldset>

          <p v-if="formError" class="crud-form-error" role="alert">{{ formError }}</p>
        </fieldset>

        <footer class="crud-dialog__footer">
          <AppButton :disabled="saving" @click="closeDialog">取消</AppButton>
          <AppButton variant="primary" type="submit" :loading="saving">保存</AppButton>
        </footer>
      </form>
    </AppSheet>
  </div>
</template>

<style scoped>
.model-heading h1 { margin: 0; font-size: 24px; }
.model-heading__actions { display: flex; justify-content: flex-end; gap: 8px; flex-wrap: wrap; margin-inline-start: auto; }
.model-toolbar { margin-bottom: 12px; }
.model-counts { margin: 0 0 14px; color: var(--ink-muted); font-size: 13px; }
.model-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 340px), 1fr)); gap: 14px; }
.model-card { display: flex; flex-direction: column; min-width: 0; border-radius: var(--r-lg); }
.model-card__head { display: flex; align-items: flex-start; gap: 12px; flex-wrap: wrap; padding: 16px; }
.model-card__head h2 { margin: 0; font-size: 16px; overflow-wrap: anywhere; }
.model-card__head code { color: var(--ink-muted); overflow-wrap: anywhere; }
.model-card__icon { display: grid; place-items: center; width: 38px; height: 38px; border-radius: var(--r-sm); color: var(--blue); background: var(--blue-soft); }
.model-card__states { display: flex; margin-left: auto; }
.model-card__details { display: grid; gap: 9px; margin: 0; padding: 0 16px 16px; }
.model-card__details div { display: grid; grid-template-columns: minmax(5em, auto) minmax(0, 1fr); gap: 12px; }
.model-card__details dt { color: var(--ink-muted); }
.model-card__details dd { margin: 0; overflow-wrap: anywhere; }
.model-card__actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: auto; padding: 12px 16px; border-top: 1px solid var(--line); }
.model-card__actions :deep(.btn--ghost:not(:disabled)) { color: var(--color-danger-text); }
.model-form-lock, .model-fields { display: grid; gap: 12px; min-width: 0; margin: 0; }
.model-form-lock { padding: 0; border: 0; }
.model-fields { padding: 12px; border: 1px solid var(--line-strong); border-radius: var(--r-md); }
.model-fields legend { padding: 0 6px; font-weight: 650; }

.field-input {
  min-height: 2.5rem;
  padding: 0 var(--space-3);
  font: inherit;
  font-size: var(--font-size-s);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

.field-input:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
}

.grid-2 {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
  gap: var(--space-3);
}

.grid-3 {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(9rem, 1fr));
  gap: var(--space-3);
  align-items: end;
}

.pill {
  display: inline-block;
  margin-right: var(--space-1);
  padding: 1px var(--space-2);
  font-size: var(--font-size-xs);
  border-radius: var(--radius-pill);
}

.pill--ok {
  color: var(--color-success-text);
  background: var(--color-success-weak);
}

.pill--off {
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
}

.pill--brand {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}
</style>
