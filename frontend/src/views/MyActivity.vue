<template>
  <el-card shadow="never">
    <el-tabs v-model="activeTab" @tab-change="onTabChange">
      <!-- ① 可报名活动：学生只能看到本院"非草稿、非已取消"的活动（第43课院级收口；后端 studentVisibleOnly + 学院范围过滤） -->
      <el-tab-pane label="可报名活动" name="all">
        <el-form inline class="toolbar">
          <el-form-item label="标题">
            <el-input v-model="query.keyword" placeholder="活动标题" clearable style="width: 180px" @keyup.enter="search" />
          </el-form-item>
          <el-form-item label="类别">
            <el-select v-model="query.category" placeholder="全部" clearable style="width: 120px">
              <el-option v-for="(text, code) in CATEGORY_MAP" :key="code" :label="text" :value="Number(code)" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="search">查询</el-button>
            <el-button @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="rows" border stripe v-loading="loading" empty-text="暂无可报名的活动">
          <el-table-column prop="title" label="活动" min-width="160" show-overflow-tooltip />
          <el-table-column label="类别" width="90">
            <template #default="{ row }">{{ row.categoryText || CATEGORY_MAP[row.category] || '-' }}</template>
          </el-table-column>
          <el-table-column prop="location" label="地点" width="140" show-overflow-tooltip />
          <el-table-column label="活动时间" width="260">
            <template #default="{ row }">{{ fmtTime(row.startTime) }} ~ {{ fmtTime(row.endTime) }}</template>
          </el-table-column>
          <el-table-column label="报名截止" width="150">
            <template #default="{ row }">{{ fmtTime(row.signupDeadline) }}</template>
          </el-table-column>
          <el-table-column label="名额" width="100">
            <template #default="{ row }">{{ row.signupCount }} / {{ row.capacity > 0 ? row.capacity : '不限' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="statusType(row.status)">{{ row.statusText || STATUS_MAP[row.status] }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="180" fixed="right">
            <template #default="{ row }">
              <!-- 我的报名状态来自 mySignups（列表接口不返回本人状态，前端做一次小 join） -->
              <el-button v-if="isSigned(row.id)" link type="warning" @click="handleCancelSignup(row)">取消报名</el-button>
              <el-button v-else-if="row.status === 1" link type="success" @click="handleSignup(row)">报名</el-button>
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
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
      </el-tab-pane>

      <!-- ② 我的报名：只返回本人（数据范围由后端按登录态推导，前端传什么都没用） -->
      <el-tab-pane label="我的报名" name="mine">
        <el-table :data="myRows" border stripe v-loading="myLoading" empty-text="你还没有报名任何活动">
          <el-table-column prop="title" label="活动" min-width="160" show-overflow-tooltip />
          <el-table-column label="类别" width="90">
            <template #default="{ row }">{{ row.categoryText || CATEGORY_MAP[row.category] || '-' }}</template>
          </el-table-column>
          <el-table-column label="活动时间" width="260">
            <template #default="{ row }">{{ fmtTime(row.startTime) }} ~ {{ fmtTime(row.endTime) }}</template>
          </el-table-column>
          <el-table-column label="活动状态" width="110">
            <template #default="{ row }">
              <el-tag size="small" :type="statusType(row.status)">{{ row.statusText || STATUS_MAP[row.status] }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="我的报名" width="110">
            <template #default="{ row }">
              <el-tag size="small" :type="row.mySignupStatus === 1 ? 'success' : row.mySignupStatus === 3 ? 'primary' : 'info'">
                {{ SIGNUP_STATUS_MAP[row.mySignupStatus] || '-' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="160" fixed="right">
            <template #default="{ row }">
              <el-button v-if="(row.mySignupStatus === 1 || row.mySignupStatus === 3) && row.status !== 3 && row.status !== 4"
                         link type="warning" @click="handleCancelSignup(row)">取消报名</el-button>
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- 活动详情：学生视角会带 signedUp / mySignupStatus -->
    <el-dialog v-model="detailVisible" title="活动详情" width="560px">
      <el-descriptions :column="2" border size="small" class="mb12">
        <el-descriptions-item label="标题" :span="2">{{ detail.title }}</el-descriptions-item>
        <el-descriptions-item label="类别">{{ detail.categoryText || CATEGORY_MAP[detail.category] }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ detail.statusText || STATUS_MAP[detail.status] }}</el-descriptions-item>
        <el-descriptions-item label="地点">{{ detail.location || '-' }}</el-descriptions-item>
        <el-descriptions-item label="名额">{{ detail.signupCount }} / {{ detail.capacity > 0 ? detail.capacity : '不限' }}</el-descriptions-item>
        <el-descriptions-item label="报名截止">{{ fmtTime(detail.signupDeadline) }}</el-descriptions-item>
        <el-descriptions-item label="我的报名">
          {{ detail.signedUp ? (SIGNUP_STATUS_MAP[detail.mySignupStatus] || '已报名') : '未报名' }}
        </el-descriptions-item>
        <el-descriptions-item label="活动时间" :span="2">{{ fmtTime(detail.startTime) }} ~ {{ fmtTime(detail.endTime) }}</el-descriptions-item>
        <el-descriptions-item label="详情" :span="2">
          <div class="content">{{ detail.content || '（暂无详情）' }}</div>
        </el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button type="primary" @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { pageActivities, mySignups, activityDetail, signupActivity, cancelSignup } from '../api/activity'

/**
 * 我的活动（学生端）
 * - 活动列表：只看到非草稿、非已取消的活动（后端过滤），只有"报名中"能报名
 * - 我的报名：本人报过名的活动（含已取消的痕迹），带 mySignupStatus
 * - "我是否已报名"这个信息列表接口不返回，所以前端把 mySignups 拉回来做一次小 join（myStatusMap）
 */
const STATUS_MAP = { 0: '草稿', 1: '报名中', 2: '报名结束', 3: '进行中', 4: '已结束', 5: '已取消' }
const CATEGORY_MAP = { 1: '文体', 2: '学术', 3: '志愿', 4: '社团', 5: '其他' }
const SIGNUP_STATUS_MAP = { 1: '已报名', 2: '已取消', 3: '已签到' }
const statusType = (s) => ({ 0: 'info', 1: 'success', 2: 'warning', 3: 'warning', 4: 'info', 5: 'danger' }[s] || 'info')
const fmtTime = (t) => (t ? String(t).replace('T', ' ').slice(0, 16) : '-')

const activeTab = ref('all')

// ① 可报名活动
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ keyword: '', category: null, pageNum: 1, pageSize: 10 })

// ② 我的报名
const myRows = ref([])
const myLoading = ref(false)

// 活动 id → 我的报名状态（只放"有效报名"，用于列表上显示"取消报名"还是"报名"）
const myStatusMap = reactive({})

const isSigned = (activityId) => myStatusMap[activityId] === 1 || myStatusMap[activityId] === 3

async function loadList() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.keyword) params.keyword = query.keyword
    if (query.category !== null && query.category !== undefined) params.category = query.category
    const page = await pageActivities(params)
    rows.value = page.records || []
    total.value = page.total || 0
  } finally {
    loading.value = false
  }
  await loadMyStatus()
}

/** 拉本人报名记录，建立 activityId → 状态 的映射（列表按钮据此切换） */
async function loadMyStatus() {
  Object.keys(myStatusMap).forEach((k) => delete myStatusMap[k])
  try {
    const page = await mySignups({ pageNum: 1, pageSize: 100 })
    myRows.value = page.records || []
    myRows.value.forEach((r) => { myStatusMap[r.id] = r.mySignupStatus })
  } catch (e) {
    myRows.value = []
  }
}

function search() {
  query.pageNum = 1
  loadList()
}

function resetQuery() {
  Object.assign(query, { keyword: '', category: null, pageNum: 1 })
  loadList()
}

function onTabChange(name) {
  if (name === 'mine') loadMyStatus()
}

// ===== 报名 / 取消报名 =====

async function handleSignup(row) {
  await ElMessageBox.confirm(`确定报名「${row.title}」吗？`, '提示', { type: 'info' })
  await signupActivity(row.id)
  ElMessage.success('报名成功')
  await loadList()
}

async function handleCancelSignup(row) {
  await ElMessageBox.confirm(`确定取消「${row.title}」的报名吗？名额会立即释放给其他同学。`, '提示', { type: 'warning' })
  await cancelSignup(row.id)
  ElMessage.success('已取消报名')
  await loadList()
}

// ===== 详情 =====

const detailVisible = ref(false)
const detail = ref({})

async function openDetail(row) {
  detail.value = await activityDetail(row.id)
  detailVisible.value = true
}

onMounted(loadList)
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.mb12 { margin-bottom: 12px; }
.content { white-space: pre-wrap; }
</style>
