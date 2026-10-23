<script setup lang="ts">
/**
 * 我的综测（学生端）。
 *
 * 学生只能看到本院方案；启用中的方案可自评，已发布/公示的结果可查看。
 */
import { computed, onMounted, reactive, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import {
  fetchRecordPanel,
  fetchResultPage,
  fetchSchemeIndicators,
  fetchSchemePage,
  submitRecord,
  type AssessIndicatorWeight,
  type AssessRecord,
  type AssessResult,
  type AssessScheme,
} from '@/api/endpoints/assess'
import { fetchStudents, type StudentVO } from '@/api/endpoints/student'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'

const toast = useToast()
const userStore = useUserStore()

const canScore = computed(() => userStore.hasPerm('assess:record:add'))
const canResult = computed(() => userStore.hasPerm('assess:result:list'))

const loading = ref(false)
const error = ref<Error | null>(null)
const schemes = ref<AssessScheme[]>([])
const student = ref<StudentVO | null>(null)
const schemeId = ref('')
const weights = ref<AssessIndicatorWeight[]>([])
const records = ref<AssessRecord[]>([])
const values = reactive<Record<string, string>>({})
const saving = ref(false)
const panelError = ref('')
const result = ref<AssessResult | null>(null)

const selectedScheme = computed(() => schemes.value.find((item) => String(item.id) === schemeId.value) ?? null)
const enabledSchemes = computed(() => schemes.value.filter((item) => item.status === 1))
const publishedSchemes = computed(() => schemes.value.filter((item) => item.status >= 1))

function messageOf(caught: unknown, fallback: string): string {
  return caught instanceof Error ? caught.message : fallback
}

function termText(term: number): string {
  return term === 2 ? '下学期' : '上学期'
}

function scoreKey(indicatorId: number): string {
  return String(indicatorId)
}

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const [schemePage, studentPage] = await Promise.all([
      fetchSchemePage({ pageNum: 1, pageSize: 100 }),
      fetchStudents({ pageNum: 1, pageSize: 1 }),
    ])
    schemes.value = schemePage.records.filter((item) => item.status >= 1)
    student.value = studentPage.records[0] ?? null
    if (!schemeId.value) {
      schemeId.value = String(enabledSchemes.value[0]?.id ?? publishedSchemes.value[0]?.id ?? '')
    }
    if (schemeId.value) await loadScheme()
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('综测信息加载失败')
  } finally {
    loading.value = false
  }
}

async function loadScheme(): Promise<void> {
  panelError.value = ''
  weights.value = []
  records.value = []
  result.value = null
  Object.keys(values).forEach((key) => delete values[key])
  if (!schemeId.value) return
  const id = Number(schemeId.value)
  if (canScore.value && selectedScheme.value?.status === 1) {
    try {
      weights.value = await fetchSchemeIndicators(id)
      if (student.value) {
        records.value = await fetchRecordPanel(id, student.value.id)
        for (const record of records.value) {
          if (record.scorerType === 1) values[scoreKey(record.indicatorId)] = String(record.score)
        }
      }
    } catch (caught) {
      panelError.value = messageOf(caught, '自评面板加载失败')
    }
  }
  if (canResult.value && selectedScheme.value && selectedScheme.value.status >= 1) {
    try {
      const page = await fetchResultPage({ schemeId: id, pageNum: 1, pageSize: 10 })
      result.value = page.records[0] ?? null
    } catch {
      result.value = null
    }
  }
}

async function saveSelfScores(): Promise<void> {
  if (!student.value || !schemeId.value || saving.value) return
  const payloads: Array<{ indicatorId: number; score: number }> = []
  for (const weight of weights.value) {
    const raw = values[scoreKey(weight.indicatorId)]
    if (raw === undefined || raw === '') continue
    const score = Number(raw)
    if (!Number.isFinite(score) || score < 0 || score > 100) {
      panelError.value = `「${weight.indicatorName}」的分数须在 0~100 之间`
      return
    }
    payloads.push({ indicatorId: weight.indicatorId, score })
  }
  if (!payloads.length) {
    panelError.value = '没有可保存的分数'
    return
  }
  saving.value = true
  panelError.value = ''
  try {
    for (const payload of payloads) {
      await submitRecord({
        schemeId: Number(schemeId.value),
        studentId: student.value.id,
        indicatorId: payload.indicatorId,
        scorerType: 1,
        score: payload.score,
      })
    }
    toast.success(`已保存 ${payloads.length} 条自评`)
    await loadScheme()
  } catch (caught) {
    panelError.value = messageOf(caught, '保存失败，请稍后重试')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="my-assess">
    <AppPageHeader title="我的综测" description="查看本院测评方案与已发布结果；开放期内可完成自评。" />

    <AppCard v-if="loading" compact><p class="muted">正在加载…</p></AppCard>
    <AppErrorState v-else-if="error" :error="error" title="综测信息加载失败" @retry="load" />

    <template v-else>
      <AppCard class="scheme-picker" compact>
        <div class="scheme-picker__row">
          <label class="select-field">
            <span>测评方案</span>
            <select v-model="schemeId" @change="loadScheme">
              <option value="">请选择方案</option>
              <option v-for="item in schemes" :key="item.id" :value="String(item.id)">
                {{ item.name }}（{{ item.academicYear }} · {{ termText(item.term) }}）
              </option>
            </select>
          </label>
          <div v-if="selectedScheme" class="scheme-meta">
            <span>状态：{{ selectedScheme.statusText ?? (selectedScheme.status === 0 ? '草稿' : selectedScheme.status === 1 ? '启用' : '锁定') }}</span>
            <span>打分：{{ selectedScheme.startDate }} ~ {{ selectedScheme.endDate }}</span>
          </div>
        </div>
      </AppCard>

      <AppEmptyState v-if="!schemeId" icon="assess" title="暂无可用测评方案"
        description="本院方案开放后会显示在这里。" />

      <template v-else>
        <AppCard v-if="canScore && selectedScheme?.status === 1" class="score-card" divided>
          <template #title>我的自评</template>
          <template #description>只填自己的分数；同一指标重新保存会覆盖旧分。</template>
          <p v-if="panelError" class="form-error" role="alert">{{ panelError }}</p>
          <div v-if="weights.length" class="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>指标</th>
                  <th>权重</th>
                  <th>我的分数</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="item in weights" :key="item.indicatorId">
                  <td>
                    <strong>{{ item.indicatorName ?? '未知指标' }}</strong>
                    <small>{{ item.indicatorCode ?? '—' }}</small>
                  </td>
                  <td>{{ item.weight }}%</td>
                  <td>
                    <input
                      v-model="values[scoreKey(item.indicatorId)]"
                      class="score-input"
                      type="number"
                      min="0"
                      max="100"
                      step="0.01"
                      :aria-label="`${item.indicatorName} 自评分数`"
                    >
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
          <AppEmptyState v-else compact icon="assess" title="方案暂未配置指标" />
          <template #actions>
            <AppButton v-if="weights.length" variant="primary" :loading="saving" @click="saveSelfScores">保存自评</AppButton>
          </template>
        </AppCard>

        <AppCard v-if="canResult" class="result-card" divided>
          <template #title>我的测评结果</template>
          <template #description>只有已发布或已公示的结果会显示。</template>
          <div v-if="result" class="result-view">
            <div class="result-view__score">
              <strong>{{ result.totalScore }}</strong>
              <span>总分</span>
            </div>
            <dl>
              <div><dt>班级排名</dt><dd>{{ result.classRank ?? '—' }}</dd></div>
              <div><dt>学院排名</dt><dd>{{ result.collegeRank ?? '—' }}</dd></div>
              <div><dt>状态</dt><dd>{{ result.statusText ?? '—' }}</dd></div>
            </dl>
          </div>
          <AppEmptyState v-else compact icon="assess" title="暂无已发布结果"
            description="方案完成打分、计算并发布后，这里会显示你的总分和排名。" />
        </AppCard>
      </template>
    </template>
  </div>
</template>

<style scoped>
.my-assess {
  max-width: 1100px;
}

.scheme-picker,
.score-card,
.result-card {
  margin-bottom: var(--space-4);
}

.scheme-picker__row {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-4);
  align-items: end;
}

.scheme-meta {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.select-field {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  min-width: 16rem;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
}

.select-field select,
.score-input {
  min-height: 40px;
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

.score-input {
  width: 8rem;
}

.table-wrap {
  overflow-x: auto;
}

table {
  width: 100%;
  border-collapse: collapse;
}

th,
td {
  padding: var(--space-3);
  text-align: left;
  vertical-align: middle;
  border-bottom: 1px solid var(--color-border-subtle);
}

th {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

td {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

td strong {
  display: block;
  color: var(--color-text-primary);
}

td small {
  display: block;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.result-view {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-6);
  align-items: center;
}

.result-view__score {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
  padding: var(--space-4) var(--space-6);
  color: var(--color-brand);
  background: var(--color-brand-weak);
  border-radius: var(--radius-m);
}

.result-view__score strong {
  font-size: 2.5rem;
  line-height: 1;
}

.result-view__score span {
  font-size: var(--font-size-s);
}

.result-view dl {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-5);
  margin: 0;
}

.result-view dl > div {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
}

.result-view dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.result-view dd {
  margin: 0;
  color: var(--color-text-primary);
  font-size: var(--font-size-m);
}

.muted {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.form-error {
  margin: 0 0 var(--space-3);
  color: var(--color-danger-text);
  font-size: var(--font-size-s);
}
</style>
