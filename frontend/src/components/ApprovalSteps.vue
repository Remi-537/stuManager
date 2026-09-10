<template>
  <el-steps :active="active" simple size="small" :process-status="processStatus" finish-status="success">
    <el-step v-for="(s, i) in steps" :key="i" :title="s" />
  </el-steps>
</template>

<script setup>
/**
 * 审批进度条（第 35 课需求：所有"有申请进度的申请"都要告诉用户审核到哪一级了）
 *
 * 用法：页面把"状态 → 第几步"的映射算好传进来，组件只负责画。
 *   <ApprovalSteps :steps="['提交', '辅导员审批', '结果']" :active="2" process-status="process" />
 *
 * 约定：
 *   · active = 已完成的步数（el-steps 的语义：active=1 表示第 1 步已完成、第 2 步进行中）；
 *   · 驳回/未通过时传 process-status="error"，让"进行中"那一步显示为红色，一眼看出卡在哪一级被否。
 */
defineProps({
  /** 步骤标题数组（按审批顺序，含"提交"与"结果"） */
  steps: { type: Array, required: true },
  /** 当前进行到第几步（1 = 第 1 步已完成） */
  active: { type: Number, required: true },
  /** 进行中步骤的状态：process 正常 / error 被驳回 / success 全部完成 */
  processStatus: { type: String, default: 'process' },
})
</script>
