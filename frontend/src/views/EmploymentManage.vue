<template>
  <el-card shadow="never">
    <!-- 学生视图：就业升学填报 -->
    <template v-if="isStudent">
      <div class="toolbar">
        <el-button type="primary" @click="openFill">填报就业信息</el-button>
      </div>
      <el-table :data="list" border stripe v-loading="loading">
        <el-table-column prop="graduateYear" label="毕业年份" width="100" />
        <el-table-column prop="destinationTypeText" label="去向" width="90" />
        <el-table-column prop="companyName" label="单位" min-width="150" show-overflow-tooltip />
        <el-table-column prop="position" label="职位" width="120" show-overflow-tooltip />
        <el-table-column prop="schoolName" label="录取院校" min-width="150" show-overflow-tooltip />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 0 ? 'warning' : row.status === 1 ? 'success' : 'danger'">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="rejectReason" label="驳回原因" min-width="150" show-overflow-tooltip />
      </el-table>
    </template>

    <!-- 教师视图：就业升学管理 -->
    <template v-else>
      <el-form inline class="toolbar">
        <el-form-item label="年份">
          <el-input v-model="query.graduateYear" placeholder="yyyy" clearable style="width: 100px" @keyup.enter="loadList" />
        </el-form-item>
        <el-form-item label="去向">
          <el-select v-model="query.destinationType" placeholder="全部" clearable style="width: 110px">
            <el-option label="就业" :value="1" />
            <el-option label="升学" :value="2" />
            <el-option label="考公" :value="3" />
            <el-option label="创业" :value="4" />
            <el-option label="待就业" :value="5" />
            <el-option label="其他" :value="6" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 110px">
            <el-option label="待确认" :value="0" />
            <el-option label="已确认" :value="1" />
            <el-option label="已驳回" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadList">查询</el-button>
          <el-button @click="resetQuery">重置</el-button>
          <el-button type="info" plain @click="loadStats">统计</el-button>
        </el-form-item>
      </el-form>
      <el-table :data="list" border stripe v-loading="loading">
        <el-table-column prop="studentName" label="学生" width="100" />
        <el-table-column prop="studentNo" label="学号" width="130" />
        <el-table-column prop="graduateYear" label="年份" width="80" />
        <el-table-column prop="destinationTypeText" label="去向" width="80" />
        <el-table-column prop="companyName" label="单位" min-width="150" show-overflow-tooltip />
        <el-table-column prop="position" label="职位" width="120" show-overflow-tooltip />
        <el-table-column prop="schoolName" label="录取院校" min-width="150" show-overflow-tooltip />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 0 ? 'warning' : row.status === 1 ? 'success' : 'danger'">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 0 && store.hasPerm('employment:confirm')">
              <el-button link type="success" @click="handleConfirm(row, true)">确认</el-button>
              <el-button link type="danger" @click="openReject(row)">驳回</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
    </template>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                   :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   @current-change="loadList" @size-change="loadList" />

    <!-- 填报弹窗 -->
    <el-dialog v-model="fillVisible" title="填报就业信息" width="520px">
      <el-form :model="fillForm" label-width="90px">
        <el-form-item label="毕业年份">
          <el-input v-model="fillForm.graduateYear" placeholder="yyyy" />
        </el-form-item>
        <el-form-item label="去向类型">
          <el-select v-model="fillForm.destinationType" style="width: 100%">
            <el-option label="就业" :value="1" />
            <el-option label="升学" :value="2" />
            <el-option label="考公" :value="3" />
            <el-option label="创业" :value="4" />
            <el-option label="待就业" :value="5" />
            <el-option label="其他" :value="6" />
          </el-select>
        </el-form-item>
        <el-form-item label="单位名称">
          <el-input v-model="fillForm.companyName" />
        </el-form-item>
        <el-form-item label="职位">
          <el-input v-model="fillForm.position" />
        </el-form-item>
        <el-form-item label="录取院校">
          <el-input v-model="fillForm.schoolName" />
        </el-form-item>
        <el-form-item label="录取专业">
          <el-input v-model="fillForm.major" />
        </el-form-item>
        <el-form-item label="薪资(元/月)">
          <el-input-number v-model="fillForm.salary" :min="0" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="fillForm.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="fillVisible = false">取消</el-button>
        <el-button type="primary" @click="submitFill">确定</el-button>
      </template>
    </el-dialog>

    <!-- 驳回弹窗 -->
    <el-dialog v-model="rejectVisible" title="驳回填报" width="450px">
      <el-form label-width="90px">
        <el-form-item label="驳回原因">
          <el-input v-model="rejectForm.rejectReason" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="primary" @click="submitReject">确定</el-button>
      </template>
    </el-dialog>

    <!-- 统计弹窗 -->
    <el-dialog v-model="statsVisible" title="就业去向统计" width="500px">
      <el-table :data="statsData" border>
        <el-table-column prop="destinationTypeText" label="去向类型" />
        <el-table-column prop="count" label="人数" width="100" />
        <el-table-column label="占比" width="120">
          <template #default="{ row }">{{ (row.ratio * 100).toFixed(1) }}%</template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fillEmployment, myEmploymentPage, employmentPage, confirmEmployment, employmentStats } from '../api/employment'
import { useRoute } from 'vue-router'
import { useUserStore } from '../stores/user'

const store = useUserStore()
const route = useRoute()
// 第 41 课：按路由判视角（学生视图 '/employment'，管理视图带 -admin 后缀），角色判断会误伤双重身份
const isStudent = computed(() => route.path === '/employment')

const list = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ graduateYear: '', destinationType: null, status: null, pageNum: 1, pageSize: 10 })

async function loadList() {
  loading.value = true
  try {
    const res = isStudent.value ? await myEmploymentPage(query) : await employmentPage(query)
    list.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  query.graduateYear = ''
  query.destinationType = null
  query.status = null
  query.pageNum = 1
  loadList()
}

// 填报
const fillVisible = ref(false)
const fillForm = reactive({})

function openFill() {
  Object.assign(fillForm, { graduateYear: String(new Date().getFullYear()), destinationType: 1, companyName: '', position: '', schoolName: '', major: '', salary: null, remark: '' })
  fillVisible.value = true
}

async function submitFill() {
  await fillEmployment(fillForm)
  ElMessage.success('填报成功')
  fillVisible.value = false
  loadList()
}

// 确认/驳回
async function handleConfirm(row, approved) {
  await ElMessageBox.confirm('确认通过该填报？', '提示')
  await confirmEmployment(row.id, { approved })   // 第 41 课：原来忽略入参硬编码 true
  ElMessage.success('已确认')
  loadList()
}

const rejectVisible = ref(false)
const rejectForm = reactive({ id: null, rejectReason: '' })

function openReject(row) {
  rejectForm.id = row.id
  rejectForm.rejectReason = ''
  rejectVisible.value = true
}

async function submitReject() {
  await confirmEmployment(rejectForm.id, { approved: false, rejectReason: rejectForm.rejectReason })
  ElMessage.success('已驳回')
  rejectVisible.value = false
  loadList()
}

// 统计
const statsVisible = ref(false)
const statsData = ref([])

async function loadStats() {
  statsData.value = await employmentStats({ graduateYear: query.graduateYear || null })
  statsVisible.value = true
}

onMounted(loadList)
</script>

<style scoped>
.toolbar { margin-bottom: 16px; }
.pager { margin-top: 16px; justify-content: flex-end; }
</style>