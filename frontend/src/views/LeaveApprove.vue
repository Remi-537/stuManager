<template>
  <el-card shadow="never">
    <!-- 审批列表：GET /leave/approve/page?status=&keyword=（数据范围：admin 全部/书记本院/辅导员本班） -->
    <el-form inline class="toolbar">
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 150px">
          <el-option label="待辅导员审批" :value="1" />
          <el-option label="待书记审批" :value="2" />
          <el-option label="已批准" :value="3" />
          <el-option label="已驳回" :value="4" />
          <el-option label="已撤销" :value="7" />
        </el-select>
      </el-form-item>
      <el-form-item label="学生姓名">
        <el-input v-model="query.keyword" placeholder="姓名模糊" clearable style="width: 140px" @keyup.enter="search" />
      </el-form-item>
      <el-form-item label="学院">
        <el-select v-model="query.filterCollegeId" placeholder="全部" clearable filterable style="width: 160px">
          <el-option v-for="c in colleges" :key="c.id" :label="c.collegeName" :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="班级">
        <el-select v-model="query.filterClassId" placeholder="全部" clearable filterable style="width: 180px">
          <el-option v-for="c in classes" :key="c.id" :label="c.className" :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="rows" border stripe v-loading="loading">
      <el-table-column prop="studentName" label="学生" width="100" />
      <el-table-column label="班级" min-width="130">
        <template #default="{ row }">{{ row.className || '-' }}</template>
      </el-table-column>
      <el-table-column label="类型" width="90">
        <template #default="{ row }">{{ row.leaveTypeText || row.leaveType }}</template>
      </el-table-column>
      <el-table-column label="开始时间" width="155">
        <template #default="{ row }">{{ fmt(row.startTime) }}</template>
      </el-table-column>
      <el-table-column label="结束时间" width="155">
        <template #default="{ row }">{{ fmt(row.endTime) }}</template>
      </el-table-column>
      <el-table-column prop="days" label="天数" width="70" />
      <el-table-column prop="reason" label="事由" min-width="160" show-overflow-tooltip />
      <el-table-column label="状态" width="120">
        <template #default="{ row }">
          <el-tag size="small" :type="statusInfo(row.status).type">{{ row.statusText || statusInfo(row.status).text }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <!-- 第 44 课：所有行提供"查看详情"（请假单全字段 + 审批记录时间线） -->
          <el-button link type="info" @click="openDetail(row)">查看详情</el-button>
          <!-- 待辅导员/待书记：同意/驳回（第 29 课整改：销假功能已移除） -->
          <template v-if="row.status === 1 || row.status === 2">
            <el-button link type="success" @click="openApprove(row, 1)">同意</el-button>
            <el-button link type="danger" @click="openApprove(row, 0)">驳回</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                   :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   :page-sizes="[10, 20, 50]" @current-change="loadRows" @size-change="loadRows" />

    <!-- 审批对话框：POST /leave/approve/{id}（后端三重校验：状态机/级别/数据范围） -->
    <el-dialog v-model="approveVisible" :title="approveAction === 1 ? '同意请假申请' : '驳回请假申请'" width="480px">
      <p class="dlg-student">学生：{{ current.studentName }}（{{ current.className }}），请假 {{ current.days }} 天</p>
      <el-input v-model="opinion" type="textarea" :rows="3" maxlength="500" show-word-limit
                :placeholder="approveAction === 1 ? '审批意见（可空）' : '驳回原因（建议填写，将通知学生）'" />
      <template #footer>
        <el-button @click="approveVisible = false">取消</el-button>
        <el-button :type="approveAction === 1 ? 'success' : 'danger'" :loading="saving"
                   @click="submitApprove">确认{{ approveAction === 1 ? '同意' : '驳回' }}</el-button>
      </template>
    </el-dialog>

    <!-- 请假单详情对话框（第 44 课）：主数据取列表行；审批记录走 GET /leave/apply/{id}/approves -->
    <el-dialog v-model="detailVisible" title="请假单详情" width="640px">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="学生">{{ currentRow.studentName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="班级">{{ currentRow.className || '-' }}</el-descriptions-item>
        <el-descriptions-item label="请假类型">{{ currentRow.leaveTypeText || currentRow.leaveType || '-' }}</el-descriptions-item>
        <el-descriptions-item label="天数">{{ currentRow.days != null ? `${currentRow.days} 天` : '-' }}</el-descriptions-item>
        <el-descriptions-item label="开始时间">{{ fmt(currentRow.startTime) }}</el-descriptions-item>
        <el-descriptions-item label="结束时间">{{ fmt(currentRow.endTime) }}</el-descriptions-item>
        <el-descriptions-item label="提交时间">{{ fmt(currentRow.createTime) }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag size="small" :type="statusInfo(currentRow.status).type">
            {{ currentRow.statusText || statusInfo(currentRow.status).text }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="事由" :span="2">{{ currentRow.reason || '-' }}</el-descriptions-item>
      </el-descriptions>

      <el-divider content-position="left">审批记录</el-divider>
      <div v-loading="approvesLoading">
        <el-timeline v-if="approves.length">
          <el-timeline-item v-for="a in approves" :key="a.id" :timestamp="fmt(a.approveTime)" placement="top"
                            :type="a.result === 1 ? 'success' : a.result === 0 ? 'danger' : 'primary'">
            <div class="ap-title">
              {{ a.approveLevelText || `级别${a.approveLevel ?? '-'}` }}：{{ a.approverName || '-' }}
              <el-tag size="small" :type="a.result === 1 ? 'success' : 'danger'">{{ a.resultText || '-' }}</el-tag>
            </div>
            <div class="ap-opinion">意见：{{ a.opinion || '（无）' }}</div>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else-if="!approvesLoading" description="暂无审批记录" :image-size="60" />
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { pageApproveLeaves, approveLeave, listLeaveApproves } from '../api/leave'
import { collegeOptions } from '../api/college'
import { classOptions } from '../api/class'
import { useUserStore } from '../stores/user'

const store = useUserStore()

const STATUS_MAP = {
  0: { text: '草稿', type: 'info' },
  1: { text: '待辅导员审批', type: 'warning' },
  2: { text: '待书记审批', type: 'warning' },
  3: { text: '已批准', type: 'success' },
  4: { text: '已驳回', type: 'danger' },
  7: { text: '已撤销', type: 'info' },
}
const statusInfo = (code) => STATUS_MAP[code] || { text: '未知', type: 'info' }
const fmt = (s) => (s ? String(s).replace('T', ' ') : '-')

// ===== 列表（默认筛选按角色自适应：书记看二级、辅导员看一级、admin 看全部） =====
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ status: defaultStatus(), keyword: '', filterCollegeId: null, filterClassId: null, pageNum: 1, pageSize: 10 })

// 学院/班级下拉（登录即可的 options 接口）
const colleges = ref([])
const classes = ref([])
async function loadOptions() {
  try { colleges.value = await collegeOptions() } catch (e) { colleges.value = [] }
  try { classes.value = await classOptions() } catch (e) { classes.value = [] }
}

function defaultStatus() {
  if (store.roles.includes('dean')) return null
  if (store.roles.includes('secretary')) return 2
  if (store.roles.includes('counselor')) return 1
  return null
}

async function loadRows() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.status !== null && query.status !== undefined) params.status = query.status
    if (query.keyword) params.keyword = query.keyword
    if (query.filterCollegeId) params.filterCollegeId = query.filterCollegeId
    if (query.filterClassId) params.filterClassId = query.filterClassId
    const page = await pageApproveLeaves(params)
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  loadRows()
}

function resetQuery() {
  query.status = defaultStatus()
  query.keyword = ''
  query.filterCollegeId = null
  query.filterClassId = null
  query.pageNum = 1
  loadRows()
}

// ===== 审批 =====
const approveVisible = ref(false)
const saving = ref(false)
const current = ref({})
const approveAction = ref(1)
const opinion = ref('')

function openApprove(row, result) {
  current.value = row
  approveAction.value = result
  opinion.value = ''
  approveVisible.value = true
}

async function submitApprove() {
  if (approveAction.value === 0 && !opinion.value.trim()) {
    return ElMessage.warning('请填写驳回原因（将通知学生）')
  }
  saving.value = true
  try {
    await approveLeave(current.value.id, { result: approveAction.value, opinion: opinion.value.trim() })
    ElMessage.success(approveAction.value === 1 ? '已同意' : '已驳回')
    approveVisible.value = false
    loadRows()
  } finally {
    saving.value = false
  }
}

// ===== 第 44 课：请假单详情（主数据直接用行数据，审批记录一次请求拉时间线） =====
const detailVisible = ref(false)
const approvesLoading = ref(false)
const approves = ref([])
const currentRow = ref({})

async function openDetail(row) {
  currentRow.value = row
  approves.value = []
  detailVisible.value = true
  approvesLoading.value = true
  try {
    approves.value = await listLeaveApproves(row.id)
  } finally {
    approvesLoading.value = false
  }
}

// ===== 销假（第 29 课已移除：业务与数据库同步下线） =====

onMounted(() => {
  loadOptions()
  loadRows()
})
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.pager { margin-top: 14px; justify-content: flex-end; }
.dlg-student { margin: 0 0 12px; color: #606266; font-size: 14px; }
.ap-title { font-size: 14px; color: #303133; display: flex; align-items: center; gap: 8px; }
.ap-opinion { margin-top: 4px; font-size: 13px; color: #606266; }
</style>
