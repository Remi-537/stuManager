<template>
  <el-card shadow="never">
    <!-- 公告通知（第 44 课⑥）：一页两用——
         有 notice:manage 的（院长/书记/admin）看到"新建/编辑/发布/撤回/删除"管理按钮；
         学生/辅导员只有列表和"查看"。可见范围由后端算（本院+全校已发布），前端不拼权限条件。 -->
    <el-form inline class="toolbar">
      <el-form-item label="标题">
        <el-input v-model="query.keyword" placeholder="标题模糊" clearable style="width: 160px" @keyup.enter="loadList" />
      </el-form-item>
      <el-form-item label="类型">
        <el-select v-model="query.noticeType" placeholder="全部" clearable style="width: 110px">
          <el-option label="公告" :value="1" />
          <el-option label="通知" :value="2" />
          <el-option label="紧急" :value="3" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="canManage" label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 110px">
          <el-option label="草稿" :value="0" />
          <el-option label="已发布" :value="1" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="loadList">查询</el-button>
        <el-button v-if="canManage" type="success" plain @click="openCreate">新建公告</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="list" border stripe v-loading="loading">
      <el-table-column prop="title" label="标题" min-width="220" show-overflow-tooltip />
      <el-table-column prop="noticeTypeText" label="类型" width="80" />
      <el-table-column prop="collegeName" label="范围" width="120" />
      <el-table-column prop="publisherName" label="发布人" width="100" />
      <el-table-column prop="publishTime" label="发布时间" width="170">
        <template #default="{ row }">{{ fmt(row.publishTime) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.statusText }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openView(row)">查看</el-button>
          <template v-if="canManage && row.status === 0">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="success" @click="doPublish(row)">发布</el-button>
            <el-button link type="danger" @click="doDelete(row)">删除</el-button>
          </template>
          <el-button v-if="canManage && row.status === 1" link type="warning" @click="doRevoke(row)">撤回</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" background layout="total, prev, pager, next"
                   :total="total" v-model:current-page="query.pageNum" :page-size="query.pageSize"
                   @current-change="loadList" />

    <!-- 新建/编辑 -->
    <el-dialog v-model="editVisible" :title="form.id ? '编辑公告' : '新建公告'" width="620px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="标题" required>
          <el-input v-model="form.title" maxlength="100" show-word-limit />
        </el-form-item>
        <el-form-item label="类型">
          <el-radio-group v-model="form.noticeType">
            <el-radio :value="1">公告</el-radio>
            <el-radio :value="2">通知</el-radio>
            <el-radio :value="3">紧急</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="正文" required>
          <el-input v-model="form.content" type="textarea" :rows="8" maxlength="5000" show-word-limit
                    placeholder="支持换行，将按段落展示" />
        </el-form-item>
        <el-form-item v-if="!form.id" label="立即发布">
          <el-switch v-model="form.publishNow" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 查看 -->
    <el-dialog v-model="viewVisible" title="公告详情" width="620px">
      <h3 class="view-title">{{ view.noticeType === 3 ? '🔴' : '📢' }} {{ view.title }}</h3>
      <p class="view-meta">{{ view.collegeName }} · {{ view.publisherName }} · {{ fmt(view.publishTime || view.createTime) }}</p>
      <el-divider />
      <div class="view-content">{{ view.content }}</div>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '../stores/user'
import {
  pageNotices, createNotice, updateNotice, publishNotice, revokeNotice, deleteNotice, noticeDetail,
} from '../api/notice'

const store = useUserStore()
const canManage = computed(() => store.hasPerm('notice:manage'))
const fmt = (t) => (t ? String(t).replace('T', ' ').slice(0, 16) : '—')

const list = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ keyword: '', noticeType: null, status: null, pageNum: 1, pageSize: 10 })

async function loadList() {
  loading.value = true
  try {
    const data = await pageNotices(query)
    list.value = data.records
    total.value = data.total
  } finally {
    loading.value = false
  }
}

const editVisible = ref(false)
const form = reactive({ id: null, title: '', content: '', noticeType: 1, publishNow: false })

function openCreate() {
  Object.assign(form, { id: null, title: '', content: '', noticeType: 1, publishNow: false })
  editVisible.value = true
}
async function openEdit(row) {
  const d = await noticeDetail(row.id)
  Object.assign(form, { id: d.id, title: d.title, content: d.content, noticeType: d.noticeType, publishNow: false })
  editVisible.value = true
}
async function submitForm() {
  if (!form.title.trim() || !form.content.trim()) {
    ElMessage.warning('标题与正文必填')
    return
  }
  if (form.id) {
    await updateNotice(form.id, { title: form.title, content: form.content, noticeType: form.noticeType })
    ElMessage.success('已保存')
  } else {
    await createNotice({ title: form.title, content: form.content, noticeType: form.noticeType, publishNow: form.publishNow })
    ElMessage.success(form.publishNow ? '已发布' : '已存草稿')
  }
  editVisible.value = false
  loadList()
}

async function doPublish(row) {
  await publishNotice(row.id)
  ElMessage.success('已发布')
  loadList()
}
async function doRevoke(row) {
  await ElMessageBox.confirm('撤回后公告对学生不可见（可再编辑重发）', '确认撤回', { type: 'warning' })
  await revokeNotice(row.id)
  ElMessage.success('已撤回')
  loadList()
}
async function doDelete(row) {
  await ElMessageBox.confirm('删除该草稿公告？', '确认', { type: 'warning' })
  await deleteNotice(row.id)
  ElMessage.success('已删除')
  loadList()
}

const viewVisible = ref(false)
const view = ref({})
async function openView(row) {
  view.value = await noticeDetail(row.id)
  viewVisible.value = true
}

onMounted(loadList)
</script>

<style scoped>
.toolbar { margin-bottom: 4px; }
.pager { margin-top: 16px; justify-content: flex-end; }
.view-title { margin: 0 0 6px; }
.view-meta { color: #909399; font-size: 13px; margin: 0; }
.view-content { white-space: pre-wrap; line-height: 1.7; }
</style>
