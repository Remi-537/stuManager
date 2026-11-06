<script setup lang="ts">
/** 仪表盘 ECharts 图表：学生性别分布 + 党员支部分布。 */
import { BarChart, PieChart } from 'echarts/charts'
import {
  AriaComponent,
  GraphicComponent,
  GridComponent,
  LegendComponent,
  TooltipComponent,
} from 'echarts/components'
import { init, use, type ECharts, type EChartsCoreOption } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'

import AppCard from '@/components/AppCard.vue'
import type { DashboardChartItem } from '@/api/types'

use([PieChart, BarChart, TooltipComponent, LegendComponent, GridComponent, GraphicComponent, AriaComponent, CanvasRenderer])

const props = defineProps<{
  studentGender: DashboardChartItem[]
  partyBranches: DashboardChartItem[]
}>()

const genderEl = ref<HTMLDivElement | null>(null)
const branchEl = ref<HTMLDivElement | null>(null)
let genderChart: ECharts | null = null
let branchChart: ECharts | null = null
let resizeObserver: ResizeObserver | null = null
let themeObserver: MutationObserver | null = null
const motionQuery = window.matchMedia('(prefers-reduced-motion: reduce)')

const studentTotal = computed(() => props.studentGender.reduce((sum, item) => sum + item.value, 0))
const hasGenderData = computed(() => studentTotal.value > 0)
const hasBranchData = computed(() => props.partyBranches.some((item) => item.value > 0))

function cssVar(name: string): string {
  return getComputedStyle(document.documentElement).getPropertyValue(name).trim()
}

function genderOption(): EChartsCoreOption {
  const total = studentTotal.value
  // 空数据时不要画圆环/中心数字/图例：它们会和"暂无数据"文案叠在一起。
  if (!hasGenderData.value) {
    return {
      animation: false,
      aria: { enabled: true, description: '暂无在读学生数据。' },
      tooltip: { show: false },
      legend: { show: false },
      graphic: [],
      series: [],
    }
  }
  return {
    animation: !motionQuery.matches,
    color: [cssVar('--color-brand'), cssVar('--color-chart-female'), cssVar('--color-border-control')],
    tooltip: {
      trigger: 'item',
      formatter: (params: { name?: string; value?: number; percent?: number }) =>
        `${params.name ?? ''}<br/>${params.value ?? 0} 人（${params.percent ?? 0}%）`,
    },
    legend: {
      bottom: 0,
      icon: 'circle',
      itemWidth: 9,
      itemHeight: 9,
      textStyle: { color: cssVar('--color-text-secondary'), fontSize: 12 },
    },
    aria: {
      enabled: true,
      description: `在读学生共 ${total} 人，${props.studentGender.map((item) => `${item.name}${item.value}人`).join('，')}。`,
    },
    series: [
      {
        name: '学生性别分布',
        type: 'pie',
        radius: ['56%', '76%'],
        center: ['50%', '43%'],
        avoidLabelOverlap: true,
        itemStyle: { borderColor: cssVar('--color-bg-surface'), borderWidth: 3, borderRadius: 5 },
        label: { show: false },
        emphasis: { label: { show: true, fontSize: 14, fontWeight: 600 } },
        data: props.studentGender,
      },
    ],
    graphic: [
      {
        type: 'text',
        left: 'center',
        top: '34%',
        style: { text: total.toLocaleString('zh-CN'), fill: cssVar('--color-text-primary'), fontSize: 28, fontWeight: 600, textAlign: 'center' },
      },
      {
        type: 'text',
        left: 'center',
        top: '47%',
        style: { text: '在读学生', fill: cssVar('--color-text-tertiary'), fontSize: 12, textAlign: 'center' },
      },
    ],
  }
}

function branchOption(): EChartsCoreOption {
  const rows = [...props.partyBranches].sort((a, b) => a.value - b.value)
  // 空数据时隐藏坐标轴与空网格，避免和空态文案叠在一起。
  if (!hasBranchData.value) {
    return {
      animation: false,
      aria: { enabled: true, description: '暂无党员支部数据。' },
      tooltip: { show: false },
      grid: { show: false },
      xAxis: { show: false },
      yAxis: { show: false },
      series: [],
    }
  }
  return {
    animation: !window.matchMedia('(prefers-reduced-motion: reduce)').matches,
    color: [cssVar('--color-brand')],
    grid: { top: 8, right: 36, bottom: 28, left: 16, containLabel: true },
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: (params: Array<{ name?: string; value?: number }>) =>
        `${params[0]?.name ?? ''}<br/>党员 ${params[0]?.value ?? 0} 人`,
    },
    aria: {
      enabled: true,
      description: `各党支部党员人数：${props.partyBranches.map((item) => `${item.name}${item.value}人`).join('，')}。`,
    },
    xAxis: {
      type: 'value',
      minInterval: 1,
      axisLabel: { color: cssVar('--color-text-tertiary'), fontSize: 11 },
      splitLine: { lineStyle: { color: cssVar('--color-border-subtle') } },
    },
    yAxis: {
      type: 'category',
      data: rows.map((item) => item.name),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: cssVar('--color-text-secondary'), width: 150, overflow: 'truncate', fontSize: 12 },
    },
    series: [
      {
        name: '党员人数',
        type: 'bar',
        data: rows.map((item) => item.value),
        barMaxWidth: 22,
        itemStyle: { borderRadius: [0, 6, 6, 0] },
        label: { show: true, position: 'right', color: cssVar('--color-text-secondary'), formatter: '{c} 人' },
      },
    ],
  }
}

function renderCharts(): void {
  if (genderChart) genderChart.setOption(genderOption(), true)
  if (branchChart) branchChart.setOption(branchOption(), true)
}

onMounted(async () => {
  await nextTick()
  if (genderEl.value) genderChart = init(genderEl.value)
  if (branchEl.value) branchChart = init(branchEl.value)
  renderCharts()
  // Canvas 图表不会自动继承 CSS 更新；主题变化后重新读取语义色。
  themeObserver = new MutationObserver(renderCharts)
  themeObserver.observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] })
  motionQuery.addEventListener('change', renderCharts)
  resizeObserver = new ResizeObserver(() => {
    genderChart?.resize()
    branchChart?.resize()
  })
  if (genderEl.value) resizeObserver.observe(genderEl.value)
  if (branchEl.value) resizeObserver.observe(branchEl.value)
})

watch(() => [props.studentGender, props.partyBranches], renderCharts, { deep: true })

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  themeObserver?.disconnect()
  motionQuery.removeEventListener('change', renderCharts)
  genderChart?.dispose()
  branchChart?.dispose()
})
</script>

<template>
  <div class="charts">
    <AppCard class="chart-card" compact>
      <div class="chart-card__head">
        <div><h3>学生男女比例</h3><p>当前在读学生性别构成</p></div>
        <span class="chart-card__mark chart-card__mark--student">学生</span>
      </div>
      <div class="chart-wrap">
        <div ref="genderEl" class="chart" role="img" aria-label="学生男女比例饼图" />
        <p v-if="!hasGenderData" class="chart-empty">暂无在读学生数据</p>
      </div>
    </AppCard>

    <AppCard class="chart-card" compact>
      <div class="chart-card__head">
        <div><h3>党员支部分布</h3><p>预备党员与正式党员按支部统计</p></div>
        <span class="chart-card__mark chart-card__mark--party">党支部</span>
      </div>
      <div ref="branchEl" class="chart" role="img" aria-label="各党支部党员人数条形图" />
      <p v-if="!hasBranchData" class="chart-empty">暂无党员支部数据</p>
    </AppCard>
  </div>
</template>

<style scoped>
.charts { display: grid; grid-template-columns: minmax(18rem, 0.82fr) minmax(24rem, 1.18fr); gap: var(--space-5); }
.chart-card { min-width: 0; }
.chart-card :deep(.card__body) { position: relative; height: 100%; }
.chart-card__head { display: flex; align-items: flex-start; justify-content: space-between; gap: var(--space-3); }
.chart-card__head h3, .chart-card__head p { margin: 0; }
.chart-card__head h3 { font-size: var(--font-size-l); }
.chart-card__head p { margin-top: var(--space-1); color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.chart-card__mark { flex: none; padding: var(--space-1) var(--space-3); font-size: var(--font-size-xs); font-weight: var(--font-weight-medium); border-radius: var(--radius-pill); }
.chart-card__mark--student { color: var(--color-brand); background: var(--color-brand-weak); }
.chart-card__mark--party { color: var(--color-brand); background: var(--color-brand-weak); }
.chart { width: 100%; height: 22rem; margin-top: var(--space-2); }
.chart-wrap { position: relative; }
/* 空态覆盖在图表区域内，不再用 top:55% 压到中心数字上 */
.chart-empty {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0;
  padding: var(--space-4);
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
  text-align: center;
  pointer-events: none;
}
@media (max-width: 900px) { .charts { grid-template-columns: 1fr; } }
@media (max-width: 480px) { .chart { height: 18rem; } }
</style>
