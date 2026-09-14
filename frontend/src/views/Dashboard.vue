<template>
  <div class="dash" v-loading="loading">
    <!-- 仪表盘（第 44 课⑦）：登录后首页。一次 summary 请求给齐所有数字（后端按登录人角色算口径）。 -->
    <h2 class="greet">{{ greeting }}，{{ store.userInfo?.realName || store.userInfo?.username }}！</h2>

    <el-row :gutter="16" class="cards">
      <el-col :span="6">
        <el-card shadow="hover" class="stat"><div class="num">👩‍🏫 {{ data.teacherCount ?? '—' }}</div><div class="lbl">在职教师</div></el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat"><div class="num">🎒 {{ data.studentCount ?? '—' }}</div><div class="lbl">在读学生</div></el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat"><div class="num">🎭 {{ data.clubCount ?? '—' }}</div><div class="lbl">社团</div></el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat"><div class="num">🏛️ {{ data.studentUnionCount ?? '—' }}</div><div class="lbl">学生会</div></el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="cards">
      <el-col :span="24">
        <el-card shadow="never">
          <template #header>📌 我的待办</template>
          <div class="todos">
            <div class="todo" @click="go(data.leaveTodo > 0, leavePath)">
              <span class="t-num">{{ data.leaveTodo ?? 0 }}</span><span>请假待办</span>
            </div>
            <div class="todo" @click="go(data.orgTodo > 0, '/org')">
              <span class="t-num">{{ data.orgTodo ?? 0 }}</span><span>组织申请待办</span>
            </div>
            <div class="todo" @click="router.push('/message')">
              <span class="t-num">{{ data.unreadMessages ?? 0 }}</span><span>未读消息</span>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="cards">
      <template #header>
        <div class="notice-head"><span>📢 公告通知</span>
          <el-link type="primary" :underline="false" @click="router.push('/notice')">全部 →</el-link>
        </div>
      </template>
      <el-empty v-if="!data.latestNotices?.length" description="暂无可见公告" :image-size="60" />
      <!-- 点公告行不再跳转公告页，直接弹窗看详情（列表接口本就带回 content，零额外请求） -->
      <div v-for="n in data.latestNotices" :key="n.id" class="notice-row" @click="openView(n)">
        <el-tag size="small" :type="n.noticeType === 3 ? 'danger' : (n.noticeType === 2 ? 'warning' : 'info')">{{ n.noticeTypeText }}</el-tag>
        <span class="n-title">{{ n.title }}</span>
        <span class="n-meta">{{ n.collegeName }} · {{ fmt(n.publishTime) }}</span>
      </div>
    </el-card>

    <!-- 公告详情弹窗 -->
    <el-dialog v-model="viewVisible" title="公告详情" width="620px">
      <h3 class="view-title">{{ view.noticeType === 3 ? '🔴' : '📢' }} {{ view.title }}</h3>
      <p class="view-meta">{{ view.collegeName }} · {{ view.publisherName }} · {{ fmt(view.publishTime || view.createTime) }}</p>
      <el-divider />
      <div class="view-content">{{ view.content }}</div>
      <template #footer>
        <el-button @click="viewVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '../stores/user'
import { dashboardSummary } from '../api/dashboard'

const router = useRouter()
const store = useUserStore()
const loading = ref(false)
const data = ref({})

const greeting = computed(() => {
  const h = new Date().getHours()
  return h < 6 ? '夜深了' : h < 12 ? '早上好' : h < 18 ? '下午好' : '晚上好'
})
// 学生点"请假待办"去"我的请假"，教师去"请假审批"
const leavePath = computed(() =>
  store.hasPerm('leave:approve') && !store.roles.includes('student') && !store.roles.includes('student_admin')
    ? '/approve' : '/leave')

const fmt = (t) => (t ? String(t).replace('T', ' ').slice(0, 16) : '')

// 公告详情弹窗（数据就在 latestNotices 行里，直接展示）
const viewVisible = ref(false)
const view = ref({})
function openView(n) {
  view.value = n
  viewVisible.value = true
}
function go(has, path) {
  router.push(path)
  void has
}

onMounted(async () => {
  loading.value = true
  try {
    data.value = await dashboardSummary()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.dash { padding: 4px; }
.greet { margin: 6px 2px 18px; }
.cards { margin-bottom: 16px; width: 100%; }
.stat { text-align: center; }
.num { font-size: 26px; font-weight: 700; }
.lbl { color: #909399; margin-top: 4px; }
.todos { display: flex; gap: 40px; }
.todo { cursor: pointer; display: flex; align-items: center; gap: 8px; color: #606266; }
.t-num { font-size: 22px; font-weight: 700; color: #409eff; }
.notice-head { display: flex; justify-content: space-between; align-items: center; }
.notice-row { display: flex; align-items: center; gap: 10px; padding: 8px 4px; cursor: pointer; border-bottom: 1px dashed #f0f0f0; }
.n-title { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.n-meta { color: #909399; font-size: 12px; }
.view-title { margin: 0 0 6px; }
.view-meta { color: #909399; font-size: 13px; margin: 0; }
.view-content { white-space: pre-wrap; line-height: 1.7; }
</style>
