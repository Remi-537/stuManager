<script setup lang="ts">
import { computed } from 'vue'
import type { AiBusinessResult } from '@/api/endpoints/ai'
const props = defineProps<{ item: AiBusinessResult }>()
const labels: Record<string, string> = {
  studentNo: '学号', studentName: '姓名', className: '班级', collegeName: '学院', buildingName: '寝室楼', roomNo: '寝室号',
  leaveType: '请假类型', startTime: '开始时间', endTime: '结束时间', reason: '请假原因', description: '事件描述',
  occurTime: '事件时间', discLevel: '处分级别', decisionDate: '决定日期', decisionStatus: '处分状态', eventStatus: '事件状态',
  itemName: '项目名称', academicYear: '学年', totalScore: '综测总分', classRank: '班级排名', collegeRank: '学院排名',
  effectiveDisciplineCount: '当前有效处分数', hasEffectiveDiscipline: '是否存在有效处分', statusText: '状态说明', status: '记录状态码', note: '说明', message: '提示', conclusion: '核查结论', page: '当前页', hasMore: '还有后续记录',
}
const data = computed(() => (props.item.result.data ?? props.item.result) as Record<string, unknown>)
const reviewSections = computed(() => ['discipline', 'awards', 'assessment'].flatMap((key) => {
  const value = data.value[key]
  if (!value || typeof value !== 'object') return []
  const section = value as Record<string, unknown>
  const label = ({ discipline: '处分核查', awards: '评奖记录', assessment: '综测核查' } as Record<string, string>)[key]
  return [{ key, label, status: section.status, note: section.note,
    records: Array.isArray(section.records) ? section.records as Record<string, unknown>[] : [section] }]
}))
const queriedAt = computed(() => String(props.item.result.queriedAt ?? '').replace('T', ' ').slice(0, 19))
const rows = computed(() => {
  const value = data.value.records ?? data.value.candidates
  return Array.isArray(value) ? value as Record<string, unknown>[] : [data.value]
})
function entries(row: Record<string, unknown>): [string, unknown][] {
  return Object.entries(row).filter(([key, value]) => labels[key] && (value === null || typeof value !== 'object'))
}
function display(key: string, value: unknown): string {
  if (value == null || value === '') return '暂无记录'
  if (key === 'decisionStatus') return ({ 0: '决定中', 1: '已生效', 2: '已解除' } as Record<string, string>)[String(value)] ?? String(value)
  if (key === 'discLevel') return ({ 0: '无处分', 1: '警告', 2: '严重警告', 3: '记过', 4: '留校察看', 5: '开除学籍' } as Record<string, string>)[String(value)] ?? String(value)
  if (value === 'DENIED_OR_INVALID') return '未执行：无权限或参数不符合要求'
  if (value === 'QUERY_FAILED') return '查询服务失败，不能视为无记录'
  if (value === 'NEEDS_MANUAL_REVIEW') return '需人工核实，不自动审批'
  if (value === 'NOT_AUTHORIZED') return '无查询权限，不能据此认定无记录'
  if (value === 'NO_RECORDS' || value === 'NO_DATA') return '本次范围内未找到记录'
  if (value === 'AVAILABLE') return '已查询到记录'
  if (typeof value === 'boolean') return value ? '是' : '否'
  return String(value)
}
</script>

<template>
  <section class="ai-evidence" :aria-label="`${item.label}原始记录`">
    <p class="ai-evidence__meta">业务系统 · {{ queriedAt || '本次查询' }}</p>
    <div class="ai-evidence__body">
      <p v-if="!rows.length">本次查询范围内未找到记录，不代表其他范围或系统外不存在记录。</p>
      <dl v-for="(row, index) in rows" :key="index">
        <template v-for="([key, value]) in entries(row)" :key="key">
          <dt>{{ labels[key] }}</dt><dd>{{ display(key, value) }}</dd>
        </template>
      </dl>
      <p v-if="data.needsSelection">存在同名学生，请提供明确学号后继续。</p>
      <p v-if="data.hasMore">当前仅显示部分记录，可继续查询下一页。</p>
      <p v-if="data.note && rows[0] !== data">{{ data.note }}</p>
      <section v-for="section in reviewSections" :key="section.key">
        <h4>{{ section.label }}</h4>
        <p v-if="section.status">{{ display('status', section.status) }}</p>
        <dl v-for="(row, index) in section.records" :key="index">
          <template v-for="([key, value]) in entries(row)" :key="key"><dt>{{ labels[key] }}</dt><dd>{{ display(key, value) }}</dd></template>
        </dl>
        <p v-if="section.note">{{ section.note }}</p>
      </section>
      <p v-if="data.application">最终结论需老师依据项目制度人工复核。</p>
    </div>
  </section>
</template>

<style scoped>
/* finesse: component · existing product tokens · quiet inline evidence, no card container */
.ai-evidence { margin: 0; padding: 0; background: transparent; color: var(--color-text-secondary); font-family: var(--font-family-base); font-size: var(--font-size-s); line-height: var(--line-height-relaxed); }
.ai-evidence__meta { margin: 0 0 var(--space-3); color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.ai-evidence__body { padding: 0; }
dl { display: grid; grid-template-columns: minmax(4.5rem, auto) minmax(0, 1fr); gap: var(--space-2) var(--space-4); margin: 0; padding: var(--space-3) 0; }
dl + dl { border-top: 1px solid var(--color-border-subtle); }
dl:empty { display: none; }
dt { color: var(--color-text-tertiary); } dd { margin: 0; white-space: pre-wrap; overflow-wrap: anywhere; }
p { margin: 0 0 var(--space-3); }
h4 { margin: var(--space-4) 0 var(--space-2); font-size: inherit; font-weight: var(--font-weight-medium); color: var(--color-text-primary); }
</style>
