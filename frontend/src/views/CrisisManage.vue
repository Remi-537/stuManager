<template>
  <el-card shadow="never">
    <el-tabs v-model="tab">
      <!-- Tab1：事件列表（上报 / 详情时间线 / 处置流转 / 总结复盘） -->
      <el-tab-pane label="事件列表" name="list">
        <el-form inline class="toolbar">
          <el-form-item label="关键字">
            <el-input v-model="query.keyword" placeholder="标题/编号/学生" clearable style="width: 160px" @keyup.enter="search" />
          </el-form-item>
          <el-form-item label="类型">
            <el-select v-model="query.incidentType" placeholder="全部" clearable style="width: 120px">
              <el-option v-for="t in typeOptions" :key="t.value" :label="t.label" :value="t.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="等级">
            <el-select v-model="query.incidentLevel" placeholder="全部" clearable style="width: 110px">
              <el-option v-for="l in levelOptions" :key="l.value" :label="l.label" :value="l.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" placeholder="全部" clearable style="width: 110px">
              <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="学院">
            <el-select v-model="query.filterCollegeId" placeholder="全部" clearable filterable style="width: 150px">
              <el-option v-for="c in filterColleges" :key="c.id" :label="c.collegeName" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="班级">
            <el-select v-model="query.filterClassId" placeholder="全部" clearable filterable style="width: 170px">
              <el-option v-for="c in filterClasses" :key="c.id" :label="c.className" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="发生时间">
            <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="起" end-placeholder="止" style="width: 240px" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="search">查询</el-button>
            <el-button @click="resetQuery">重置</el-button>
          </el-form-item>
          <el-form-item class="add-btn">
            <el-button v-if="store.hasPerm('crisis:incident:add')" type="danger" plain @click="openReport">上报事件</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="incidents" border stripe v-loading="loading">
          <el-table-column prop="incidentNo" label="事件编号" width="150" />
          <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
          <el-table-column prop="incidentTypeText" label="类型" width="100" />
          <el-table-column label="等级" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="levelTagType(row.incidentLevel)">{{ row.incidentLevelText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="occurTime" label="发生时间" width="160" />
          <el-table-column prop="location" label="地点" width="140" show-overflow-tooltip />
          <el-table-column prop="studentName" label="主责学生" width="100" />
          <el-table-column prop="className" label="班级" width="140" />
          <el-table-column prop="reporterName" label="上报人" width="90" />
          <el-table-column prop="actionCount" label="处置记录" width="90" />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="statusTagType(row.status)">{{ row.statusText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="220" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button v-if="row.status <= 1 && store.hasPerm('crisis:action:add')" link type="warning" @click="openAction(row)">处置记录</el-button>
              <el-button v-if="row.status === 1 && store.hasPerm('crisis:incident:handle')" link type="success" @click="handleFinish(row)">标记已处置</el-button>
              <el-button v-if="row.status === 2 && store.hasPerm('crisis:summary:add')" link type="primary" @click="openSummary(row)">总结复盘</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                       :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                       :page-sizes="[10, 20, 50]" @current-change="load" @size-change="load" />
      </el-tab-pane>

      <!-- Tab2：统计分析 -->
      <el-tab-pane v-if="store.hasPerm('crisis:incident:stats')" label="统计分析" name="stats">
        <el-form inline class="toolbar">
          <el-form-item label="发生时间">
            <el-date-picker v-model="statsRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="起" end-placeholder="止" style="width: 240px" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="loadStats">统计</el-button>
          </el-form-item>
        </el-form>

        <el-row :gutter="16" class="stat-cards">
          <el-col :span="6">
            <el-card shadow="never" class="stat-card">
              <div class="stat-label">事件总数</div>
              <div class="stat-value">{{ statsData.total }}</div>
            </el-card>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="8">
            <el-card shadow="never">
              <template #header>按类型分布</template>
              <el-table :data="statsData.byType" size="small" border>
                <el-table-column prop="name" label="类型" />
                <el-table-column prop="count" label="数量" width="80" align="right" />
              </el-table>
            </el-card>
          </el-col>
          <el-col :span="8">
            <el-card shadow="never">
              <template #header>按等级分布</template>
              <el-table :data="statsData.byLevel" size="small" border>
                <el-table-column prop="name" label="等级" />
                <el-table-column prop="count" label="数量" width="80" align="right" />
              </el-table>
            </el-card>
          </el-col>
          <el-col :span="8">
            <el-card shadow="never">
              <template #header>按学院分布</template>
              <el-table :data="statsData.byCollege" size="small" border>
                <el-table-column prop="name" label="学院" />
                <el-table-column prop="count" label="数量" width="80" align="right" />
              </el-table>
            </el-card>
          </el-col>
        </el-row>
      </el-tab-pane>
    </el-tabs>

    <!-- 上报事件弹窗 -->
    <el-dialog v-model="reportDialog" title="上报突发事件" width="620px">
      <el-form :model="reportForm" label-width="100px">
        <el-form-item label="事件标题"><el-input v-model="reportForm.title" placeholder="一句话概括" /></el-form-item>
        <el-form-item label="类型">
          <el-select v-model="reportForm.incidentType" style="width: 100%">
            <el-option v-for="t in typeOptions" :key="t.value" :label="t.label" :value="t.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="等级">
          <el-radio-group v-model="reportForm.incidentLevel">
            <el-radio v-for="l in levelOptions" :key="l.value" :value="l.value">{{ l.label }}</el-radio>
          </el-radio-group>
          <div class="tip">等级为"重大/特别重大"时，系统会自动通知书记与管理员</div>
        </el-form-item>
        <el-form-item label="发生时间">
          <el-date-picker v-model="reportForm.occurTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" />
        </el-form-item>
        <el-form-item label="发生地点"><el-input v-model="reportForm.location" /></el-form-item>
        <el-form-item label="主责学生">
          <el-select v-model="reportForm.studentId" filterable remote :remote-method="searchStudents" clearable placeholder="输入姓名搜索（可空）" style="width: 100%">
            <el-option v-for="s in studentOptions" :key="s.id" :label="`${s.name}（${s.className || '未分班'}）`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="涉及学生ID"><el-input v-model="reportForm.involveStudentIds" placeholder="逗号分隔（可选）" /></el-form-item>
        <el-form-item label="事件描述">
          <el-input v-model="reportForm.description" type="textarea" :rows="4" placeholder="发生了什么、目前状况、已采取的措施" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reportDialog = false">取消</el-button>
        <el-button type="danger" @click="submitReport">立即上报</el-button>
      </template>
    </el-dialog>

    <!-- 事件详情（描述 + 时间线 + 总结） -->
    <el-dialog v-model="detailDialog" title="事件详情" width="720px">
      <template v-if="detail">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="事件编号">{{ detail.incidentNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag size="small" :type="statusTagType(detail.status)">{{ detail.statusText }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="类型">{{ detail.incidentTypeText }}</el-descriptions-item>
          <el-descriptions-item label="等级">
            <el-tag size="small" :type="levelTagType(detail.incidentLevel)">{{ detail.incidentLevelText }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="发生时间">{{ detail.occurTime }}</el-descriptions-item>
          <el-descriptions-item label="发生地点">{{ detail.location || '-' }}</el-descriptions-item>
          <el-descriptions-item label="主责学生">{{ detail.studentName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="班级">{{ detail.className || '-' }}</el-descriptions-item>
          <el-descriptions-item label="上报人">{{ detail.reporterName }}</el-descriptions-item>
          <el-descriptions-item label="上报时间">{{ detail.reportTime }}</el-descriptions-item>
          <el-descriptions-item label="事件描述" :span="2">{{ detail.description }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.conclusion" label="处置结论" :span="2">{{ detail.conclusion }}</el-descriptions-item>
        </el-descriptions>

        <div class="section-title">处置时间线</div>
        <el-timeline v-if="detail.actions && detail.actions.length">
          <el-timeline-item v-for="a in detail.actions" :key="a.id" :timestamp="a.actionTime" placement="top">
            <div class="timeline-item">
              <div class="timeline-measure">{{ a.measure }}</div>
              <div class="timeline-meta">执行人：{{ a.executorName || '-' }}<span v-if="a.effect">　效果：{{ a.effect }}</span></div>
            </div>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else description="暂无处置记录" :image-size="60" />

        <template v-if="detail.summary">
          <div class="section-title">总结复盘</div>
          <el-descriptions :column="1" border size="small">
            <el-descriptions-item label="原因分析">{{ detail.summary.causeAnalysis || '-' }}</el-descriptions-item>
            <el-descriptions-item label="处置经过">{{ detail.summary.handlingProcess || '-' }}</el-descriptions-item>
            <el-descriptions-item label="经验教训">{{ detail.summary.lesson || '-' }}</el-descriptions-item>
            <el-descriptions-item label="改进措施">{{ detail.summary.improvement || '-' }}</el-descriptions-item>
            <el-descriptions-item label="总结人">{{ detail.summary.summaryByName }}（{{ detail.summary.summaryTime }}）</el-descriptions-item>
          </el-descriptions>
        </template>
      </template>
    </el-dialog>

    <!-- 添加处置记录 -->
    <el-dialog v-model="actionDialog" title="添加处置记录" width="560px">
      <el-form :model="actionForm" label-width="90px">
        <el-form-item label="处置时间">
          <el-date-picker v-model="actionForm.actionTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" />
        </el-form-item>
        <el-form-item label="处置措施">
          <el-input v-model="actionForm.measure" type="textarea" :rows="3" placeholder="做了什么、谁做的" />
        </el-form-item>
        <el-form-item label="处置效果">
          <el-input v-model="actionForm.effect" type="textarea" :rows="2" placeholder="当前效果/后续安排" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="actionDialog = false">取消</el-button>
        <el-button type="primary" @click="submitAction">保存</el-button>
      </template>
    </el-dialog>

    <!-- 总结复盘 -->
    <el-dialog v-model="summaryDialog" title="总结复盘" width="620px">
      <el-form :model="summaryForm" label-width="90px">
        <el-form-item label="原因分析"><el-input v-model="summaryForm.causeAnalysis" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="处置经过"><el-input v-model="summaryForm.handlingProcess" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="经验教训"><el-input v-model="summaryForm.lesson" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="改进措施"><el-input v-model="summaryForm.improvement" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="summaryDialog = false">取消</el-button>
        <el-button type="primary" @click="submitSummary">提交（已复盘为终态）</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '../stores/user'
import { useStudentFilters } from '../composables/useStudentFilters'
import {
  addAction,
  finishIncident,
  incidentDetail,
  pageIncidents,
  pageStudents,
  reportIncident,
  stats,
  submitSummary as submitSummaryApi,
} from '../api/crisis'

const store = useUserStore()
const tab = ref('list')

const typeOptions = [
  { label: '人身安全', value: 1 },
  { label: '心理危机', value: 2 },
  { label: '舆情', value: 3 },
  { label: '公共卫生', value: 4 },
  { label: '自然灾害', value: 5 },
  { label: '其他', value: 6 },
]
const levelOptions = [
  { label: '一般', value: 1 },
  { label: '较大', value: 2 },
  { label: '重大', value: 3 },
  { label: '特别重大', value: 4 },
]
const statusOptions = [
  { label: '待处置', value: 0 },
  { label: '处置中', value: 1 },
  { label: '已处置', value: 2 },
  { label: '已复盘', value: 3 },
]

// ===== 列表 =====
const incidents = ref([])
const total = ref(0)
const loading = ref(false)
const dateRange = ref([])
const query = reactive({
  keyword: '', incidentType: null, incidentLevel: null, status: null,
  filterCollegeId: null, filterClassId: null,
  pageNum: 1, pageSize: 10,
})

// 学院/班级筛选下拉（第 30 课整改 1）
const {
  colleges: filterColleges,
  classes: filterClasses,
  loadStudentOptions: loadFilterOptions,
  appendStudentFilters,
} = useStudentFilters()

const load = async () => {
  loading.value = true
  try {
    const params = appendStudentFilters({ ...query }, query)
    if (dateRange.value && dateRange.value.length === 2) {
      params.dateFrom = dateRange.value[0]
      params.dateTo = dateRange.value[1]
    }
    const data = await pageIncidents(params)
    incidents.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}
const search = () => { query.pageNum = 1; load() }
const resetQuery = () => {
  Object.assign(query, { keyword: '', incidentType: null, incidentLevel: null, status: null, pageNum: 1, pageSize: 10 })
  dateRange.value = []
  load()
}

// ===== 上报 =====
const reportDialog = ref(false)
const studentOptions = ref([])
const emptyReport = () => ({
  title: '', incidentType: 2, incidentLevel: 1, occurTime: '',
  location: '', studentId: null, involveStudentIds: '', description: '',
})
const reportForm = reactive(emptyReport())

const openReport = () => {
  Object.assign(reportForm, emptyReport())
  const now = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  // 默认值必须与后端契约一致：LocalDateTime 用 ISO-8601（T 分隔），不能用空格（踩坑 #29）
  reportForm.occurTime = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}T${pad(now.getHours())}:${pad(now.getMinutes())}:00`
  studentOptions.value = []
  reportDialog.value = true
}
const searchStudents = async (kw) => {
  if (!kw) { studentOptions.value = []; return }
  const data = await pageStudents({ keyword: kw, pageNum: 1, pageSize: 20 })
  studentOptions.value = data.records
}
const submitReport = async () => {
  // 空串会被后端 Long 转换失败（"请求体缺失或格式错误"）——统一转成不传该字段
  const payload = { ...reportForm }
  if (payload.studentId === '' || payload.studentId === undefined) delete payload.studentId
  if (payload.involveStudentIds === '') delete payload.involveStudentIds
  await reportIncident(payload)
  ElMessage.success('上报成功（重大事件已自动通知书记/管理员）')
  reportDialog.value = false
  load()
}

// ===== 详情 =====
const detailDialog = ref(false)
const detail = ref(null)
const openDetail = async (row) => {
  detail.value = await incidentDetail(row.id)
  detailDialog.value = true
}

// ===== 处置记录 =====
const actionDialog = ref(false)
const actionForm = reactive({ incidentId: null, actionTime: '', measure: '', effect: '' })
const openAction = (row) => {
  Object.assign(actionForm, { incidentId: row.id, actionTime: '', measure: '', effect: '' })
  const now = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  // 同上：ISO-8601（T 分隔）
  actionForm.actionTime = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}T${pad(now.getHours())}:${pad(now.getMinutes())}:00`
  actionDialog.value = true
}
const submitAction = async () => {
  await addAction({ ...actionForm })
  ElMessage.success('处置记录已保存（事件已进入"处置中"）')
  actionDialog.value = false
  load()
}

// ===== 标记已处置 =====
const handleFinish = async (row) => {
  const { value } = await ElMessageBox.prompt('请填写处置结论', '标记已处置', {
    inputPlaceholder: '如：事件已妥善处置，学生情绪稳定',
  })
  await finishIncident(row.id, { conclusion: value })
  ElMessage.success('已标记处置完成')
  load()
}

// ===== 总结复盘 =====
const summaryDialog = ref(false)
const summaryForm = reactive({ incidentId: null, causeAnalysis: '', handlingProcess: '', lesson: '', improvement: '' })
const openSummary = (row) => {
  Object.assign(summaryForm, { incidentId: row.id, causeAnalysis: '', handlingProcess: '', lesson: '', improvement: '' })
  summaryDialog.value = true
}
const submitSummary = async () => {
  await submitSummaryApi({ ...summaryForm })
  ElMessage.success('复盘已提交（事件进入终态"已复盘"）')
  summaryDialog.value = false
  load()
}

// ===== 统计 =====
const statsRange = ref([])
const statsData = reactive({ total: 0, byType: [], byLevel: [], byCollege: [] })
const loadStats = async () => {
  const params = {}
  if (statsRange.value && statsRange.value.length === 2) {
    params.dateFrom = statsRange.value[0]
    params.dateTo = statsRange.value[1]
  }
  const data = await stats(params)
  statsData.total = data.total
  statsData.byType = data.byType || []
  statsData.byLevel = data.byLevel || []
  statsData.byCollege = data.byCollege || []
}

// ===== 标签颜色 =====
const levelTagType = (l) => ({ 1: 'info', 2: 'warning', 3: 'danger', 4: 'danger' }[l] || '')
const statusTagType = (s) => ({ 0: 'danger', 1: 'warning', 2: 'primary', 3: 'success' }[s] || '')

onMounted(() => {
  loadFilterOptions()
  load()
  if (store.hasPerm('crisis:incident:stats')) loadStats()
})
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.add-btn { margin-left: auto; }
.tip { color: #909399; font-size: 12px; line-height: 18px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.section-title { margin: 16px 0 8px; font-weight: 600; color: #303133; }
.timeline-item { padding: 4px 0; }
.timeline-measure { color: #303133; }
.timeline-meta { color: #909399; font-size: 12px; margin-top: 2px; }
.stat-cards { margin-bottom: 16px; }
.stat-card { text-align: center; }
.stat-label { color: #909399; font-size: 13px; }
.stat-value { font-size: 28px; font-weight: 600; color: #f56c6c; margin-top: 4px; }
</style>
