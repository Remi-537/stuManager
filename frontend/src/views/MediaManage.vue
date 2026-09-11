<template>
  <el-card shadow="never">
    <!-- 学生视图：我的媒体信息 -->
    <template v-if="isStudent">
      <el-table :data="list" border stripe v-loading="loading">
        <el-table-column prop="platformText" label="平台" width="110" />
        <el-table-column prop="accountName" label="账号名称" min-width="150" />
        <el-table-column prop="accountUrl" label="链接" min-width="200" show-overflow-tooltip />
        <el-table-column prop="followerCount" label="粉丝数" width="100" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 0 ? 'success' : 'info'">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="150" show-overflow-tooltip />
      </el-table>
    </template>

    <!-- 教师视图：媒体信息管理 -->
    <template v-else>
      <el-form inline class="toolbar">
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" placeholder="姓名/学号" clearable style="width: 160px" @keyup.enter="loadList" />
        </el-form-item>
        <el-form-item label="平台">
          <el-select v-model="query.platform" placeholder="全部" clearable style="width: 120px">
            <el-option label="微信公众号" :value="1" />
            <el-option label="抖音" :value="2" />
            <el-option label="B站" :value="3" />
            <el-option label="微博" :value="4" />
            <el-option label="小红书" :value="5" />
            <el-option label="其他" :value="6" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadList">查询</el-button>
          <el-button @click="resetQuery">重置</el-button>
          <el-button v-if="store.hasPerm('media:info:add')" type="primary" plain @click="openCreate">登记</el-button>
        </el-form-item>
      </el-form>
      <el-table :data="list" border stripe v-loading="loading">
        <el-table-column prop="studentName" label="学生" width="100" />
        <el-table-column prop="studentNo" label="学号" width="130" />
        <el-table-column prop="platformText" label="平台" width="110" />
        <el-table-column prop="accountName" label="账号名称" min-width="150" />
        <el-table-column prop="followerCount" label="粉丝数" width="100" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 0 ? 'success' : 'info'">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="creatorName" label="登记人" width="100" />
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button v-if="store.hasPerm('media:info:edit')" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="store.hasPerm('media:info:delete')" link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </template>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                   :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   @current-change="loadList" @size-change="loadList" />

    <!-- 登记/编辑弹窗 -->
    <el-dialog v-model="formVisible" :title="formTitle" width="520px">
      <el-form :model="form" label-width="90px">
        <el-form-item v-if="!form.id" label="学生">
          <el-select v-model="form.studentId" filterable placeholder="搜索学生" style="width: 100%"
                     :remote-method="searchStudents" remote>
            <el-option v-for="s in students" :key="s.id" :label="`${s.name}(${s.studentNo})`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="平台">
          <el-select v-model="form.platform" style="width: 100%">
            <el-option label="微信公众号" :value="1" />
            <el-option label="抖音" :value="2" />
            <el-option label="B站" :value="3" />
            <el-option label="微博" :value="4" />
            <el-option label="小红书" :value="5" />
            <el-option label="其他" :value="6" />
          </el-select>
        </el-form-item>
        <el-form-item label="账号名称">
          <el-input v-model="form.accountName" />
        </el-form-item>
        <el-form-item label="账号链接">
          <el-input v-model="form.accountUrl" />
        </el-form-item>
        <el-form-item label="粉丝数">
          <el-input-number v-model="form.followerCount" :min="0" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="在运营" :value="0" />
            <el-option label="已停更" :value="1" />
            <el-option label="已注销" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" @click="submitForm">确定</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { pageMedia, myMediaPage, createMedia, updateMedia, deleteMedia, pageStudents } from '../api/media'
import { useRoute } from 'vue-router'
import { useUserStore } from '../stores/user'

const store = useUserStore()
const route = useRoute()
// 第 41 课：按路由判视角（学生视图 '/media'，管理视图带 -admin 后缀），角色判断会误伤双重身份
const isStudent = computed(() => route.path === '/media')

const list = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ keyword: '', platform: null, pageNum: 1, pageSize: 10 })

async function loadList() {
  loading.value = true
  try {
    const res = isStudent.value ? await myMediaPage(query) : await pageMedia(query)
    list.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  query.keyword = ''
  query.platform = null
  query.pageNum = 1
  loadList()
}

// 登记/编辑
const formVisible = ref(false)
const formTitle = ref('')
const form = reactive({})
const students = ref([])

async function searchStudents(keyword) {
  const res = await pageStudents({ keyword, pageNum: 1, pageSize: 20 })
  students.value = res.records
}

function openCreate() {
  Object.assign(form, { id: null, studentId: null, platform: 2, accountName: '', accountUrl: '', followerCount: 0, status: 0, remark: '' })
  formTitle.value = '登记媒体信息'
  formVisible.value = true
}

function openEdit(row) {
  Object.assign(form, { id: row.id, studentId: row.studentId, platform: row.platform, accountName: row.accountName, accountUrl: row.accountUrl, followerCount: row.followerCount, status: row.status, remark: row.remark })
  formTitle.value = '编辑媒体信息'
  formVisible.value = true
}

async function submitForm() {
  if (form.id) {
    await updateMedia(form.id, form)
    ElMessage.success('编辑成功')
  } else {
    await createMedia(form)
    ElMessage.success('登记成功')
  }
  formVisible.value = false
  loadList()
}

async function handleDelete(row) {
  await ElMessageBox.confirm('确认删除该媒体信息？', '提示', { type: 'warning' })
  await deleteMedia(row.id)
  ElMessage.success('已删除')
  loadList()
}

onMounted(loadList)
</script>

<style scoped>
.toolbar { margin-bottom: 16px; }
.pager { margin-top: 16px; justify-content: flex-end; }
</style>