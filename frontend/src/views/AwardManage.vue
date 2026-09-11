<template>
  <el-card shadow="never">
    <el-tabs v-model="tab">
      <!-- Tab1：奖项管理（建/编辑/状态流转/定名单/公示/发文） -->
      <el-tab-pane label="奖项管理" name="item">
        <el-form inline class="toolbar">
          <el-form-item label="奖项名称">
            <el-input v-model="itemQuery.keyword" placeholder="名称模糊" clearable style="width: 160px" @keyup.enter="searchItems" />
          </el-form-item>
          <el-form-item label="类型">
            <el-select v-model="itemQuery.itemType" placeholder="全部" clearable style="width: 110px">
              <el-option label="奖学金" :value="1" />
              <el-option label="荣誉称号" :value="2" />
              <el-option label="单项奖" :value="3" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="itemQuery.status" placeholder="全部" clearable style="width: 120px">
              <el-option v-for="s in itemStatusOptions" :key="s.value" :label="s.label" :value="s.value" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="searchItems">查询</el-button>
            <el-button @click="resetItemQuery">重置</el-button>
          </el-form-item>
          <el-form-item class="add-btn">
            <el-button v-if="store.hasPerm('award:item:manage')" type="primary" plain @click="openItemCreate">新建奖项</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="items" border stripe v-loading="itemLoading">
          <el-table-column prop="collegeName" label="主办学院" width="120" show-overflow-tooltip />
        <el-table-column prop="itemName" label="奖项名称" min-width="200" />
          <el-table-column prop="itemTypeText" label="类型" width="90" />
          <el-table-column prop="awardLevelText" label="级别" width="80" />
          <el-table-column label="金额" width="100">
            <template #default="{ row }">{{ Number(row.amount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column prop="quota" label="名额" width="70" />
          <el-table-column prop="academicYear" label="学年" width="110" />
          <el-table-column label="申报窗口" width="200">
            <template #default="{ row }">{{ row.applyStart }} ~ {{ row.applyEnd }}</template>
          </el-table-column>
          <el-table-column prop="appliedCount" label="已申请" width="80" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="itemStatusType(row.status)">{{ row.statusText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="360" fixed="right">
            <template #default="{ row }">
              <template v-if="row.status === 0">
                <el-button v-if="store.hasPerm('award:item:manage')" link type="primary" @click="openItemEdit(row)">编辑</el-button>
                <el-button v-if="store.hasPerm('award:item:manage')" link type="success" @click="handlePublish(row)">发布申报</el-button>
                <el-button v-if="store.hasPerm('award:item:manage')" link type="danger" @click="handleDelete(row)">删除</el-button>
              </template>
              <template v-else-if="row.status === 1">
                <el-button v-if="store.hasPerm('award:item:manage')" link type="primary" @click="handleStartCollege(row)">开始学院审核</el-button>
                <el-button v-if="store.hasPerm('award:item:manage')" link type="danger" @click="handleCancel(row)">取消</el-button>
              </template>
              <template v-else-if="row.status === 2">
                <el-button v-if="store.hasPerm('award:item:manage')" link type="primary" @click="handleStartFinalReview(row)">开始学院复审</el-button>
                <el-button v-if="store.hasPerm('award:item:manage')" link type="danger" @click="handleCancel(row)">取消</el-button>
              </template>
              <template v-else-if="row.status === 3">
                <el-button v-if="store.hasPerm('award:result:publish')" link type="success" @click="handleStartPublicity(row)">定名单</el-button>
                <el-button v-if="store.hasPerm('award:item:manage')" link type="danger" @click="handleCancel(row)">取消</el-button>
              </template>
              <template v-else-if="row.status === 4">
                <el-button v-if="store.hasPerm('award:result:publish')" link type="primary" @click="handlePublicizeResult(row)">开始公示</el-button>
                <el-button v-if="store.hasPerm('award:result:publish')" link type="success" @click="handleFinish(row)">发文结束</el-button>
              </template>
              <template v-else-if="row.status === 6">
                <el-button v-if="store.hasPerm('award:item:manage')" link type="danger" @click="handleDelete(row)">删除</el-button>
              </template>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                       :total="itemTotal" v-model:current-page="itemQuery.pageNum" v-model:page-size="itemQuery.pageSize"
                       :page-sizes="[10, 20, 50]" @current-change="loadItems" @size-change="loadItems" />
      </el-tab-pane>

      <!-- Tab2：申请推荐（学生自荐 / 辅导员推荐） -->
      <el-tab-pane label="申请推荐" name="application">
        <el-form inline class="toolbar">
          <el-form-item label="奖项">
            <el-select v-model="appQuery.itemId" placeholder="全部" clearable style="width: 220px" @change="searchApplications">
              <el-option v-for="i in items" :key="i.id" :label="i.itemName" :value="i.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="学生姓名">
            <el-input v-model="appQuery.keyword" placeholder="姓名模糊" clearable style="width: 130px" @keyup.enter="searchApplications" />
          </el-form-item>
          <el-form-item label="学院">
            <el-select v-model="appQuery.filterCollegeId" placeholder="全部" clearable filterable style="width: 150px">
              <el-option v-for="c in filterColleges" :key="c.id" :label="c.collegeName" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="班级">
            <el-select v-model="appQuery.filterClassId" placeholder="全部" clearable filterable style="width: 170px">
              <el-option v-for="c in filterClasses" :key="c.id" :label="c.className" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="appQuery.status" placeholder="全部" clearable style="width: 120px">
              <el-option v-for="s in appStatusOptions" :key="s.value" :label="s.label" :value="s.value" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="searchApplications">查询</el-button>
            <el-button @click="resetAppQuery">重置</el-button>
          </el-form-item>
          <el-form-item class="add-btn">
            <el-button v-if="store.hasPerm('award:apply:add')" type="primary" plain @click="openApply">申请 / 推荐</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="applications" border stripe v-loading="appLoading">
          <el-table-column prop="itemName" label="奖项" min-width="180" />
          <el-table-column prop="studentName" label="学生" width="100" />
          <el-table-column prop="className" label="班级" width="130" />
          <el-table-column prop="collegeName" label="学院" width="130" />
          <el-table-column prop="applyTypeText" label="方式" width="100" />
          <el-table-column prop="reason" label="申请理由" min-width="180" show-overflow-tooltip />
          <el-table-column prop="recommendByName" label="推荐人" width="100" />
          <!-- 审批进度（第 35 课需求）：告诉学生评奖评优审核到哪一级了 -->
          <el-table-column label="审批进度" width="300">
            <template #default="{ row }">
              <!-- 映射规则：0待审核=第1步、1学院通过=第2步、2学院驳回=停在第1步(error)、3复审通过=第3步、4复审驳回=停在第2步(error)、5/6已定结果=4步走完(success) -->
              <ApprovalSteps :steps="awardSteps" :active="awardActive(row)" :process-status="awardProcessStatus(row)" />
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="appStatusType(row.status)">{{ row.statusText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="申请时间" width="170" />
        </el-table>

        <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                       :total="appTotal" v-model:current-page="appQuery.pageNum" v-model:page-size="appQuery.pageSize"
                       :page-sizes="[10, 20, 50]" @current-change="loadApplications" @size-change="loadApplications" />
      </el-tab-pane>

      <!-- Tab3：审核（初审级 / 复审级） -->
      <el-tab-pane v-if="store.hasPerm('award:review:handle')" label="审核" name="review">
        <el-form inline class="toolbar">
          <el-form-item label="奖项">
            <el-select v-model="reviewQuery.itemId" placeholder="全部" clearable style="width: 220px" @change="loadReviewList">
              <el-option v-for="i in items" :key="i.id" :label="i.itemName" :value="i.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="学生姓名">
            <el-input v-model="reviewQuery.keyword" placeholder="姓名模糊" clearable style="width: 130px" @keyup.enter="loadReviewList" />
          </el-form-item>
          <el-form-item label="学院">
            <el-select v-model="reviewQuery.filterCollegeId" placeholder="全部" clearable filterable style="width: 150px">
              <el-option v-for="c in filterColleges" :key="c.id" :label="c.collegeName" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="班级">
            <el-select v-model="reviewQuery.filterClassId" placeholder="全部" clearable filterable style="width: 170px">
              <el-option v-for="c in filterClasses" :key="c.id" :label="c.className" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="loadReviewList">查询</el-button>
          </el-form-item>
          <el-form-item class="tip-item">
            <span class="tip">初审级审"待审核"的申请；复审级审"学院通过"的申请（两级均为院长/书记，业务最高院级）</span>
          </el-form-item>
        </el-form>

        <el-table :data="reviewList" border stripe v-loading="reviewLoading">
          <el-table-column prop="itemName" label="奖项" min-width="180" />
          <el-table-column prop="studentName" label="学生" width="100" />
          <el-table-column prop="className" label="班级" width="130" />
          <el-table-column prop="applyTypeText" label="方式" width="100" />
          <el-table-column prop="reason" label="申请理由" min-width="200" show-overflow-tooltip />
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <el-tag size="small" :type="appStatusType(row.status)">{{ row.statusText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="260" fixed="right">
            <template #default="{ row }">
              <template v-if="row.status === 0">
                <el-button link type="success" @click="handleReview(row, 1, true)">学院通过</el-button>
                <el-button link type="danger" @click="handleReview(row, 1, false)">学院驳回</el-button>
              </template>
              <template v-if="row.status === 1 && store.roles.includes('admin')">
                <el-button link type="success" @click="handleReview(row, 2, true)">复审通过</el-button>
                <el-button link type="danger" @click="handleReview(row, 2, false)">复审驳回</el-button>
              </template>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                       :total="reviewTotal" v-model:current-page="reviewQuery.pageNum" v-model:page-size="reviewQuery.pageSize"
                       :page-sizes="[10, 20, 50]" @current-change="loadReviewList" @size-change="loadReviewList" />
      </el-tab-pane>

      <!-- Tab4：结果查询（获奖名单 / 公示 / 发文号） -->
      <el-tab-pane label="结果查询" name="result">
        <el-form inline class="toolbar">
          <el-form-item label="奖项">
            <el-select v-model="resultQuery.itemId" placeholder="全部" clearable style="width: 220px" @change="searchResults">
              <el-option v-for="i in items" :key="i.id" :label="i.itemName" :value="i.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="学生姓名">
            <el-input v-model="resultQuery.keyword" placeholder="姓名模糊" clearable style="width: 130px" @keyup.enter="searchResults" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="searchResults">查询</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="results" border stripe v-loading="resultLoading">
          <el-table-column prop="itemName" label="奖项" min-width="200" />
          <el-table-column prop="rankNo" label="名次" width="70" />
          <el-table-column prop="studentName" label="学生" width="110" />
          <el-table-column prop="className" label="班级" width="150" />
          <el-table-column label="公示期" width="200">
            <template #default="{ row }">{{ row.publicizeStart || '-' }} ~ {{ row.publicizeEnd || '-' }}</template>
          </el-table-column>
          <el-table-column prop="docNo" label="发文号" min-width="150" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="resultStatusType(row.status)">{{ row.statusText }}</el-tag>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination class="pager" background layout="total, sizes, prev, pager, next, jumper"
                       :total="resultTotal" v-model:current-page="resultQuery.pageNum" v-model:page-size="resultQuery.pageSize"
                       :page-sizes="[10, 20, 50]" @current-change="loadResults" @size-change="loadResults" />
      </el-tab-pane>
    </el-tabs>

    <!-- 奖项新建/编辑弹窗 -->
    <el-dialog v-model="itemDialog" :title="itemForm.id ? '编辑奖项' : '新建奖项'" width="640px">
      <el-form :model="itemForm" label-width="110px">
                <!-- 第 43 课奖项院级化：admin 建奖必选主办学院；院长/书记建奖服务端自动落本院、无需选 -->
        <el-form-item v-if="isAdmin" label="主办学院">
          <el-select v-model="itemForm.collegeId" style="width: 100%" :disabled="!!itemForm.id" placeholder="请选择主办学院">
            <el-option v-for="c in filterColleges" :key="c.id" :label="c.collegeName" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="奖项名称"><el-input v-model="itemForm.itemName" /></el-form-item>
        <el-form-item label="类型">
          <el-select v-model="itemForm.itemType" style="width: 100%">
            <el-option label="奖学金" :value="1" />
            <el-option label="荣誉称号" :value="2" />
            <el-option label="单项奖" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="级别">
          <el-select v-model="itemForm.awardLevel" style="width: 100%">
            <el-option label="国家级" :value="1" />
            <el-option label="省级" :value="2" />
            <el-option label="校级" :value="3" />
            <el-option label="院级" :value="4" />
          </el-select>
        </el-form-item>
        <el-form-item label="金额 / 名额">
          <el-input-number v-model="itemForm.amount" :min="0" :precision="2" style="width: 45%" />
          <el-input-number v-model="itemForm.quota" :min="1" style="width: 45%; margin-left: 10px" />
        </el-form-item>
        <el-form-item label="评选学年"><el-input v-model="itemForm.academicYear" placeholder="如 2025-2026" /></el-form-item>
        <el-form-item label="申报窗口">
          <el-date-picker v-model="itemForm.applyStart" type="date" value-format="YYYY-MM-DD" placeholder="开始" style="width: 45%" />
          <el-date-picker v-model="itemForm.applyEnd" type="date" value-format="YYYY-MM-DD" placeholder="截止" style="width: 45%; margin-left: 10px" />
        </el-form-item>
        <el-form-item label="综测方案">
          <el-input-number v-model="itemForm.assessSchemeId" :min="1" placeholder="方案ID（不填=不要求）" style="width: 100%" />
        </el-form-item>
        <el-form-item label="排名要求">
          <el-input-number v-model="itemForm.maxClassRank" :min="1" placeholder="班排前 N" style="width: 45%" />
          <el-input-number v-model="itemForm.maxCollegeRank" :min="1" placeholder="院排前 N" style="width: 45%; margin-left: 10px" />
        </el-form-item>
        <el-form-item label="资格条件">
          <el-checkbox v-model="itemForm.requireNoDiscipline" :true-value="1" :false-value="0">要求无未解除处分</el-checkbox>
          <el-checkbox v-model="itemForm.requireDifficulty" :true-value="1" :false-value="0">要求已通过困难认定</el-checkbox>
        </el-form-item>
        <el-form-item label="评选说明"><el-input v-model="itemForm.remark" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="itemDialog = false">取消</el-button>
        <el-button type="primary" @click="submitItem">保存</el-button>
      </template>
    </el-dialog>

    <!-- 申请 / 推荐弹窗 -->
    <el-dialog v-model="applyDialog" title="申请 / 推荐" width="560px">
      <el-form :model="applyForm" label-width="100px">
        <el-form-item label="奖项">
          <el-select v-model="applyForm.itemId" style="width: 100%">
            <el-option v-for="i in items.filter((x) => x.status === 1)" :key="i.id" :label="i.itemName" :value="i.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请方式">
          <el-radio-group v-model="applyForm.applyType">
            <el-radio :value="1" :disabled="!isStudent">自荐</el-radio>
            <el-radio :value="2" :disabled="isStudent">辅导员推荐</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="!isStudent" label="选择学生">
          <el-select v-model="applyForm.studentId" filterable remote :remote-method="searchStudents"
                     placeholder="输入姓名搜索" style="width: 100%">
            <el-option v-for="s in studentOptions" :key="s.id" :label="`${s.name}（${s.className || '未分班'}）`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请理由">
          <el-input v-model="applyForm.reason" type="textarea" :rows="3" placeholder="简述符合的评选条件与主要事迹" />
        </el-form-item>
        <el-form-item label="证明材料">
          <el-input v-model="applyForm.materials" placeholder="材料清单说明（可选）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyDialog = false">取消</el-button>
        <el-button type="primary" @click="submitApply">提交</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '../stores/user'
import { useStudentFilters } from '../composables/useStudentFilters'
import ApprovalSteps from '../components/ApprovalSteps.vue'
import {
  apply,
  cancelItem,
  deleteItem,
  finishItem,
  pageApplications,
  pageItems,
  pageResults,
  pageStudents,
  publicizeResult,
  publishItem,
  review,
  saveItem,
  startCollegeReview,
  startPublicity,
  startFinalReview,
} from '../api/award'

const store = useUserStore()
const tab = ref('item')
const isStudent = computed(() => store.roles.includes('student') || store.roles.includes('student_admin'))

const itemStatusOptions = [
  { label: '草稿', value: 0 },
  { label: '申报中', value: 1 },
  { label: '学院审核中', value: 2 },
  { label: '学院复审中', value: 3 },
  { label: '公示中', value: 4 },
  { label: '已结束', value: 5 },
  { label: '已取消', value: 6 },
]
const appStatusOptions = [
  { label: '待审核', value: 0 },
  { label: '学院通过', value: 1 },
  { label: '学院驳回', value: 2 },
  { label: '复审通过', value: 3 },
  { label: '复审驳回', value: 4 },
  { label: '已获奖', value: 5 },
  { label: '未获奖', value: 6 },
]

// ===== 奖项 =====
const items = ref([])
const itemTotal = ref(0)
const itemLoading = ref(false)
const itemQuery = reactive({ keyword: '', itemType: null, status: null, pageNum: 1, pageSize: 10 })
const itemDialog = ref(false)
const emptyItemForm = () => ({
  id: null, itemName: '', itemType: 1, awardLevel: 3, amount: 0, quota: 1,
  academicYear: '2025-2026', applyStart: '', applyEnd: '',
  assessSchemeId: null, maxClassRank: null, maxCollegeRank: null,
  requireNoDiscipline: 0, requireDifficulty: 0, remark: '',
})
const itemForm = reactive(emptyItemForm())
const isAdmin = computed(() => store.roles.includes('admin'))

const loadItems = async () => {
  itemLoading.value = true
  try {
    const data = await pageItems(itemQuery)
    items.value = data.records
    itemTotal.value = data.total
  } finally {
    itemLoading.value = false
  }
}
const searchItems = () => { itemQuery.pageNum = 1; loadItems() }
const resetItemQuery = () => {
  Object.assign(itemQuery, { keyword: '', itemType: null, status: null, pageNum: 1, pageSize: 10 })
  loadItems()
}
const openItemCreate = () => { Object.assign(itemForm, emptyItemForm()); itemDialog.value = true }
const openItemEdit = (row) => {
  Object.assign(itemForm, emptyItemForm(), {
    ...row,
    assessSchemeId: row.assessSchemeId || null,
    maxClassRank: row.maxClassRank || null,
    maxCollegeRank: row.maxCollegeRank || null,
  })
  itemDialog.value = true
}
const submitItem = async () => {
  if (isAdmin.value && !itemForm.id && !itemForm.collegeId) {
    ElMessage.warning('请选择主办学院')
    return
  }
  await saveItem({ ...itemForm })
  ElMessage.success('保存成功')
  itemDialog.value = false
  loadItems()
}
const handlePublish = async (row) => {
  await publishItem(row.id)
  ElMessage.success('已发布申报')
  loadItems()
}
const handleStartCollege = async (row) => {
  await startCollegeReview(row.id)
  ElMessage.success('已进入学院审核阶段')
  loadItems()
}
const handleStartFinalReview = async (row) => {
  await startFinalReview(row.id)
  ElMessage.success('已进入学院复审阶段')
  loadItems()
}
const handleStartPublicity = async (row) => {
  await ElMessageBox.confirm('将按综测总分排序取前 ' + row.quota + ' 名定名单，确定继续？', '定名单', { type: 'warning' })
  await startPublicity(row.id)
  ElMessage.success('名单已确定，奖项进入公示阶段')
  loadItems()
}
const handlePublicizeResult = async (row) => {
  await publicizeResult(row.id)
  ElMessage.success('已开始公示（7 天）')
  loadResults()
}
const handleFinish = async (row) => {
  const { value } = await ElMessageBox.prompt('请输入发文号（如 校学字〔2026〕8号）', '发文结束', {
    inputPlaceholder: '发文号',
  })
  await finishItem(row.id, value)
  ElMessage.success('已发文结束')
  loadItems()
}
const handleCancel = async (row) => {
  await ElMessageBox.confirm('取消后奖项不再接受申请/审核，确定取消？', '取消奖项', { type: 'warning' })
  await cancelItem(row.id)
  ElMessage.success('已取消')
  loadItems()
}
const handleDelete = async (row) => {
  await ElMessageBox.confirm('确定删除该奖项？', '删除', { type: 'warning' })
  await deleteItem(row.id)
  ElMessage.success('已删除')
  loadItems()
}

// ===== 申请 =====
const applications = ref([])
const appTotal = ref(0)
const appLoading = ref(false)
const appQuery = reactive({ itemId: null, keyword: '', status: null, filterCollegeId: null, filterClassId: null, pageNum: 1, pageSize: 10 })
const applyDialog = ref(false)
const applyForm = reactive({ itemId: null, studentId: null, applyType: 1, reason: '', materials: '' })
const studentOptions = ref([])

// 学院/班级筛选下拉（第 30 课整改 1）
const {
  colleges: filterColleges,
  classes: filterClasses,
  loadStudentOptions: loadFilterOptions,
  appendStudentFilters,
  clearStudentFilters,
} = useStudentFilters()

const loadApplications = async () => {
  appLoading.value = true
  try {
    const data = await pageApplications(appendStudentFilters({ ...appQuery }, appQuery))
    applications.value = data.records
    appTotal.value = data.total
  } finally {
    appLoading.value = false
  }
}
const searchApplications = () => { appQuery.pageNum = 1; loadApplications() }
const resetAppQuery = () => {
  Object.assign(appQuery, { itemId: null, keyword: '', status: null, pageNum: 1, pageSize: 10 })
  loadApplications()
}
const openApply = () => {
  Object.assign(applyForm, { itemId: null, studentId: null, applyType: 1, reason: '', materials: '' })
  studentOptions.value = []
  applyDialog.value = true
}
const searchStudents = async (kw) => {
  if (!kw) { studentOptions.value = []; return }
  const data = await pageStudents({ keyword: kw, pageNum: 1, pageSize: 20 })
  studentOptions.value = data.records
}
const submitApply = async () => {
  // 学生自荐：不传 studentId，由后端从登录态推导（前端传空串会被 @NotNull/类型转换拦下）
  const payload = { ...applyForm }
  if (isStudent.value) delete payload.studentId
  await apply(payload)
  ElMessage.success('提交成功')
  applyDialog.value = false
  loadApplications()
}

// ===== 审核 =====
const reviewList = ref([])
const reviewTotal = ref(0)
const reviewLoading = ref(false)
const reviewQuery = reactive({ itemId: null, keyword: '', filterCollegeId: null, filterClassId: null, pageNum: 1, pageSize: 10 })

const loadReviewList = async () => {
  reviewLoading.value = true
  try {
    // 初审级待审（0）+ 复审级待审（1）都要展示，这里按奖项+姓名过滤，状态由前端按行判断
    const data = await pageApplications(appendStudentFilters({ ...reviewQuery, status: null }, reviewQuery))
    reviewList.value = data.records.filter((r) => r.status === 0 || r.status === 1)
    reviewTotal.value = reviewList.value.length
  } finally {
    reviewLoading.value = false
  }
}
const handleReview = async (row, level, pass) => {
  const label = `${level === 1 ? '学院' : '复审'}${pass ? '通过' : '驳回'}`
  const { value } = await ElMessageBox.prompt(`${label}意见`, label, {
    inputPlaceholder: '审核意见（可选）',
    inputValue: '',
  })
  await review({ applicationId: row.id, reviewLevel: level, result: pass ? 1 : 2, opinion: value })
  ElMessage.success(`已${label}`)
  loadReviewList()
  loadApplications()
}

// ===== 结果 =====
const results = ref([])
const resultTotal = ref(0)
const resultLoading = ref(false)
const resultQuery = reactive({ itemId: null, keyword: '', pageNum: 1, pageSize: 10 })

const loadResults = async () => {
  resultLoading.value = true
  try {
    const data = await pageResults(resultQuery)
    results.value = data.records
    resultTotal.value = data.total
  } finally {
    resultLoading.value = false
  }
}
const searchResults = () => { resultQuery.pageNum = 1; loadResults() }

// ===== 状态标签颜色 =====
const itemStatusType = (s) =>
  ({ 0: 'info', 1: 'primary', 2: 'warning', 3: 'warning', 4: 'success', 5: '', 6: 'danger' }[s] || '')
const appStatusType = (s) =>
  ({ 0: 'warning', 1: 'primary', 2: 'danger', 3: 'primary', 4: 'danger', 5: 'success', 6: 'info' }[s] || '')
const resultStatusType = (s) => ({ 0: 'info', 1: 'warning', 2: 'success' }[s] || '')

// ===== 审批进度映射（第 35 课：申请状态 → 已完成步数 / 进度条样式） =====
// 申请推荐：提交 → 学院审核 → 学院复审 → 定名单公示
const awardSteps = ['提交', '学院审核', '学院复审', '定名单公示']
/** 申请状态 → 已完成步数：0待审核→1、1学院通过→2、2学院驳回→1（停在学院审核）、3复审通过→3、4复审驳回→2（停在学院复审）、5已获奖/6未获奖→4（走完） */
const awardActive = (row) => {
  const map = { 0: 1, 1: 2, 2: 1, 3: 3, 4: 2, 5: 4, 6: 4 }
  return map[Number(row.status)] || 1
}
/** 申请状态 → 进度条样式：2学院驳回/4复审驳回 error（卡住那一级变红）、5已获奖/6未获奖 success（已定结果）、其余正常 process */
const awardProcessStatus = (row) => {
  const s = Number(row.status)
  if (s === 2 || s === 4) return 'error'
  if (s === 5 || s === 6) return 'success'
  return 'process'
}

onMounted(() => {
  loadFilterOptions()
  loadItems()
  loadApplications()
  loadResults()
  if (store.hasPerm('award:review:handle')) loadReviewList()
})
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.add-btn { margin-left: auto; }
.tip { color: #909399; font-size: 12px; }
.tip-item { margin-left: 8px; }
.pager { margin-top: 12px; justify-content: flex-end; }
</style>
