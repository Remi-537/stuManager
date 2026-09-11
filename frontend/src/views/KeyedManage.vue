<template>
  <el-card shadow="never">
    <el-form inline class="toolbar">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="姓名/学号" clearable style="width: 160px" @keyup.enter="loadList" />
      </el-form-item>
      <el-form-item label="类别">
        <el-select v-model="query.category" placeholder="全部" clearable style="width: 120px">
          <el-option label="心理关注" :value="1" />
          <el-option label="学业困难" :value="2" />
          <el-option label="经济困难" :value="3" />
          <el-option label="行为异常" :value="4" />
          <el-option label="家庭变故" :value="5" />
          <el-option label="其他" :value="6" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 100px">
          <el-option label="在档" :value="0" />
          <el-option label="已解除" :value="1" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="loadList">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
        <el-button v-if="store.hasPerm('keyed:case:add')" type="primary" plain @click="openCreate">建档</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="list" border stripe v-loading="loading">
      <el-table-column prop="studentName" label="学生" width="100" />
      <el-table-column prop="studentNo" label="学号" width="130" />
      <el-table-column prop="categoryText" label="类别" width="100" />
      <el-table-column prop="levelText" label="级别" width="80" />
      <el-table-column prop="reason" label="原因" min-width="200" show-overflow-tooltip />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 0 ? 'warning' : 'success'">{{ row.statusText }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="creatorName" label="建档人" width="100" />
      <el-table-column prop="createTime" label="建档时间" width="170" />
      <el-table-column label="操作" width="240" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          <el-button v-if="row.status === 0 && store.hasPerm('keyed:case:update')" link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button v-if="row.status === 0 && store.hasPerm('keyed:case:resolve')" link type="success" @click="openResolve(row)">解除</el-button>
          <el-button v-if="store.hasPerm('keyed:case:delete')" link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                   :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   @current-change="loadList" @size-change="loadList" />

    <!-- 建档/编辑弹窗 -->
    <el-dialog v-model="formVisible" :title="formTitle" width="500px">
      <el-form :model="form" label-width="80px">
        <el-form-item v-if="!form.id" label="学生">
          <el-select v-model="form.studentId" filterable placeholder="搜索学生" style="width: 100%"
                     :remote-method="searchStudents" remote>
            <el-option v-for="s in students" :key="s.id" :label="`${s.name}(${s.studentNo})`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="类别">
          <el-select v-model="form.category" style="width: 100%">
            <el-option label="心理关注" :value="1" />
            <el-option label="学业困难" :value="2" />
            <el-option label="经济困难" :value="3" />
            <el-option label="行为异常" :value="4" />
            <el-option label="家庭变故" :value="5" />
            <el-option label="其他" :value="6" />
          </el-select>
        </el-form-item>
        <el-form-item label="级别">
          <el-select v-model="form.level" style="width: 100%">
            <el-option label="一般" :value="1" />
            <el-option label="重点" :value="2" />
            <el-option label="紧急" :value="3" />   <!-- 与 KeyedLevel.URGENT 文案一致 -->
          </el-select>
        </el-form-item>
        <el-form-item label="原因">
          <el-input v-model="form.reason" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" @click="submitForm">确定</el-button>
      </template>
    </el-dialog>

    <!-- 解除弹窗 -->
    <el-dialog v-model="resolveVisible" title="解除建档" width="450px">
      <el-form label-width="80px">
        <el-form-item label="解除原因">
          <el-input v-model="resolveForm.resolveReason" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resolveVisible = false">取消</el-button>
        <el-button type="primary" @click="submitResolve">确定</el-button>
      </template>
    </el-dialog>

    <!-- 详情弹窗 -->
    <el-dialog v-model="detailVisible" title="建档详情" width="600px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="学生">{{ detail.studentName }}({{ detail.studentNo }})</el-descriptions-item>
        <el-descriptions-item label="类别">{{ detail.categoryText }}</el-descriptions-item>
        <el-descriptions-item label="级别">{{ detail.levelText }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ detail.statusText }}</el-descriptions-item>
        <el-descriptions-item label="原因" :span="2">{{ detail.reason }}</el-descriptions-item>
      </el-descriptions>
      <el-divider content-position="left">跟踪记录</el-divider>
      <el-timeline>
        <el-timeline-item v-for="r in detail.records" :key="r.id" :timestamp="r.recordTime">
          <p>{{ r.helperName }}：{{ r.content }}</p>
          <p v-if="r.effect" style="color: #999">效果：{{ r.effect }}</p>
        </el-timeline-item>
      </el-timeline>
      <!-- 第 41 课：详情里补"添加跟踪记录"入口——菜单 97 keyed:record:add 与 POST /keyed/record 此前在前端空转 -->
      <el-form v-if="store.hasPerm('keyed:record:add') && detail.status === 0" :inline="true" class="record-form" @submit.prevent>
        <el-form-item>
          <el-date-picker v-model="recordForm.recordTime" type="datetime" placeholder="帮扶时间" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 190px" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="recordForm.content" placeholder="帮扶内容（必填）" maxlength="1000" style="width: 220px" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="recordForm.effect" placeholder="效果（可空）" maxlength="500" style="width: 160px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" plain @click="submitRecord">添加记录</el-button>
        </el-form-item>
      </el-form>
    </el-dialog>

  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { pageKeyed, keyedDetail, createKeyed, updateKeyed, resolveKeyed, deleteKeyed, pageStudents, addRecord } from '../api/keyed'
import { useUserStore } from '../stores/user'

const store = useUserStore()
const list = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ keyword: '', category: null, status: null, pageNum: 1, pageSize: 10 })

async function loadList() {
  loading.value = true
  try {
    const res = await pageKeyed(query)
    list.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  query.keyword = ''
  query.category = null
  query.status = null
  query.pageNum = 1
  loadList()
}

// 建档/编辑
const formVisible = ref(false)
const formTitle = ref('')
const form = reactive({})
const students = ref([])

async function searchStudents(keyword) {
  const res = await pageStudents({ keyword, pageNum: 1, pageSize: 20 })
  students.value = res.records
}

function openCreate() {
  Object.assign(form, { id: null, studentId: null, category: 1, level: 2, reason: '' })
  formTitle.value = '重点建档'
  formVisible.value = true
}

function openEdit(row) {
  Object.assign(form, { id: row.id, studentId: row.studentId, category: row.category, level: row.level, reason: row.reason })
  formTitle.value = '编辑建档'
  formVisible.value = true
}

async function submitForm() {
  if (form.id) {
    await updateKeyed(form.id, form)
    ElMessage.success('编辑成功')
  } else {
    await createKeyed(form)
    ElMessage.success('建档成功')
  }
  formVisible.value = false
  loadList()
}

// 解除
const resolveVisible = ref(false)
const resolveForm = reactive({ id: null, resolveReason: '' })

function openResolve(row) {
  resolveForm.id = row.id
  resolveForm.resolveReason = ''
  resolveVisible.value = true
}

async function submitResolve() {
  await resolveKeyed(resolveForm.id, resolveForm)
  ElMessage.success('已解除')
  resolveVisible.value = false
  loadList()
}

// 详情
const detailVisible = ref(false)
const detail = ref({})

const detailId = ref(null)
const recordForm = reactive({ recordTime: '', content: '', effect: '' })

/** 本地时间→后端 LocalDateTime 惯用 ISO 串（不带 Z，避免时区歧义） */
function nowLocalIso() {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}

async function openDetail(row) {
  detailId.value = row.id
  detail.value = await keyedDetail(row.id)
  recordForm.recordTime = nowLocalIso()
  recordForm.content = ''
  recordForm.effect = ''
  detailVisible.value = true
}

/** 第 41 课：跟踪记录录入（此前后端接口与权限点齐备、前端空转，时间线只能看不能写） */
async function submitRecord() {
  if (!recordForm.recordTime || !recordForm.content) {
    ElMessage.warning('帮扶时间与帮扶内容必填')
    return
  }
  await addRecord({ keyedId: detailId.value, recordTime: recordForm.recordTime, content: recordForm.content, effect: recordForm.effect })
  ElMessage.success('跟踪记录已添加')
  detail.value = await keyedDetail(detailId.value)
  recordForm.content = ''
  recordForm.effect = ''
}

// 删除
async function handleDelete(row) {
  await ElMessageBox.confirm('确认删除该建档记录？', '提示', { type: 'warning' })
  await deleteKeyed(row.id)
  ElMessage.success('已删除')
  loadList()
}

onMounted(loadList)
</script>

<style scoped>
.toolbar { margin-bottom: 16px; }
.pager { margin-top: 16px; justify-content: flex-end; }
.record-form { margin-top: 8px; }
</style>