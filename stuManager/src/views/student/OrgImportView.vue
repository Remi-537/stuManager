<script setup lang="ts">
/**
 * 架构导入（学院 / 专业 / 班级 三合一）。
 *
 * 流程：下载模板 → 上传 → 预览（只校验）→ 确认导入（整批事务）。
 */
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import EducationHeader from '@/components/education/EducationHeader.vue'
import '@/styles/education.css'
import {
  commitOrgImport,
  downloadOrgImportTemplate,
  previewOrgImport,
  type OrgImportMode,
  type OrgImportMissingCollege,
  type OrgImportPreview,
  type OrgImportResult,
} from '@/api/endpoints/orgImport'
import { createCollege, fetchCollegeOptions, type CollegeOption } from '@/api/endpoints/edu'
import { BizError } from '@/api/http'
import { EASE, gsap, motionSkipped, slideThumb } from '@/composables/motion'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'

const toast = useToast()
const confirm = useConfirm()
const router = useRouter()

interface MissingCollegeRow {
  item: OrgImportMissingCollege
  mode: 'existing' | 'new'
  targetCollegeId: string
  newCollegeName: string
}

const fileInput = ref<HTMLInputElement | null>(null)
const file = ref<File | null>(null)
const mode = ref<OrgImportMode>('CREATE_ONLY')
const preview = ref<OrgImportPreview | null>(null)
const result = ref<OrgImportResult | null>(null)
const previewing = ref(false)
const committing = ref(false)
const error = ref('')

const collegeMappings = ref<Record<string, number>>({})
const collegeOptions = ref<CollegeOption[]>([])
const missingRows = ref<MissingCollegeRow[]>([])
const missingOpen = ref(false)
const missingDialogRef = ref<HTMLDialogElement | null>(null)
const resolvingMissing = ref(false)

watch(missingOpen, async (open) => {
  await nextTick()
  if (open && !missingDialogRef.value?.open) missingDialogRef.value?.showModal()
  if (!open && missingDialogRef.value?.open) missingDialogRef.value.close()
})

onMounted(async () => {
  try {
    collegeOptions.value = await fetchCollegeOptions()
  } catch {
    // 下拉加载失败不阻断导入：用户仍可改选「新建学院」
  }
})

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
    saveBlob(await downloadOrgImportTemplate(), '架构导入模板.xlsx')
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '模板下载失败')
  }
}

function pickFile(): void {
  if (previewing.value || committing.value || resolvingMissing.value) return
  fileInput.value?.click()
}

async function onFileSelected(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const selected = input.files?.[0]
  input.value = ''
  if (!selected || previewing.value || committing.value || resolvingMissing.value) return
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
  collegeMappings.value = {}
  missingOpen.value = false
  await runPreview()
}

async function runPreview(): Promise<void> {
  if (!file.value || previewing.value) return
  previewing.value = true
  result.value = null
  error.value = ''
  try {
    preview.value = await previewOrgImport(file.value, mode.value, collegeMappings.value)
    if (preview.value.missingColleges?.length) {
      missingRows.value = preview.value.missingColleges.map((item) => ({
        item,
        mode: 'existing',
        targetCollegeId: '',
        newCollegeName: '',
      }))
      missingOpen.value = true
    }
  } catch (caught) {
    preview.value = null
    error.value = caught instanceof Error ? caught.message : '预览失败，请检查文件'
  } finally {
    previewing.value = false
  }
}

/** 缺失学院确认：已有学院直接用；新建学院先落库拿 ID，再带映射重新预览。 */
async function confirmMissing(): Promise<void> {
  if (resolvingMissing.value) return
  resolvingMissing.value = true
  try {
    const next: Record<string, number> = { ...collegeMappings.value }
    for (const row of missingRows.value) {
      const code = row.item.collegeCode
      if (row.mode === 'existing') {
        const id = Number(row.targetCollegeId)
        if (!id) {
          toast.warning(`请选择学院：${code}`)
          return
        }
        next[code] = id
        continue
      }
      const name = row.newCollegeName.trim()
      if (!name) {
        toast.warning(`请填写学院名称：${code}`)
        return
      }
      try {
        next[code] = await createCollege({ collegeCode: code, collegeName: name, sort: 0, status: 0 })
      } catch (caught) {
        // 并发下该编码可能已被创建：刷新下拉后按编码找回，找到就直接用
        try {
          collegeOptions.value = await fetchCollegeOptions()
        } catch {
          // 忽略刷新失败，按原错误处理
        }
        const existing = collegeOptions.value.find((option) => option.collegeCode === code)
        if (existing) {
          next[code] = existing.id
        } else {
          toast.error(caught instanceof Error ? caught.message : `创建学院失败：${code}`)
          return
        }
      }
    }
    collegeMappings.value = next
    missingOpen.value = false
    await runPreview()
  } finally {
    resolvingMissing.value = false
  }
}

async function changeMode(next: OrgImportMode): Promise<void> {
  if (mode.value === next || previewing.value || committing.value || resolvingMissing.value) return
  mode.value = next
  if (file.value) await runPreview()
}

async function commit(): Promise<void> {
  if (!canCommit.value || !file.value || !preview.value || resolvingMissing.value) return
  const summary = preview.value.sheets
    .map((sheet) => `${sheet.sheet} 新增 ${sheet.create} / 跳过 ${sheet.skip} / 错误 ${sheet.error}`)
    .join('；')
  const ok = await confirm.ask({
    title: '确认导入组织架构',
    message: `将按当前预览结果写入数据库：${summary}。导入为整批事务，任意一行失败都不会写入。`,
    confirmText: '确认导入',
  })
  if (!ok || !canCommit.value || !file.value || !preview.value || resolvingMissing.value) return

  committing.value = true
  error.value = ''
  try {
    const committed = await commitOrgImport(file.value, mode.value, collegeMappings.value)
    result.value = committed
    if (committed.committed) {
      toast.success('架构导入完成')
      preview.value = null
    } else {
      toast.error('整批提交未通过校验；此前单独新建的学院仍然保留')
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
  if (previewing.value || committing.value || resolvingMissing.value) return
  file.value = null
  preview.value = null
  result.value = null
  error.value = ''
  collegeMappings.value = {}
  missingOpen.value = false
}

// 提交时重新校验的结果优先，避免展示提交前的过期预览。
const issues = computed(() => result.value?.issues ?? preview.value?.issues ?? [])
const importStep = computed(() => result.value?.committed ? 4 : preview.value ? 3 : file.value ? 2 : 1)
const steps = ['选择模式', '上传文件', '校验确认', '导入结果']
const stepRail = ref<HTMLOListElement | null>(null)
const stepThumb = ref<HTMLElement | null>(null)
const stages = ref<HTMLElement | null>(null)
let stepObserver: ResizeObserver | undefined

function syncStep(instant = false): void {
  const current = stepRail.value?.querySelector<HTMLElement>('[aria-current="step"]') ?? null
  slideThumb(stepThumb.value, current, 'x', instant)
}

watch(importStep, async (step, previous) => {
  await nextTick()
  syncStep()
  const stage = stages.value?.querySelector(`[data-import-stage="${step}"]`)
  if (stage && !motionSkipped()) {
    gsap.fromTo(stage, { x: step > previous ? 28 : -28, opacity: 0 }, {
      x: 0, opacity: 1, duration: 0.5, ease: EASE.glide, clearProps: 'transform,opacity', overwrite: 'auto',
    })
  }
})
onMounted(() => {
  if (!stepRail.value) return
  stepObserver = new ResizeObserver(() => syncStep(true))
  stepObserver.observe(stepRail.value)
  syncStep(true)
})
onBeforeUnmount(() => {
  stepObserver?.disconnect()
  if (stepThumb.value) gsap.killTweensOf(stepThumb.value)
  if (stages.value) gsap.killTweensOf(stages.value.querySelectorAll('[data-import-stage]'))
})
</script>

<template>
  <div ref="stages" class="org-import education-page">
    <EducationHeader current="import"
      title="架构导入"
      description="用一个 Excel 同时导入学院、专业、班级；先预览校验，再整批写入。"
    >
      <template #actions>
        <AppButton :disabled="previewing || committing || resolvingMissing" @click="downloadTemplate">下载模板</AppButton>
        <AppButton variant="primary" icon="plus" :disabled="previewing || committing || resolvingMissing" @click="pickFile">选择文件</AppButton>
        <input ref="fileInput" class="visually-hidden" type="file" accept=".xlsx" @change="onFileSelected">
      </template>
    </EducationHeader>

    <ol ref="stepRail" class="org-import__steps m-groove" aria-label="架构导入进度">
      <li v-for="(step, index) in steps" :key="step" :class="{ 'is-active': importStep === index + 1, 'is-done': importStep > index + 1 }" :aria-current="importStep === index + 1 ? 'step' : undefined">
        <span>{{ index + 1 }}</span><strong>{{ step }}</strong>
      </li>
      <li ref="stepThumb" class="org-import__step-thumb m-pill" aria-hidden="true" />
    </ol>
    <aside class="edu-guidance"><strong>整批导入</strong><span>正式提交时会再次校验，全部通过后按学院 → 专业 → 班级写入。注意：在缺失学院弹窗中选择新建并确认，会提前创建学院，不属于这次整批提交。</span></aside>

    <AppCard class="org-import__card" data-import-stage="1">
      <template #title>1. 选择导入模式</template>
      <template #description>首次初始化建议“仅新增”；重复导入用“跳过已存在”。</template>
      <div class="org-import__modes" role="radiogroup" aria-label="导入模式">
        <label v-for="item in modes" :key="item.value" class="org-import__mode" :class="{ 'is-active': mode === item.value }">
          <input
            type="radio"
            name="org-import-mode"
            :disabled="previewing || committing || resolvingMissing"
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

    <AppCard class="org-import__card" data-import-stage="2">
      <template #title>2. 上传并预览</template>
      <template #description>模板包含 学院 / 专业 / 班级 / 填写说明，末尾附当前数据库的编码参照页。</template>

      <div v-if="!file" class="org-import__drop" @click="pickFile" @keydown.enter.prevent="pickFile" @keydown.space.prevent="pickFile" tabindex="0" role="button">
        <p><strong>点击选择 .xlsx 文件</strong></p>
        <p>单文件 ≤10MB；建议先下载模板填写</p>
      </div>

      <div v-else class="org-import__file">
        <div>
          <strong>{{ file.name }}</strong>
          <small>{{ fileSizeText }}</small>
        </div>
        <div class="org-import__file-actions">
          <AppButton size="s" :disabled="previewing || committing" @click="pickFile">重新选择</AppButton>
          <AppButton size="s" variant="ghost" :disabled="previewing || committing" @click="reset">移除</AppButton>
        </div>
      </div>

      <p v-if="error" class="org-import__error" role="alert">{{ error }}</p>

      <div v-if="previewing" class="org-import__loading" role="status" aria-live="polite">
        <span class="org-import__spinner" aria-hidden="true"></span>
        <span>正在校验文件…（行数较多时可能需要几秒）</span>
      </div>
      <div v-if="committing" class="org-import__loading" role="status" aria-live="polite">
        <span class="org-import__spinner" aria-hidden="true"></span>
        <span>正在写入数据库…</span>
      </div>
    </AppCard>

    <template v-if="preview">
      <AppCard class="org-import__card" data-import-stage="3">
        <template #title>3. 预览结果</template>
        <template #description>
          {{ preview.canCommit ? '校验通过，可以导入。' : `发现 ${preview.errorCount} 个错误，请修改文件后重新预览。` }}
        </template>

        <div v-if="preview.missingColleges?.length" class="org-import__missing" role="alert">
          <div>
            <strong>发现 {{ preview.missingColleges.length }} 个缺失学院</strong>
            <p>文件中引用的学院编码在系统里不存在。可改选已有学院或按编码新建，确认后会自动重新校验。</p>
          </div>
          <AppButton size="s" @click="missingOpen = true">处理缺失学院</AppButton>
        </div>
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

    <AppCard v-if="result?.committed" class="org-import__card" data-import-stage="4">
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
        title="本次整批数据未写入"
        description="提交校验未通过，未写入本次整批数据。若此前已在弹窗创建学院，该学院不会因本次失败被撤销。请查看问题后重新预览。"
      />
    </AppCard>

    <dialog ref="missingDialogRef" class="org-import__dialog" @close="missingOpen = false">
      <form @submit.prevent="confirmMissing">
        <header>
          <div>
            <h2>学院不存在，请确认处理方式</h2>
            <p>以下学院编码在文件中被专业/班级引用，但系统里没有。可改选已有学院，或按原编码新建。</p>
          </div>
          <button type="button" aria-label="关闭" @click="missingOpen = false">×</button>
        </header>
        <div class="org-import__dialog-body">
          <div class="org-import__table-wrap">
            <table>
              <thead>
                <tr>
                  <th scope="col">学院编码</th>
                  <th scope="col">涉及专业</th>
                  <th scope="col">影响行数</th>
                  <th scope="col">处理方式</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="row in missingRows" :key="row.item.collegeCode">
                  <td><strong>{{ row.item.collegeCode }}</strong></td>
                  <td>{{ row.item.majorNames.length ? row.item.majorNames.join('、') : '—' }}</td>
                  <td>{{ row.item.count }} 行<small>（第 {{ row.item.rowNumbers.slice(0, 6).join('、') }} 行）</small></td>
                  <td>
                    <div class="org-import__resolve-cell">
                      <select v-model="row.mode" aria-label="处理方式">
                        <option value="existing">使用已有学院</option>
                        <option value="new">按编码新建学院</option>
                      </select>
                      <select v-if="row.mode === 'existing'" v-model="row.targetCollegeId" aria-label="选择已有学院">
                        <option value="">请选择学院</option>
                        <option v-for="option in collegeOptions" :key="option.id" :value="String(option.id)">
                          {{ option.collegeName }} · {{ option.collegeCode }}
                        </option>
                      </select>
                      <input
                        v-else
                        v-model="row.newCollegeName"
                        placeholder="学院名称，如 信息工程学院"
                        aria-label="新学院名称"
                      >
                    </div>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
          <p class="org-import__hint">
            确认后若选择「新建学院」会立即写入学院表；随后按映射重新校验，校验通过才允许正式导入。
          </p>
        </div>
        <footer>
          <AppButton type="button" @click="missingOpen = false">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="resolvingMissing">确认并重新校验</AppButton>
        </footer>
      </form>
    </dialog>
  </div>
</template>

<style scoped>
.org-import { width:100%; min-width:0; }
.org-import__steps { position:relative; display:grid; grid-template-columns:repeat(4,minmax(0,1fr)); gap:4px; margin:0 0 var(--space-5); padding:4px; list-style:none; border-radius:var(--r-sm); }
.org-import__steps li:not(.org-import__step-thumb) { position:relative; z-index:1; display:flex; align-items:center; gap:var(--space-2); padding:var(--space-2); color:var(--color-text-secondary); }
.org-import__step-thumb { position:absolute; inset:4px auto 4px 0; border-radius:var(--r-xs); pointer-events:none; }
.org-import__steps li > span { display:grid; place-items:center; width:2rem; height:2rem; flex:none; border-radius:50%; background:var(--color-bg-sunken); font-variant-numeric:tabular-nums; }
.org-import__steps li.is-active { color:var(--color-brand); }
.org-import__steps .is-done > span { color:var(--color-text-inverse); background:var(--color-brand); }
@media(max-width:600px) {
  .org-import__steps li:not(.org-import__step-thumb) { flex-direction:column; gap:4px; text-align:center; font-size:var(--font-size-xs); }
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
  display: flex;
  align-items: center;
  gap: var(--space-2);
  margin-top: var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.org-import__spinner {
  width: 1rem;
  height: 1rem;
  border: 2px solid var(--color-border-subtle);
  border-top-color: var(--color-brand);
  border-radius: 50%;
  animation: org-import-spin 0.8s linear infinite;
}

@keyframes org-import-spin {
  to {
    transform: rotate(360deg);
  }
}

.org-import__missing {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  margin-bottom: var(--space-4);
  padding: var(--space-3);
  background: var(--color-warning-weak);
  border: 1px solid var(--color-warning-border);
  border-radius: var(--radius-s);
}

.org-import__missing strong {
  color: var(--color-warning-text);
}

.org-import__missing p {
  margin: var(--space-1) 0 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.org-import__dialog {
  width: min(94vw, 68rem);
  max-height: calc(100dvh - var(--space-6));
  padding: 0;
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-3);
}

.org-import__dialog::backdrop {
  background: var(--color-bg-overlay);
}

.org-import__dialog form {
  display: flex;
  flex-direction: column;
  max-height: inherit;
}

.org-import__dialog header,
.org-import__dialog footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  padding: var(--space-4) var(--space-5);
  border-bottom: 1px solid var(--color-border-subtle);
}

.org-import__dialog header h2,
.org-import__dialog header p {
  margin: 0;
}

.org-import__dialog header p {
  margin-top: var(--space-1);
  color: var(--color-text-tertiary);
}

.org-import__dialog header > button {
  font-size: var(--font-size-2xl);
  cursor: pointer;
  background: none;
  border: 0;
}

.org-import__dialog footer {
  justify-content: flex-end;
  border-top: 1px solid var(--color-border-subtle);
  border-bottom: 0;
}

.org-import__dialog-body {
  max-height: calc(100dvh - 12rem);
  overflow: auto;
  padding: var(--space-5);
}

.org-import__resolve-cell {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.org-import__resolve-cell select,
.org-import__resolve-cell input {
  width: 100%;
  min-width: 12rem;
}

.org-import__hint {
  margin: var(--space-3) 0 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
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
  transition: background-color var(--duration-short) var(--curve-standard);
}

.org-import__table-wrap tbody tr:is(:hover, :has(:focus-visible)) td {
  background: var(--color-bg-hover);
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
