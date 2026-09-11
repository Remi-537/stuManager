<template>
  <el-card shadow="never">
    <el-tabs v-model="tab">
      <!-- Tab1：测评方案（建/配权重/启用/计算/锁定/发布公示） -->
      <el-tab-pane v-if="!isStudent" label="测评方案" name="scheme">
        <el-form inline class="toolbar">
          <el-form-item label="方案名称">
            <el-input v-model="schemeQuery.name" placeholder="名称模糊" clearable style="width: 160px" @keyup.enter="searchSchemes" />
          </el-form-item>
          <el-form-item label="学年">
            <el-input v-model="schemeQuery.academicYear" placeholder="如 2025-2026" clearable style="width: 130px" />
          </el-form-item>
          <el-form-item label="学期">
            <el-select v-model="schemeQuery.term" placeholder="全部" clearable style="width: 90px">
              <el-option label="上" :value="1" />
              <el-option label="下" :value="2" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="schemeQuery.status" placeholder="全部" clearable style="width: 100px">
              <el-option label="草稿" :value="0" />
              <el-option label="启用" :value="1" />
              <el-option label="锁定" :value="2" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="searchSchemes">查询</el-button>
            <el-button @click="resetSchemeQuery">重置</el-button>
          </el-form-item>
          <el-form-item class="add-btn">
            <el-button v-if="store.hasPerm('assess:scheme:manage')" type="primary" plain @click="openSchemeCreate">新建方案</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="schemes" border stripe v-loading="schemeLoading">
          <el-table-column prop="name" label="方案名称" min-width="200" />
          <!-- 第 43 课"方案院级化"：列表回显归属学院（dean/书记只会看到本院行；admin 全量） -->
          <el-table-column prop="collegeName" label="归属学院" width="140">
            <template #default="{ row }">{{ row.collegeName || '-' }}</template>
          </el-table-column>
          <el-table-column prop="academicYear" label="学年" width="110" />
          <el-table-column label="学期" width="70">
            <template #default="{ row }">{{ row.term === 1 ? '上' : '下' }}</template>
          </el-table-column>
          <el-table-column label="打分窗口" width="200">
            <template #default="{ row }">{{ row.startDate }} ~ {{ row.endDate }}</template>
          </el-table-column>
          <el-table-column prop="indicatorCount" label="指标数" width="80" />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="schemeStatusType(row.status)">{{ row.statusText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="330" fixed="right">
            <template #default="{ row }">
              <template v-if="row.status === 0">
                <el-button v-if="store.hasPerm('assess:scheme:manage')" link type="primary" @click="openSchemeEdit(row)">编辑</el-button>
                <el-button v-if="store.hasPerm('assess:scheme:manage')" link type="success" @click="handleEnable(row)">启用</el-button>
              </template>
              <template v-if="row.status === 1">
                <el-button v-if="store.hasPerm('assess:scheme:manage')" link type="warning" @click="handleCalculate(row)">计算</el-button>
                <el-button v-if="store.hasPerm('assess:scheme:manage')" link type="danger" @click="handleLock(row)">锁定</el-button>
              </template>
              <template v-if="row.status === 2">
                <el-button v-if="store.hasPerm('assess:result:publish')" link type="primary" @click="handlePublish(row)">发布</el-button>
                <el-button v-if="store.hasPerm('assess:result:publish')" link type="success" @click="handlePublicize(row)">公示</el-button>
              </template>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                       :total="schemeTotal" v-model:current-page="schemeQuery.pageNum" v-model:page-size="schemeQuery.pageSize"
                       :page-sizes="[10, 20, 50]" @current-change="loadSchemes" @size-change="loadSchemes" />
      </el-tab-pane>

      <!-- Tab2：指标维护（树形，仅 assess:indicator:manage 可见） -->
      <el-tab-pane v-if="store.hasPerm('assess:indicator:manage')" label="指标维护" name="indicator">
        <div class="toolbar">
          <el-button type="primary" plain @click="openIndicatorCreate(0)">新增一级维度</el-button>
          <span class="tip">一级维度仅分组；二级叶子才是打分对象（满分统一 100，权重在方案里配）</span>
        </div>
        <el-tree :data="tree" node-key="id" default-expand-all :props="{ label: 'name', children: 'children' }" class="indicator-tree">
          <template #default="{ data }">
            <span class="node">
              <span>{{ data.name }}<span class="code">（{{ data.code }}）</span></span>
              <span class="ops">
                <el-button v-if="data.level === 1" link type="primary" size="small" @click.stop="openIndicatorCreate(data.id)">加子指标</el-button>
                <el-button link type="primary" size="small" @click.stop="openIndicatorEdit(data)">编辑</el-button>
                <el-button link type="danger" size="small" @click.stop="handleIndicatorDelete(data)">删除</el-button>
              </span>
            </span>
          </template>
        </el-tree>
      </el-tab-pane>

      <!-- Tab3：打分录入（assess:record:add） -->
      <el-tab-pane v-if="store.hasPerm('assess:record:add') && !isStudent" label="打分录入" name="score">
        <el-form inline class="toolbar">
          <el-form-item label="方案">
            <el-select v-model="scoreSchemeId" placeholder="选择启用中的方案" style="width: 260px" @change="onScoreSchemeChange">
              <el-option v-for="s in enabledSchemes" :key="s.id" :label="s.name" :value="s.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="学生">
            <el-select v-model="scoreStudentId" filterable placeholder="选择学生" style="width: 220px" @change="loadPanel">
              <el-option v-for="s in studentOptions" :key="s.id" :label="`${s.userNo} ${s.name}`" :value="s.id" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button @click="downloadImportTemplate">下载导入模板</el-button>
            <el-upload :auto-upload="false" :limit="1" accept=".xlsx,.xls"
                       :on-change="onImportFileChange" :show-file-list="false" class="upload-inline">
              <el-button type="primary" plain>选择导入文件</el-button>
            </el-upload>
            <el-button v-if="importFile" type="success" plain @click="doImport">开始导入</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="scoreRows" border stripe v-loading="scoreLoading">
          <el-table-column prop="indicatorName" label="指标" min-width="180">
            <template #default="{ row }">{{ row.indicatorName || row.indicatorId }}</template>
          </el-table-column>
          <el-table-column prop="weight" label="权重(%)" width="90" />
          <el-table-column label="我的评分" width="160">
            <template #default="{ row }">
              <el-input-number v-model="row.score" :min="0" :max="100" :step="1" :precision="2" size="small" />
            </template>
          </el-table-column>
          <el-table-column label="评分类型" width="130">
            <template #default="{ row }">
              <el-select v-model="row.scorerType" size="small">
                <el-option label="自评" :value="1" />
                <el-option label="班评" :value="2" />
                <el-option label="辅导员评" :value="3" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="备注" min-width="160">
            <template #default="{ row }">
              <el-input v-model="row.remark" size="small" placeholder="可选" />
            </template>
          </el-table-column>
          <el-table-column label="已有评分" min-width="140">
            <template #default="{ row }">
              <span v-if="row.existing">已评：{{ row.existing }}</span>
              <span v-else class="tip">未评</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="90" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="submitScore(row)">提交</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- Tab4：结果查询（assess:result:list） -->
      <el-tab-pane v-if="store.hasPerm('assess:result:list')" label="结果查询" name="result">
        <el-form inline class="toolbar">
          <el-form-item label="方案">
            <el-select v-model="resultQuery.schemeId" placeholder="选择方案" style="width: 260px" @change="searchResults">
              <el-option v-for="s in schemes" :key="s.id" :label="s.name" :value="s.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="学生姓名">
            <el-input v-model="resultQuery.keyword" placeholder="姓名模糊" clearable style="width: 140px" @keyup.enter="searchResults" />
          </el-form-item>
          <el-form-item label="学院">
            <el-select v-model="resultQuery.filterCollegeId" placeholder="全部" clearable filterable style="width: 150px">
              <el-option v-for="c in filterColleges" :key="c.id" :label="c.collegeName" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="班级">
            <el-select v-model="resultQuery.filterClassId" placeholder="全部" clearable filterable style="width: 170px">
              <el-option v-for="c in filterClasses" :key="c.id" :label="c.className" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="searchResults">查询</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="results" border stripe v-loading="resultLoading">
          <el-table-column prop="studentName" label="学生" width="110" />
          <el-table-column prop="className" label="班级" min-width="140" />
          <el-table-column prop="totalScore" label="总分" width="100" />
          <el-table-column prop="classRank" label="班级排名" width="100" />
          <el-table-column prop="collegeRank" label="学院排名" width="100" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 2 ? 'success' : row.status === 1 ? 'warning' : 'info'">{{ row.statusText }}</el-tag>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination class="pager" background layout="total, prev, pager, next"
                       :total="resultTotal" v-model:current-page="resultQuery.pageNum" @current-change="loadResults" />
      </el-tab-pane>
    </el-tabs>

    <!-- 方案对话框 -->
    <el-dialog v-model="schemeVisible" :title="schemeForm.id ? '编辑方案' : '新建方案'" width="720px">
      <el-form :model="schemeForm" label-position="top">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="方案名称" required>
              <el-input v-model="schemeForm.name" placeholder="如 2025-2026学年第一学期综测" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="学年" required>
              <el-input v-model="schemeForm.academicYear" placeholder="2025-2026" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="学期" required>
              <el-select v-model="schemeForm.term" style="width: 100%">
                <el-option label="上" :value="1" />
                <el-option label="下" :value="2" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <!-- 第 43 课"方案院级化"：仅 admin 建方案要选归属学院（系统兜底角色没有"本院"可推）；
             教师侧（dean/secretary）后端强制本院不显示；编辑不换归属学院也不显示 -->
        <el-row v-if="isAdmin && !schemeForm.id" :gutter="12">
          <el-col :span="12">
            <el-form-item label="归属学院" required>
              <el-select v-model="schemeForm.collegeId" filterable placeholder="请选择归属学院" style="width: 100%">
                <el-option v-for="c in filterColleges" :key="c.id" :label="c.collegeName" :value="c.id" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="打分开始" required>
              <el-date-picker v-model="schemeForm.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="打分截止" required>
              <el-date-picker v-model="schemeForm.endDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="指标与权重" required>
          <div class="weight-sum" :class="{ bad: weightSum !== 100 }">权重合计：{{ weightSum }}%（启用时必须 = 100）</div>
          <el-table :data="leafOptions" border size="small" max-height="300">
            <el-table-column label="选择" width="70">
              <template #default="{ row }">
                <el-checkbox :model-value="weights[row.id] !== undefined" @change="toggleLeaf(row.id)" />
              </template>
            </el-table-column>
            <el-table-column prop="dimensionName" label="维度" width="110" />
            <el-table-column prop="name" label="指标" min-width="140" />
            <el-table-column prop="code" label="编码" width="110" />
            <el-table-column label="权重(%)" width="150">
              <template #default="{ row }">
                <el-input-number v-model="weights[row.id]" :min="0.01" :max="100" :step="0.5" :precision="2"
                                 :disabled="weights[row.id] === undefined" size="small" @change="recalcWeightSum" />
              </template>
            </el-table-column>
          </el-table>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="schemeVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitScheme">保存</el-button>
      </template>
    </el-dialog>

    <!-- 指标对话框 -->
    <el-dialog v-model="indicatorVisible" :title="indicatorForm.id ? '编辑指标' : '新增指标'" width="480px">
      <el-form :model="indicatorForm" label-position="top">
        <el-form-item label="父级">
          <el-select v-model="indicatorForm.parentId" style="width: 100%">
            <el-option label="（一级维度）" :value="0" />
            <el-option v-for="d in dimensions" :key="d.id" :label="d.name" :value="d.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="指标名称" required>
          <el-input v-model="indicatorForm.name" />
        </el-form-item>
        <el-form-item label="指标编码" required>
          <el-input v-model="indicatorForm.code" placeholder="如 IDEO-11" />
        </el-form-item>
        <el-form-item label="满分">
          <el-input-number v-model="indicatorForm.maxScore" :min="1" :max="100" :precision="2" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="indicatorForm.sort" :min="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="indicatorVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitIndicator">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, computed, onMounted, h } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  indicatorTree, saveIndicator, deleteIndicator,
  pageSchemes, createScheme, updateScheme, schemeIndicators,
  enableScheme, calculateScheme, lockScheme,
  submitRecord, recordPanel, importRecords, importTemplateUrl,
  pageResults, publishResult, publicizeResult, pageStudents,
} from '../api/assess'
import { useUserStore } from '../stores/user'
import { useStudentFilters } from '../composables/useStudentFilters'

const store = useUserStore()
// 学生视角：本页只保留"结果查询"，方案与打分录入不对学生开放（学生走 /my-assess 只读页）
const isStudent = computed(() => store.roles.includes('student') || store.roles.includes('student_admin'))
// 第 43 课"方案院级化"：只有 admin 建方案时需要选归属学院（教师侧后端强制本院）
const isAdmin = computed(() => store.roles.includes('admin'))
const tab = ref('scheme')
const saving = ref(false)

const schemeStatusType = (s) => ({ 0: 'info', 1: 'warning', 2: 'success' }[s] || 'info')

// ===== Tab1 方案 =====
const schemes = ref([])
const schemeTotal = ref(0)
const schemeLoading = ref(false)
const schemeQuery = reactive({ name: '', academicYear: '', term: null, status: null, pageNum: 1, pageSize: 10 })
// 第 43 课"方案院级化"：列表按角色收敛（本院/admin 全量），前端不加学院筛选框——
// filterCollegeId 是后端内部范围字段（@ignore），列上的"归属学院"仅作展示。
const enabledSchemes = computed(() => schemes.value.filter(s => s.status === 1))

async function loadSchemes() {
  schemeLoading.value = true
  try {
    const params = { pageNum: schemeQuery.pageNum, pageSize: schemeQuery.pageSize }
    if (schemeQuery.name) params.name = schemeQuery.name
    if (schemeQuery.academicYear) params.academicYear = schemeQuery.academicYear
    if (schemeQuery.term !== null && schemeQuery.term !== undefined) params.term = schemeQuery.term
    if (schemeQuery.status !== null && schemeQuery.status !== undefined) params.status = schemeQuery.status
    const page = await pageSchemes(params)
    schemes.value = page.records
    schemeTotal.value = page.total
  } finally { schemeLoading.value = false }
}
function searchSchemes() { schemeQuery.pageNum = 1; loadSchemes() }
function resetSchemeQuery() { Object.assign(schemeQuery, { name: '', academicYear: '', term: null, status: null, pageNum: 1 }); loadSchemes() }

// 方案表单 + 权重（collegeId：第 43 课方案院级化——仅 admin 新建可选，教师侧后端强制本院）
const schemeVisible = ref(false)
const schemeForm = reactive({ id: null, name: '', academicYear: '', term: 1, startDate: '', endDate: '', collegeId: null })
const weights = reactive({})
const weightSum = computed(() => Object.values(weights).filter(v => v !== undefined && v !== null).reduce((a, b) => a + Number(b || 0), 0).toFixed(2))

const tree = ref([])
const leafOptions = ref([])
const dimensions = ref([])

async function loadTree() {
  tree.value = await indicatorTree()
  dimensions.value = tree.value.filter(n => n.level === 1)
  leafOptions.value = []
  tree.value.forEach(d => (d.children || []).forEach(l => leafOptions.value.push({ ...l, dimensionName: d.name })))
}

function toggleLeaf(id) {
  if (weights[id] === undefined) weights[id] = 0.01
  else delete weights[id]
}

function recalcWeightSum() { /* computed 自动更新 */ }

async function openSchemeCreate() {
  Object.assign(schemeForm, { id: null, name: '', academicYear: '', term: 1, startDate: '', endDate: '', collegeId: null })
  Object.keys(weights).forEach(k => delete weights[k])
  await loadTree()
  schemeVisible.value = true
}

async function openSchemeEdit(row) {
  Object.assign(schemeForm, { id: row.id, name: row.name, academicYear: row.academicYear, term: row.term, startDate: row.startDate, endDate: row.endDate, collegeId: row.collegeId ?? null })
  Object.keys(weights).forEach(k => delete weights[k])
  await loadTree()
  const rows = await schemeIndicators(row.id)
  rows.forEach(r => { weights[r.indicatorId] = Number(r.weight) })
  schemeVisible.value = true
}

async function submitScheme() {
  if (!schemeForm.name.trim()) return ElMessage.warning('请填写方案名称')
  if (!schemeForm.academicYear.trim()) return ElMessage.warning('请填写学年')
  if (!schemeForm.startDate || !schemeForm.endDate) return ElMessage.warning('请选择打分起止日期')
  // 第 43 课"方案院级化"：admin 新建必须选学院（后端同口径 400 兜底）；教师侧不用选（强制本院）
  if (!schemeForm.id && isAdmin.value && !schemeForm.collegeId) return ElMessage.warning('请选择归属学院')
  const indicators = Object.entries(weights).filter(([, w]) => w !== undefined && w !== null)
    .map(([indicatorId, weight]) => ({ indicatorId: Number(indicatorId), weight: Number(weight) }))
  if (!indicators.length) return ElMessage.warning('至少选择一个指标')
  saving.value = true
  try {
    const payload = { ...schemeForm, indicators }
    if (schemeForm.id) await updateScheme(schemeForm.id, payload)
    else await createScheme(payload)
    ElMessage.success('保存成功')
    schemeVisible.value = false
    loadSchemes()
  } finally { saving.value = false }
}

async function handleEnable(row) {
  if (weightSum.value !== '100.00') {
    // 前端先提示；后端仍会强制校验（前端校验只是体验）
    const ok = await ElMessageBox.confirm(`当前方案权重合计 ${weightSum.value}%（需 100%），仍要提交？后端会拒绝。`, '提示', { type: 'warning' }).catch(() => null)
    if (!ok) return
  }
  await enableScheme(row.id)
  ElMessage.success('已启用')
  loadSchemes()
}

async function handleCalculate(row) {
  await ElMessageBox.confirm(`计算「${row.name}」的总分与排名？将清空旧结果并全量重算。`, '提示', { type: 'warning' })
  await calculateScheme(row.id)
  ElMessage.success('计算完成')
  loadSchemes()
}

async function handleLock(row) {
  await ElMessageBox.confirm(`锁定「${row.name}」？锁定后禁止打分与重算。`, '警告', { type: 'error' })
  await lockScheme(row.id)
  ElMessage.success('已锁定')
  loadSchemes()
}

async function handlePublish(row) {
  await ElMessageBox.confirm(`发布「${row.name}」结果？发布后学生对本人可见。`, '提示', { type: 'warning' })
  await publishResult(row.id)
  ElMessage.success('已发布')
  loadSchemes()
}

async function handlePublicize(row) {
  await ElMessageBox.confirm(`公示「${row.name}」结果？公示为终态。`, '提示', { type: 'warning' })
  await publicizeResult(row.id)
  ElMessage.success('已公示')
  loadSchemes()
}

// ===== Tab2 指标 =====
const indicatorVisible = ref(false)
const indicatorForm = reactive({ id: null, parentId: 0, name: '', code: '', maxScore: 100, sort: 0 })

function openIndicatorCreate(parentId) {
  Object.assign(indicatorForm, { id: null, parentId, name: '', code: '', maxScore: 100, sort: 0 })
  indicatorVisible.value = true
}
function openIndicatorEdit(node) {
  Object.assign(indicatorForm, { id: node.id, parentId: node.parentId, name: node.name, code: node.code, maxScore: Number(node.maxScore), sort: node.sort })
  indicatorVisible.value = true
}
async function submitIndicator() {
  if (!indicatorForm.name.trim()) return ElMessage.warning('请填写指标名称')
  if (!indicatorForm.code.trim()) return ElMessage.warning('请填写指标编码')
  saving.value = true
  try {
    await saveIndicator({ ...indicatorForm, name: indicatorForm.name.trim(), code: indicatorForm.code.trim() })
    ElMessage.success('保存成功')
    indicatorVisible.value = false
    loadTree()
  } finally { saving.value = false }
}
async function handleIndicatorDelete(node) {
  await ElMessageBox.confirm(`删除指标「${node.name}」？被方案引用时会被拒绝。`, '提示', { type: 'warning' })
  await deleteIndicator(node.id)
  ElMessage.success('已删除')
  loadTree()
}

// ===== Tab3 打分 =====
const scoreSchemeId = ref(null)
const scoreStudentId = ref(null)
const scoreRows = ref([])
const scoreLoading = ref(false)
const studentOptions = ref([])

async function loadStudents() {
  try {
    const page = await pageStudents({ pageNum: 1, pageSize: 100 })
    studentOptions.value = page.records
    // 学生角色只会返回本人 → 自动选中
    if (studentOptions.value.length === 1) {
      scoreStudentId.value = studentOptions.value[0].id
      loadPanel()
    }
  } catch (e) { studentOptions.value = [] }
}

async function onScoreSchemeChange() {
  scoreRows.value = []
  if (scoreStudentId.value) loadPanel()
}

async function loadPanel() {
  if (!scoreSchemeId.value || !scoreStudentId.value) return
  scoreLoading.value = true
  try {
    const rows = await schemeIndicators(scoreSchemeId.value)
    const existing = await recordPanel({ schemeId: scoreSchemeId.value, studentId: scoreStudentId.value })
    scoreRows.value = rows.map(r => {
      const hit = (existing || []).find(e => e.indicatorId === r.indicatorId)
      return {
        indicatorId: r.indicatorId,
        indicatorName: r.indicatorName,
        weight: r.weight,
        score: hit ? Number(hit.score) : 60,
        scorerType: hit ? hit.scorerType : 1,
        remark: hit ? hit.remark : '',
        existing: hit ? `${hit.score}（${scorerText(hit.scorerType)}）` : null,
      }
    })
  } finally { scoreLoading.value = false }
}

const scorerText = (t) => ({ 1: '自评', 2: '班评', 3: '辅导员评' }[t] || t)

async function submitScore(row) {
  await submitRecord({
    schemeId: scoreSchemeId.value,
    studentId: scoreStudentId.value,
    indicatorId: row.indicatorId,
    scorerType: row.scorerType,
    score: row.score,
    remark: row.remark,
  })
  ElMessage.success('已提交')
  loadPanel()
}

// ===== 打分模板导入（第 29 课整改 22）=====
const importFile = ref(null)

function downloadImportTemplate() {
  window.open(importTemplateUrl)   // 同源下载，Cookie 自动携带（含登录态）
}

function onImportFileChange(uploadFile) {
  importFile.value = uploadFile.raw
}

async function doImport() {
  if (!scoreSchemeId.value) return ElMessage.warning('请先选择测评方案')
  if (!importFile.value) return ElMessage.warning('请先选择导入文件')
  saving.value = true
  try {
    const r = await importRecords(scoreSchemeId.value, importFile.value)
    if (r.fail === 0) {
      ElMessage.success(`导入完成：成功 ${r.success} 行`)
    } else {
      ElMessage.warning(`成功 ${r.success} 行，失败 ${r.fail} 行`)
      // 错误明细用弹窗展示（行号 + 原因）。
      // 安全：错误串由后端用 Excel 单元格里的学号/指标编码拼成，**不能用 dangerouslyUseHTMLString 渲染**——
      // 否则导入一份带 <img onerror=...> 的模板即可在操作者浏览器里执行脚本（DOM XSS）。
      // 这里改用 VNode（h 函数）渲染，文本节点天然转义。
      ElMessageBox.alert(
        h('div', { style: 'max-height:300px;overflow:auto' }, r.errors.map((e) => h('div', e))),
        '导入错误明细',
      )
    }
    importFile.value = null
    loadPanel()
  } finally {
    saving.value = false
  }
}

// ===== Tab4 结果 =====
const results = ref([])
const resultTotal = ref(0)
const resultLoading = ref(false)
const resultQuery = reactive({ schemeId: null, keyword: '', filterCollegeId: null, filterClassId: null, pageNum: 1, pageSize: 10 })

// 学院/班级筛选下拉（第 30 课整改 1）
const {
  colleges: filterColleges,
  classes: filterClasses,
  loadStudentOptions: loadFilterOptions,
  appendStudentFilters,
} = useStudentFilters()

async function loadResults() {
  if (!resultQuery.schemeId) { results.value = []; resultTotal.value = 0; return }
  resultLoading.value = true
  try {
    const params = { schemeId: resultQuery.schemeId, pageNum: resultQuery.pageNum, pageSize: resultQuery.pageSize }
    if (resultQuery.keyword) params.keyword = resultQuery.keyword
    appendStudentFilters(params, resultQuery)
    const page = await pageResults(params)
    results.value = page.records
    resultTotal.value = page.total
  } finally { resultLoading.value = false }
}
function searchResults() { resultQuery.pageNum = 1; loadResults() }

onMounted(async () => {
  loadFilterOptions()
  await loadSchemes()
  await loadTree()
  await loadStudents()
})
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.add-btn { margin-left: auto; }
.upload-inline { display: inline-block; margin: 0 8px; vertical-align: middle; }
.pager { margin-top: 14px; justify-content: flex-end; }
.tip { color: #909399; font-size: 13px; }
.indicator-tree { margin-top: 8px; }
.node { display: flex; align-items: center; gap: 10px; flex: 1; }
.node .code { color: #909399; font-size: 12px; }
.node .ops { margin-left: auto; }
.weight-sum { margin-bottom: 8px; font-size: 13px; color: #606266; }
.weight-sum.bad { color: #f56c6c; }
</style>
