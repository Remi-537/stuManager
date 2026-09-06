<template>
  <el-card shadow="never">
    <!-- 我的消息：GET /system/message/my/page?read=&pageNum=&pageSize=（数据恒为本人） -->
    <div class="toolbar">
      <el-radio-group v-model="query.read" @change="search">
        <el-radio-button :value="null">全部</el-radio-button>
        <el-radio-button :value="0">未读</el-radio-button>
        <el-radio-button :value="1">已读</el-radio-button>
      </el-radio-group>
      <el-button class="read-all" type="primary" plain @click="handleReadAll">全部标为已读</el-button>
    </div>

    <el-table :data="rows" border stripe v-loading="loading">
      <el-table-column prop="title" label="标题" min-width="150">
        <template #default="{ row }">
          <span :class="{ unread: row.isRead === 0 }">{{ row.title }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="content" label="内容" min-width="300" show-overflow-tooltip />
      <el-table-column label="时间" width="155">
        <template #default="{ row }">{{ fmt(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="80">
        <template #default="{ row }">
          <el-tag size="small" :type="row.isRead === 0 ? 'danger' : 'info'">{{ row.isRead === 0 ? '未读' : '已读' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="100" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.isRead === 0" link type="primary" @click="handleMarkRead(row)">标为已读</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                   :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
                   :page-sizes="[10, 20, 50]" @current-change="loadRows" @size-change="loadRows" />
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { pageMyMessages, markMessageRead, markAllMessagesRead } from '../api/message'

const fmt = (s) => (s ? String(s).replace('T', ' ') : '-')

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ read: null, pageNum: 1, pageSize: 10 })

async function loadRows() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.read !== null && query.read !== undefined) params.read = query.read
    const page = await pageMyMessages(params)
    rows.value = page.records
    total.value = page.total
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  loadRows()
}

async function handleMarkRead(row) {
  await markMessageRead(row.id)
  ElMessage.success('已标为已读')
  loadRows()
}

async function handleReadAll() {
  await markAllMessagesRead()
  ElMessage.success('已全部标为已读')
  loadRows()
}

onMounted(loadRows)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 12px; }
.read-all { margin-left: auto; }
.unread { font-weight: 600; }
.pager { margin-top: 14px; justify-content: flex-end; }
</style>
