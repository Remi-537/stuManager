<template>
  <el-card shadow="never">
    <div v-loading="loading" class="myleague">
      <!-- 有团员档案：身份卡 -->
      <el-descriptions v-if="league" title="我的团员档案" :column="2" border class="league-card">
        <el-descriptions-item label="姓名">{{ league.studentName || store.userInfo?.realName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="学号">{{ league.studentNo || store.userInfo?.userNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="归属学院">{{ league.collegeName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="班级">{{ league.className || '-' }}</el-descriptions-item>
        <el-descriptions-item label="团支部">{{ league.branchName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="入团日期">{{ league.joinDate || '-' }}</el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ league.remark || '-' }}</el-descriptions-item>
      </el-descriptions>
      <p v-if="league" class="tip">团员信息如有误请联系辅导员更新。</p>

      <!-- 无团员档案：空态说明（本页不含任何入党流程控件，入党请走"我的入党"） -->
      <el-empty v-else-if="!loading" description="暂无团员档案">
        <p class="tip">团员档案由各学院团委统一建档维护，如确认本人是团员但这里为空，请联系辅导员或学院团委。</p>
      </el-empty>
    </div>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getMyLeague } from '../api/party'
import { useUserStore } from '../stores/user'

const store = useUserStore()
const loading = ref(false)
const league = ref(null)

async function load() {
  loading.value = true
  try {
    league.value = await getMyLeague() // 无档案 data=null
  } finally { loading.value = false }
}

onMounted(load)
</script>

<style scoped>
.myleague { min-height: 240px; }
.league-card { max-width: 820px; }
.tip { color: #909399; font-size: 13px; line-height: 1.8; max-width: 640px; }
</style>
