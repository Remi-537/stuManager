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
import { onMounted, reactive, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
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

const KINDS: Array<{ value: AiProviderKind; label: string; hint: string }> = [
  { value: 'CHAT', label: '聊天模型', hint: '悬浮对话使用：协议、基址、对话模型、思考强度' },
  { value: 'EMBEDDING', label: '向量模型', hint: '知识库检索使用：Embedding 基址、模型、维度' },
]

const API_TYPES: Array<{ value: AiApiType; label: string; hint: string }> = [
  { value: 'CHAT_COMPLETIONS', label: 'Chat Completions', hint: 'OpenAI 兼容接口，DeepSeek 官方主用' },
  { value: 'RESPONSES', label: 'Responses', hint: 'OpenAI Responses 规范，DeepSeek 亦支持' },
  { value: 'DASHSCOPE', label: 'DashScope', hint: '阿里百炼原生 SSE 协议' },
]

const THINKING: Array<{ value: AiThinkingCode; label: string }> = [
  { value: 'none', label: '关闭思考' },
  { value: 'low', label: '低强度' },
  { value: 'high', label: '高强度' },
  { value: 'max', label: '极高' },
]

const toast = useToast()
const confirm = useConfirm()

const activeKind = ref<AiProviderKind>('CHAT')
const rows = ref<AiProviderVO[]>([])
const loading = ref(false)
const saving = ref(false)
const formError = ref('')
const dialogRef = ref<HTMLDialogElement | null>(null)
const editingId = ref<number | null>(null)

const form = reactive<AiProviderSavePayload>(emptyForm('CHAT'))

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

async function reload(): Promise<void> {
  loading.value = true
  try {
    rows.value = (await listProviders(activeKind.value)) ?? []
  } catch {
    // 全局 http 层已弹提示
  } finally {
    loading.value = false
  }
}

function switchKind(kind: AiProviderKind): void {
  if (activeKind.value === kind) return
  activeKind.value = kind
  void reload()
}

function openCreate(): void {
  editingId.value = null
  Object.assign(form, emptyForm(activeKind.value))
  formError.value = ''
  dialogRef.value?.showModal()
}

function openEdit(row: AiProviderVO): void {
  editingId.value = row.id
  Object.assign(form, {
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
  })
  formError.value = ''
  dialogRef.value?.showModal()
}

function closeDialog(): void {
  dialogRef.value?.close()
}

function validate(): string {
  if (!form.providerCode.trim()) return '请填写调用标识'
  if (!form.providerName.trim()) return '请填写显示名称'
  if (form.providerKind === 'EMBEDDING') {
    if (!form.embeddingBaseUrl?.trim()) return '请填写 Embedding 接口基址'
    if (!form.embeddingModel?.trim()) return '请填写向量模型名（如 text-embedding-v4）'
    if (form.embeddingDim != null && (form.embeddingDim < 64 || form.embeddingDim > 4096)) {
      return '向量维度需在 64 ~ 4096 之间'
    }
    return ''
  }
  if (!form.baseUrl?.trim()) return '请填写对话接口基址'
  if (!form.chatModel?.trim()) return '请填写对话模型名'
  return ''
}

async function save(): Promise<void> {
  formError.value = validate()
  if (formError.value) return

  saving.value = true
  try {
    const payload: AiProviderSavePayload = {
      ...form,
      providerCode: form.providerCode.trim(),
      providerName: form.providerName.trim(),
      baseUrl: form.baseUrl?.trim(),
      chatModel: form.chatModel?.trim(),
      visionModel: form.visionModel?.trim() ?? '',
      embeddingBaseUrl: form.embeddingBaseUrl?.trim(),
      embeddingModel: form.embeddingModel?.trim(),
      apiKey: form.apiKey?.trim(),
      embeddingApiKey: form.embeddingApiKey?.trim(),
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
  const confirmed = await confirm.ask({
    title: '删除配置',
    message: `确定删除「${row.providerName}」吗？删除后同类其余配置中最靠前的一条会自动兜底。`,
    tone: 'danger',
    confirmText: '删除',
  })
  if (!confirmed) return
  try {
    await deleteProvider(row.id)
    toast.success('已删除')
    await reload()
  } catch {
    // 全局提示
  }
}

onMounted(reload)
</script>

<template>
  <div class="crud-page">
    <h1 class="visually-hidden">模型管理</h1>
    <header class="page-head">
      <AppButton variant="primary" icon="plus" @click="openCreate">
        {{ activeKind === 'CHAT' ? '新增聊天模型' : '新增向量模型' }}
      </AppButton>
    </header>

    <div class="tabs" role="tablist" aria-label="配置类型">
      <button
        v-for="item in KINDS"
        :key="item.value"
        type="button"
        role="tab"
        class="tabs__item"
        :class="{ 'tabs__item--active': activeKind === item.value }"
        :aria-selected="activeKind === item.value"
        @click="switchKind(item.value)"
      >
        {{ item.label }}
      </button>
    </div>

    <AppCard :divided="true">
      <template #title>{{ activeKind === 'CHAT' ? '聊天模型' : '向量模型' }}</template>
      <template #description>密钥只写不读：列表仅显示掩码，编辑时留空表示沿用原值。</template>

      <div v-if="loading" class="state-line">正在加载…</div>
      <div v-else-if="!rows.length" class="state-line">
        还没有{{ activeKind === 'CHAT' ? '聊天' : '向量' }}模型配置，点击右上角新增。
      </div>
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th>名称</th>
              <th v-if="activeKind === 'CHAT'">协议 / 模型</th>
              <th v-else>向量模型</th>
              <th v-if="activeKind === 'CHAT'">默认强度</th>
              <th v-else>维度</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>
                <strong>{{ row.providerName }}</strong>
                <small>{{ row.providerCode }}</small>
              </td>
              <td v-if="activeKind === 'CHAT'">
                {{ row.apiTypeLabel }}
                <small>{{ row.chatModel }}</small>
                <small>
                  视觉：{{ row.visionModel || '未配置' }} ·
                  {{ row.apiKeySet ? row.apiKeyMask : '未配置密钥' }}
                </small>
              </td>
              <td v-else>
                {{ row.embeddingModel }}
                <small>{{ row.embeddingKeySet ? row.embeddingKeyMask : '未配置密钥' }}</small>
              </td>
              <td v-if="activeKind === 'CHAT'">{{ row.defaultThinkingLabel }}</td>
              <td v-else>{{ row.embeddingDim }}</td>
              <td>
                <span class="pill" :class="row.enabled === 1 ? 'pill--ok' : 'pill--off'">
                  {{ row.enabled === 1 ? '启用' : '停用' }}
                </span>
                <span v-if="row.isDefault === 1" class="pill pill--brand">默认</span>
              </td>
              <td>
                <div class="crud-row-actions">
                  <AppButton size="s" @click="openEdit(row)">编辑</AppButton>
                  <AppButton size="s" variant="danger" @click="remove(row)">删除</AppButton>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </AppCard>

    <dialog ref="dialogRef" class="crud-dialog">
      <div class="crud-dialog__body">
        <header class="crud-dialog__header">
          <div>
            <h2 class="crud-dialog__title">
              {{ editingId == null ? '新增' : '编辑' }}{{ form.providerKind === 'CHAT' ? '聊天模型' : '向量模型' }}
            </h2>
            <p class="crud-dialog__desc">
              {{ form.providerKind === 'CHAT'
                ? '协议决定请求体与流式解析方式；思考强度可在对话面板临时调整。'
                : '向量模型只用于知识库分块向量化与相似度检索，与聊天模型互不影响。' }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeDialog">×</button>
        </header>

        <form class="crud-form" @submit.prevent="save">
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

          <template v-if="form.providerKind === 'CHAT'">
            <label class="crud-field">
              <span>接口协议 *</span>
              <select v-model="form.apiType">
                <option v-for="item in API_TYPES" :key="item.value" :value="item.value">{{ item.label }}</option>
              </select>
              <p class="crud-hint">{{ API_TYPES.find((item) => item.value === form.apiType)?.hint }}</p>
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
              <p class="crud-hint">
                用于识别学生上传的 PU 截图；留空则关闭截图识别。接口基址与 API Key 与对话模型共用。
              </p>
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
              <p class="crud-hint">更换向量模型或维度后，已入库文档需重新上传才能检索。</p>
            </label>
          </template>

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

          <p v-if="formError" class="crud-form-error" role="alert">{{ formError }}</p>

          <footer class="crud-dialog__footer">
            <AppButton @click="closeDialog">取消</AppButton>
            <AppButton variant="primary" type="submit" :loading="saving">保存</AppButton>
          </footer>
        </form>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.page-head {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: var(--space-4);
  margin-bottom: var(--space-4);
  flex-wrap: wrap;
}

.tabs {
  display: inline-flex;
  gap: var(--space-1);
  margin-bottom: var(--space-4);
  padding: 3px;
  background: var(--color-bg-sunken);
  border-radius: var(--radius-pill);
}

.tabs__item {
  padding: var(--space-1) var(--space-4);
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
  background: transparent;
  border: 0;
  border-radius: var(--radius-pill);
  cursor: pointer;
  transition:
    background-color var(--duration-instant) var(--curve-standard),
    color var(--duration-instant) var(--curve-standard);
}

.tabs__item--active {
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  font-weight: var(--font-weight-medium);
  box-shadow: var(--elevation-1);
}

.state-line {
  padding: var(--space-5) 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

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
