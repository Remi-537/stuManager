<script setup lang="ts">
/**
 * 我的综测（学生端）。
 *
 * 综测由 PU 自动计分、取消人工评分：可按学年查看本人实时总分、
 * 班级/学院排名与五维 PU 构成；“全部学年”按学年分列展示，不跨年求和。
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { currentAcademicYear } from '@/utils/academicYear'
import { useUserStore } from '@/stores/user'
import {
  fetchMyHistory,
  fetchMyScore,
  type AssessScore,
  type AssessScoreDimension,
} from '@/api/endpoints/assess'

const loading = ref(false)
const router = useRouter()
const userStore = useUserStore()
const canAward = computed(() => userStore.hasPerm('award:my:list'))
const error = ref<Error | null>(null)
const score = ref<AssessScore | null>(null)
const history = ref<AssessScore[]>([])
const selectedYear = ref(currentAcademicYear())
const isAll = computed(() => selectedYear.value === 'all')
const yearOptions = computed(() => {
  const years = new Set(history.value.map((item) => item.academicYear))
  years.add(currentAcademicYear())
  return [...years].sort().reverse()
})

const dimensions = computed(() => score.value?.dimensions ?? [])
const formulaText = computed(
  () => '总分 = A×20% + B×40% + C×10% + D×10% + E×20%',
)
const cultureNote = computed(() => '学业成绩（B，40%）待接入，本期暂按 0 分计入')

function scoreText(value: number | null | undefined): string {
  return value === null || value === undefined ? '—' : Number(value).toFixed(2)
}

function rankText(value: number | null | undefined): string {
  return value === null || value === undefined ? '—' : String(value)
}

function dimensionPuText(dimension: AssessScoreDimension): string {
  if (dimension.pending) return '学业成绩待接入'
  if (!dimension.puDetails?.length) return '暂无计入的 PU'
  return dimension.puDetails
    .map((item) => `${item.categoryName} ${scoreText(item.puScore)}（${item.itemCount} 条）`)
    .join('、')
}

async function loadHistory(): Promise<void> {
  try {
    history.value = await fetchMyHistory()
  } catch {
    history.value = []
  }
}

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    if (isAll.value) {
      await loadHistory()
      score.value = null
    } else {
      score.value = await fetchMyScore(selectedYear.value)
    }
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('综测成绩加载失败')
  } finally {
    loading.value = false
  }
}

function changeYear(): void {
  void load()
}

onMounted(() => {
  void loadHistory()
  void load()
})
</script>

<template>
  <div class="my-assess">
    <AppPageHeader
      title="我的综测"
      description="综合素质测评按已到账 PU 与官方五维口径实时计算，无需自评打分。"
    >
      <template #actions>
        <AppButton v-if="canAward" variant="secondary" @click="router.push('/my-award')">
          评奖评优
        </AppButton>
        <label class="year-select">
          <span class="visually-hidden">学年</span>
          <select v-model="selectedYear" @change="changeYear">
            <option value="all">全部学年</option>
            <option v-for="year in yearOptions" :key="year" :value="year">{{ year }}</option>
          </select>
        </label>
        <AppButton variant="ghost" icon="refresh" :loading="loading" @click="load">刷新</AppButton>
      </template>
    </AppPageHeader>

    <AppCard v-if="loading" class="section" compact>
      <div class="skeleton-list" aria-busy="true" aria-label="正在加载综测成绩">
        <AppSkeleton :lines="3" height="1.25rem" />
        <AppSkeleton height="7rem" variant="block" />
        <AppSkeleton height="12rem" variant="block" />
      </div>
    </AppCard>

    <AppErrorState
      v-else-if="error"
      :error="error"
      title="综测成绩加载失败"
      @retry="load"
    />

    <AppEmptyState
      v-else-if="!score && !isAll"
      icon="assess"
      title="暂无综测成绩"
      description="未找到你的学生档案或该学年暂无可计分数据，请联系辅导员核对。"
    />

    <template v-else-if="isAll">
      <AppEmptyState
        v-if="!history.length"
        icon="assess"
        title="暂无历年综测成绩"
        description="当前学年及历史学年尚无已到账 PU，参加活动并完成签到后再查看。"
      />
      <template v-else>
        <AppCard v-for="item in history" :key="item.academicYear" class="section" compact>
          <div class="score-hero">
            <div class="score-hero__total">
              <span>学年总分</span>
              <strong>{{ scoreText(item.totalScore) }}</strong>
              <small>{{ item.academicYear }} 学年 · 实时计算</small>
            </div>
            <dl class="score-hero__meta">
              <div>
                <dt>班级排名</dt>
                <dd>{{ rankText(item.classRank) }}</dd>
              </div>
              <div>
                <dt>学院排名</dt>
                <dd>{{ rankText(item.collegeRank) }}</dd>
              </div>
              <div>
                <dt>计入 PU</dt>
                <dd>{{ scoreText(item.puTotal) }}</dd>
              </div>
              <div>
                <dt>学院 / 班级</dt>
                <dd>{{ item.collegeName ?? '—' }} · {{ item.className ?? '未分班' }}</dd>
              </div>
            </dl>
          </div>
        </AppCard>
        <p class="formula__note">
          全部学年按学年分列展示，<strong>不跨学年求和</strong>；历史名次按当前在册学生重算，仅供趋势参考。
        </p>
      </template>
    </template>

    <template v-else-if="score">
      <AppCard class="section" compact>
        <div class="score-hero">
          <div class="score-hero__total">
            <span>当前总分</span>
            <strong>{{ scoreText(score.totalScore) }}</strong>
            <small>{{ score.academicYear }} 学年 · 实时计算</small>
          </div>
          <dl class="score-hero__meta">
            <div>
              <dt>班级排名</dt>
              <dd>{{ rankText(score.classRank) }}</dd>
            </div>
            <div>
              <dt>学院排名</dt>
              <dd>{{ rankText(score.collegeRank) }}</dd>
            </div>
            <div>
              <dt>计入 PU</dt>
              <dd>{{ scoreText(score.puTotal) }}</dd>
            </div>
            <div>
              <dt>学院 / 班级</dt>
              <dd>{{ score.collegeName ?? '—' }} · {{ score.className ?? '未分班' }}</dd>
            </div>
          </dl>
        </div>
      </AppCard>

      <p class="formula">{{ formulaText }}</p>
      <p class="formula__note">
        {{ cultureNote }}；只统计已到账且已归类的活动 PU，待发放、已撤销与未归类流水不计入。
      </p>

      <AppCard class="section" divided>
        <template #title>五维构成</template>
        <template #description>维度得分 = 基础分 + 该维度 PU 积分；排名随 PU 到账实时变化。</template>

        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>维度</th>
                <th>权重</th>
                <th>基础分</th>
                <th>PU 原始分</th>
                <th>维度得分</th>
                <th>加权得分</th>
                <th>PU 构成</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="dimension in dimensions" :key="dimension.dimensionCode">
                <td>
                  <span class="letter">{{ dimension.letter }}</span>
                  <strong>{{ dimension.dimensionName }}</strong>
                  <small>{{ dimension.pending ? '学业成绩待接入' : 'PU 自动计分' }}</small>
                </td>
                <td>{{ dimension.weight }}%</td>
                <td>{{ scoreText(dimension.baseScore) }}</td>
                <td>{{ scoreText(dimension.rawValue) }}</td>
                <td><strong>{{ scoreText(dimension.score) }}</strong></td>
                <td>{{ scoreText(dimension.weightedScore) }}</td>
                <td>{{ dimensionPuText(dimension) }}</td>
              </tr>
            </tbody>
          </table>
        </div>

        <p class="table-note">
          PU 积分按活动实际发放值直接累加，不折算、不封顶；「其它」类别暂不计分。
        </p>
      </AppCard>
    </template>
  </div>
</template>

<style scoped>
.my-assess {
  max-width: 1200px;
}

.section {
  margin-bottom: var(--space-4);
}

.year-select select {
  min-height: 2.25rem;
  padding: 0 var(--space-3);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
}

.skeleton-list {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.score-hero {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-6);
  align-items: center;
}

.score-hero__total {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  align-items: flex-start;
  min-width: 12rem;
  padding: var(--space-4) var(--space-5);
  color: var(--color-brand);
  background: var(--color-brand-weak);
  border-radius: var(--radius-m);
}

.score-hero__total span {
  font-size: var(--font-size-s);
}

.score-hero__total strong {
  font-size: var(--font-size-3xl);
  line-height: 1;
}

.score-hero__total small {
  color: var(--color-text-secondary);
  font-size: var(--font-size-xs);
}

.score-hero__meta {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-5);
  margin: 0;
}

.score-hero__meta > div {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
}

.score-hero__meta dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.score-hero__meta dd {
  margin: 0;
  color: var(--color-text-primary);
  font-size: var(--font-size-m);
}

.formula {
  margin: 0 0 var(--space-2);
  padding: var(--space-3) var(--space-4);
  color: var(--color-brand);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-semibold);
  background: var(--color-brand-weak);
  border-radius: var(--radius-s);
}

.formula__note {
  margin: 0 0 var(--space-4);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.table-wrap {
  overflow-x: auto;
}

table {
  width: 100%;
  min-width: 52rem;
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
  font-weight: var(--font-weight-medium);
  white-space: nowrap;
}

td {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

td strong {
  color: var(--color-text-primary);
}

td small {
  display: block;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.letter {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 1.5rem;
  height: 1.5rem;
  margin-right: var(--space-2);
  color: var(--color-brand);
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-semibold);
  background: var(--color-brand-weak);
  border-radius: var(--radius-s);
}

.table-note {
  margin: var(--space-3) 0 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

@media (max-width: 767px) {
  .score-hero,
  .score-hero__meta {
    flex-direction: column;
    align-items: flex-start;
    gap: var(--space-3);
  }
}
</style>
