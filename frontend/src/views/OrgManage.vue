<template>
  <div class="page">
    <!--
      社团学生会管理（第 47 课改版）：树+面板 → "三入口下钻"。
        入口中心：🏛 团委 / 🎓 学生会 / 🎪 社团 三张卡（+管理者的待审批入口）
        分类页：团委/学生会=部门列表（增/改/解散/进详情管成员）；社团=社团卡片（点卡进详情）
        详情页：组织信息 + 成员表（添加/改身份/退出/删除）+ 编辑/解散/申请加入
      数据仍来自 unitTree()（roots 按 unit_type 分组，部门在 children），一次拉全、内存下钻。
    -->
    <el-breadcrumb separator="/" class="crumb">
      <el-breadcrumb-item>
        <!-- 非入口态时"组织管理"可点回入口中心；入口态就是当前页 -->
        <a v-if="view !== 'hub'" @click="backToHub">组织管理</a>
        <span v-else>组织管理</span>
      </el-breadcrumb-item>
      <el-breadcrumb-item v-if="view !== 'hub'">
        <a @click="backToHub">{{ catLabel || '审批中心' }}</a>
      </el-breadcrumb-item>
      <el-breadcrumb-item v-if="view === 'unit' && current">{{ current.unitName }}</el-breadcrumb-item>
    </el-breadcrumb>

    <!-- ============ ①入口中心 ============ -->
    <template v-if="view === 'hub'">
      <el-row :gutter="16">
        <el-col :span="6" v-for="c in hubCards" :key="c.type">
          <el-card shadow="hover" class="hub-card" @click="openCategory(c.type)">
            <div class="hub-icon">{{ c.icon }}</div>
            <div class="hub-name">{{ c.name }}</div>
            <div class="hub-count">{{ c.unitCount }} 个组织 · {{ c.memberCount }} 名成员</div>
            <div class="hub-desc">{{ c.desc }}</div>
          </el-card>
        </el-col>
        <el-col v-if="canManageMembers" :span="6">
          <el-card shadow="hover" class="hub-card audit" @click="goAudit">
            <div class="hub-icon">📋</div>
            <div class="hub-name">待我审批</div>
            <div class="hub-count">
              <el-badge :value="auditCount" :hidden="auditCount === 0" :max="99">
                <span class="hub-desc">组织入社/任职/成立/解散申请</span>
              </el-badge>
            </div>
          </el-card>
        </el-col>
      </el-row>
    </template>

    <!-- ============ ②分类页 ============ -->
    <template v-else-if="view === 'cat'">
      <div class="toolbar">
        <!-- 第 47 课补丁：分类页补返回按钮（详情/审批层本就有，唯独这层只能点面包屑） -->
        <el-button link @click="backToHub">← 返回</el-button>
        <span class="cat-title">{{ catIcon }} {{ catLabel }}</span>
        <el-input v-model="catKeyword" placeholder="名称搜索" clearable style="width: 180px" />
        <el-button v-if="canManage" type="success" @click="openUnitDialog()">
          {{ catType === 1 ? '新建社团' : '新建部门' }}
        </el-button>
      </div>

      <!-- 社团：卡片墙 -->
      <div v-if="catType === 1" class="card-grid">
        <el-card v-for="u in filteredCatUnits" :key="u.id" shadow="hover" class="org-card" @click="openUnit(u)">
          <div class="org-name">🎪 {{ u.unitName }}</div>
          <div class="org-meta">编号 {{ u.unitCode }} · 负责人 {{ u.leaderNames || '暂无' }}</div>
          <div class="org-meta">{{ u.collegeName }} · 在册 {{ u.memberCount }} 人 · {{ u.statusText }}</div>
          <div class="org-desc">{{ u.description || '暂无简介' }}</div>
          <div class="org-actions" v-if="canManage" @click.stop>
            <el-button link type="primary" size="small" @click="openUnitDialog(u)">编辑</el-button>
            <el-button v-if="u.status === 1" link type="danger" size="small" @click="handleDissolve(u)">解散</el-button>
          </div>
        </el-card>
        <el-empty v-if="!filteredCatUnits.length" description="该分类下暂无组织" style="grid-column: 1 / -1" />
      </div>

      <!-- 团委/学生会：顶层组织卡 + 部门表格 -->
      <template v-else>
        <el-card v-for="root in catRoots" :key="root.id" shadow="never" class="root-card">
          <div class="root-head" @click="openUnit(root)">
            <span class="org-name">{{ catIcon }} {{ root.unitName }}
              <el-tag size="small" type="info">本体 · 在册 {{ root.memberCount }} 人</el-tag>
            </span>
            <span class="org-meta">{{ root.leaderNames || '负责人暂无' }} · {{ root.collegeName }}</span>
          </div>
          <el-table :data="childrenOf(root)" size="small" border>
            <el-table-column prop="unitName" label="部门" min-width="140">
              <template #default="{ row }"><a class="link" @click="openUnit(row)">{{ row.unitName }}</a></template>
            </el-table-column>
            <el-table-column prop="unitCode" label="编号" width="150" />
            <el-table-column prop="leaderNames" label="负责人" min-width="120">
              <template #default="{ row }">{{ row.leaderNames || '暂无' }}</template>
            </el-table-column>
            <el-table-column prop="memberCount" label="在册" width="70" />
            <el-table-column prop="statusText" label="状态" width="80" />
            <el-table-column v-if="canManage" label="操作" width="200" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="openUnit(row)">管理</el-button>
                <el-button link type="primary" size="small" @click="openUnitDialog(row)">编辑</el-button>
                <el-button v-if="row.status === 1" link type="danger" size="small" @click="handleDissolve(row)">解散</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
        <el-empty v-if="!catRoots.length" description="还没有对应组织——顶层组织由学生发起「成立申请」、院团委审批后建档" />
      </template>
    </template>

    <!-- ============ ③单位详情（信息+成员管理） ============ -->
    <template v-else-if="view === 'unit' && current">
      <div class="toolbar">
        <el-button link @click="backToCategory">← 返回{{ catLabel }}</el-button>
      </div>
      <el-card shadow="never">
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
          <el-descriptions-item label="简介" :span="3">{{ current.description || '暂无' }}</el-descriptions-item>
        </el-descriptions>

        <div class="toolbar detail-actions">
          <el-button v-if="canApply" type="primary" @click="openJoinDialog">申请加入</el-button>
          <el-button v-if="canManageMembers" @click="openMemberDialog">添加成员</el-button>
          <el-button v-if="canManage" @click="openUnitDialog(current)">编辑信息</el-button>
          <el-button v-if="canManage && current.status === 1" type="danger" plain @click="handleDissolve(current)">解散组织</el-button>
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
    </template>

    <!-- ============ ④审批中心 ============ -->
    <template v-else-if="view === 'audit'">
      <div class="toolbar">
        <el-button link @click="backToHub">← 返回入口</el-button>
        <el-button type="primary" link @click="loadAudit">刷新</el-button>
      </div>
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
    </template>

    <!-- 新建/编辑组织（分类页决定类型与父级语境；编辑只改可改字段） -->
    <el-dialog v-model="unitDialog" :title="unitDialogTitle" width="560px">
      <el-form :model="unitForm" label-width="90px">
        <el-form-item label="名称" required>
          <el-input v-model="unitForm.unitName" maxlength="100" />
        </el-form-item>
        <el-form-item v-if="!unitForm.id && catType !== 1 && catRoots.length" label="上级组织" required>
          <el-select v-model="unitForm.parentId" style="width: 100%" placeholder="部门必须挂在某个组织下">
            <el-option v-for="r in catRoots" :key="r.id" :label="r.unitName" :value="r.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="指导老师">
          <el-input v-model="unitForm.advisor" maxlength="50" />
        </el-form-item>
        <el-form-item label="成立日期">
          <el-date-picker v-model="unitForm.foundedDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="简介">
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
const canManage = computed(() => store.hasPerm('org:manage'))
const canManageMembers = computed(() => store.hasPerm('org:member:manage'))
const canApply = computed(() => store.hasPerm('org:apply'))

const ROLE_OPTIONS = [
  { value: 1, label: '正职（主席/部长/负责人/社长）' },
  { value: 2, label: '副职（副主席/副部长/副社长）' },
  { value: 3, label: '团委副书记' },
  { value: 4, label: '干事' },
  { value: 5, label: '成员' },
]

// ===== 视图状态机：hub → cat(type) → unit(id)；audit 从 hub 进出 =====
const view = ref('hub')
const catType = ref(1)
const catKeyword = ref('')
const current = ref(null)

const CAT_META = {
  3: { icon: '🏛', name: '团委', desc: '团员发展、推优入党，统领学生会' },
  2: { icon: '🎓', name: '学生会', desc: '学生自治组织与各部门' },
  1: { icon: '🎪', name: '社团', desc: '兴趣与专业类学生团体' },
}
const catLabel = computed(() => (view.value === 'audit' ? '审批中心' : CAT_META[catType.value].name))
const catIcon = computed(() => CAT_META[catType.value]?.icon || '')

const tree = ref([])
const flat = ref([])

const flatten = (nodes, out = []) => {
  nodes.forEach((n) => {
    out.push(n)
    if (n.children?.length) flatten(n.children, out)
  })
  return out
}

const loadTree = async () => {
  tree.value = await unitTree()
  flat.value = flatten(tree.value)
}

// hub 三卡的统计（成员数=各组织 memberCount 求和；解散的组织 status≠1 不计）
const catUnitsOf = (type) => flat.value.filter((u) => u.unitType === type && u.status === 1)
const hubCards = computed(() => [3, 2, 1].map((type) => ({
  type,
  ...CAT_META[type],
  unitCount: catUnitsOf(type).length,
  memberCount: catUnitsOf(type).reduce((s, u) => s + (u.memberCount || 0), 0),
})))

const catRoots = computed(() => tree.value.filter((n) => n.unitType === catType.value))
const catUnits = computed(() => {
  // 社团分类：平铺卡片；团委/学生会分类：根卡片 + 部门表格（各自渲染）
  const list = catType.value === 1 ? catUnitsOf(1) : []
  return list
})
const filteredCatUnits = computed(() => {
  const kw = catKeyword.value.trim()
  return kw ? catUnits.value.filter((u) => u.unitName.includes(kw)) : catUnits.value
})
const childrenOf = (root) => {
  const kw = catKeyword.value.trim()
  const kids = root.children || []
  return kw ? kids.filter((u) => u.unitName.includes(kw)) : kids
}

const openCategory = (type) => { catType.value = type; catKeyword.value = ''; view.value = 'cat' }
const backToHub = () => { view.value = 'hub'; current.value = null }
const backToCategory = () => { view.value = 'cat' }

const openUnit = async (u) => {
  if (!u?.id) return
  if (u.id === current.value?.id && view.value === 'unit') return
  current.value = await unitDetail(u.id)
  memberQuery.pageNum = 1
  view.value = 'unit'
  await loadMembers()
}

// ===== 成员管理 =====
const members = ref([])
const memberTotal = ref(0)
const memberLoading = ref(false)
const memberQuery = reactive({ pageNum: 1, pageSize: 10 })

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

// ===== 组织新建/编辑（类型与父级由分类语境决定，弹窗不再让选类型——防选错类别）=====
const unitDialog = ref(false)
const unitForm = reactive({ id: null, unitName: '', unitType: 1, parentId: null, advisor: '', foundedDate: null, description: '' })
const unitDialogTitle = computed(() => {
  if (unitForm.id) return '编辑组织信息'
  return catType.value === 1 ? '新建社团' : `新建${CAT_META[catType.value].name}部门`
})

const openUnitDialog = (row) => {
  Object.assign(unitForm, {
    id: row?.id || null,
    unitName: row?.unitName || '',
    unitType: row?.unitType ?? catType.value,
    parentId: row?.parentId ?? (catType.value === 1 ? null : (catRoots.value.length === 1 ? catRoots.value[0].id : null)),
    advisor: row?.advisor || '',
    foundedDate: row?.foundedDate || null,
    description: row?.description ?? '',
  })
  unitDialog.value = true
}

const submitUnit = async () => {
  if (!unitForm.unitName.trim()) { ElMessage.warning('请填写名称'); return }
  if (!unitForm.id && catType.value !== 1 && !unitForm.parentId && catRoots.value.length) {
    ElMessage.warning('部门需要选择上级组织'); return
  }
  if (unitForm.id) {
    await updateUnit(unitForm.id, {
      unitName: unitForm.unitName, unitType: unitForm.unitType,
      advisor: unitForm.advisor, foundedDate: unitForm.foundedDate, description: unitForm.description,
    })
    ElMessage.success('已保存')
  } else {
    await createUnit({
      unitName: unitForm.unitName, unitType: catType.value, parentId: unitForm.parentId || null,
      advisor: unitForm.advisor, foundedDate: unitForm.foundedDate, description: unitForm.description,
    })
    ElMessage.success('组织已创建')
  }
  unitDialog.value = false
  const curId = current.value?.id
  await loadTree()
  if (unitForm.id && curId === unitForm.id) await openUnit({ id: curId })
}

const handleDissolve = async (u) => {
  await ElMessageBox.confirm(`确定解散「${u.unitName}」？在册成员将全部置为已退出。`, '解散组织', { type: 'warning' })
  await dissolveUnit(u.id)
  ElMessage.success('已解散')
  await loadTree()
  if (current.value?.id === u.id) { current.value = null; view.value = 'cat' }
}

// ===== 申请加入（学生） =====
const joinDialog = ref(false)
const joinReason = ref('')
const openJoinDialog = () => { joinReason.value = ''; joinDialog.value = true }
const submitJoin = async () => {
  if (!joinReason.value.trim()) { ElMessage.warning('请填写申请理由'); return }
  await submitMemberApply({ applyType: 1, unitId: current.value.id, reason: joinReason.value })
  ElMessage.success('申请已提交，等待审批')
  joinDialog.value = false
}

// ===== 成员添加/改身份/退出/删除 =====
const memberDialog = ref(false)
const memberForm = reactive({ studentId: null, memberRole: 5 })
const studentOptions = ref([])
const searchStudents = async (kw) => {
  if (!kw) { studentOptions.value = []; return }
  const data = await pageStudents({ keyword: kw, pageNum: 1, pageSize: 20 })
  studentOptions.value = data.records || []
}
const openMemberDialog = () => {
  memberForm.studentId = null; memberForm.memberRole = 5; studentOptions.value = []
  memberDialog.value = true
}
const submitMember = async () => {
  if (!memberForm.studentId) { ElMessage.warning('请选择学生'); return }
  await addMember(current.value.id, { studentId: memberForm.studentId, memberRole: memberForm.memberRole })
  ElMessage.success('已添加成员')
  memberDialog.value = false
  await loadMembers()
  current.value = await unitDetail(current.value.id)
}

const editDialog = ref(false)
const editRow = ref(null)
const editRole = ref(5)
const openMemberEdit = (row) => { editRow.value = row; editRole.value = row.memberRole; editDialog.value = true }
const submitEditRole = async () => {
  await updateMember(editRow.value.id, { memberRole: editRole.value })
  ElMessage.success('已修改身份')
  editDialog.value = false
  await loadMembers()
  current.value = await unitDetail(current.value.id)
}
const quitMember = async (row) => {
  await ElMessageBox.confirm(`确定将「${row.studentName}」置为已退出？`, '置退出', { type: 'warning' })
  await updateMember(row.id, { status: 2 })
  ElMessage.success('已置退出')
  await loadMembers()
}
const removeMember = async (row) => {
  await ElMessageBox.confirm('确定删除该成员记录？（纠正误录用，正常退出请用置退出）', '删除成员', { type: 'warning' })
  await deleteMember(row.id)
  ElMessage.success('已删除')
  await loadMembers()
}

// ===== 审批 =====
const auditOrgApplies = ref([])
const auditMemberApplies = ref([])
const auditLoading = ref(false)
const auditCount = computed(() =>
  auditOrgApplies.value.filter((r) => r.status === 0).length + auditMemberApplies.value.filter((r) => r.status === 0).length)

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
const goAudit = async () => { view.value = 'audit'; await loadAudit() }

const askOpinion = async (title) => {
  try {
    const { value } = await ElMessageBox.prompt('请填写意见（申请人可见）', title, {
      inputPlaceholder: '驳回意见（必填）',
      inputValidator: (v) => (v && v.trim() ? true : '意见不能为空'),
    })
    return value
  } catch (e) { return null }
}
const approveOrg = async (row) => {
  await ElMessageBox.confirm(`确定通过该${row.applyTypeText}申请？`, '审批', { type: 'warning' })
  await approveOrgApply(row.id)
  ElMessage.success('已通过')
  await loadAudit(); await loadTree()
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
.crumb { margin-bottom: 14px; }
.toolbar { display: flex; gap: 10px; align-items: center; margin-bottom: 12px; }
.cat-title { font-weight: 700; font-size: 15px; margin-right: auto; }
.hub-card { cursor: pointer; text-align: center; min-height: 150px; }
.hub-icon { font-size: 30px; }
.hub-name { font-weight: 700; margin: 6px 0 2px; }
.hub-count { color: #409eff; font-size: 13px; }
.hub-desc { color: #909399; font-size: 12px; margin-top: 6px; }
.card-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 14px; }
.org-card { cursor: pointer; }
.org-name { font-weight: 700; margin-bottom: 6px; }
.org-meta { color: #909399; font-size: 12px; line-height: 1.7; }
.org-desc { margin-top: 6px; font-size: 13px; color: #606266; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.org-actions { margin-top: 6px; }
.root-card { margin-bottom: 14px; }
.root-head { display: flex; justify-content: space-between; align-items: center; cursor: pointer; margin-bottom: 10px; }
.link { color: #409eff; cursor: pointer; }
.detail-actions { margin-top: 12px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.tip { color: #909399; font-size: 13px; margin-bottom: 8px; }
</style>
