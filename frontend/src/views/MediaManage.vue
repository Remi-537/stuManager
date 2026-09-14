<template>
  <div class="page">
    <!-- 媒体宣传（第 48 课重构）：学院对外发布的文章/视频登记与统计。
         作品台账：查询+登记+编辑+删除；平台字典：渠道随时增减（后端字典表，前端动态下拉/标签）；
         统计分析：按平台、级别两表聚合。数据范围后端按登录人收敛（admin 全量、教师本院）。 -->
    <el-tabs v-model="tab">
      <!-- ① 作品台账 -->
      <el-tab-pane label="作品台账" name="article">
        <el-form inline class="toolbar">
          <el-form-item label="平台">
            <el-select v-model="query.platformId" placeholder="全部" clearable style="width: 170px" @change="loadArticles">
              <el-option v-for="p in platforms" :key="p.id" :label="p.name" :value="p.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="级别">
            <el-select v-model="query.level" placeholder="全部" clearable filterable allow-create style="width: 120px" @change="loadArticles">
              <el-option v-for="l in LEVELS" :key="l" :label="l" :value="l" />
            </el-select>
          </el-form-item>
          <el-form-item label="发布日">
            <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
                            start-placeholder="起" end-placeholder="止" style="width: 230px" @change="loadArticles" />
          </el-form-item>
          <el-form-item label="关键字">
            <el-input v-model="query.keyword" placeholder="标题/作者" clearable style="width: 150px" @keyup.enter="loadArticles" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="loadArticles">查询</el-button>
            <el-button v-if="canAdd" type="success" @click="openArticleDialog()">登记作品</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="articles" border stripe v-loading="articleLoading">
          <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
          <el-table-column prop="platformName" label="平台" width="150">
            <template #default="{ row }"><el-tag size="small" type="info">{{ row.platformName }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="level" label="级别" width="80">
            <template #default="{ row }">{{ row.level || '未标注' }}</template>
          </el-table-column>
          <el-table-column prop="publishTime" label="发布日期" width="110" />
          <el-table-column prop="author" label="作者" width="110" show-overflow-tooltip />
          <el-table-column label="阅读/点赞/在看/评论" width="170">
            <template #default="{ row }">{{ row.readCount }} / {{ row.likeCount }} / {{ row.watchCount }} / {{ row.commentCount }}</template>
          </el-table-column>
          <el-table-column prop="score" label="考核分" width="80" />
          <el-table-column prop="collegeName" label="学院" width="120" show-overflow-tooltip />
          <el-table-column prop="creatorName" label="登记人" width="90" />
          <el-table-column label="操作" width="140" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openArticleDialog(row)">编辑</el-button>
              <el-button v-if="canDelete" link type="danger" @click="doDeleteArticle(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination class="pager" background layout="total, prev, pager, next" :total="articleTotal"
                       v-model:current-page="query.pageNum" :page-size="query.pageSize" @current-change="loadArticles" />
      </el-tab-pane>

      <!-- ② 平台字典 -->
      <el-tab-pane v-if="canPlatform" label="平台字典" name="platform">
        <div class="tip">平台决定登记下拉与统计分组；被作品引用的平台不能删除（可停用）。停用即从下拉消失，历史作品保留当时平台名（快照）。</div>
        <div class="toolbar">
          <el-input v-model="pfQuery.name" placeholder="名称模糊" clearable style="width: 160px" @keyup.enter="loadPlatforms" />
          <el-select v-model="pfQuery.status" placeholder="全部状态" clearable style="width: 110px">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
          <el-button type="primary" @click="loadPlatforms">查询</el-button>
          <el-button v-if="canPlatformManage" type="success" @click="openPfDialog()">新增平台</el-button>
        </div>
        <el-table :data="platformsAll" border stripe v-loading="pfLoading">
          <el-table-column prop="name" label="平台名称" min-width="200" />
          <el-table-column prop="sortOrder" label="排序" width="80" />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="创建时间" width="170">
            <template #default="{ row }">{{ fmt(row.createTime) }}</template>
          </el-table-column>
          <el-table-column v-if="canPlatformManage" label="操作" width="200" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openPfDialog(row)">编辑</el-button>
              <el-button link :type="row.status === 1 ? 'warning' : 'success'" @click="togglePlatform(row)">
                {{ row.status === 1 ? '停用' : '启用' }}
              </el-button>
              <el-button link type="danger" @click="doDeletePlatform(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination class="pager" background layout="total, prev, pager, next" :total="pfTotal"
                       v-model:current-page="pfQuery.pageNum" :page-size="pfQuery.pageSize" @current-change="loadPlatforms" />
      </el-tab-pane>

      <!-- ③ 统计分析 -->
      <el-tab-pane label="统计分析" name="stat">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-card shadow="never">
              <template #header>按平台统计</template>
              <el-table :data="stat.byPlatform || []" border stripe size="small">
                <el-table-column prop="platformName" label="平台" min-width="140" />
                <el-table-column prop="articleCount" label="作品数" width="80" />
                <el-table-column prop="readTotal" label="阅读合计" width="100" />
                <el-table-column prop="likeTotal" label="点赞合计" width="100" />
                <el-table-column prop="scoreTotal" label="分值合计" width="100" />
              </el-table>
            </el-card>
          </el-col>
          <el-col :span="12">
            <el-card shadow="never">
              <template #header>按级别统计</template>
              <el-table :data="stat.byLevel || []" border stripe size="small">
                <el-table-column prop="level" label="级别" min-width="120" />
                <el-table-column prop="articleCount" label="作品数" width="90" />
                <el-table-column prop="readTotal" label="阅读合计" width="110" />
                <el-table-column prop="scoreTotal" label="分值合计" width="110" />
              </el-table>
            </el-card>
          </el-col>
        </el-row>
      </el-tab-pane>
    </el-tabs>

    <!-- 登记/编辑作品 -->
    <el-dialog v-model="articleDialog" :title="articleForm.id ? '编辑作品' : '登记作品'" width="640px">
      <el-form :model="articleForm" label-width="90px">
        <el-form-item label="平台" required>
          <el-select v-model="articleForm.platformId" placeholder="选择发布平台（平台字典维护）" style="width: 100%">
            <el-option v-for="p in platforms" :key="p.id" :label="p.name" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="标题" required>
          <el-input v-model="articleForm.title" maxlength="200" show-word-limit />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="级别">
              <el-select v-model="articleForm.level" placeholder="国家级/省级…" clearable filterable allow-create style="width: 100%">
                <el-option v-for="l in LEVELS" :key="l" :label="l" :value="l" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="发布日期" required>
              <el-date-picker v-model="articleForm.publishTime" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="作者">
          <el-input v-model="articleForm.author" maxlength="200" placeholder="多人用逗号分隔" />
        </el-form-item>
        <el-form-item label="链接">
          <el-input v-model="articleForm.url" maxlength="500" placeholder="https://…" />
        </el-form-item>
        <el-form-item label="内容简介">
          <el-input v-model="articleForm.content" type="textarea" :rows="2" maxlength="500" show-word-limit />
        </el-form-item>
        <el-form-item label="数据">
          <el-space wrap :size="8">
            <el-input-number v-model="articleForm.readCount" :min="0" controls-position="right" style="width: 128px" />
            <span class="unit">阅读</span>
            <el-input-number v-model="articleForm.likeCount" :min="0" controls-position="right" style="width: 118px" />
            <span class="unit">点赞</span>
            <el-input-number v-model="articleForm.watchCount" :min="0" controls-position="right" style="width: 118px" />
            <span class="unit">在看</span>
            <el-input-number v-model="articleForm.commentCount" :min="0" controls-position="right" style="width: 118px" />
            <span class="unit">评论</span>
            <el-input-number v-model="articleForm.score" :min="0" :max="999.99" :precision="2" controls-position="right" style="width: 128px" />
            <span class="unit">考核分</span>
          </el-space>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="articleForm.remark" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="articleDialog = false">取消</el-button>
        <el-button type="primary" @click="submitArticle">保存</el-button>
      </template>
    </el-dialog>

    <!-- 新增/编辑平台 -->
    <el-dialog v-model="pfDialog" :title="pfForm.id ? '编辑平台' : '新增平台'" width="420px">
      <el-form :model="pfForm" label-width="80px">
        <el-form-item label="名称" required>
          <el-input v-model="pfForm.name" maxlength="50" placeholder="如：抖音、视频号" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="pfForm.sortOrder" :min="0" controls-position="right" />
        </el-form-item>
        <el-form-item v-if="pfForm.id" label="状态">
          <el-switch v-model="pfForm.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pfDialog = false">取消</el-button>
        <el-button type="primary" @click="submitPlatform">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '../stores/user'
import {
  listPlatforms, pagePlatforms, createPlatform, updatePlatform, deletePlatform,
  pageArticles, createArticle, updateArticle, deleteArticle, articleStatistics,
} from '../api/media'

const store = useUserStore()
const canAdd = computed(() => store.hasPerm('media:article:add'))
const canDelete = computed(() => store.hasPerm('media:article:delete'))
const canPlatform = computed(() => store.hasPerm('media:platform:list'))
const canPlatformManage = computed(() => store.hasPerm('media:platform:add'))

const LEVELS = ['国家级', '省级', '市级', '校级']
const tab = ref('article')
const fmt = (t) => (t ? String(t).replace('T', ' ').slice(0, 16) : '—')

// 启用平台（登记下拉/筛选共用）；字典变更后 refreshPlatforms 重取
const platforms = ref([])
async function refreshPlatforms() {
  platforms.value = await listPlatforms()
}

// ===== 作品台账 =====
const articles = ref([])
const articleTotal = ref(0)
const articleLoading = ref(false)
const dateRange = ref([])
const query = reactive({ platformId: null, level: null, keyword: '', startDate: null, endDate: null, pageNum: 1, pageSize: 10 })

async function loadArticles() {
  articleLoading.value = true
  try {
    Object.assign(query, { startDate: dateRange.value?.[0] || null, endDate: dateRange.value?.[1] || null })
    const data = await pageArticles(query)
    articles.value = data.records
    articleTotal.value = data.total
  } finally {
    articleLoading.value = false
  }
}

const articleDialog = ref(false)
const emptyArticle = { id: null, platformId: null, title: '', level: '', publishTime: null, url: '', author: '', content: '', coverImage: null, readCount: 0, likeCount: 0, watchCount: 0, commentCount: 0, score: 0, remark: '' }
const articleForm = reactive({ ...emptyArticle })
function openArticleDialog(row) {
  Object.assign(articleForm, row ? { ...emptyArticle, ...row } : { ...emptyArticle, publishTime: new Date().toISOString().slice(0, 10) })
  articleDialog.value = true
}
async function submitArticle() {
  if (!articleForm.platformId || !articleForm.title.trim() || !articleForm.publishTime) {
    ElMessage.warning('平台、标题、发布日期必填')
    return
  }
  const body = {
    platformId: articleForm.platformId, title: articleForm.title, level: articleForm.level || null,
    publishTime: articleForm.publishTime, url: articleForm.url || null, author: articleForm.author || null,
    content: articleForm.content || null, coverImage: articleForm.coverImage || null,
    readCount: articleForm.readCount ?? 0, likeCount: articleForm.likeCount ?? 0,
    watchCount: articleForm.watchCount ?? 0, commentCount: articleForm.commentCount ?? 0,
    score: articleForm.score ?? 0, remark: articleForm.remark || null,
  }
  if (articleForm.id) {
    await updateArticle(articleForm.id, body)
    ElMessage.success('已保存')
  } else {
    await createArticle(body)
    ElMessage.success('已登记')
  }
  articleDialog.value = false
  await Promise.all([loadArticles(), loadStat()])
}
async function doDeleteArticle(row) {
  await ElMessageBox.confirm(`删除作品「${row.title}」？`, '确认', { type: 'warning' })
  await deleteArticle(row.id)
  ElMessage.success('已删除')
  await Promise.all([loadArticles(), loadStat()])
}

// ===== 平台字典 =====
const platformsAll = ref([])
const pfTotal = ref(0)
const pfLoading = ref(false)
const pfQuery = reactive({ name: '', status: null, pageNum: 1, pageSize: 10 })

async function loadPlatforms() {
  pfLoading.value = true
  try {
    const data = await pagePlatforms(pfQuery)
    platformsAll.value = data.records
    pfTotal.value = data.total
  } finally {
    pfLoading.value = false
  }
}

const pfDialog = ref(false)
const pfForm = reactive({ id: null, name: '', sortOrder: 0, status: 1 })
function openPfDialog(row) {
  Object.assign(pfForm, row ? { id: row.id, name: row.name, sortOrder: row.sortOrder, status: row.status } : { id: null, name: '', sortOrder: 0, status: 1 })
  pfDialog.value = true
}
async function submitPlatform() {
  if (!pfForm.name.trim()) { ElMessage.warning('请填写平台名称'); return }
  if (pfForm.id) {
    await updatePlatform(pfForm.id, { name: pfForm.name, sortOrder: pfForm.sortOrder, status: pfForm.status })
    ElMessage.success('已保存')
  } else {
    await createPlatform({ name: pfForm.name, sortOrder: pfForm.sortOrder })
    ElMessage.success('已新增')
  }
  pfDialog.value = false
  await Promise.all([loadPlatforms(), refreshPlatforms()])
}
async function togglePlatform(row) {
  await updatePlatform(row.id, { name: row.name, sortOrder: row.sortOrder, status: row.status === 1 ? 0 : 1 })
  ElMessage.success(row.status === 1 ? '已停用' : '已启用')
  await Promise.all([loadPlatforms(), refreshPlatforms()])
}
async function doDeletePlatform(row) {
  await ElMessageBox.confirm(`删除平台「${row.name}」？有作品的平台会被拒绝，请改用停用。`, '确认', { type: 'warning' })
  await deletePlatform(row.id)
  ElMessage.success('已删除')
  await Promise.all([loadPlatforms(), refreshPlatforms()])
}

// ===== 统计 =====
const stat = ref({})
async function loadStat() {
  stat.value = await articleStatistics()
}
watch(tab, (t) => { if (t === 'stat') loadStat(); if (t === 'platform' && !platformsAll.value.length) loadPlatforms() })

onMounted(async () => {
  await refreshPlatforms()
  await loadArticles()
})
</script>

<style scoped>
.toolbar { margin-bottom: 4px; }
.pager { margin-top: 16px; justify-content: flex-end; }
.tip { color: #909399; font-size: 13px; margin-bottom: 10px; }
.unit { color: #909399; font-size: 12px; }
</style>
