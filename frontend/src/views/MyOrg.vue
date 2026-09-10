<template>
  <div class="page">
    <!-- 我的组织 -->
    <el-card shadow="never">
      <template #header>
        <span>我的组织</span>
        <el-button v-if="canApply" type="primary" link class="add-btn" @click="openOrgApply">发起成立/解散申请</el-button>
      </template>

      <el-empty v-if="!orgs.length" description="还没有加入任何组织——去「社团与学生会」申请加入吧" />
      <el-row v-else :gutter="12">
        <el-col v-for="o in orgs" :key="o.unitId" :span="8">
          <el-card shadow="hover" class="org-card">
            <div class="org-title">
              {{ o.unitName }}
              <el-tag size="small" :type="o.unitType === 1 ? 'success' : 'warning'">{{ o.unitTypeText }}</el-tag>
            </div>
            <div class="org-line">我的身份：<el-tag size="small" type="primary">{{ o.myRoleText }}</el-tag></div>
            <div class="org-line">挂靠学院：{{ o.collegeName }}</div>
            <div class="org-line">在册人数：{{ o.memberCount }} 人</div>
            <div class="org-line">加入日期：{{ o.joinDate || '-' }}</div>
            <el-button v-if="canApply" size="small" type="primary" plain @click="openPositionApply(o)">申请任职</el-button>
          </el-card>
        </el-col>
      </el-row>
    </el-card>

    <!-- 我的申请（含审批进度） -->
    <el-card shadow="never" class="mt">
      <template #header>我的申请</template>
      <el-tabs v-model="applyTab">
        <el-tab-pane label="入社/任职申请" name="member">
          <el-table :data="memberApplies" border stripe size="small">
            <el-table-column prop="applyTypeText" label="类型" width="80" />
            <el-table-column prop="unitName" label="组织" min-width="140" />
            <el-table-column prop="targetRoleText" label="申请身份" width="110">
              <template #default="{ row }">{{ row.targetRoleText || '-' }}</template>
            </el-table-column>
            <el-table-column label="审批进度" width="240">
              <template #default="{ row }">
                <el-steps :active="stepActive(row.status)" simple size="small"
                          :process-status="row.status === 2 ? 'error' : 'process'" finish-status="success">
                  <el-step title="提交" />
                  <el-step title="审批" />
                  <el-step :title="row.status === 0 ? '待审批' : '结果'" />
                </el-steps>
              </template>
            </el-table-column>
            <el-table-column prop="statusText" label="状态" width="90" />
            <el-table-column prop="reviewOpinion" label="审批意见" min-width="140" show-overflow-tooltip />
            <el-table-column prop="applyTime" label="申请时间" width="160" />
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="组织成立/解散申请" name="org">
          <el-table :data="orgApplies" border stripe size="small">
            <el-table-column prop="applyTypeText" label="类型" width="80" />
            <el-table-column label="组织" min-width="140">
              <template #default="{ row }">{{ row.unitName || row.targetUnitName }}</template>
            </el-table-column>
            <el-table-column prop="collegeName" label="学院" width="120" />
            <el-table-column label="审批进度" width="240">
              <template #default="{ row }">
                <el-steps :active="stepActive(row.status)" simple size="small"
                          :process-status="row.status === 2 ? 'error' : 'process'" finish-status="success">
                  <el-step title="提交" />
                  <el-step title="院团委审批" />
                  <el-step :title="row.status === 0 ? '待审批' : '结果'" />
                </el-steps>
              </template>
            </el-table-column>
            <el-table-column prop="statusText" label="状态" width="90" />
            <el-table-column prop="reviewOpinion" label="审批意见" min-width="140" show-overflow-tooltip />
            <el-table-column prop="applyTime" label="申请时间" width="160" />
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 申请任职 -->
    <el-dialog v-model="positionDialog" title="申请任职" width="480px">
      <p class="tip">组织：{{ positionTarget?.unitName }}（当前身份：{{ positionTarget?.myRoleText }}）</p>
      <el-form label-width="90px">
        <el-form-item label="申请身份" required>
          <el-select v-model="positionForm.targetRole" style="width: 100%">
            <el-option label="正职（主席/部长/负责人/社长）" :value="1" />
            <el-option label="副职（副主席/副部长/副社长）" :value="2" />
            <el-option label="团委副书记" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请理由" required>
          <el-input v-model="positionForm.reason" type="textarea" :rows="3" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="positionDialog = false">取消</el-button>
        <el-button type="primary" @click="submitPosition">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- 成立 / 解散申请 -->
    <el-dialog v-model="orgApplyDialog" title="发起组织申请" width="560px">
      <el-form :model="orgApplyForm" label-width="90px">
        <el-form-item label="申请类型" required>
          <el-radio-group v-model="orgApplyForm.applyType">
            <el-radio :value="1">成立组织</el-radio>
            <el-radio :value="2">解散组织</el-radio>
          </el-radio-group>
        </el-form-item>

        <template v-if="orgApplyForm.applyType === 1">
          <el-form-item label="组织名称" required>
            <el-input v-model="orgApplyForm.unitName" maxlength="100" />
          </el-form-item>
          <el-form-item label="组织类型" required>
            <el-radio-group v-model="orgApplyForm.unitType">
              <el-radio :value="1">社团</el-radio>
              <el-radio :value="2">学生会（部门）</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item v-if="orgApplyForm.unitType === 2" label="上级组织">
            <el-select v-model="orgApplyForm.parentId" clearable placeholder="成立部门时选择所属学生会" style="width: 100%">
              <el-option v-for="u in unionOptions" :key="u.id" :label="u.unitName" :value="u.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="指导老师">
            <el-input v-model="orgApplyForm.advisor" maxlength="50" />
          </el-form-item>
        </template>

        <template v-else>
          <el-form-item label="解散组织" required>
            <el-select v-model="orgApplyForm.targetUnitId" placeholder="只能选择你任正职的组织" style="width: 100%">
              <el-option v-for="o in leaderOrgs" :key="o.unitId" :label="o.unitName" :value="o.unitId" />
            </el-select>
          </el-form-item>
        </template>

        <el-form-item label="申请理由" required>
          <el-input v-model="orgApplyForm.reason" type="textarea" :rows="3" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="orgApplyDialog = false">取消</el-button>
        <el-button type="primary" @click="submitOrgApplyForm">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '../stores/user'
import {
  myOrgs, unitTree, submitOrgApply as submitOrgApplyApi, submitMemberApply,
  myOrgApplyPage, myMemberApplyPage,
} from '../api/org'

const store = useUserStore()
const canApply = computed(() => store.hasPerm('org:apply'))

const orgs = ref([])
const unionOptions = ref([])
const memberApplies = ref([])
const orgApplies = ref([])
const applyTab = ref('member')

const positionDialog = ref(false)
const positionTarget = ref(null)
const positionForm = reactive({ targetRole: 2, reason: '' })

const orgApplyDialog = ref(false)
const orgApplyForm = reactive({
  applyType: 1, unitName: '', unitType: 1, parentId: null, advisor: '', targetUnitId: null, reason: '',
})

const leaderOrgs = computed(() => orgs.value.filter((o) => o.myRole === 1))

/** 单级审批的进度映射：0待审批 → 停在第 2 步；1通过 / 2驳回 → 第 3 步（驳回显示 error） */
const stepActive = (status) => (status === 0 ? 1 : 3)

const loadOrgs = async () => {
  orgs.value = await myOrgs()
}

const loadApplies = async () => {
  const memberPageData = await myMemberApplyPage({ pageNum: 1, pageSize: 20 })
  memberApplies.value = memberPageData.records || []
  const orgPage = await myOrgApplyPage({ pageNum: 1, pageSize: 20 })
  orgApplies.value = orgPage.records || []
}

const openPositionApply = (org) => {
  positionTarget.value = org
  positionForm.targetRole = org.myRole === 1 ? 2 : 1
  positionForm.reason = ''
  positionDialog.value = true
}

const submitPosition = async () => {
  if (!positionForm.reason.trim()) {
    ElMessage.warning('请填写申请理由')
    return
  }
  await submitMemberApply({
    applyType: 2, unitId: positionTarget.value.unitId,
    targetRole: positionForm.targetRole, reason: positionForm.reason,
  })
  ElMessage.success('任职申请已提交，等待审批')
  positionDialog.value = false
  await loadApplies()
}

const openOrgApply = async () => {
  Object.assign(orgApplyForm, {
    applyType: 1, unitName: '', unitType: 1, parentId: null, advisor: '', targetUnitId: null, reason: '',
  })
  const tree = await unitTree()
  const flat = []
  const walk = (nodes) => nodes.forEach((n) => { flat.push(n); if (n.children?.length) walk(n.children) })
  walk(tree)
  unionOptions.value = flat.filter((n) => n.unitType === 2)
  orgApplyDialog.value = true
}

const submitOrgApplyForm = async () => {
  if (!orgApplyForm.reason.trim()) {
    ElMessage.warning('请填写申请理由')
    return
  }
  if (orgApplyForm.applyType === 1 && !orgApplyForm.unitName.trim()) {
    ElMessage.warning('请填写组织名称')
    return
  }
  if (orgApplyForm.applyType === 2 && !orgApplyForm.targetUnitId) {
    ElMessage.warning('请选择要解散的组织')
    return
  }
  const payload = orgApplyForm.applyType === 1
    ? {
        applyType: 1, unitType: orgApplyForm.unitType, unitName: orgApplyForm.unitName,
        parentId: orgApplyForm.unitType === 2 ? orgApplyForm.parentId : null,
        advisor: orgApplyForm.advisor, reason: orgApplyForm.reason,
      }
    : { applyType: 2, targetUnitId: orgApplyForm.targetUnitId, reason: orgApplyForm.reason }
  await submitOrgApplyApi(payload)
  ElMessage.success('申请已提交，等待院团委审批')
  orgApplyDialog.value = false
  await loadApplies()
}

onMounted(async () => {
  await loadOrgs()
  await loadApplies()
})
</script>

<style scoped>
.mt { margin-top: 12px; }
.add-btn { float: right; }
.org-card { margin-bottom: 12px; }
.org-title { font-weight: 600; margin-bottom: 8px; display: flex; align-items: center; gap: 6px; }
.org-line { color: #606266; font-size: 13px; margin-bottom: 4px; }
.tip { color: #909399; font-size: 13px; margin-bottom: 8px; }
</style>
