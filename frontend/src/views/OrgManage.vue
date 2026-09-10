<template>
  <div class="page">
    <el-tabs v-model="tab" @tab-change="onTabChange">
      <!-- ① 组织架构：左树右详情 + 成员 -->
      <el-tab-pane label="组织架构" name="tree">
        <el-row :gutter="12">
          <el-col :span="8">
            <el-card shadow="never">
              <template #header>
                <span>组织树</span>
                <el-button v-if="canManage" type="primary" link class="add-btn" @click="openUnitDialog()">新建组织</el-button>
              </template>
              <el-tree :data="tree" node-key="id" :props="{ label: 'unitName', children: 'children' }"
                       default-expand-all highlight-current :expand-on-click-node="false" @node-click="onSelectUnit">
                <template #default="{ data }">
                  <span class="node">
                    {{ data.unitName }}
                    <el-tag size="small" :type="data.unitType === 1 ? 'success' : 'warning'">{{ data.unitTypeText }}</el-tag>
                  </span>
                </template>
              </el-tree>
            </el-card>
          </el-col>

          <el-col :span="16">
            <el-card v-if="current" shadow="never">
              <el-descriptions :column="3" border size="small">
                <el-descriptions-item label="名称">{{ current.unitName }}</el-descriptions-item>
                <el-descriptions-item label="编号">{{ current.unitCode }}</el-descriptions-item>
                <el-descriptions-item label="类型">{{ current.unitTypeText }}</el-descriptions-item>
                <el-descriptions-item label="挂靠学院">{{ current.collegeName }}</el-descriptions-item>
                <el-descriptions-item label="指导老师">{{ current.advisor || '-' }}</el-descriptions-item>
                <el-descriptions-item label="负责人">{{ current.leaderNames || '暂无' }}</el-descriptions-item>
                <el-descriptions-item label="在册人数">{{ current.memberCount }}</el-descriptions-item>
                <el-descriptions-item label="状态">{{ current.statusText }}</el-descriptions-item>
                <el-descriptions-item label="成立日期">{{ current.foundedDate || '-' }}</el-descriptions-item>
              </el-descriptions>

              <div class="toolbar">
                <el-button v-if="canApply" type="primary" @click="openJoinDialog">申请加入</el-button>
                <el-button v-if="canManageMembers" @click="openMemberDialog">添加成员</el-button>
                <el-button v-if="canManage" @click="openUnitDialog(current)">编辑组织</el-button>
                <el-button v-if="canManage" type="danger" plain @click="handleDissolve">解散组织</el-button>
              </div>

              <el-table :data="members" border stripe size="small" v-loading="memberLoading">
                <el-table-column prop="studentName" label="姓名" width="90" />
                <el-table-column prop="studentNo" label="学号" width="120" />
                <el-table-column prop="className" label="班级" min-width="150" />
                <el-table-column prop="memberRoleText" label="身份" width="100" />
                <el-table-column prop="joinDate" label="加入日期" width="110" />
                <el-table-column prop="statusText" label="状态" width="80" />
                <el-table-column v-if="canManageMembers" label="操作" width="190" fixed="right">
                  <template #default="{ row }">
                    <el-button link type="primary" @click="openMemberEdit(row)">改身份</el-button>
                    <el-button v-if="row.status === 1" link type="warning" @click="quitMember(row)">置退出</el-button>
                    <el-button link type="danger" @click="removeMember(row)">删除</el-button>
                  </template>
                </el-table-column>
              </el-table>
              <el-pagination class="pager" background layout="total, prev, pager, next" :total="memberTotal"
                             v-model:current-page="memberQuery.pageNum" :page-size="memberQuery.pageSize"
                             @current-change="loadMembers" />
            </el-card>
            <el-empty v-else description="请选择左侧组织" />
          </el-col>
        </el-row>
      </el-tab-pane>

      <!-- ② 待我审批 -->
      <el-tab-pane v-if="canManageMembers" label="待我审批" name="audit">
        <el-divider content-position="left">组织成立/解散申请（院团委书记/院长审批）</el-divider>
        <el-table :data="auditOrgApplies" border stripe size="small" v-loading="auditLoading">
          <el-table-column prop="applyTypeText" label="类型" width="80" />
          <el-table-column label="组织" min-width="150">
            <template #default="{ row }">{{ row.unitName || row.targetUnitName }}</template>
          </el-table-column>
          <el-table-column prop="applicantName" label="申请人" width="100" />
          <el-table-column prop="collegeName" label="学院" width="120" />
          <el-table-column prop="reason" label="理由" min-width="160" show-overflow-tooltip />
          <el-table-column prop="statusText" label="状态" width="90" />
          <el-table-column prop="applyTime" label="申请时间" width="160" />
          <el-table-column label="操作" width="140" fixed="right">
            <template #default="{ row }">
              <el-button link type="success" :disabled="row.status !== 0" @click="approveOrg(row)">通过</el-button>
              <el-button link type="danger" :disabled="row.status !== 0" @click="rejectOrg(row)">驳回</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-divider content-position="left">入社/任职申请（组织管理身份或院级审批）</el-divider>
        <el-table :data="auditMemberApplies" border stripe size="small" v-loading="auditLoading">
          <el-table-column prop="applyTypeText" label="类型" width="80" />
          <el-table-column prop="unitName" label="组织" min-width="150" />
          <el-table-column prop="studentName" label="申请人" width="100" />
          <el-table-column prop="targetRoleText" label="目标身份" width="110" />
          <el-table-column prop="reason" label="理由" min-width="160" show-overflow-tooltip />
          <el-table-column prop="statusText" label="状态" width="90" />
          <el-table-column prop="applyTime" label="申请时间" width="160" />
          <el-table-column label="操作" width="140" fixed="right">
            <template #default="{ row }">
              <el-button link type="success" :disabled="row.status !== 0" @click="approveMember(row)">通过</el-button>
              <el-button link type="danger" :disabled="row.status !== 0" @click="rejectMember(row)">驳回</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- 新建/编辑组织 -->
    <el-dialog v-model="unitDialog" :title="unitForm.id ? '编辑组织' : '新建组织'" width="560px">
      <el-form :model="unitForm" label-width="90px">
        <el-form-item label="组织名称" required>
          <el-input v-model="unitForm.unitName" maxlength="100" />
        </el-form-item>
        <el-form-item v-if="!unitForm.id" label="类型" required>
          <el-radio-group v-model="unitForm.unitType">
            <el-radio :value="1">社团</el-radio>
            <el-radio :value="2">学生会</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="!unitForm.id" label="上级组织">
          <el-select v-model="unitForm.parentId" clearable placeholder="不选=顶层（部门请挂到学生会下）" style="width: 100%">
            <el-option v-for="u in unionOptions" :key="u.id" :label="u.unitName" :value="u.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="指导老师">
          <el-input v-model="unitForm.advisor" maxlength="50" />
        </el-form-item>
        <el-form-item label="成立日期">
          <el-date-picker v-model="unitForm.foundedDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="组织简介">
          <el-input v-model="unitForm.description" type="textarea" :rows="3" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="unitDialog = false">取消</el-button>
        <el-button type="primary" @click="submitUnit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 申请加入 -->
    <el-dialog v-model="joinDialog" title="申请加入组织" width="460px">
      <p class="tip">目标组织：{{ current?.unitName }}（提交后由该组织管理身份审批）</p>
      <el-input v-model="joinReason" type="textarea" :rows="3" maxlength="500" placeholder="申请理由（必填）" />
      <template #footer>
        <el-button @click="joinDialog = false">取消</el-button>
        <el-button type="primary" @click="submitJoin">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- 添加成员 -->
    <el-dialog v-model="memberDialog" title="添加成员" width="520px">
      <el-form label-width="80px">
        <el-form-item label="学生" required>
          <el-select v-model="memberForm.studentId" filterable remote :remote-method="searchStudents"
                     placeholder="输入姓名搜索学生" style="width: 100%">
            <el-option v-for="s in studentOptions" :key="s.id"
                       :label="`${s.name}（${s.studentNo || '无学号'}）`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="身份" required>
          <el-select v-model="memberForm.memberRole" style="width: 100%">
            <el-option v-for="r in ROLE_OPTIONS" :key="r.value" :label="r.label" :value="r.value" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="memberDialog = false">取消</el-button>
        <el-button type="primary" @click="submitMember">保存</el-button>
      </template>
    </el-dialog>

    <!-- 改身份 -->
    <el-dialog v-model="editDialog" title="修改成员身份" width="440px">
      <el-form label-width="80px">
        <el-form-item label="学生">{{ editRow?.studentName }}</el-form-item>
        <el-form-item label="身份" required>
          <el-select v-model="editRole" style="width: 100%">
            <el-option v-for="r in ROLE_OPTIONS" :key="r.value" :label="r.label" :value="r.value" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDialog = false">取消</el-button>
        <el-button type="primary" @click="submitEditRole">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '../stores/user'
import { pageStudents } from '../api/student'
import {
  unitTree, unitDetail, createUnit, updateUnit, dissolveUnit,
  memberPage, addMember, updateMember, deleteMember,
  submitMemberApply, auditOrgApplyPage, approveOrgApply, rejectOrgApply,
  auditMemberApplyPage, approveMemberApply, rejectMemberApply,
} from '../api/org'

const store = useUserStore()

// 权限：管理组织 / 管理成员 / 提交申请（学生端只有 org:apply，看到的就是"树 + 申请加入"）
const canManage = computed(() => store.hasPerm('org:manage'))
const canManageMembers = computed(() => store.hasPerm('org:member:manage'))
const canApply = computed(() => store.hasPerm('org:apply'))

// 身份称谓不落库，这里只提供 rank（正/副）选项，具体称谓由组织语境决定
const ROLE_OPTIONS = [
  { value: 1, label: '正职（主席/部长/负责人/社长）' },
  { value: 2, label: '副职（副主席/副部长/副社长）' },
  { value: 3, label: '团委副书记' },
  { value: 4, label: '干事' },
  { value: 5, label: '成员' },
]

const tab = ref('tree')
const tree = ref([])
const unionOptions = ref([])
const current = ref(null)

const members = ref([])
const memberTotal = ref(0)
const memberLoading = ref(false)
const memberQuery = reactive({ pageNum: 1, pageSize: 10 })

const auditOrgApplies = ref([])
const auditMemberApplies = ref([])
const auditLoading = ref(false)

const unitDialog = ref(false)
const unitForm = reactive({ id: null, unitName: '', unitType: 1, parentId: null, advisor: '', foundedDate: null, description: '' })

const joinDialog = ref(false)
const joinReason = ref('')

const memberDialog = ref(false)
const memberForm = reactive({ studentId: null, memberRole: 5 })
const studentOptions = ref([])

const editDialog = ref(false)
const editRow = ref(null)
const editRole = ref(5)

const flatten = (nodes, out = []) => {
  nodes.forEach((n) => {
    out.push(n)
    if (n.children?.length) flatten(n.children, out)
  })
  return out
}

const loadTree = async () => {
  tree.value = await unitTree()
  unionOptions.value = flatten(tree.value).filter((n) => n.unitType === 2)
}

const onSelectUnit = async (data) => {
  if (!data?.id) return
  current.value = await unitDetail(data.id)
  memberQuery.pageNum = 1
  await loadMembers()
}

const loadMembers = async () => {
  if (!current.value) return
  memberLoading.value = true
  try {
    const data = await memberPage(current.value.id, memberQuery)
    members.value = data.records || []
    memberTotal.value = data.total || 0
  } finally {
    memberLoading.value = false
  }
}

const openUnitDialog = (row) => {
  Object.assign(unitForm, {
    id: row?.id || null,
    unitName: row?.unitName || '',
    unitType: row?.unitType || 1,
    parentId: row?.parentId || null,
    advisor: row?.advisor || '',
    foundedDate: row?.foundedDate || null,
    description: '',
  })
  unitDialog.value = true
}

const submitUnit = async () => {
  if (!unitForm.unitName.trim()) {
    ElMessage.warning('请填写组织名称')
    return
  }
  if (unitForm.id) {
    await updateUnit(unitForm.id, {
      unitName: unitForm.unitName, unitType: unitForm.unitType,
      advisor: unitForm.advisor, foundedDate: unitForm.foundedDate, description: unitForm.description,
    })
    ElMessage.success('已保存')
  } else {
    await createUnit({
      unitName: unitForm.unitName, unitType: unitForm.unitType, parentId: unitForm.parentId || null,
      advisor: unitForm.advisor, foundedDate: unitForm.foundedDate, description: unitForm.description,
    })
    ElMessage.success('组织已创建')
  }
  unitDialog.value = false
  await loadTree()
  if (unitForm.id && current.value?.id === unitForm.id) await onSelectUnit({ id: unitForm.id })
}

const handleDissolve = async () => {
  await ElMessageBox.confirm(
    `确定解散「${current.value.unitName}」？在册成员将全部置为已退出。`, '解散组织', { type: 'warning' },
  )
  await dissolveUnit(current.value.id)
  ElMessage.success('已解散')
  const id = current.value.id
  await loadTree()
  current.value = null
  members.value = []
  void id
}

const openJoinDialog = () => {
  joinReason.value = ''
  joinDialog.value = true
}

const submitJoin = async () => {
  if (!joinReason.value.trim()) {
    ElMessage.warning('请填写申请理由')
    return
  }
  await submitMemberApply({ applyType: 1, unitId: current.value.id, reason: joinReason.value })
  ElMessage.success('申请已提交，等待审批')
  joinDialog.value = false
}

const searchStudents = async (kw) => {
  if (!kw) {
    studentOptions.value = []
    return
  }
  const data = await pageStudents({ keyword: kw, pageNum: 1, pageSize: 20 })
  studentOptions.value = data.records || []
}

const openMemberDialog = () => {
  memberForm.studentId = null
  memberForm.memberRole = 5
  studentOptions.value = []
  memberDialog.value = true
}

const submitMember = async () => {
  if (!memberForm.studentId) {
    ElMessage.warning('请选择学生')
    return
  }
  await addMember(current.value.id, { studentId: memberForm.studentId, memberRole: memberForm.memberRole })
  ElMessage.success('已添加成员')
  memberDialog.value = false
  await loadMembers()
  await onSelectUnit({ id: current.value.id })
}

const openMemberEdit = (row) => {
  editRow.value = row
  editRole.value = row.memberRole
  editDialog.value = true
}

const submitEditRole = async () => {
  await updateMember(editRow.value.id, { memberRole: editRole.value })
  ElMessage.success('已修改身份')
  editDialog.value = false
  await loadMembers()
  await onSelectUnit({ id: current.value.id })
}

const quitMember = async (row) => {
  await ElMessageBox.confirm(`确定将「${row.studentName}」置为已退出？`, '置退出', { type: 'warning' })
  await updateMember(row.id, { status: 2 })
  ElMessage.success('已置退出')
  await loadMembers()
}

const removeMember = async (row) => {
  await ElMessageBox.confirm(`确定删除「${row.studentName}」的成员记录？（纠正误录用，正常退出请用置退出）`, '删除成员', { type: 'warning' })
  await deleteMember(row.id)
  ElMessage.success('已删除')
  await loadMembers()
}

// ===== 审批 =====

const loadAudit = async () => {
  if (!canManageMembers.value) return
  auditLoading.value = true
  try {
    const orgPage = await auditOrgApplyPage({ status: 0, pageNum: 1, pageSize: 20 })
    auditOrgApplies.value = orgPage.records || []
    const memberPageData = await auditMemberApplyPage({ status: 0, pageNum: 1, pageSize: 20 })
    auditMemberApplies.value = memberPageData.records || []
  } finally {
    auditLoading.value = false
  }
}

const onTabChange = (name) => {
  if (name === 'audit') loadAudit()
}

const askOpinion = async (title) => {
  try {
    const { value } = await ElMessageBox.prompt('请填写意见（申请人可见）', title, {
      inputPlaceholder: '驳回意见（必填）',
      inputValidator: (v) => (v && v.trim() ? true : '意见不能为空'),
    })
    return value
  } catch (e) {
    return null
  }
}

const approveOrg = async (row) => {
  await ElMessageBox.confirm(`确定通过该${row.applyTypeText}申请？`, '审批', { type: 'warning' })
  await approveOrgApply(row.id)
  ElMessage.success('已通过')
  await loadAudit()
  await loadTree()
}

const rejectOrg = async (row) => {
  const opinion = await askOpinion('驳回组织申请')
  if (!opinion) return
  await rejectOrgApply(row.id, { opinion })
  ElMessage.success('已驳回')
  await loadAudit()
}

const approveMember = async (row) => {
  await ElMessageBox.confirm(`确定通过「${row.studentName}」的${row.applyTypeText}申请？`, '审批', { type: 'warning' })
  await approveMemberApply(row.id)
  ElMessage.success('已通过')
  await loadAudit()
  if (current.value) await loadMembers()
}

const rejectMember = async (row) => {
  const opinion = await askOpinion('驳回成员申请')
  if (!opinion) return
  await rejectMemberApply(row.id, { opinion })
  ElMessage.success('已驳回')
  await loadAudit()
}

onMounted(async () => {
  await loadTree()
  if (canManageMembers.value) await loadAudit()
})
</script>

<style scoped>
.add-btn { float: right; }
.node { display: inline-flex; align-items: center; gap: 6px; }
.toolbar { margin-top: 12px; display: flex; gap: 8px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.tip { color: #909399; font-size: 13px; margin-bottom: 8px; }
</style>
