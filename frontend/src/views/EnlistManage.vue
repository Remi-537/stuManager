<template>
  <el-card shadow="never">
    <!-- 学生视图：我的应征 -->
    <template v-if="isStudent">
      <div class="toolbar">
        <el-button type="primary" @click="openApply">登记应征</el-button>
      </div>
      <el-table :data="list" border stripe v-loading="loading">
        <el-table-column prop="applyYear" label="年份" width="80" />
        <el-table-column prop="branchText" label="军种" width="90" />
        <el-table-column prop="contactPhone" label="联系电话" width="130" />
        <el-table-column prop="remark" label="备注" min-width="200" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.status)">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="登记时间" width="170" />
      </el-table>
    </template>

    <!-- 教师视图：征兵管理 -->
    <template v-else>
      <el-form inline class="toolbar">
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" placeholder="姓名/学号" clearable style="width: 160px" @keyup.enter="loadList" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
            <el-option label="已登记" :value="0" />
            <el-option label="初审通过" :value="1" />
            <el-option label="终审通过" :value="2" />
            <el-option label="已入伍" :value="3" />
            <el-option label="已驳回" :value="9" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadList">查询</el-button>
          <el-button @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>
      <el-table :data="list" border stripe v-loading="loading">
        <el-table-column prop="studentName" label="学生" width="100" />
        <el-table-column prop="studentNo" label="学号" width="130" />
        <el-table-column prop="applyYear" label="年份" width="80" />
        <el-table-column prop="branchText" label="军种" width="90" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.status)">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="confirmByName" label="初审人" width="90" />
        <el-table-column prop="auditByName" label="终审人" width="90" />
        <el-table-column prop="createTime" label="登记时间" width="170" />
        <el-table-column label="操作" width="260" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 0 && store.hasPerm('enlist:record:confirm')" link type="primary" @click="handleConfirm(row)">初审</el-button>
            <el-button v-if="row.status === 1 && store.hasPerm('enlist:record:audit')" link type="success" @click="handleAudit(row)">终审</el-button>
            <el-button v-if="(row.status === 0 || row.status === 1) && store.hasPerm('enlist:record:audit')" link type="warning" @click="openReject(row)">驳回</el-button>
            <el-button v-if="row.status === 2 && store.hasPerm('enlist:record:complete')" link type="success" @click="handleComplete(row)">标记入伍</el-button>
          </template>
        </el-table-column>
      </el-table>
    </template>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                   :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   @current-change="loadList" @size-change="loadList" />

    <!-- 登记弹窗 -->
    <el-dialog v-model="applyVisible" title="登记应征" width="450px">
      <el-form :model="applyForm" label-width="90px">
        <el-form-item label="应征年份">
          <el-input v-model="applyForm.applyYear" placeholder="yyyy" />
        </el-form-item>
        <el-form-item label="军种意向">
          <el-select v-model="applyForm.branch" style="width: 100%">
            <el-option label="陆军" :value="1" />
            <el-option label="海军" :value="2" />
            <el-option label="空军" :value="3" />
            <el-option label="火箭军" :value="4" />
            <el-option label="武警" :value="5" />
            <el-option label="其他" :value="6" />
          </el-select>
        </el-form-item>
        <el-form-item label="联系电话">
          <el-input v-model="applyForm.contactPhone" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="applyForm.remark" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" @click="submitApply">确定</el-button>
      </template>
    </el-dialog>

    <!-- 驳回弹窗 -->
    <el-dialog v-model="rejectVisible" title="驳回应征" width="450px">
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
  </el-card>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { applyEnlist, myEnlistPage, enlistPage, confirmEnlist, auditEnlist, rejectEnlist, completeEnlist } from '../api/enlist'
import { useUserStore } from '../stores/user'

const store = useUserStore()
const route = useRoute()
// 第 41 课：按【路由】判视角而不是角色——兼有双重身份的人（学生+管理岗）走 -admin 路由就该看管理视图
const isStudent = computed(() => route.path === '/enlist')

const list = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ keyword: '', status: null, pageNum: 1, pageSize: 10 })

async function loadList() {
  loading.value = true
  try {
    const res = isStudent.value ? await myEnlistPage(query) : await enlistPage(query)
    list.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  query.keyword = ''
  query.status = null
  query.pageNum = 1
  loadList()
}

function statusType(s) {
  return { 0: 'info', 1: 'warning', 2: 'success', 3: 'success', 9: 'danger' }[s] || 'info'
}

// 登记
const applyVisible = ref(false)
const applyForm = reactive({ applyYear: '', branch: 1, contactPhone: '', remark: '' })

function openApply() {
  Object.assign(applyForm, { applyYear: String(new Date().getFullYear()), branch: 1, contactPhone: '', remark: '' })
  applyVisible.value = true
}

async function submitApply() {
  await applyEnlist(applyForm)
  ElMessage.success('登记成功')
  applyVisible.value = false
  loadList()
}

// 初审/终审/入伍
async function handleConfirm(row) {
  await ElMessageBox.confirm('确认初审通过？', '提示')
  await confirmEnlist(row.id, '')
  ElMessage.success('初审通过')
  loadList()
}

async function handleAudit(row) {
  await ElMessageBox.confirm('确认终审通过？', '提示')
  await auditEnlist(row.id, '')
  ElMessage.success('终审通过')
  loadList()
}

async function handleComplete(row) {
  await ElMessageBox.confirm('确认标记已入伍？', '提示')
  await completeEnlist(row.id)
  ElMessage.success('已标记入伍')
  loadList()
}

// 驳回
const rejectVisible = ref(false)
const rejectForm = reactive({ id: null, rejectReason: '' })

function openReject(row) {
  rejectForm.id = row.id
  rejectForm.rejectReason = ''
  rejectVisible.value = true
}

async function submitReject() {
  await rejectEnlist(rejectForm.id, rejectForm)
  ElMessage.success('已驳回')
  rejectVisible.value = false
  loadList()
}

onMounted(loadList)
</script>

<style scoped>
.toolbar { margin-bottom: 16px; }
.pager { margin-top: 16px; justify-content: flex-end; }
</style>