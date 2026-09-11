<template>
  <el-card shadow="never">
    <el-tabs v-model="tab">
      <!-- Tab1：资助项目（全员可见；dean 可管理） -->
      <el-tab-pane label="资助项目" name="fund">
        <el-form inline class="toolbar">
          <el-form-item label="项目名称">
            <el-input v-model="fundQuery.keyword" placeholder="名称模糊" clearable style="width: 150px" @keyup.enter="searchFunds" />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="fundQuery.status" placeholder="全部" clearable style="width: 120px">
              <el-option v-for="(t, c) in FUND_STATUS" :key="c" :label="t.text" :value="Number(c)" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="searchFunds">查询</el-button>
            <el-button @click="resetFundQuery">重置</el-button>
          </el-form-item>
          <el-form-item class="add-btn">
            <el-button v-if="store.hasPerm('aid:fund:add')" type="primary" plain @click="openFundCreate">新建项目</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="funds" border stripe v-loading="fundLoading">
          <el-table-column prop="collegeName" label="主办学院" width="110" show-overflow-tooltip />
          <el-table-column prop="itemName" label="项目名称" min-width="140" show-overflow-tooltip />
          <el-table-column label="类型" width="95">
            <template #default="{ row }">{{ FUND_TYPES[row.fundType] || row.fundType }}</template>
          </el-table-column>
          <el-table-column prop="academicYear" label="学年" width="90" />
          <el-table-column label="名额" width="70">
            <template #default="{ row }">{{ row.quota === 0 ? '不限' : row.quota }}</template>
          </el-table-column>
          <el-table-column prop="amount" label="金额(元)" width="90" />
          <el-table-column label="等级要求" width="90">
            <template #default="{ row }">{{ row.difficultyLevel ? (LEVELS[row.difficultyLevel] || row.difficultyLevel) : '不限' }}</template>
          </el-table-column>
          <el-table-column label="申请窗口" width="200">
            <template #default="{ row }">{{ row.startDate }} ~ {{ row.endDate }}</template>
          </el-table-column>
          <el-table-column label="状态" width="85">
            <template #default="{ row }">
              <el-tag size="small" :type="(FUND_STATUS[row.status] || {}).type || 'info'">{{ row.statusText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="220" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.status === 0 && store.hasPerm('aid:fund:update')" link type="primary" @click="openFundEdit(row)">编辑</el-button>
              <el-button v-if="row.status === 0 && store.hasPerm('aid:fund:operate')" link type="success" @click="handleFundAction(publishFundItem, row.id, '发布')">发布</el-button>
              <el-button v-if="row.status === 1 && store.hasPerm('aid:fund:operate')" link type="warning" @click="handleFundAction(startReviewFundItem, row.id, '开始评审')">开始评审</el-button>
              <el-button v-if="row.status === 2 && store.hasPerm('aid:fund:operate')" link type="info" @click="handleFundAction(finishFundItem, row.id, '结束')">结束</el-button>
              <el-button v-if="row.status === 0 && store.hasPerm('aid:fund:delete')" link type="danger" @click="handleFundDelete(row)">删除</el-button>
              <!-- 学生报名入口：报名中的项目可直接申请；已申请过的显示"已申请"（第 29 课整改） -->
              <template v-if="isStudent">
                <el-tag v-if="myAppliedItemIds.has(row.id)" type="success" size="small">已申请</el-tag>
                <el-button v-else-if="row.status === 1 && store.hasPerm('aid:apply:apply')"
                           link type="success" @click="openApplyFromFund(row)">申请</el-button>
              </template>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination class="pager" background layout="total, sizes, prev, pager, next"
                       :total="fundTotal" v-model:current-page="fundQuery.pageNum" v-model:page-size="fundQuery.pageSize"
                       :page-sizes="[10, 20, 50]" @current-change="loadFunds" @size-change="loadFunds" />
      </el-tab-pane>

      <!-- Tab2：困难认定（教师审列表 / 学生本人列表） -->
      <el-tab-pane v-if="store.hasPerm('aid:difficulty:list')" label="困难认定" name="diff">
        <el-form inline class="toolbar">
          <el-form-item label="学生姓名">
            <el-input v-model="diffQuery.keyword" placeholder="姓名模糊" clearable style="width: 140px" @keyup.enter="searchDiffs" />
          </el-form-item>
          <el-form-item label="学院">
            <el-select v-model="diffQuery.filterCollegeId" placeholder="全部" clearable filterable style="width: 150px">
              <el-option v-for="c in filterColleges" :key="c.id" :label="c.collegeName" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="班级">
            <el-select v-model="diffQuery.filterClassId" placeholder="全部" clearable filterable style="width: 170px">
              <el-option v-for="c in filterClasses" :key="c.id" :label="c.className" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="diffQuery.status" placeholder="全部" clearable style="width: 120px">
              <el-option v-for="(t, c) in DIFF_STATUS" :key="c" :label="t.text" :value="Number(c)" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="searchDiffs">查询</el-button>
          </el-form-item>
          <el-form-item class="add-btn">
            <el-button v-if="store.hasPerm('aid:difficulty:apply')" type="primary" plain @click="openDiffApply">申请认定</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="diffs" border stripe v-loading="diffLoading">
          <el-table-column prop="studentName" label="学生" width="100" />
          <el-table-column prop="className" label="班级" min-width="130">
            <template #default="{ row }">{{ row.className || '-' }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="申请理由" min-width="170" show-overflow-tooltip />
          <el-table-column label="认定等级" width="90">
            <template #default="{ row }">{{ row.level ? (LEVELS[row.level] || row.level) : '-' }}</template>
          </el-table-column>
          <!-- 审批进度（第 35 课需求）：告诉学生困难认定审核到哪一级了 -->
          <el-table-column label="审批进度" width="300">
            <template #default="{ row }">
              <!-- 映射规则：0待评议=第1步、1待学院审核=第2步、2已认定=4步走完(success)、3未通过=停在第2步(error) -->
              <ApprovalSteps :steps="diffSteps" :active="diffActive(row)" :process-status="diffProcessStatus(row)" />
            </template>
          </el-table-column>
          <el-table-column label="状态" width="95">
            <template #default="{ row }">
              <el-tag size="small" :type="(DIFF_STATUS[row.status] || {}).type || 'info'">{{ row.statusText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="审核意见" min-width="120" show-overflow-tooltip />
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <!-- 待评议(0)→班级评议(一级)；待学院审核(1)→学院审核(二级)；级别与角色是否匹配由后端兜底 -->
              <el-button v-if="(row.status === 0 || row.status === 1) && store.hasPerm('aid:review:add')"
                         link type="primary" @click="openDiffReview(row)">评审</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination class="pager" background layout="total, prev, pager, next"
                       :total="diffTotal" v-model:current-page="diffQuery.pageNum" @current-change="loadDiffs" />
      </el-tab-pane>

      <!-- Tab3：资助申请（教师审列表 / 学生本人列表） -->
      <el-tab-pane v-if="store.hasPerm('aid:apply:list')" label="资助申请" name="apply">
        <el-form inline class="toolbar">
          <el-form-item label="学生姓名">
            <el-input v-model="applyQuery.keyword" placeholder="姓名模糊" clearable style="width: 140px" @keyup.enter="searchApplies" />
          </el-form-item>
          <el-form-item label="学院">
            <el-select v-model="applyQuery.filterCollegeId" placeholder="全部" clearable filterable style="width: 150px">
              <el-option v-for="c in filterColleges" :key="c.id" :label="c.collegeName" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="班级">
            <el-select v-model="applyQuery.filterClassId" placeholder="全部" clearable filterable style="width: 170px">
              <el-option v-for="c in filterClasses" :key="c.id" :label="c.className" :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="applyQuery.status" placeholder="全部" clearable style="width: 120px">
              <el-option v-for="(t, c) in APPLY_STATUS" :key="c" :label="t.text" :value="Number(c)" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="searchApplies">查询</el-button>
          </el-form-item>
          <el-form-item class="tip-item">
            <span class="tip">评审入口在本页行内「评审」按钮：待评议=辅导员 → 待学院审核=书记 → 待学院复审=院长</span>
          </el-form-item>
          <el-form-item class="add-btn">
            <el-button v-if="store.hasPerm('aid:apply:apply')" type="primary" plain @click="openApplyCreate">申请资助</el-button>
          </el-form-item>
        </el-form>

        <el-table :data="applies" border stripe v-loading="applyLoading">
          <el-table-column prop="studentName" label="学生" width="100" />
          <el-table-column prop="className" label="班级" min-width="120">
            <template #default="{ row }">{{ row.className || '-' }}</template>
          </el-table-column>
          <el-table-column prop="itemName" label="资助项目" min-width="130" show-overflow-tooltip />
          <el-table-column label="困难等级(快照)" width="105">
            <template #default="{ row }">{{ row.difficultyLevel ? (LEVELS[row.difficultyLevel] || row.difficultyLevel) : '-' }}</template>
          </el-table-column>
          <el-table-column prop="amount" label="金额(快照)" width="90" />
          <el-table-column prop="reason" label="申请理由" min-width="140" show-overflow-tooltip />
          <!-- 审批进度（第 35 课需求）：告诉学生资助申请审核到哪一级了 -->
          <el-table-column label="审批进度" width="300">
            <template #default="{ row }">
              <!-- 映射规则：0待评议=第1步、1待学院审核=第2步、2待学院复审=第3步、3已通过=5步走完(success)、4未通过=停在第3步(error) -->
              <ApprovalSteps :steps="applySteps" :active="applyActive(row)" :process-status="applyProcessStatus(row)" />
            </template>
          </el-table-column>
          <el-table-column label="状态" width="95">
            <template #default="{ row }">
              <el-tag size="small" :type="(APPLY_STATUS[row.status] || {}).type || 'info'">{{ row.statusText }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <!-- 待评议/待学院/待学院复审 → 对应一级/二级/三级评审 -->
              <el-button v-if="row.status <= 2 && store.hasPerm('aid:review:add')"
                         link type="primary" @click="openApplyReview(row)">评审</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-pagination class="pager" background layout="total, prev, pager, next"
                       :total="applyTotal" v-model:current-page="applyQuery.pageNum" @current-change="loadApplies" />
      </el-tab-pane>
    </el-tabs>

    <!-- 项目新建/编辑对话框 -->
    <el-dialog v-model="fundVisible" :title="fundForm.id ? '编辑资助项目' : '新建资助项目'" width="560px">
      <el-form :model="fundForm" label-width="90px">
        <!-- 第 43 课项目院级化：admin 建项目必选主办学院；书记/辅导员/院长自动落本院 -->
        <el-form-item v-if="isAdmin" label="主办学院" required>
          <el-select v-model="fundForm.collegeId" style="width: 100%" :disabled="!!fundForm.id" placeholder="请选择主办学院">
            <el-option v-for="c in filterColleges" :key="c.id" :label="c.collegeName" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="项目名称" required>
          <el-input v-model="fundForm.itemName" maxlength="100" />
        </el-form-item>
        <el-form-item label="项目类型" required>
          <el-select v-model="fundForm.fundType" style="width: 100%">
            <el-option v-for="(label, code) in FUND_TYPES" :key="code" :label="label" :value="code" />
          </el-select>
        </el-form-item>
        <el-form-item label="学年" required>
          <el-input v-model="fundForm.academicYear" placeholder="如 2025-2026" />
        </el-form-item>
        <el-form-item label="名额" required>
          <el-input-number v-model="fundForm.quota" :min="0" :max="100000" />
          <span class="tip">0 = 不限</span>
        </el-form-item>
        <el-form-item label="人均金额" required>
          <el-input-number v-model="fundForm.amount" :min="0.01" :precision="2" :step="100" />
        </el-form-item>
        <el-form-item label="等级要求">
          <el-select v-model="fundForm.difficultyLevel" placeholder="不限" clearable style="width: 100%">
            <el-option v-for="(label, code) in LEVELS" :key="code" :label="label" :value="code" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请窗口" required>
          <el-date-picker v-model="fundRange" type="daterange" value-format="YYYY-MM-DD"
                         start-placeholder="开始日期" end-placeholder="截止日期" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="fundForm.remark" type="textarea" :rows="2" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="fundVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitFund">保存</el-button>
      </template>
    </el-dialog>

    <!-- 申请困难认定对话框（学生本人申请 / 教师代单个学生申请） -->
    <el-dialog v-model="diffApplyVisible" title="申请困难认定" width="480px">
      <el-form label-position="top">
        <el-form-item v-if="!isStudent" label="选择学生" required>
          <el-select v-model="diffApplyForm.studentId" filterable remote :remote-method="searchStudentsForDiff"
                     placeholder="输入姓名搜索（教师代申请）" style="width: 100%">
            <el-option v-for="s in diffStudentOptions" :key="s.id" :label="`${s.name}（${s.className || '未分班'}）`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请理由（家庭情况说明）" required>
          <el-input v-model="diffApplyForm.reason" type="textarea" :rows="4" maxlength="1000" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="diffApplyVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitDiffApply">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- 认定评审对话框（bizType=difficulty） -->
    <el-dialog v-model="diffReviewVisible" title="困难认定评审" width="480px">
      <p class="dlg-tip">学生：{{ currentDiff.studentName }}（{{ currentDiff.className || '-' }}）——当前状态：{{ currentDiff.statusText }}</p>
      <el-form label-position="top">
        <el-form-item label="评审结论" required>
          <el-radio-group v-model="reviewForm.result">
            <el-radio :value="1">通过</el-radio>
            <el-radio :value="0">不通过</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="currentDiff.status === 1 && reviewForm.result === 1" label="认定等级（学院审核通过必填）" required>
          <el-select v-model="reviewForm.level" style="width: 100%">
            <el-option v-for="(label, code) in LEVELS" :key="code" :label="label" :value="code" />
          </el-select>
        </el-form-item>
        <el-form-item label="评审意见">
          <el-input v-model="reviewForm.opinion" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="diffReviewVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitDiffReview">提交评审</el-button>
      </template>
    </el-dialog>

    <!-- 学生申请资助对话框 -->
    <el-dialog v-model="applyCreateVisible" title="申请资助" width="480px">
      <el-form label-position="top">
        <el-form-item label="资助项目（报名中）" required>
          <el-select v-model="applyForm.fundItemId" placeholder="选择项目" style="width: 100%">
            <el-option v-for="f in openFunds" :key="f.id" :label="`${f.itemName}（${f.amount}元，${f.difficultyLevel ? '需 ' + (LEVELS[f.difficultyLevel] || f.difficultyLevel) : '等级不限'}）`" :value="f.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请理由" required>
          <el-input v-model="applyForm.reason" type="textarea" :rows="3" maxlength="1000" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyCreateVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitApplyCreate">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- 资助申请评审对话框（bizType=aid） -->
    <el-dialog v-model="applyReviewVisible" title="资助申请评审" width="480px">
      <p class="dlg-tip">学生：{{ currentApply.studentName }}——项目：{{ currentApply.itemName }}——当前状态：{{ currentApply.statusText }}</p>
      <el-form label-position="top">
        <el-form-item label="评审结论" required>
          <el-radio-group v-model="reviewForm.result">
            <el-radio :value="1">通过</el-radio>
            <el-radio :value="0">不通过</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="评审意见">
          <el-input v-model="reviewForm.opinion" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyReviewVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitApplyReview">提交评审</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  pageFundItems, createFundItem, updateFundItem, deleteFundItem,
  publishFundItem, startReviewFundItem, finishFundItem,
  applyDifficulty, pageDifficulties, applyAid, pageAidApplications, reviewAid,
} from '../api/aid'
import { useUserStore } from '../stores/user'
import { pageStudents } from '../api/student'
import { useStudentFilters } from '../composables/useStudentFilters'
import ApprovalSteps from '../components/ApprovalSteps.vue'

const store = useUserStore()
const tab = ref('fund')
const saving = ref(false)

// ===== 字典（fundType/difficultyLevel 是可调字典——前端展示映射，与 lesson19 种子一致） =====
const FUND_TYPES = { grant: '助学金', inspire: '励志奖学金', subsidy: '困难补助', reduction: '学费减免', loan: '助学贷款' }
const LEVELS = { special: '特别困难', comparative: '比较困难', general: '一般困难' }
const FUND_STATUS = { 0: { text: '草稿', type: 'info' }, 1: { text: '报名中', type: 'success' }, 2: { text: '评审中', type: 'warning' }, 3: { text: '已结束', type: 'info' } }
const DIFF_STATUS = { 0: { text: '待评议', type: 'warning' }, 1: { text: '待学院审核', type: 'warning' }, 2: { text: '已认定', type: 'success' }, 3: { text: '未通过', type: 'danger' } }
const APPLY_STATUS = { 0: { text: '待评议', type: 'warning' }, 1: { text: '待学院审核', type: 'warning' }, 2: { text: '待学院复审', type: 'warning' }, 3: { text: '已通过', type: 'success' }, 4: { text: '未通过', type: 'danger' } }

// ===== 审批进度映射（第 35 课：状态 → 已完成步数 / 进度条样式） =====
// 资助申请：提交 → 班级评议 → 学院审核 → 学院复审 → 结果
const applySteps = ['提交', '班级评议', '学院审核', '学院复审', '结果']
/** 资助申请状态 → 已完成步数：0待评议→1、1待学院审核→2、2待学院复审→3、3已通过→5（走完）、4未通过→3（停在学院复审） */
const applyActive = (row) => {
  const s = Number(row.status)
  if (s === 3) return 5
  if (s === 4) return 3
  return s + 1
}
/** 资助申请状态 → 进度条样式：3已通过 success，4未通过 error（卡住那一级变红），其余正常 process */
const applyProcessStatus = (row) => {
  const s = Number(row.status)
  if (s === 3) return 'success'
  if (s === 4) return 'error'
  return 'process'
}

// 困难认定：提交 → 班级评议 → 学院审核 → 结果
const diffSteps = ['提交', '班级评议', '学院审核', '结果']
/** 困难认定状态 → 已完成步数：0待评议→1、1待学院审核→2、2已认定→4（走完）、3未通过→2（停在学院审核） */
const diffActive = (row) => {
  const s = Number(row.status)
  if (s === 2) return 4
  if (s === 3) return 2
  return s + 1
}
/** 困难认定状态 → 进度条样式：2已认定 success，3未通过 error（卡住那一级变红），其余正常 process */
const diffProcessStatus = (row) => {
  const s = Number(row.status)
  if (s === 2) return 'success'
  if (s === 3) return 'error'
  return 'process'
}

// ===== Tab1 资助项目 =====
const funds = ref([])
const fundTotal = ref(0)
const fundLoading = ref(false)
const fundQuery = reactive({ keyword: '', status: null, pageNum: 1, pageSize: 10 })

// 学生已申请的项目 id 集合（用于项目列表显示"已申请"）
const myAppliedItemIds = ref(new Set())

async function loadMyApplied() {
  if (!isStudent.value) return
  try {
    // 学生查自己的申请列表（aid:apply:list 数据范围为本人），建 fundItemId 集合
    const page = await pageAidApplications({ pageNum: 1, pageSize: 200 })
    myAppliedItemIds.value = new Set((page.records || []).map((a) => a.fundItemId))
  } catch (e) {
    myAppliedItemIds.value = new Set()
  }
}

async function loadFunds() {
  fundLoading.value = true
  try {
    const params = { pageNum: fundQuery.pageNum, pageSize: fundQuery.pageSize }
    if (fundQuery.keyword) params.keyword = fundQuery.keyword
    if (fundQuery.status !== null && fundQuery.status !== undefined) params.status = fundQuery.status
    const page = await pageFundItems(params)
    funds.value = page.records
    fundTotal.value = page.total
  } finally { fundLoading.value = false }
}
function searchFunds() { fundQuery.pageNum = 1; loadFunds() }
function resetFundQuery() { Object.assign(fundQuery, { keyword: '', status: null, pageNum: 1 }); loadFunds() }

const fundVisible = ref(false)
const fundRange = ref([])
const isAdmin = computed(() => store.roles.includes('admin'))
const fundForm = reactive({ id: null, collegeId: null, itemName: '', fundType: 'grant', academicYear: '2025-2026', quota: 10, amount: 1000, difficultyLevel: null, remark: '' })

function openFundCreate() {
  Object.assign(fundForm, { id: null, itemName: '', fundType: 'grant', academicYear: '2025-2026', quota: 10, amount: 1000, difficultyLevel: null, remark: '' })
  fundRange.value = []
  fundVisible.value = true
}
function openFundEdit(row) {
  Object.assign(fundForm, { id: row.id, itemName: row.itemName, fundType: row.fundType, academicYear: row.academicYear, quota: row.quota, amount: Number(row.amount), difficultyLevel: row.difficultyLevel || null, remark: row.remark || '' })
  fundRange.value = row.startDate && row.endDate ? [row.startDate, row.endDate] : []
  fundVisible.value = true
}

async function submitFund() {
  if (isAdmin.value && !fundForm.id && !fundForm.collegeId) {
    ElMessage.warning('请选择主办学院')
    return
  }
  if (!fundForm.itemName.trim()) return ElMessage.warning('请填写项目名称')
  if (!fundForm.academicYear.trim()) return ElMessage.warning('请填写学年')
  if (fundRange.value?.length !== 2) return ElMessage.warning('请选择申请窗口')
  saving.value = true
  try {
    const data = { ...fundForm, itemName: fundForm.itemName.trim(), academicYear: fundForm.academicYear.trim(), startDate: fundRange.value[0], endDate: fundRange.value[1] }
    if (fundForm.id) await updateFundItem(fundForm.id, data)
    else await createFundItem(data)
    ElMessage.success('保存成功')
    fundVisible.value = false
    loadFunds()
  } finally { saving.value = false }
}

async function handleFundAction(api, id, action) {
  await ElMessageBox.confirm(`确认${action}该资助项目？`, '提示', { type: 'warning' })
  await api(id)
  ElMessage.success(`${action}成功`)
  loadFunds()
}

async function handleFundDelete(row) {
  await ElMessageBox.confirm(`删除资助项目「${row.itemName}」？（有人申请过将无法删除）`, '提示', { type: 'warning' })
  await deleteFundItem(row.id)
  ElMessage.success('已删除')
  loadFunds()
}

// ===== Tab2 困难认定 =====
const diffs = ref([])
const diffTotal = ref(0)
const diffLoading = ref(false)
const diffQuery = reactive({ keyword: '', status: null, filterCollegeId: null, filterClassId: null, pageNum: 1, pageSize: 10 })

// 学院/班级筛选下拉（第 30 课整改 1）
const {
  colleges: filterColleges,
  classes: filterClasses,
  loadStudentOptions: loadFilterOptions,
  appendStudentFilters,
  clearStudentFilters,
} = useStudentFilters()

async function loadDiffs() {
  diffLoading.value = true
  try {
    const params = { pageNum: diffQuery.pageNum, pageSize: diffQuery.pageSize }
    if (diffQuery.keyword) params.keyword = diffQuery.keyword
    if (diffQuery.status !== null && diffQuery.status !== undefined) params.status = diffQuery.status
    appendStudentFilters(params, diffQuery)
    const page = await pageDifficulties(params)
    diffs.value = page.records
    diffTotal.value = page.total
  } finally { diffLoading.value = false }
}
function searchDiffs() { diffQuery.pageNum = 1; loadDiffs() }

// 申请困难认定（学生本人 / 教师代单个学生）
const diffApplyVisible = ref(false)
const diffApplyForm = reactive({ reason: '', studentId: null })
const diffStudentOptions = ref([])
const isStudent = computed(() => store.roles.includes('student') || store.roles.includes('student_admin'))

async function searchStudentsForDiff(kw) {
  if (!kw) { diffStudentOptions.value = []; return }
  try {
    const page = await pageStudents({ keyword: kw, pageNum: 1, pageSize: 20 })
    diffStudentOptions.value = page.records
  } catch (e) { diffStudentOptions.value = [] }
}

function openDiffApply() {
  Object.assign(diffApplyForm, { reason: '', studentId: null })
  diffStudentOptions.value = []
  diffApplyVisible.value = true
}
async function submitDiffApply() {
  if (!diffApplyForm.reason.trim()) return ElMessage.warning('请填写申请理由')
  if (!isStudent.value && !diffApplyForm.studentId) return ElMessage.warning('请选择学生')
  saving.value = true
  try {
    const payload = { reason: diffApplyForm.reason.trim() }
    if (!isStudent.value) payload.studentId = diffApplyForm.studentId
    await applyDifficulty(payload)
    ElMessage.success('申请已提交，等待班级评议')
    diffApplyVisible.value = false
    loadDiffs()
  } finally { saving.value = false }
}

// 认定评审：待评议(0)→一级班级评议；待学院审核(1)→二级学院审核（通过须定等级）
const diffReviewVisible = ref(false)
const currentDiff = ref({})
const reviewForm = reactive({ result: 1, level: null, opinion: '' })

function openDiffReview(row) {
  currentDiff.value = row
  Object.assign(reviewForm, { result: 1, level: null, opinion: '' })
  diffReviewVisible.value = true
}
async function submitDiffReview() {
  if (currentDiff.value.status === 1 && reviewForm.result === 1 && !reviewForm.level) {
    return ElMessage.warning('学院审核通过必须选择认定等级')
  }
  saving.value = true
  try {
    await reviewAid({
      bizType: 'difficulty',
      bizId: currentDiff.value.id,
      reviewLevel: currentDiff.value.status === 0 ? 1 : 2,   // 待评议→一级，待学院→二级
      result: reviewForm.result,
      level: currentDiff.value.status === 1 ? reviewForm.level : null,
      opinion: reviewForm.opinion,
    })
    ElMessage.success('评审完成')
    diffReviewVisible.value = false
    loadDiffs()
  } finally { saving.value = false }
}

// ===== Tab3 资助申请 =====
const applies = ref([])
const applyTotal = ref(0)
const applyLoading = ref(false)
const applyQuery = reactive({ keyword: '', status: null, filterCollegeId: null, filterClassId: null, pageNum: 1, pageSize: 10 })
const openFunds = ref([])

async function loadApplies() {
  applyLoading.value = true
  try {
    const params = { pageNum: applyQuery.pageNum, pageSize: applyQuery.pageSize }
    if (applyQuery.keyword) params.keyword = applyQuery.keyword
    if (applyQuery.status !== null && applyQuery.status !== undefined) params.status = applyQuery.status
    appendStudentFilters(params, applyQuery)
    const page = await pageAidApplications(params)
    applies.value = page.records
    applyTotal.value = page.total
  } finally { applyLoading.value = false }
}
function searchApplies() { applyQuery.pageNum = 1; loadApplies() }

// 学生申请资助（项目下拉 = 报名中的项目）
const applyCreateVisible = ref(false)
const applyForm = reactive({ fundItemId: null, reason: '' })

async function openApplyCreate() {
  applyForm.fundItemId = null
  applyForm.reason = ''
  try {
    const page = await pageFundItems({ pageNum: 1, pageSize: 100, status: 1 })
    openFunds.value = page.records
  } catch (e) { openFunds.value = [] }
  applyCreateVisible.value = true
}

/** 从"资助项目"列表直接报名（学生点行内「申请」，项目已预选） */
async function openApplyFromFund(row) {
  applyForm.fundItemId = row.id
  applyForm.reason = ''
  try {
    const page = await pageFundItems({ pageNum: 1, pageSize: 100, status: 1 })
    openFunds.value = page.records
  } catch (e) { openFunds.value = [row] }
  applyCreateVisible.value = true
}
async function submitApplyCreate() {
  if (!applyForm.fundItemId) return ElMessage.warning('请选择资助项目')
  if (!applyForm.reason.trim()) return ElMessage.warning('请填写申请理由')
  saving.value = true
  try {
    await applyAid({ fundItemId: applyForm.fundItemId, reason: applyForm.reason.trim() })
    ElMessage.success('申请已提交（金额与等级已按当前数据快照）')
    // 立刻把该项目标记为"已申请"（无需刷新页面）
    myAppliedItemIds.value = new Set([...myAppliedItemIds.value, applyForm.fundItemId])
    applyCreateVisible.value = false
    loadApplies()
    loadMyApplied()
  } finally { saving.value = false }
}

// 资助申请评审：状态 0/1/2 → 评审级别 1/2/3（级别与角色匹配由后端 requireRole 兜底）
const applyReviewVisible = ref(false)
const currentApply = ref({})

function openApplyReview(row) {
  currentApply.value = row
  Object.assign(reviewForm, { result: 1, level: null, opinion: '' })
  applyReviewVisible.value = true
}
async function submitApplyReview() {
  saving.value = true
  try {
    await reviewAid({
      bizType: 'aid',
      bizId: currentApply.value.id,
      reviewLevel: currentApply.value.status + 1,   // 0待评议→1级；1待学院→2级；2待复审→3级
      result: reviewForm.result,
      opinion: reviewForm.opinion,
    })
    ElMessage.success('评审完成')
    applyReviewVisible.value = false
    loadApplies()
  } finally { saving.value = false }
}

onMounted(() => {
  loadFilterOptions()
  loadFunds()
  loadMyApplied()   // 学生：标记已申请过的项目
  if (store.hasPerm('aid:difficulty:list')) loadDiffs()
  if (store.hasPerm('aid:apply:list')) loadApplies()
})
</script>

<style scoped>
.toolbar { margin-bottom: 12px; }
.add-btn { margin-left: auto; }
.pager { margin-top: 14px; justify-content: flex-end; }
.dlg-tip { margin: 0 0 12px; color: #606266; font-size: 14px; }
.tip { margin-left: 8px; color: #909399; font-size: 12px; }
</style>
