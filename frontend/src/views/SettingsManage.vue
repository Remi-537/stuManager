<template>
  <div class="page">
    <!--
      系统设置（管理员）：把散落在后端的三类"系统级配置"收进一页——
        ① 数据字典：类型 + 项 两级联动（左选类型、右管该类型的字典项）
        ② 参数配置：sys_config 键值对（请假天数上限等业务参数）
        ③ 操作日志：AOP 记录的写操作流水（只读）
      入口只对持有 system:dict:list 的 admin 可见（Layout 菜单同口径）；
      页内按钮按各自的 add/update/delete 权限点控制。
    -->
    <el-tabs v-model="activeTab" @tab-change="onTabChange">
      <!-- ==================== ① 数据字典 ==================== -->
      <el-tab-pane label="数据字典" name="dict">
        <el-row :gutter="16">
          <el-col :span="10">
            <div class="toolbar">
              <el-input v-model="typeQuery.keyword" placeholder="名称/编码" clearable style="width: 170px"
                        @keyup.enter="loadTypes" />
              <el-button type="primary" @click="loadTypes">查询</el-button>
              <el-button v-if="store.hasPerm('system:dict:add')" type="success" @click="openTypeDialog()">新增类型</el-button>
            </div>
            <el-table :data="types" v-loading="typeLoading" highlight-current-row size="small"
                      @current-change="onTypePick">
              <el-table-column prop="dictName" label="名称" min-width="110" show-overflow-tooltip />
              <el-table-column prop="dictCode" label="编码" min-width="130" show-overflow-tooltip />
              <el-table-column prop="status" label="状态" width="70">
                <template #default="{ row }">
                  <el-tag :type="row.status === 0 ? 'success' : 'info'" size="small">{{ row.status === 0 ? '正常' : '停用' }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="120">
                <template #default="{ row }">
                  <el-button v-if="store.hasPerm('system:dict:update')" link type="primary" size="small" @click="openTypeDialog(row)">编辑</el-button>
                  <el-button v-if="store.hasPerm('system:dict:delete')" link type="danger" size="small" @click="removeType(row)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
            <el-pagination class="pager" layout="total, prev, pager, next" :total="typeTotal"
                           v-model:current-page="typeQuery.pageNum" :page-size="typeQuery.pageSize" @current-change="loadTypes" />
          </el-col>
          <el-col :span="14">
            <div class="toolbar">
              <span class="hint">{{ currentType ? `字典项：${currentType.dictName}（${currentType.dictCode}）` : '← 先选择左侧字典类型' }}</span>
              <el-input v-if="currentType" v-model="dataQuery.keyword" placeholder="标签搜索" clearable style="width: 140px"
                        @keyup.enter="loadData" />
              <el-button v-if="currentType && store.hasPerm('system:dict:add')" type="success" @click="openDataDialog()">新增字典项</el-button>
            </div>
            <el-table :data="datas" v-loading="dataLoading" size="small">
              <el-table-column prop="sort" label="排序" width="60" />
              <el-table-column prop="dictLabel" label="标签" min-width="110" show-overflow-tooltip />
              <el-table-column prop="dictValue" label="值" min-width="90" show-overflow-tooltip />
              <el-table-column prop="status" label="状态" width="70">
                <template #default="{ row }">
                  <el-tag :type="row.status === 0 ? 'success' : 'info'" size="small">{{ row.status === 0 ? '正常' : '停用' }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="120">
                <template #default="{ row }">
                  <el-button v-if="store.hasPerm('system:dict:update')" link type="primary" size="small" @click="openDataDialog(row)">编辑</el-button>
                  <el-button v-if="store.hasPerm('system:dict:delete')" link type="danger" size="small" @click="removeData(row)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
            <el-pagination class="pager" layout="total, prev, pager, next" :total="dataTotal"
                           v-model:current-page="dataQuery.pageNum" :page-size="dataQuery.pageSize" @current-change="loadData" />
          </el-col>
        </el-row>
      </el-tab-pane>

      <!-- ==================== ② 参数配置 ==================== -->
      <el-tab-pane label="参数配置" name="config">
        <div class="toolbar">
          <el-input v-model="configQuery.keyword" placeholder="键/名称/备注" clearable style="width: 200px"
                    @keyup.enter="loadConfigs" />
          <el-button type="primary" @click="loadConfigs">查询</el-button>
          <el-button v-if="store.hasPerm('system:config:add')" type="success" @click="openConfigDialog()">新增参数</el-button>
        </div>
        <el-table :data="configs" v-loading="configLoading" size="small">
          <el-table-column prop="configKey" label="参数键" min-width="160" show-overflow-tooltip />
          <el-table-column prop="configValue" label="参数值" min-width="100" />
          <el-table-column prop="remark" label="说明" min-width="240" show-overflow-tooltip />
          <el-table-column prop="createTime" label="创建时间" width="160">
            <template #default="{ row }">{{ fmt(row.createTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="130">
            <template #default="{ row }">
              <el-button v-if="store.hasPerm('system:config:update')" link type="primary" size="small" @click="openConfigDialog(row)">编辑</el-button>
              <el-button v-if="store.hasPerm('system:config:delete')" link type="danger" size="small" @click="removeConfig(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination class="pager" layout="total, prev, pager, next" :total="configTotal"
                       v-model:current-page="configQuery.pageNum" :page-size="configQuery.pageSize" @current-change="loadConfigs" />
      </el-tab-pane>

      <!-- ==================== ③ 操作日志 ==================== -->
      <el-tab-pane label="操作日志" name="log">
        <div class="toolbar">
          <el-input v-model="logQuery.keyword" placeholder="模块/操作/账号/IP" clearable style="width: 220px"
                    @keyup.enter="loadLogs" />
          <el-button type="primary" @click="loadLogs">查询</el-button>
        </div>
        <el-table :data="logs" v-loading="logLoading" size="small">
          <el-table-column prop="createTime" label="时间" width="160">
            <template #default="{ row }">{{ fmt(row.createTime) }}</template>
          </el-table-column>
          <el-table-column prop="username" label="操作人" width="110" show-overflow-tooltip />
          <el-table-column prop="module" label="模块" width="100" />
          <el-table-column prop="action" label="动作" width="90" />
          <el-table-column prop="ip" label="IP" width="130" show-overflow-tooltip />
          <el-table-column prop="result" label="结果" width="80">
            <template #default="{ row }">
              <el-tag :type="row.result === 1 ? 'success' : 'danger'" size="small">{{ row.result === 1 ? '成功' : '失败' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="costTime" label="耗时(ms)" width="90" />
          <el-table-column prop="params" label="参数" min-width="200" show-overflow-tooltip />
          <el-table-column prop="errorMsg" label="错误信息" min-width="160" show-overflow-tooltip />
        </el-table>
        <el-pagination class="pager" layout="total, prev, pager, next" :total="logTotal"
                       v-model:current-page="logQuery.pageNum" :page-size="logQuery.pageSize" @current-change="loadLogs" />
      </el-tab-pane>
    </el-tabs>

    <!-- 字典类型 弹窗 -->
    <el-dialog v-model="typeDialog" :title="typeForm.id ? '编辑字典类型' : '新增字典类型'" width="440px">
      <el-form ref="typeFormRef" :model="typeForm" :rules="typeRules" label-width="80px">
        <el-form-item label="名称" prop="dictName"><el-input v-model="typeForm.dictName" maxlength="50" /></el-form-item>
        <el-form-item label="编码" prop="dictCode">
          <el-input v-model="typeForm.dictCode" maxlength="100" :disabled="!!typeForm.id" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="typeForm.status"><el-radio :value="0">正常</el-radio><el-radio :value="1">停用</el-radio></el-radio-group>
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="typeForm.remark" type="textarea" :rows="2" maxlength="200" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeDialog = false">取消</el-button>
        <el-button type="primary" @click="saveType">保存</el-button>
      </template>
    </el-dialog>

    <!-- 字典项 弹窗 -->
    <el-dialog v-model="dataDialog" :title="dataForm.id ? '编辑字典项' : '新增字典项'" width="440px">
      <el-form ref="dataFormRef" :model="dataForm" :rules="dataRules" label-width="80px">
        <el-form-item label="所属类型"><el-input :model-value="currentType?.dictCode" disabled /></el-form-item>
        <el-form-item label="标签" prop="dictLabel"><el-input v-model="dataForm.dictLabel" maxlength="50" /></el-form-item>
        <el-form-item label="值" prop="dictValue"><el-input v-model="dataForm.dictValue" maxlength="100" /></el-form-item>
        <el-form-item label="排序" prop="sort"><el-input-number v-model="dataForm.sort" :min="0" :max="9999" /></el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="dataForm.status"><el-radio :value="0">正常</el-radio><el-radio :value="1">停用</el-radio></el-radio-group>
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="dataForm.remark" type="textarea" :rows="2" maxlength="200" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dataDialog = false">取消</el-button>
        <el-button type="primary" @click="saveData">保存</el-button>
      </template>
    </el-dialog>

    <!-- 参数 弹窗 -->
    <el-dialog v-model="configDialog" :title="configForm.id ? '编辑参数' : '新增参数'" width="460px">
      <el-form ref="configFormRef" :model="configForm" :rules="configRules" label-width="80px">
        <el-form-item label="参数键" prop="configKey"><el-input v-model="configForm.configKey" maxlength="100" /></el-form-item>
        <el-form-item label="参数值" prop="configValue"><el-input v-model="configForm.configValue" maxlength="500" /></el-form-item>
        <el-form-item label="说明"><el-input v-model="configForm.remark" type="textarea" :rows="2" maxlength="200" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="configDialog = false">取消</el-button>
        <el-button type="primary" @click="saveConfig">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '../stores/user'
import {
  dictTypePage, dictTypeCreate, dictTypeUpdate, dictTypeDelete,
  dictDataPage, dictDataCreate, dictDataUpdate, dictDataDelete,
  configPage, configCreate, configUpdate, configDelete,
  operLogPage,
} from '../api/settings'

const store = useUserStore()
const activeTab = ref('dict')
const fmt = (t) => (t ? String(t).replace('T', ' ').slice(0, 19) : '')

// ---------- ① 字典（类型 + 项 联动）----------
const typeLoading = ref(false)
const types = ref([])
const typeTotal = ref(0)
const typeQuery = reactive({ keyword: '', pageNum: 1, pageSize: 10 })
const currentType = ref(null)

async function loadTypes() {
  typeLoading.value = true
  try {
    const page = await dictTypePage(typeQuery)
    types.value = page.records
    typeTotal.value = page.total
  } finally {
    typeLoading.value = false
  }
}
function onTypePick(row) {
  if (!row) return
  currentType.value = row
  dataQuery.pageNum = 1
  loadData()
}

const dataLoading = ref(false)
const datas = ref([])
const dataTotal = ref(0)
const dataQuery = reactive({ dictCode: '', keyword: '', pageNum: 1, pageSize: 10 })

async function loadData() {
  if (!currentType.value) { datas.value = []; dataTotal.value = 0; return }
  dataLoading.value = true
  try {
    dataQuery.dictCode = currentType.value.dictCode
    const page = await dictDataPage(dataQuery)
    datas.value = page.records
    dataTotal.value = page.total
  } finally {
    dataLoading.value = false
  }
}

const typeDialog = ref(false)
const typeFormRef = ref()
const typeForm = reactive({ id: null, dictName: '', dictCode: '', status: 0, remark: '' })
const typeRules = {
  dictName: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  dictCode: [{ required: true, message: '请输入编码', trigger: 'blur' }],
}
function openTypeDialog(row) {
  Object.assign(typeForm, row ? { id: row.id, dictName: row.dictName, dictCode: row.dictCode, status: row.status, remark: row.remark }
                             : { id: null, dictName: '', dictCode: '', status: 0, remark: '' })
  typeDialog.value = true
}
async function saveType() {
  await typeFormRef.value.validate()
  const { id, ...body } = typeForm
  if (id) { await dictTypeUpdate(id, body); ElMessage.success('已保存') }
  else { await dictTypeCreate(body); ElMessage.success('已新增') }
  typeDialog.value = false
  loadTypes()
  if (currentType.value && currentType.value.id === id) loadData()
}
async function removeType(row) {
  await ElMessageBox.confirm(`删除字典类型「${row.dictName}」？（其下还有字典项时会被后端拒绝）`, '确认', { type: 'warning' })
  await dictTypeDelete(row.id)
  ElMessage.success('已删除')
  if (currentType.value?.id === row.id) { currentType.value = null; datas.value = []; dataTotal.value = 0 }
  loadTypes()
}

const dataDialog = ref(false)
const dataFormRef = ref()
const dataForm = reactive({ id: null, dictLabel: '', dictValue: '', sort: 0, status: 0, remark: '' })
const dataRules = {
  dictLabel: [{ required: true, message: '请输入标签', trigger: 'blur' }],
  dictValue: [{ required: true, message: '请输入值', trigger: 'blur' }],
}
function openDataDialog(row) {
  Object.assign(dataForm, row ? { id: row.id, dictLabel: row.dictLabel, dictValue: row.dictValue, sort: row.sort, status: row.status, remark: row.remark }
                             : { id: null, dictLabel: '', dictValue: '', sort: 0, status: 0, remark: '' })
  dataDialog.value = true
}
async function saveData() {
  await dataFormRef.value.validate()
  const { id, ...body } = dataForm
  body.dictCode = currentType.value.dictCode   // 字典项归属由所选类型决定
  if (id) { await dictDataUpdate(id, body); ElMessage.success('已保存') }
  else { await dictDataCreate(body); ElMessage.success('已新增') }
  dataDialog.value = false
  loadData()
}
async function removeData(row) {
  await ElMessageBox.confirm(`删除字典项「${row.dictLabel}」？`, '确认', { type: 'warning' })
  await dictDataDelete(row.id)
  ElMessage.success('已删除')
  loadData()
}

// ---------- ② 参数配置 ----------
const configLoading = ref(false)
const configs = ref([])
const configTotal = ref(0)
const configQuery = reactive({ keyword: '', pageNum: 1, pageSize: 10 })
const loadedTabs = new Set()

async function loadConfigs() {
  configLoading.value = true
  try {
    const page = await configPage(configQuery)
    configs.value = page.records
    configTotal.value = page.total
  } finally {
    configLoading.value = false
  }
}
const configDialog = ref(false)
const configFormRef = ref()
const configForm = reactive({ id: null, configKey: '', configValue: '', remark: '' })
const configRules = {
  configKey: [{ required: true, message: '请输入参数键', trigger: 'blur' }],
  configValue: [{ required: true, message: '请输入参数值', trigger: 'blur' }],
}
function openConfigDialog(row) {
  Object.assign(configForm, row ? { id: row.id, configKey: row.configKey, configValue: row.configValue, remark: row.remark }
                               : { id: null, configKey: '', configValue: '', remark: '' })
  configDialog.value = true
}
async function saveConfig() {
  await configFormRef.value.validate()
  const { id, ...body } = configForm
  if (id) { await configUpdate(id, body); ElMessage.success('已保存') }
  else { await configCreate(body); ElMessage.success('已新增') }
  configDialog.value = false
  loadConfigs()
}
async function removeConfig(row) {
  await ElMessageBox.confirm(`删除参数「${row.configKey}」？删除后读取该参数的业务将回退到代码内默认值`, '确认', { type: 'warning' })
  await configDelete(row.id)
  ElMessage.success('已删除')
  loadConfigs()
}

// ---------- ③ 操作日志（只读；量大，切到页签才加载）----------
const logLoading = ref(false)
const logs = ref([])
const logTotal = ref(0)
const logQuery = reactive({ keyword: '', pageNum: 1, pageSize: 10 })

async function loadLogs() {
  logLoading.value = true
  try {
    const page = await operLogPage(logQuery)
    logs.value = page.records
    logTotal.value = page.total
  } finally {
    logLoading.value = false
  }
}

function onTabChange(name) {
  if (loadedTabs.has(name)) return
  loadedTabs.add(name)
  if (name === 'config') loadConfigs()
  if (name === 'log') loadLogs()
}

onMounted(() => {
  loadedTabs.add('dict')
  loadTypes()
  loadConfigs()   // 参数量小，顺带预热，编辑弹窗回显不空白
})
</script>

<style scoped>
.page { padding: 4px; }
.toolbar { display: flex; gap: 8px; margin-bottom: 10px; align-items: center; }
.hint { font-size: 13px; color: #606266; margin-right: auto; }
.pager { margin-top: 10px; justify-content: flex-end; }
</style>
