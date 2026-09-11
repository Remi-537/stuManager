<template>
  <el-card shadow="never">
    <!-- 查询条件：GET /activity/page（学生管理员/管理员能看到草稿与已取消，其他人只看到发布后的） -->
    <el-form inline class="toolbar">
      <el-form-item label="标题">
        <el-input v-model="query.keyword" placeholder="活动标题" clearable style="width: 180px" @keyup.enter="search" />
      </el-form-item>
      <el-form-item label="类别">
        <el-select v-model="query.category" placeholder="全部" clearable style="width: 120px">
          <el-option v-for="(text, code) in CATEGORY_MAP" :key="code" :label="text" :value="Number(code)" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="(text, code) in STATUS_MAP" :key="code" :label="text" :value="Number(code)" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
      <el-form-item class="add-btn">
        <el-button v-if="store.hasPerm('activity:manage')" type="primary" plain @click="openCreate">新建活动</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="rows" border stripe v-loading="loading" empty-text="暂无活动">
      <el-table-column prop="title" label="标题" min-width="160" show-overflow-tooltip />
      <el-table-column label="类别" width="90">
        <template #default="{ row }">{{ row.categoryText || CATEGORY_MAP[row.category] || '-' }}</template>
      </el-table-column>
      <el-table-column prop="location" label="地点" width="140" show-overflow-tooltip />
      <el-table-column label="报名截止" width="150">
        <template #default="{ row }">{{ fmtTime(row.signupDeadline) }}</template>
      </el-table-column>
      <el-table-column label="活动时间" width="260">
        <template #default="{ row }">{{ fmtTime(row.startTime) }} ~ {{ fmtTime(row.endTime) }}</template>
      </el-table-column>
      <el-table-column label="名额" width="100">
        <!-- capacity=0 表示不限名额，展示成 "3 / 不限" 比 "3 / 0" 好懂 -->
        <template #default="{ row }">{{ row.signupCount }} / {{ row.capacity > 0 ? row.capacity : '不限' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="statusType(row.status)">{{ row.statusText || STATUS_MAP[row.status] }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="publisherName" label="发布人" width="100">
        <template #default="{ row }">{{ row.publisherName || '-' }}</template>
      </el-table-column>
      <!-- 第43课院级收口：活动池按学院分池，列表展示主办学院（非 admin 看到的恒是自己学院，admin 跨院时才用得上这列） -->
      <el-table-column prop="collegeName" label="学院" width="140" show-overflow-tooltip>
        <template #default="{ row }">{{ row.collegeName || '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="260" fixed="right">
        <template #default="{ row }">
          <el-button v-if="store.hasPerm('activity:signup:list')" link type="primary" @click="openSignups(row)">名单</el-button>
          <el-button v-if="canManage && (row.status === 0 || row.status === 1)" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="canManage && row.status === 0" link type="success" @click="handlePublish(row)">发布</el-button>
          <el-button v-if="canManage && row.status !== 4 && row.status !== 5" link type="warning" @click="handleCancel(row)">取消</el-button>
          <el-button v-if="canManage && row.status === 0" link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      class="pager"
      layout="total, prev, pager, next, sizes"
      :total="total"
      :current-page="query.pageNum"
      :page-size="query.pageSize"
      :page-sizes="[10, 20, 50]"
      @current-change="(p) => { query.pageNum = p; loadList() }"
      @size-change="(s) => { query.pageSize = s; query.pageNum = 1; loadList() }"
    />

    <!-- 新建 / 编辑：一份表单两用（id 为空=新建，草稿） -->
    <el-dialog v-model="formVisible" :title="form.id ? '编辑活动' : '新建活动'" width="620px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" maxlength="100" show-word-limit placeholder="如：2025 年秋季运动会" />
        </el-form-item>
        <el-form-item label="类别" prop="category">
          <el-select v-model="form.category" style="width: 100%">
            <el-option v-for="(text, code) in CATEGORY_MAP" :key="code" :label="text" :value="Number(code)" />
          </el-select>
        </el-form-item>
        <!-- 第43课院级收口：admin 不归属任何学院（系统兜底角色），建活动必须显式选主办学院；
             其他角色不显示这一项——服务端会强制填成发布者本院，传了也会被忽略（防越权指定别院）。 -->
        <el-form-item v-if="isAdmin" label="主办学院" prop="collegeId">
          <el-select v-model="form.collegeId" :disabled="!!form.id" filterable placeholder="请选择主办学院" style="width: 100%">
            <el-option v-for="c in colleges" :key="c.id" :label="c.collegeName" :value="c.id" />
          </el-select>
          <span v-if="form.id" class="tip">主办学院创建后不可变更</span>
        </el-form-item>
        <el-form-item label="地点">
          <el-input v-model="form.location" maxlength="100" placeholder="如：大学生活动中心" />
        </el-form-item>
        <el-form-item label="报名截止" prop="signupDeadline">
          <!-- ⚠️ value-format 必须是 ISO-8601（带 T）：后端 Jackson 用 ISO 解析，
               写成 'YYYY-MM-DD HH:mm:ss'（空格）会被 400 拦下（docs/04 踩坑 #29.1） -->
          <el-date-picker v-model="form.signupDeadline" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"
                          placeholder="报名截止时间" style="width: 100%" />
        </el-form-item>
        <el-form-item label="开始时间" prop="startTime">
          <el-date-picker v-model="form.startTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"
                          placeholder="活动开始时间" style="width: 100%" />
        </el-form-item>
        <el-form-item label="结束时间" prop="endTime">
          <el-date-picker v-model="form.endTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss"
                          placeholder="活动结束时间" style="width: 100%" />
        </el-form-item>
        <el-form-item label="名额">
          <el-input-number v-model="form.capacity" :min="0" :max="9999" />
          <span class="tip">0 = 不限名额；已有人报名时不能再调小到人数以下</span>
        </el-form-item>
        <el-form-item label="活动详情">
          <el-input v-model="form.content" type="textarea" :rows="3" placeholder="活动介绍、注意事项等" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" maxlength="255" placeholder="内部备注（学生看不到）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 报名名单：现场点名/导出用 -->
    <el-dialog v-model="signupVisible" :title="`报名名单 - ${currentActivity.title || ''}`" width="720px">
      <el-form inline class="toolbar">
        <el-form-item label="学生">
          <el-input v-model="signupQuery.keyword" placeholder="姓名/学号" clearable style="width: 160px" @keyup.enter="loadSignups" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="signupQuery.status" placeholder="全部" clearable style="width: 120px">
            <el-option v-for="(text, code) in SIGNUP_STATUS_MAP" :key="code" :label="text" :value="Number(code)" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadSignups">查询</el-button>
        </el-form-item>
      </el-form>
      <el-table :data="signupRows" border size="small" v-loading="signupLoading" empty-text="还没有人报名">
        <el-table-column prop="studentNo" label="学号" width="120" />
        <el-table-column prop="studentName" label="姓名" width="100" />
        <el-table-column prop="className" label="班级" min-width="140" show-overflow-tooltip />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 1 ? 'success' : row.status === 3 ? 'primary' : 'info'">
              {{ row.statusText || SIGNUP_STATUS_MAP[row.status] }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="报名时间" width="150">
          <template #default="{ row }">{{ fmtTime(row.signupTime) }}</template>
        </el-table-column>
        <el-table-column label="取消时间" width="150">
          <template #default="{ row }">{{ fmtTime(row.cancelTime) }}</template>
        </el-table-column>
      </el-table>
      <el-pagination
        class="pager"
        layout="total, prev, pager, next"
        :total="signupTotal"
        :current-page="signupQuery.pageNum"
        :page-size="signupQuery.pageSize"
        @current-change="(p) => { signupQuery.pageNum = p; loadSignups() }"
      />
      <template #footer>
        <el-button type="primary" @click="signupVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '../stores/user'
import { collegeOptions } from '../api/college'
import {
  createActivity, updateActivity, publishActivity, cancelActivity, deleteActivity,
  pageActivities, signupPage,
} from '../api/activity'

/**
 * 活动管理（管理端）
 * - 能看全部状态（含草稿）：后端按角色决定可见范围（第 43 课起收口本院活动池，admin 全量），管理端不做额外过滤
 * - 按钮由权限点 + 状态机共同决定：草稿可编辑/发布/删除，非终态可取消，报名中仍可编辑
 * - 名单单独弹窗（activity:signup:list）
 */
const store = useUserStore()
const canManage = computed(() => store.hasPerm('activity:manage'))
// 第43课：只有 admin 建活动时要选"主办学院"（admin 不归属学院，必须显式指定）；
// 学生管理员等其他角色由后端强制填本院，前端不给选择器（给了也改不动，反而误导）。
const isAdmin = computed(() => store.roles.includes('admin'))
const colleges = ref([])
/** 学院下拉（/options 登录即可，admin 恒有权限；照 ClassManage 的静默降级写法） */
async function loadColleges() {
  try { colleges.value = await collegeOptions() } catch (e) { colleges.value = [] }
}

// 与后端 ActActivityStatus / ActCategory 同口径（编码入库、文案出库，这里只是兜底展示）
const STATUS_MAP = { 0: '草稿', 1: '报名中', 2: '报名结束', 3: '进行中', 4: '已结束', 5: '已取消' }
const CATEGORY_MAP = { 1: '文体', 2: '学术', 3: '志愿', 4: '社团', 5: '其他' }
const SIGNUP_STATUS_MAP = { 1: '已报名', 2: '已取消', 3: '已签到' }
const statusType = (s) => ({ 0: 'info', 1: 'success', 2: 'warning', 3: 'warning', 4: 'info', 5: 'danger' }[s] || 'info')

// 后端返回 ISO（2026-09-10T12:00:00），展示时换成"空格 + 到分钟"更好读
const fmtTime = (t) => (t ? String(t).replace('T', ' ').slice(0, 16) : '-')

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ keyword: '', category: null, status: null, pageNum: 1, pageSize: 10 })

async function loadList() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.keyword) params.keyword = query.keyword
    if (query.category !== null && query.category !== undefined) params.category = query.category
    if (query.status !== null && query.status !== undefined) params.status = query.status
    const page = await pageActivities(params)
    rows.value = page.records || []
    total.value = page.total || 0
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  loadList()
}

function resetQuery() {
  Object.assign(query, { keyword: '', category: null, status: null, pageNum: 1 })
  loadList()
}

// ===== 新建 / 编辑 =====

const formVisible = ref(false)
const saving = ref(false)
const formRef = ref()
const emptyForm = {
  id: null, title: '', category: 1, location: '', content: '', remark: '',
  signupDeadline: '', startTime: '', endTime: '', capacity: 0, collegeId: null,
}
const form = reactive({ ...emptyForm })
const rules = {
  title: [{ required: true, message: '活动标题不能为空', trigger: 'blur' }],
  category: [{ required: true, message: '请选择活动类别', trigger: 'change' }],
  signupDeadline: [{ required: true, message: '请选择报名截止时间', trigger: 'change' }],
  startTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  endTime: [{ required: true, message: '请选择结束时间', trigger: 'change' }],
  // 主办学院必填只对 admin 生效：该项用 v-if="isAdmin" 渲染，未渲染的字段不会被 validate() 校验
  collegeId: [{ required: true, message: '请选择主办学院', trigger: 'change' }],
}

function openCreate() {
  Object.assign(form, { ...emptyForm })
  formVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id, title: row.title, category: row.category, location: row.location,
    content: row.content, remark: row.remark,
    signupDeadline: row.signupDeadline, startTime: row.startTime, endTime: row.endTime,
    capacity: row.capacity ?? 0, collegeId: row.collegeId ?? null,
  })
  formVisible.value = true
}

async function handleSubmit() {
  // 前端先做一次跨字段校验，省一次往返（后端还会再校验一次，双保险）
  if (form.signupDeadline > form.startTime) return ElMessage.warning('报名截止时间不能晚于开始时间')
  if (form.startTime >= form.endTime) return ElMessage.warning('结束时间必须晚于开始时间')
  await formRef.value.validate()
  saving.value = true
  try {
    const payload = { ...form }
    delete payload.id
    if (form.id) {
      await updateActivity(form.id, payload)
    } else {
      await createActivity(payload)
    }
    ElMessage.success('保存成功')
    formVisible.value = false
    loadList()
  } finally {
    saving.value = false
  }
}

// ===== 状态机操作 =====

async function handlePublish(row) {
  await ElMessageBox.confirm(`确定发布活动「${row.title}」吗？发布后学生即可报名。`, '提示', { type: 'warning' })
  await publishActivity(row.id)
  ElMessage.success('已发布')
  loadList()
}

async function handleCancel(row) {
  await ElMessageBox.confirm(`确定取消活动「${row.title}」吗？取消后不可恢复（已报名的学生需要另行通知）。`, '提示', { type: 'warning' })
  await cancelActivity(row.id)
  ElMessage.success('已取消')
  loadList()
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确定删除草稿活动「${row.title}」吗？`, '提示', { type: 'warning' })
  await deleteActivity(row.id)
  ElMessage.success('已删除')
  loadList()
}

// ===== 报名名单 =====

const signupVisible = ref(false)
const signupLoading = ref(false)
const signupRows = ref([])
const signupTotal = ref(0)
const currentActivity = ref({})
const signupQuery = reactive({ keyword: '', status: null, pageNum: 1, pageSize: 10 })

async function openSignups(row) {
  currentActivity.value = row
  Object.assign(signupQuery, { keyword: '', status: null, pageNum: 1 })
  signupVisible.value = true
  await loadSignups()
}

async function loadSignups() {
  signupLoading.value = true
  try {
    const params = { pageNum: signupQuery.pageNum, pageSize: signupQuery.pageSize }
    if (signupQuery.keyword) params.keyword = signupQuery.keyword
    if (signupQuery.status !== null && signupQuery.status !== undefined) params.status = signupQuery.status
    const page = await signupPage(currentActivity.value.id, params)
    signupRows.value = page.records || []
    signupTotal.value = page.total || 0
  } finally {
    signupLoading.value = false
  }
}

onMounted(() => {
  loadList()
  if (isAdmin.value) loadColleges()   // 只有 admin 的建活动表单需要学院下拉，别让其他角色白发一次请求
})
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.add-btn { margin-left: auto; }
.pager { margin-top: 12px; justify-content: flex-end; }
.tip { color: #909399; font-size: 12px; margin-left: 8px; }
</style>
