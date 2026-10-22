<script setup lang="ts">
/**
 * 组织架构导入（学院 / 专业 / 班级 三合一）。
 *
 * 流程：下载模板 → 上传 → 预览（只校验）→ 确认导入（整批事务）。
 */
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import {
  commitOrgImport,
  downloadOrgImportTemplate,
  previewOrgImport,
  type OrgImportMode,
  type OrgImportPreview,
  type OrgImportResult,
} from '@/api/endpoints/orgImport'
import { BizError } from '@/api/http'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'

const toast = useToast()
const confirm = useConfirm()
const router = useRouter()

const fileInput = ref<HTMLInputElement | null>(null)
const file = ref<File | null>(null)
const mode = ref<OrgImportMode>('CREATE_ONLY')
const preview = ref<OrgImportPreview | null>(null)
const result = ref<OrgImportResult | null>(null)
const previewing = ref(false)
const committing = ref(false)
const error = ref('')

const modes: Array<{ value: OrgImportMode; label: string; hint: string }> = [
  { value: 'CREATE_ONLY', label: '仅新增', hint: '编码已存在则报错，适合首次导入' },
  { value: 'SKIP_EXISTING', label: '跳过已存在', hint: '编码已存在则跳过，适合重复导入' },
  { value: 'UPSERT', label: '新增并更新', hint: '编码已存在则更新名称/排序/状态' },
]

const fileSizeText = computed(() => {
  if (!file.value) return ''
  const size = file.value.size
  return size >= 1024 * 1024 ? `${(size / 1024 / 1024).toFixed(1)} MB` : `${Math.ceil(size / 1024)} KB`
})

const canCommit = computed(() => !!file.value && !!preview.value?.canCommit && !previewing.value && !committing.value)

function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  a.click()
  URL.revokeObjectURL(url)
}

async function downloadTemplate(): Promise<void> {
  try {
    saveBlob(await downloadOrgImportTemplate(), '组织架构导入模板.xlsx')
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '模板下载失败')
  }
}

function pickFile(): void {
  fileInput.value?.click()
}

async function onFileSelected(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const selected = input.files?.[0]
  input.value = ''
  if (!selected) return
  if (!/\.xlsx$/i.test(selected.name)) {
    toast.warning('请选择 .xlsx 文件')
    return
  }
  if (selected.size > 10 * 1024 * 1024) {
    toast.warning('文件不能超过 10MB')
    return
  }
  file.value = selected
  preview.value = null
  result.value = null
  error.value = ''
  await runPreview()
}

async function runPreview(): Promise<void> {
  if (!file.value || previewing.value) return
  previewing.value = true
  error.value = ''
  try {
    preview.value = await previewOrgImport(file.value, mode.value)
  } catch (caught) {
    preview.value = null
    error.value = caught instanceof Error ? caught.message : '预览失败，请检查文件'
  } finally {
    previewing.value = false
  }
}

async function changeMode(next: OrgImportMode): Promise<void> {
  if (mode.value === next) return
  mode.value = next
  if (file.value) await runPreview()
}

async function commit(): Promise<void> {
  if (!file.value || !preview.value?.canCommit || committing.value) return
  const summary = preview.value.sheets
    .map((sheet) => `${sheet.sheet} 新增 ${sheet.create} / 跳过 ${sheet.skip} / 错误 ${sheet.error}`)
    .join('；')
  const ok = await confirm.ask({
    title: '确认导入组织架构',
    message: `将按当前预览结果写入数据库：${summary}。导入为整批事务，任意一行失败都不会写入。`,
    confirmText: '确认导入',
  })
  if (!ok) return

  committing.value = true
  error.value = ''
  try {
    const committed = await commitOrgImport(file.value, mode.value)
    result.value = committed
    if (committed.committed) {
      toast.success('组织架构导入完成')
      preview.value = null
    } else {
      toast.error('导入未通过校验，未写入任何数据')
    }
  } catch (caught) {
    // 业务错误请求层已弹 Toast；网络错误这里补一条
    if (!(caught instanceof BizError)) {
      error.value = caught instanceof Error ? caught.message : '导入失败，请稍后重试'
    }
  } finally {
    committing.value = false
  }
}

function reset(): void {
  file.value = null
  preview.value = null
  result.value = null
  error.value = ''
}

const issues = computed(() => preview.value?.issues ?? result.value?.issues ?? [])
</script>

<template>
  <div class="org-import">
    <AppPageHeader
      title="组织架构导入"
      description="用一个 Excel 同时导入学院、专业、班级；先预览校验，再整批写入。"
    >
      <template #actions>
        <AppButton @click="downloadTemplate">下载模板</AppButton>
        <AppButton variant="primary" icon="plus" @click="pickFile">选择文件</AppButton>
        <input ref="fileInput" class="visually-hidden" type="file" accept=".xlsx" @change="onFileSelected">
      </template>
    </AppPageHeader>

    <AppCard class="org-import__card">
      <template #title>1. 选择导入模式</template>
      <template #description>首次初始化建议“仅新增”；重复导入用“跳过已存在”。</template>
      <div class="org-import__modes" role="radiogroup" aria-label="导入模式">
        <label v-for="item in modes" :key="item.value" class="org-import__mode" :class="{ 'is-active': mode === item.value }">
          <input
            type="radio"
            name="org-import-mode"
            :value="item.value"
            :checked="mode === item.value"
            @change="changeMode(item.value)"
          >
          <span>
            <strong>{{ item.label }}</strong>
            <small>{{ item.hint }}</small>
          </span>
        </label>
      </div>
    </AppCard>

    <AppCard class="org-import__card">
      <template #title>2. 上传并预览</template>
      <template #description>模板包含 学院 / 专业 / 班级 / 填写说明，末尾附当前数据库的编码参照页。</template>

      <div v-if="!file" class="org-import__drop" @click="pickFile" @keydown.enter.prevent="pickFile" tabindex="0" role="button">
        <p><strong>点击选择 .xlsx 文件</strong></p>
        <p>单文件 ≤10MB；建议先下载模板填写</p>
      </div>

      <div v-else class="org-import__file">
        <div>
          <strong>{{ file.name }}</strong>
          <small>{{ fileSizeText }}</small>
        </div>
        <div class="org-import__file-actions">
          <AppButton size="s" @click="pickFile">重新选择</AppButton>
          <AppButton size="s" variant="ghost" @click="reset">移除</AppButton>
        </div>
      </div>

      <p v-if="error" class="org-import__error" role="alert">{{ error }}</p>

      <div v-if="previewing" class="org-import__loading" aria-live="polite">正在校验文件…</div>
    </AppCard>

    <template v-if="preview">
      <AppCard class="org-import__card">
        <template #title>3. 预览结果</template>
        <template #description>
          {{ preview.canCommit ? '校验通过，可以导入。' : `发现 ${preview.errorCount} 个错误，请修改文件后重新预览。` }}
        </template>

        <ul class="org-import__summary">
          <li v-for="sheet in preview.sheets" :key="sheet.sheet">
            <strong>{{ sheet.sheet }}</strong>
            <span>共 {{ sheet.total }}</span>
            <span class="is-create">新增 {{ sheet.create }}</span>
            <span v-if="sheet.skip" class="is-skip">跳过 {{ sheet.skip }}</span>
            <span v-if="sheet.update" class="is-update">更新 {{ sheet.update }}</span>
            <span v-if="sheet.error" class="is-error">错误 {{ sheet.error }}</span>
          </li>
        </ul>

        <div v-if="issues.length" class="org-import__issues">
          <h3>问题明细</h3>
          <div class="org-import__table-wrap">
            <table>
              <thead>
                <tr>
                  <th scope="col">Sheet</th>
                  <th scope="col">行号</th>
                  <th scope="col">编码</th>
                  <th scope="col">名称</th>
                  <th scope="col">级别</th>
                  <th scope="col">原因</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(issue, index) in issues.slice(0, 200)" :key="`${issue.sheet}-${issue.rowNum}-${index}`">
                  <td>{{ issue.sheet }}</td>
                  <td>{{ issue.rowNum }}</td>
                  <td>{{ issue.code || '—' }}</td>
                  <td>{{ issue.name || '—' }}</td>
                  <td><span class="org-import__level" :class="`is-${issue.level.toLowerCase()}`">{{ issue.level === 'ERROR' ? '错误' : '提示' }}</span></td>
                  <td>{{ issue.reason }}</td>
                </tr>
              </tbody>
            </table>
          </div>
          <p v-if="issues.length > 200" class="org-import__more">仅展示前 200 条，共 {{ issues.length }} 条。</p>
        </div>

        <footer class="org-import__footer">
          <AppButton variant="ghost" @click="runPreview">重新校验</AppButton>
          <AppButton variant="primary" :disabled="!canCommit" :loading="committing" @click="commit">
            确认导入
          </AppButton>
        </footer>
      </AppCard>
    </template>

    <AppCard v-if="result?.committed" class="org-import__card">
      <template #title>导入完成</template>
      <template #description>已按 学院 → 专业 → 班级 顺序写入。</template>
      <ul class="org-import__summary">
        <li><strong>学院</strong><span>新增 {{ result.collegeCreated }}</span></li>
        <li><strong>专业</strong><span>新增 {{ result.majorCreated }}</span></li>
        <li><strong>班级</strong><span>新增 {{ result.classCreated }}</span></li>
        <li v-if="result.skipped"><strong>跳过</strong><span>{{ result.skipped }}</span></li>
        <li v-if="result.updated"><strong>更新</strong><span>{{ result.updated }}</span></li>
        <li><strong>耗时</strong><span>{{ result.durationMs }} ms</span></li>
      </ul>
      <div class="org-import__footer">
        <AppButton @click="router.push('/college')">去学院管理</AppButton>
        <AppButton @click="router.push('/major')">去专业管理</AppButton>
        <AppButton variant="primary" @click="router.push('/class')">去班级管理</AppButton>
      </div>
    </AppCard>

    <AppCard v-if="result && !result.committed" class="org-import__card">
      <template #title>导入未完成</template>
      <AppEmptyState
        compact
        icon="warning"
        title="没有写入任何数据"
        description="文件在提交前又出现了校验问题，请根据下方问题修改后重新预览。"
      />
    </AppCard>
  </div>
</template>

<style scoped>
.org-import {
  max-width: 1100px;
}

.org-import__card + .org-import__card {
  margin-top: var(--space-4);
}

.org-import__modes {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 15rem), 1fr));
  gap: var(--space-3);
}

.org-import__mode {
  display: flex;
  gap: var(--space-2);
  align-items: flex-start;
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s);
  cursor: pointer;
}

.org-import__mode.is-active {
  border-color: var(--color-brand);
  background: var(--color-bg-selected);
}

.org-import__mode input {
  margin-top: 2px;
}

.org-import__mode span {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.org-import__mode small {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
  line-height: var(--line-height-normal);
}

.org-import__drop {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-1);
  padding: var(--space-7) var(--space-4);
  color: var(--color-text-secondary);
  text-align: center;
  background: var(--color-bg-canvas);
  border: 1px dashed var(--color-border-control);
  border-radius: var(--radius-m);
  cursor: pointer;
}

.org-import__drop p {
  margin: 0;
}

.org-import__drop p:last-child {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.org-import__drop:focus-visible {
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
}

.org-import__file {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s);
}

.org-import__file div:first-child {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.org-import__file small {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.org-import__file-actions {
  display: flex;
  gap: var(--space-2);
}

.org-import__loading {
  margin-top: var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.org-import__error {
  margin: var(--space-3) 0 0;
  color: var(--color-danger-text);
  font-size: var(--font-size-s);
}

.org-import__summary {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-3);
  margin: 0;
  padding: 0;
  list-style: none;
}

.org-import__summary li {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.org-import__summary strong {
  color: var(--color-text-primary);
}

.is-create {
  color: var(--color-brand);
}

.is-skip {
  color: var(--color-text-tertiary);
}

.is-update {
  color: var(--color-info-text);
}

.is-error {
  color: var(--color-danger-text);
}

.org-import__issues {
  margin-top: var(--space-5);
}

.org-import__issues h3 {
  margin: 0 0 var(--space-2);
  font-size: var(--font-size-m);
}

.org-import__table-wrap {
  overflow-x: auto;
}

.org-import__table-wrap table {
  width: 100%;
  border-collapse: collapse;
}

.org-import__table-wrap th,
.org-import__table-wrap td {
  padding: var(--space-2);
  text-align: left;
  vertical-align: top;
  border-bottom: 1px solid var(--color-border-subtle);
}

.org-import__table-wrap th {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  white-space: nowrap;
}

.org-import__table-wrap td {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  overflow-wrap: anywhere;
}

.org-import__level {
  display: inline-block;
  padding: 1px var(--space-2);
  font-size: var(--font-size-xs);
  border-radius: var(--radius-pill);
}

.org-import__level.is-error {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.org-import__level.is-warning {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.org-import__more {
  margin: var(--space-2) 0 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.org-import__footer {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: var(--space-2);
  margin-top: var(--space-4);
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-border-subtle);
}
</style>
