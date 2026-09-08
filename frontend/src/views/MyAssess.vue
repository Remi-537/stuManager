<template>
  <el-card shadow="never">
    <div class="toolbar">
      <span class="tip">这里只展示本人已发布的综合素质测评结果；如需了解评分细则请联系辅导员</span>
    </div>

    <el-table :data="rows" border stripe v-loading="loading" empty-text="暂无已发布的综测结果">
      <el-table-column prop="schemeId" label="方案ID" width="90" />
      <el-table-column prop="totalScore" label="总分" width="100" />
      <el-table-column prop="classRank" label="班级排名" width="100">
        <template #default="{ row }">{{ row.classRank ?? '-' }}</template>
      </el-table-column>
      <el-table-column prop="collegeRank" label="学院排名" width="100">
        <template #default="{ row }">{{ row.collegeRank ?? '-' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 2 ? 'success' : 'warning'">{{ row.statusText }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">查看详细</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 详细：各指标得分明细（只读，无打分入口） -->
    <el-dialog v-model="detailVisible" title="我的综测明细" width="560px">
      <el-descriptions :column="2" border size="small" class="mb12">
        <el-descriptions-item label="总分">{{ current.totalScore }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ current.statusText }}</el-descriptions-item>
        <el-descriptions-item label="班级排名">{{ current.classRank ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="学院排名">{{ current.collegeRank ?? '-' }}</el-descriptions-item>
      </el-descriptions>
      <el-table :data="records" border size="small" empty-text="暂无打分明细">
        <el-table-column prop="indicatorId" label="指标ID" width="90" />
        <el-table-column label="评分人类型" width="120">
          <template #default="{ row }">{{ scorerText(row.scorerType) }}</template>
        </el-table-column>
        <el-table-column prop="score" label="得分" width="90" />
        <el-table-column prop="remark" label="评语" show-overflow-tooltip />
      </el-table>
      <template #footer>
        <el-button type="primary" @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { pageResults, recordPanel, pageStudents } from '../api/assess'

/**
 * 我的综测（学生只读页）
 * - 只展示本人、且已发布以上的结果（后端 publishedOnly + 本人范围）
 * - 明细只读：展示各指标得分，不提供任何打分入口
 */
const rows = ref([])
const loading = ref(false)
const records = ref([])
const current = ref({})
const detailVisible = ref(false)
const myStudentId = ref(null)

const scorerText = (t) => ({ 1: '自评', 2: '班评', 3: '辅导员评' }[t] || '未知')

async function load() {
  loading.value = true
  try {
    const page = await pageResults({ pageNum: 1, pageSize: 50 })
    rows.value = page.records || []
  } finally {
    loading.value = false
  }
}

async function openDetail(row) {
  current.value = row
  records.value = []
  // 学生自己的档案 id：/student/page 在本人范围下只返回一行
  if (!myStudentId.value) {
    try {
      const mine = await pageStudents({ pageNum: 1, pageSize: 1 })
      myStudentId.value = mine.records?.[0]?.id ?? null
    } catch (e) {
      myStudentId.value = null
    }
  }
  if (myStudentId.value) {
    try {
      records.value = await recordPanel({ schemeId: row.schemeId, studentId: myStudentId.value })
    } catch (e) {
      records.value = []
    }
  }
  detailVisible.value = true
}

onMounted(load)
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.tip { color: #909399; font-size: 12px; }
.mb12 { margin-bottom: 12px; }
</style>
