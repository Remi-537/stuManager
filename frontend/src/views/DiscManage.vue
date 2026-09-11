<template>
  <el-card shadow="never">
    <el-tabs v-model="tab">
      <!-- Tab1：违纪事件（列表 + 登记 + 决定 + 生效） -->
      <el-tab-pane label="违纪事件" name="case">
        <el-form inline class="toolbar">
          <el-form-item label="学生姓名">
            <el-input v-model="caseQuery.keyword" placeholder="姓名模糊" clearable style="width: 140px" @keyup.enter="searchCases" />
          </el-form-item>
          <el-form-item label="学院">
            <el-select v-model="caseQuery.filterCollegeId" placeholder="全部" clearable filterable style="width: 160px">
              <el-option v-for="c in filterColleges" :key="c.id" :label="c.collegeName" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="班级">
            <el-select v-model="caseQuery.filterClassId" placeholder="全部" clearable filterable style="width: 180px">
              <el-option v-for="c in filterClasses" :key="c.id" :label="c.className" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="事件状态">
            <el-select v-model="caseQuery.status" placeholder="全部" clearable style="width: 130px">
              <el-option label="待处理" :value="0" />
              <el-option label="已处分" :value="1" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="searchCases">查询</el-button>
            <el-button @click="resetCaseQuery">重置</el-button>
          </el-form-item>
          <el-form-item class="add-btn">
            <el-button v-if="store.hasPerm('disc:case:add')" type="primary" plain @click="openCaseCreate">登记违纪事件</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="cases" border stripe v-loading="caseLoading"
                  :empty-text="isStudent ? '暂无违纪记录' : '暂无数据'">
          <el-table-column prop="studentName" label="学生" width="100" />
          <el-table-column label="班级" min-width="130">
            <template #default="{ row }">{{ row.className || '-' }}</template>
          </el-table-column>
          <el-table-column label="发生时间" width="155">
            <template #default="{ row }">{{ fmt(row.occurTime) }}</template>
          </el-table-column>
          <el-table-column prop="location" label="地点" width="110" show-overflow-tooltip />
          <el-table-column prop="description" label="违纪事实" min-width="160" show-overflow-tooltip />
          <el-table-column prop="reporterName" label="登记人" width="90" />
          <el-table-column label="事件状态" width="85">
            <template #default="{ row }">
              <el-tag size="small" :type="caseStatusInfo(row).type">{{ caseStatusInfo(row).text }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="处分" min-width="150">
            <template #default="{ row }">
              <template v-if="row.decisionNo">
                <div>{{ row.discLevelText || '-' }}（{{ row.decisionNo }}）</div>
                <el-tag size="small" :type="dStatusType(row.decisionStatus)">{{ row.decisionStatusText || '-' }}</el-tag>
              </template>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="250" fixed="right">
            <template #default="{ row }">
              <!-- 第 44 课：按钮按身份显隐——教师侧只显示审批动作（决定/生效），
                   申诉/申请解除是"本人动作"仅学生侧显示；所有身份统一有"查看详情"。 -->
              <el-button v-if="!isStudent && row.status === 0 && store.hasPerm('disc:decision:add')" link type="primary" @click="openDecision(row)">作出决定</el-button>
              <el-button v-if="!isStudent && row.decisionStatus === 0 && store.hasPerm('disc:decision:add')" link type="success" @click="handleEffect(row)">告知生效</el-button>
              <el-button v-if="isStudent && row.decisionStatus === 1 && store.hasPerm('disc:appeal:add')" link type="warning" @click="openAppeal(row)">申诉</el-button>
              <el-button v-if="isStudent && row.decisionStatus === 1 && store.hasPerm('disc:remove:add')" link type="success" @click="openRemove(row)">申请解除</el-button>
              <el-button link type="info" @click="openCaseDetail(row)">查看详情</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                       :total="caseTotal" v-model:current-page="caseQuery.pageNum" v-model:page-size="caseQuery.pageSize"
                       :page-sizes="[10, 20, 50]" @current-change="loadCases" @size-change="loadCases" />
      </el-tab-pane>

      <!-- Tab2：申诉处理（书记/管理员） -->
      <el-tab-pane v-if="store.hasPerm('disc:appeal:handle')" label="申诉处理" name="appeal">
        <el-form inline class="toolbar">
          <el-form-item label="状态">
            <el-select v-model="appealQuery.status" placeholder="全部" clearable style="width: 130px" @change="searchAppeals">
              <el-option label="待处理" :value="0" />
              <el-option label="已处理" :value="1" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="searchAppeals">查询</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="appeals" border stripe v-loading="appealLoading">
          <el-table-column prop="studentName" label="学生" width="100" />
          <el-table-column prop="className" label="班级" min-width="130" />
          <el-table-column prop="decisionNo" label="决定文号" width="150" />
          <el-table-column prop="reason" label="申诉理由" min-width="180" show-overflow-tooltip />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 0 ? 'warning' : 'info'">{{ row.statusText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="处理意见" min-width="140" show-overflow-tooltip />
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <!-- 第 44 课：处理按钮是书记侧审批动作，学生身份恒不显示 -->
              <el-button v-if="!isStudent && row.status === 0" link type="primary" @click="openHandle(row)">处理</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination class="pager" background layout="total, prev, pager, next"
                       :total="appealTotal" v-model:current-page="appealQuery.pageNum" @current-change="loadAppeals" />
      </el-tab-pane>

      <!-- Tab3：解除审批（书记/管理员） -->
      <el-tab-pane v-if="store.hasPerm('disc:remove:approve')" label="解除审批" name="remove">
        <el-form inline class="toolbar">
          <el-form-item label="状态">
            <el-select v-model="removeQuery.status" placeholder="全部" clearable style="width: 130px" @change="searchRemoves">
              <el-option label="待审批" :value="0" />
              <el-option label="已批准" :value="1" />
              <el-option label="已驳回" :value="2" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="searchRemoves">查询</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="removes" border stripe v-loading="removeLoading">
          <el-table-column prop="studentName" label="学生" width="100" />
          <el-table-column prop="className" label="班级" min-width="130" />
          <el-table-column prop="decisionNo" label="决定文号" width="150" />
          <el-table-column prop="reason" label="解除理由" min-width="180" show-overflow-tooltip />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 1 ? 'success' : row.status === 2 ? 'danger' : 'warning'">{{ row.statusText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="140" fixed="right">
            <template #default="{ row }">
              <!-- 第 44 课：批准/驳回是书记侧审批动作，学生身份恒不显示 -->
              <template v-if="!isStudent && row.status === 0">
                <el-button link type="success" @click="openRemoveApprove(row, 1)">批准</el-button>
                <el-button link type="danger" @click="openRemoveApprove(row, 0)">驳回</el-button>
              </template>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination class="pager" background layout="total, prev, pager, next"
                       :total="removeTotal" v-model:current-page="removeQuery.pageNum" @current-change="loadRemoves" />
      </el-tab-pane>
    </el-tabs>

    <!-- 登记事件对话框 -->
    <el-dialog v-model="caseVisible" title="登记违纪事件" width="520px">
      <el-form :model="caseForm" label-position="top">
        <el-form-item label="违纪学生" required>
          <el-select v-model="caseForm.studentId" filterable placeholder="选择学生" style="width: 100%">
            <el-option v-for="s in studentOptions" :key="s.id" :label="`${s.userNo} ${s.name}`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="发生时间" required>
          <el-date-picker v-model="caseForm.occurTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" />
        </el-form-item>
        <el-form-item label="地点">
          <el-input v-model="caseForm.location" placeholder="违纪地点" />
        </el-form-item>
        <el-form-item label="违纪事实" required>
          <el-input v-model="caseForm.description" type="textarea" :rows="3" maxlength="1000" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="caseVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCase">保存</el-button>
      </template>
    </el-dialog>

    <!-- 处分决定对话框 -->
    <el-dialog v-model="decisionVisible" title="作出处分决定" width="520px">
      <p class="dlg-student">学生：{{ currentCase.studentName }}（{{ currentCase.className }}）</p>
      <el-form :model="decisionForm" label-position="top">
        <el-form-item label="处分级别" required>
          <el-select v-model="decisionForm.discLevel" style="width: 100%">
            <el-option v-for="l in LEVELS" :key="l.value" :label="l.label" :value="l.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="决定文号" required>
          <el-input v-model="decisionForm.decisionNo" placeholder="如 校学字〔2026〕12号" />
        </el-form-item>
        <el-form-item label="决定日期" required>
          <el-date-picker v-model="decisionForm.decisionDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="处分期限（月）">
          <el-input-number v-model="decisionForm.validPeriod" :min="1" :max="120" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="decisionForm.remark" type="textarea" :rows="2" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="decisionVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitDecision">保存</el-button>
      </template>
    </el-dialog>

    <!-- 处理申诉对话框 -->
    <el-dialog v-model="handleVisible" title="处理申诉" width="480px">
      <p class="dlg-student">学生：{{ currentAppeal.studentName }}（{{ currentAppeal.className }}），文号 {{ currentAppeal.decisionNo }}</p>
      <el-form label-position="top">
        <el-form-item label="处理结果" required>
          <el-radio-group v-model="handleForm.result">
            <el-radio :value="1">维持原决定</el-radio>
            <el-radio :value="0">撤销处分</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="处理意见">
          <el-input v-model="handleForm.remark" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="handleVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitHandle">提交处理</el-button>
      </template>
    </el-dialog>

    <!-- 解除审批对话框 -->
    <el-dialog v-model="removeVisible" :title="removeForm.result === 1 ? '批准解除申请' : '驳回解除申请'" width="480px">
      <p class="dlg-student">学生：{{ currentRemove.studentName }}（{{ currentRemove.className }}），文号 {{ currentRemove.decisionNo }}</p>
      <el-form label-position="top">
        <el-form-item label="审批意见">
          <el-input v-model="removeForm.remark" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="removeVisible = false">取消</el-button>
        <el-button :type="removeForm.result === 1 ? 'success' : 'danger'" :loading="saving" @click="submitRemoveApprove">
          {{ removeForm.result === 1 ? '确认批准' : '确认驳回' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 学生申诉对话框 -->
    <el-dialog v-model="stuAppealVisible" title="提交申诉" width="480px">
      <el-form label-position="top">
        <el-form-item label="申诉理由" required>
          <el-input v-model="stuAppealForm.reason" type="textarea" :rows="4" maxlength="1000" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="stuAppealVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitStuAppeal">提交申诉</el-button>
      </template>
    </el-dialog>

    <!-- 学生申请解除对话框 -->
    <el-dialog v-model="stuRemoveVisible" title="申请解除处分" width="480px">
      <el-form label-position="top">
        <el-form-item label="表现总结/解除理由" required>
          <el-input v-model="stuRemoveForm.reason" type="textarea" :rows="4" maxlength="1000" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="stuRemoveVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitStuRemove">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- 事件详情对话框（第 44 课）：所有身份统一入口，一次请求拿聚合数据
         GET /disc/case/{id}/detail（disc:case:list；数据范围本院/本班/本人，越权=404） -->
    <el-dialog v-model="caseDetailVisible" title="违纪事件详情" width="700px">
      <div v-loading="caseDetailLoading">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="学生">{{ detail.studentName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="班级">{{ detail.className || '-' }}</el-descriptions-item>
          <el-descriptions-item label="发生时间">{{ fmt(detail.occurTime) }}</el-descriptions-item>
          <el-descriptions-item label="地点">{{ detail.location || '-' }}</el-descriptions-item>
          <el-descriptions-item label="事件状态">
            <el-tag size="small" :type="caseStatusInfo(detail).type">{{ caseStatusInfo(detail).text }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="登记人">{{ detail.reporterName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="违纪事实" :span="2">{{ detail.description || '-' }}</el-descriptions-item>
        </el-descriptions>

        <el-divider content-position="left">处分决定</el-divider>
        <el-descriptions v-if="detail.decisionId" :column="2" border size="small">
          <el-descriptions-item label="决定文号">{{ detail.decisionNo || '-' }}</el-descriptions-item>
          <el-descriptions-item label="处分级别">{{ detail.discLevelText || '-' }}</el-descriptions-item>
          <el-descriptions-item label="决定日期">{{ detail.decisionDate || '-' }}</el-descriptions-item>
          <el-descriptions-item label="处分期限">{{ detail.validPeriod ? `${detail.validPeriod} 个月` : '无期限' }}</el-descriptions-item>
          <el-descriptions-item label="决定状态" :span="2">
            <el-tag size="small" :type="dStatusType(detail.decisionStatus)">{{ detail.decisionStatusText || '-' }}</el-tag>
          </el-descriptions-item>
        </el-descriptions>
        <el-empty v-else description="尚未作出处分决定" :image-size="60" />

        <el-divider content-position="left">申诉记录</el-divider>
        <el-table v-if="detail.appeals && detail.appeals.length" :data="detail.appeals" border size="small">
          <el-table-column label="申诉时间" width="150">
            <template #default="{ row }">{{ fmt(row.createTime) }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="申诉理由" min-width="150" show-overflow-tooltip />
          <el-table-column label="状态" width="80">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 0 ? 'warning' : 'info'">{{ row.statusText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="处理意见" min-width="110" show-overflow-tooltip />
        </el-table>
        <el-empty v-else description="暂无申诉记录" :image-size="60" />

        <el-divider content-position="left">解除申请记录</el-divider>
        <el-table v-if="detail.removes && detail.removes.length" :data="detail.removes" border size="small">
          <el-table-column label="申请时间" width="150">
            <template #default="{ row }">{{ fmt(row.createTime) }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="解除理由" min-width="150" show-overflow-tooltip />
          <el-table-column label="状态" width="80">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 1 ? 'success' : row.status === 2 ? 'danger' : 'warning'">{{ row.statusText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="审批意见" min-width="110" show-overflow-tooltip />
        </el-table>
        <el-empty v-else description="暂无解除申请记录" :image-size="60" />
      </div>
      <template #footer>
        <el-button @click="caseDetailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  pageDiscCases, getDiscCaseDetail, createDiscCase, createDiscDecision, effectDecision,
  pageAppeals, handleAppeal, pageRemoves, approveRemove, pageStudents,
  submitAppeal, submitRemoveApply,
} from '../api/disc'
import { useUserStore } from '../stores/user'
import { useStudentFilters } from '../composables/useStudentFilters'

const store = useUserStore()
// 学生视角：本页展示"我的违纪"（数据范围=本人），空列表显示"暂无违纪记录"
const isStudent = computed(() => store.roles.includes('student') || store.roles.includes('student_admin'))
const tab = ref('case')

const LEVELS = [
  { value: 1, label: '警告' },
  { value: 2, label: '严重警告' },
  { value: 3, label: '记过' },
  { value: 4, label: '留校察看' },
  { value: 5, label: '开除学籍' },
]
const D_STATUS = { 0: { text: '决定中', type: 'warning' }, 1: { text: '已生效', type: 'danger' }, 2: { text: '已解除', type: 'success' } }
const dStatusType = (code) => (D_STATUS[code] || {}).type || 'info'
const fmt = (s) => (s ? String(s).replace('T', ' ') : '-')

// 第 44 课：事件状态三态——待处理 → 已处分 → 已解除（联动"最新决定"的状态，
// 决定=已解除时不再显示"已处分"，改 success 色"已解除"；decisionStatus 由列表接口带出）
function caseStatusInfo(row) {
  if (row.status === 0) return { text: '待处理', type: 'warning' }
  if (row.status === 1) {
    if (row.decisionStatus === 2) return { text: '已解除', type: 'success' }
    return { text: '已处分', type: 'primary' }
  }
  return { text: '-', type: 'info' }   // 详情弹窗加载中：字段未回填时不误显示"已处分"
}

// ===== Tab1 事件 =====
const cases = ref([])
const caseTotal = ref(0)
const caseLoading = ref(false)
const caseQuery = reactive({ keyword: '', status: null, filterCollegeId: null, filterClassId: null, pageNum: 1, pageSize: 10 })
const studentOptions = ref([])

// 学院/班级筛选下拉（第 30 课整改 1）；本页已有 loadStudentOptions（学生下拉），故别名区分
const {
  colleges: filterColleges,
  classes: filterClasses,
  loadStudentOptions: loadFilterOptions,
  appendStudentFilters,
  clearStudentFilters,
} = useStudentFilters()

async function loadCases() {
  caseLoading.value = true
  try {
    const params = { pageNum: caseQuery.pageNum, pageSize: caseQuery.pageSize }
    if (caseQuery.keyword) params.keyword = caseQuery.keyword
    if (caseQuery.status !== null && caseQuery.status !== undefined) params.status = caseQuery.status
    appendStudentFilters(params, caseQuery)
    const page = await pageDiscCases(params)
    cases.value = page.records
    caseTotal.value = page.total
  } finally {
    caseLoading.value = false
  }
}

function searchCases() { caseQuery.pageNum = 1; loadCases() }
function resetCaseQuery() {
  Object.assign(caseQuery, { keyword: '', status: null, pageNum: 1 })
  clearStudentFilters(caseQuery)
  loadCases()
}

async function loadStudentOptions() {
  try {
    const page = await pageStudents({ pageNum: 1, pageSize: 100 })
    studentOptions.value = page.records
  } catch (e) { studentOptions.value = [] }
}

// 登记
const caseVisible = ref(false)
const caseForm = reactive({ studentId: null, occurTime: '', location: '', description: '' })

function openCaseCreate() {
  Object.assign(caseForm, { studentId: null, occurTime: '', location: '', description: '' })
  caseVisible.value = true
}

async function submitCase() {
  if (!caseForm.studentId) return ElMessage.warning('请选择违纪学生')
  if (!caseForm.occurTime) return ElMessage.warning('请选择发生时间')
  if (!caseForm.description.trim()) return ElMessage.warning('请填写违纪事实')
  saving.value = true
  try {
    await createDiscCase({ ...caseForm, description: caseForm.description.trim() })
    ElMessage.success('登记成功')
    caseVisible.value = false
    loadCases()
  } finally { saving.value = false }
}

// 决定
const decisionVisible = ref(false)
const currentCase = ref({})
const decisionForm = reactive({ discLevel: 3, decisionNo: '', decisionDate: '', validPeriod: 12, remark: '' })

function openDecision(row) {
  currentCase.value = row
  Object.assign(decisionForm, { discLevel: 3, decisionNo: '', decisionDate: '', validPeriod: 12, remark: '' })
  decisionVisible.value = true
}

async function submitDecision() {
  if (!decisionForm.decisionNo.trim()) return ElMessage.warning('请填写决定文号')
  if (!decisionForm.decisionDate) return ElMessage.warning('请选择决定日期')
  saving.value = true
  try {
    await createDiscDecision(currentCase.value.id, { ...decisionForm, decisionNo: decisionForm.decisionNo.trim() })
    ElMessage.success('决定已作出（决定中，需告知生效）')
    decisionVisible.value = false
    loadCases()
  } finally { saving.value = false }
}

async function handleEffect(row) {
  await ElMessageBox.confirm(`对「${row.studentName}」的处分（${row.discLevelText}）执行告知生效？`, '提示', { type: 'warning' })
  await effectDecision(row.decisionId)
  ElMessage.success('已生效')
  loadCases()
}

// ===== Tab2 申诉 =====
const appeals = ref([])
const appealTotal = ref(0)
const appealLoading = ref(false)
const appealQuery = reactive({ status: null, pageNum: 1, pageSize: 10 })

async function loadAppeals() {
  appealLoading.value = true
  try {
    const params = { pageNum: appealQuery.pageNum, pageSize: appealQuery.pageSize }
    if (appealQuery.status !== null && appealQuery.status !== undefined) params.status = appealQuery.status
    const page = await pageAppeals(params)
    appeals.value = page.records
    appealTotal.value = page.total
  } finally { appealLoading.value = false }
}

function searchAppeals() { appealQuery.pageNum = 1; loadAppeals() }

const handleVisible = ref(false)
const currentAppeal = ref({})
const handleForm = reactive({ result: 1, remark: '' })

function openHandle(row) {
  currentAppeal.value = row
  Object.assign(handleForm, { result: 1, remark: '' })
  handleVisible.value = true
}

async function submitHandle() {
  saving.value = true
  try {
    const r = await handleAppeal(currentAppeal.value.id, { ...handleForm })
    ElMessage.success(r)
    handleVisible.value = false
    loadAppeals()
    loadCases()
  } finally { saving.value = false }
}

// ===== Tab3 解除 =====
const removes = ref([])
const removeTotal = ref(0)
const removeLoading = ref(false)
const removeQuery = reactive({ status: 0, pageNum: 1, pageSize: 10 })

async function loadRemoves() {
  removeLoading.value = true
  try {
    const params = { pageNum: removeQuery.pageNum, pageSize: removeQuery.pageSize }
    if (removeQuery.status !== null && removeQuery.status !== undefined) params.status = removeQuery.status
    const page = await pageRemoves(params)
    removes.value = page.records
    removeTotal.value = page.total
  } finally { removeLoading.value = false }
}

function searchRemoves() { removeQuery.pageNum = 1; loadRemoves() }

const removeVisible = ref(false)
const currentRemove = ref({})
const removeForm = reactive({ result: 1, remark: '' })

function openRemoveApprove(row, result) {
  currentRemove.value = row
  Object.assign(removeForm, { result, remark: '' })
  removeVisible.value = true
}

async function submitRemoveApprove() {
  saving.value = true
  try {
    const r = await approveRemove(currentRemove.value.id, { ...removeForm })
    ElMessage.success(r)
    removeVisible.value = false
    loadRemoves()
    loadCases()
  } finally { saving.value = false }
}

const saving = ref(false)

// ===== 学生端：申诉 / 申请解除 =====
const stuAppealVisible = ref(false)
const stuAppealForm = reactive({ decisionId: null, reason: '' })
const stuRemoveVisible = ref(false)
const stuRemoveForm = reactive({ decisionId: null, reason: '' })

function openAppeal(row) {
  stuAppealForm.decisionId = row.decisionId
  stuAppealForm.reason = ''
  stuAppealVisible.value = true
}

async function submitStuAppeal() {
  if (!stuAppealForm.reason.trim()) { ElMessage.warning('请填写申诉理由'); return }
  saving.value = true
  try {
    await submitAppeal(stuAppealForm)
    ElMessage.success('申诉已提交')
    stuAppealVisible.value = false
    loadCases()
  } finally { saving.value = false }
}

function openRemove(row) {
  stuRemoveForm.decisionId = row.decisionId
  stuRemoveForm.reason = ''
  stuRemoveVisible.value = true
}

async function submitStuRemove() {
  if (!stuRemoveForm.reason.trim()) { ElMessage.warning('请填写解除理由'); return }
  saving.value = true
  try {
    await submitRemoveApply(stuRemoveForm)
    ElMessage.success('解除申请已提交')
    stuRemoveVisible.value = false
    loadCases()
  } finally { saving.value = false }
}

// ===== 第 44 课：事件详情（所有身份统一的"查看详情"弹窗，聚合接口一次请求） =====
const caseDetailVisible = ref(false)
const caseDetailLoading = ref(false)
const detail = ref({})

async function openCaseDetail(row) {
  detail.value = {}
  caseDetailVisible.value = true
  caseDetailLoading.value = true
  try {
    detail.value = await getDiscCaseDetail(row.id)
  } finally {
    caseDetailLoading.value = false
  }
}

onMounted(() => {
  loadFilterOptions()
  loadCases()
  // 按权限条件加载：申诉处理/解除审批接口本身要求对应权限，
  // 无条件加载会让辅导员/学生一进页面就弹"无权限"（第 29 课整改）
  if (store.hasPerm('disc:appeal:handle')) loadAppeals()
  if (store.hasPerm('disc:remove:approve')) loadRemoves()
  if (store.hasPerm('disc:case:add') || store.hasPerm('disc:decision:add')) loadStudentOptions()
})
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.add-btn { margin-left: auto; }
.pager { margin-top: 14px; justify-content: flex-end; }
.dlg-student { margin: 0 0 12px; color: #606266; font-size: 14px; }
</style>
