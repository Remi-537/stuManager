<template>
  <el-card shadow="never">
    <!-- 我的请假：GET /leave/my/page（数据范围恒为"本人"，后端从登录态推导） -->
    <div class="toolbar">
      <el-button type="primary" @click="openApply">📝 提交请假申请</el-button>
      <span class="tip">请假超过 3 天需学工书记二次审批（天数不足半天按半天计）</span>
    </div>

    <el-table :data="rows" border stripe v-loading="loading">
      <el-table-column prop="leaveTypeText" label="类型" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="row.leaveType === 'sick' ? 'danger' : row.leaveType === 'official' ? 'success' : ''">
            {{ row.leaveTypeText || row.leaveType }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="开始时间" width="160">
        <template #default="{ row }">{{ fmt(row.startTime) }}</template>
      </el-table-column>
      <el-table-column label="结束时间" width="160">
        <template #default="{ row }">{{ fmt(row.endTime) }}</template>
      </el-table-column>
      <el-table-column prop="days" label="天数" width="80" />
      <el-table-column prop="reason" label="事由" min-width="180" show-overflow-tooltip />
      <el-table-column label="状态" width="130">
        <template #default="{ row }">
          <el-tag size="small" :type="statusInfo(row.status).type">{{ row.statusText || statusInfo(row.status).text }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="销假时间" width="160">
        <template #default="{ row }">{{ fmt(row.returnTime) }}</template>
      </el-table-column>
      <el-table-column label="提交时间" width="160">
        <template #default="{ row }">{{ fmt(row.createTime) }}</template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                   :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   :page-sizes="[10, 20, 50]" @current-change="loadLeaves" @size-change="loadLeaves" />

    <!-- 提交申请：POST /leave/apply（后端校验：类型须在字典里、结束时间须晚于开始时间） -->
    <el-dialog v-model="formVisible" title="提交请假申请" width="520px">
      <el-form :model="form" label-position="top">
        <el-form-item label="请假类型" required>
          <el-select v-model="form.leaveType" placeholder="请选择请假类型" style="width: 100%">
            <el-option v-for="t in typeOptions" :key="t.dictValue" :label="t.dictLabel" :value="t.dictValue" />
          </el-select>
        </el-form-item>
        <el-form-item label="开始时间" required>
          <el-date-picker v-model="form.startTime" type="datetime" placeholder="选择开始时间"
                          value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" />
        </el-form-item>
        <el-form-item label="结束时间" required>
          <el-date-picker v-model="form.endTime" type="datetime" placeholder="选择结束时间"
                          value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" />
        </el-form-item>
        <el-form-item label="请假事由" required>
          <el-input v-model="form.reason" type="textarea" :rows="3" maxlength="500" show-word-limit
                    placeholder="请填写请假事由" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">提交</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { applyLeave, pageMyLeaves } from '../api/leave'
import { getDictOptions } from '../api/dict'

// ===== 状态机文案/标签（与后端 LeaveStatus 枚举对应：0草稿~7已撤销） =====
const STATUS_MAP = {
  0: { text: '草稿', type: 'info' },
  1: { text: '待辅导员审批', type: 'warning' },
  2: { text: '待书记审批', type: 'warning' },
  3: { text: '已批准', type: 'success' },
  4: { text: '已驳回', type: 'danger' },
  5: { text: '已销假', type: 'success' },
  6: { text: '超期未销假', type: 'danger' },
  7: { text: '已撤销', type: 'info' },
}
const statusInfo = (code) => STATUS_MAP[code] || { text: '未知', type: 'info' }

/** ISO 时间展示：把 T 换成空格，更接近人读习惯 */
const fmt = (s) => (s ? String(s).replace('T', ' ') : '-')

// ===== 列表 =====
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ pageNum: 1, pageSize: 10 })

async function loadLeaves() {
  loading.value = true
  try {
    const page = await pageMyLeaves({ pageNum: query.pageNum, pageSize: query.pageSize })
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

// ===== 请假类型下拉（字典 leave_type：sick/personal/official） =====
const typeOptions = ref([])

async function loadTypes() {
  try {
    typeOptions.value = await getDictOptions('leave_type')
  } catch (e) {
    typeOptions.value = []
  }
}

// ===== 提交申请 =====
const formVisible = ref(false)
const saving = ref(false)
const form = reactive({ leaveType: '', startTime: '', endTime: '', reason: '' })

function openApply() {
  Object.assign(form, { leaveType: '', startTime: '', endTime: '', reason: '' })
  formVisible.value = true
}

async function handleSubmit() {
  // 前端先做友好提示（后端还有同样的业务校验兜底——前端校验只是体验，后端才是防线）
  if (!form.leaveType) return ElMessage.warning('请选择请假类型')
  if (!form.startTime || !form.endTime) return ElMessage.warning('请选择请假起止时间')
  if (!form.reason.trim()) return ElMessage.warning('请填写请假事由')
  saving.value = true
  try {
    await applyLeave({ ...form, reason: form.reason.trim() })
    ElMessage.success('提交成功，等待审批')
    formVisible.value = false
    query.pageNum = 1
    loadLeaves()
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  loadLeaves()
  loadTypes()
})
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; }
.tip { color: #909399; font-size: 13px; }
.pager { margin-top: 14px; justify-content: flex-end; }
</style>
