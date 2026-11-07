<script setup lang="ts">
/**
 * 我的就业升学（学生端 /employment）。
 *
 * 【填报口径】一人一年可多条协议（换单位/毁约重签）：已就业需先申请纸质协议（申请日期），
 *   下载打印盖章上传后填盖章日期 → 网签完成；其余去向（升学/入伍/考公/未就业）无阶段。
 * 【状态】提交后待辅导员确认；被驳回后可查看原因并重新填报（新记录）。
 */
import { computed, nextTick, onMounted, reactive, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import StudentAffairsHeader from '@/components/affairs/StudentAffairsHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  AGREEMENT_TYPES,
  EMPLOYER_NATURES,
  agreementTypeText,
  fillEmployment,
  pageMyEmployment,
  type EmploymentFillForm,
  type EmploymentRecordVO,
} from '@/api/endpoints/employment'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { formatDate, formatDateTime, toCount } from '@/utils/format'

const toast = useToast()
const currentYear = String(new Date().getFullYear())

const rows = ref<EmploymentRecordVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const error = ref<Error | null>(null)

const filter = reactive({
  graduateYear: '',
  status: '' as '' | number,
})
const appliedFilter = reactive({
  graduateYear: '',
  status: '' as '' | number,
})

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const result = await pageMyEmployment({
      graduateYear: appliedFilter.graduateYear.trim() || undefined,
      status: appliedFilter.status === '' ? undefined : appliedFilter.status,
      pageNum: pageNum.value,
      pageSize: pageSize.value,
    })
    rows.value = result.records ?? []
    total.value = toCount(result.total)
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('我的就业协议加载失败')
  } finally {
    loading.value = false
  }
}

function search(): void {
  appliedFilter.graduateYear = filter.graduateYear.trim()
  appliedFilter.status = filter.status
  pageNum.value = 1
  void load()
}

function resetSearch(): void {
  filter.graduateYear = ''
  filter.status = ''
  appliedFilter.graduateYear = ''
  appliedFilter.status = ''
  pageNum.value = 1
  void load()
}

function onPage(next: number): void {
  pageNum.value = next
  void load()
}

function onPageSize(next: number): void {
  pageSize.value = next
  pageNum.value = 1
  void load()
}

// ---------------------------------------------------------------------------
// 填报
// ---------------------------------------------------------------------------
const fillDialog = ref<HTMLDialogElement | null>(null)
const formError = ref('')
const { pending: submitting, guard } = useSubmitGuard()

const form = reactive({
  graduateYear: currentYear,
  agreementType: 3,
  companyName: '',
  position: '',
  schoolName: '',
  major: '',
  salary: '',
  employerNature: null as number | null,
  applyDate: '',
  stampDate: '',
  teacherName: '',
  remark: '',
})

const isEmployed = computed(() => form.agreementType === 3)
const needsCompany = computed(() => form.agreementType === 3 || form.agreementType === 4)

function openFill(): void {
  form.graduateYear = appliedFilter.graduateYear || currentYear
  form.agreementType = 3
  form.companyName = ''
  form.position = ''
  form.schoolName = ''
  form.major = ''
  form.salary = ''
  form.employerNature = null
  form.applyDate = ''
  form.stampDate = ''
  form.teacherName = ''
  form.remark = ''
  formError.value = ''
  fillDialog.value?.showModal()
}

function closeFill(): void {
  fillDialog.value?.close()
}

function onTypeChange(): void {
  formError.value = ''
}

async function submitFill(): Promise<void> {
  await guard(async () => {
    const year = form.graduateYear.trim()
    if (!/^\d{4}$/.test(year)) {
      formError.value = '请填写 4 位毕业年份，如 2026'
      return
    }
    if (isEmployed.value && !form.applyDate && !form.stampDate) {
      formError.value = '已就业请至少填写「纸质协议申请日期」或「盖章上传日期」'
      return
    }
    if (form.applyDate && form.stampDate && form.stampDate < form.applyDate) {
      formError.value = '盖章上传日期不能早于申请日期'
      return
    }
    let salary: number | null = null
    if (form.salary.trim()) {
      salary = Number(form.salary)
      if (!Number.isFinite(salary) || salary < 0) {
        formError.value = '薪资格式不正确'
        return
      }
    }
    formError.value = ''

    const payload: EmploymentFillForm = {
      graduateYear: year,
      agreementType: form.agreementType,
      companyName: needsCompany.value ? form.companyName.trim() || null : null,
      position: needsCompany.value ? form.position.trim() || null : null,
      schoolName: form.agreementType === 1 ? form.schoolName.trim() || null : null,
      major: form.agreementType === 1 ? form.major.trim() || null : null,
      salary: isEmployed.value ? salary : null,
      employerNature: isEmployed.value ? form.employerNature : null,
      applyDate: isEmployed.value ? form.applyDate || null : null,
      stampDate: isEmployed.value ? form.stampDate || null : null,
      teacherName: isEmployed.value ? form.teacherName.trim() || null : null,
      remark: form.remark.trim() || null,
    }
    try {
      await fillEmployment(payload)
      closeFill()
      toast.success('就业协议已提交，等待辅导员确认')
      await load()
    } catch (caught) {
      formError.value = caught instanceof Error ? caught.message : '提交失败'
    }
  })
}

// ---------------------------------------------------------------------------
// 详情
// ---------------------------------------------------------------------------
const detailDialog = ref<HTMLDialogElement | null>(null)
const detail = ref<EmploymentRecordVO | null>(null)

function openDetail(row: EmploymentRecordVO): void {
  detail.value = row
  void nextTick(() => detailDialog.value?.showModal())
}

function closeDetail(): void {
  detailDialog.value?.close()
  detail.value = null
}

// ---------------------------------------------------------------------------
// 展示
// ---------------------------------------------------------------------------
function statusTone(status: number, invalid: number): string {
  if (invalid === 1) return 'is-invalid'
  if (status === 1) return 'is-confirmed'
  if (status === 2) return 'is-rejected'
  return 'is-pending'
}

function statusLabel(row: EmploymentRecordVO): string {
  if (row.invalid === 1) return '已作废'
  return row.statusText ?? '待确认'
}

function targetText(row: EmploymentRecordVO): string {
  if (row.companyName) return row.companyName
  if (row.schoolName) return row.schoolName
  return '—'
}

function targetSubText(row: EmploymentRecordVO): string {
  if (row.position) return row.position
  if (row.major) return row.major
  return ''
}

onMounted(load)
</script>

<template>
  <div class="crud-page employment-page">
    <StudentAffairsHeader current="my-employment"
      title="我的就业升学"
      description="填报毕业去向与就业协议进度：已就业先申请纸质协议，下载打印盖章上传后即完成网签；一人一年可登记多份协议。"
    >
      <template #actions>
        <AppButton variant="primary" icon="plus" @click="openFill">填报协议</AppButton>
      </template>
    </StudentAffairsHeader>

    <AppCard divided>
      <template #title>我的协议记录</template>
      <template #description>{{ loading ? '正在加载…' : `共 ${total} 条记录` }}</template>

      <form class="crud-toolbar" role="search" @submit.prevent="search">
        <AppInput v-model="filter.graduateYear" class="crud-toolbar__field" label="毕业年份" inputmode="numeric"
          placeholder="如 2026" :maxlength="4" />
        <label class="crud-field crud-toolbar__field">
          <span>确认状态</span>
          <select v-model="filter.status">
            <option value="">全部状态</option>
            <option :value="0">待确认</option>
            <option :value="1">已确认</option>
            <option :value="2">已驳回</option>
          </select>
        </label>
        <div class="crud-toolbar__actions">
          <AppButton type="submit">查询</AppButton>
          <AppButton variant="ghost" @click="resetSearch">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="loading && !rows.length" :lines="5" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="我的就业协议加载失败" @retry="load" />
      <AppEmptyState v-else-if="!rows.length" compact icon="employment" title="还没有就业协议"
        description="点击右上角「填报协议」登记毕业去向；已就业请填写纸质协议申请与盖章日期。" />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th scope="col">毕业年份</th>
              <th scope="col">去向类型</th>
              <th scope="col">单位 / 院校</th>
              <th scope="col">申请日期</th>
              <th scope="col">盖章上传</th>
              <th scope="col">确认状态</th>
              <th scope="col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td><strong>{{ row.graduateYear }}</strong></td>
              <td>
                {{ row.agreementTypeText || agreementTypeText(row.agreementType) }}
                <small v-if="row.stage !== null">阶段：{{ row.stageText || '—' }}</small>
              </td>
              <td>
                {{ targetText(row) }}
                <small v-if="targetSubText(row)">{{ targetSubText(row) }}</small>
              </td>
              <td>{{ row.applyDate ? formatDate(row.applyDate) : '—' }}</td>
              <td>{{ row.stampDate ? formatDate(row.stampDate) : '—' }}</td>
              <td>
                <span class="employment-status" :class="statusTone(row.status, row.invalid)">
                  {{ statusLabel(row) }}
                </span>
                <small v-if="row.status === 2 && row.rejectReason">{{ row.rejectReason }}</small>
              </td>
              <td>
                <div class="crud-row-actions">
                  <AppButton size="s" @click="openDetail(row)">查看</AppButton>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <AppPagination v-if="total" :page-num="pageNum" :page-size="pageSize" :total="total" :disabled="loading"
        @update:page-num="onPage" @update:page-size="onPageSize" />
    </AppCard>

    <!-- 填报协议 -->
    <dialog ref="fillDialog" class="crud-dialog" aria-labelledby="employment-fill-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitFill">
        <header class="crud-dialog__header">
          <div>
            <h2 id="employment-fill-title" class="crud-dialog__title">填报就业协议</h2>
            <p class="crud-dialog__desc">一人一年可登记多份协议；换单位或毁约重签后，辅导员会将旧协议作废。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeFill">×</button>
        </header>

        <div class="crud-form">
          <AppInput v-model="form.graduateYear" label="毕业年份" required inputmode="numeric" placeholder="如 2026"
            :maxlength="4" />
          <label class="crud-field">
            <span>去向类型 <b aria-hidden="true">*</b></span>
            <select v-model.number="form.agreementType" @change="onTypeChange">
              <option v-for="item in AGREEMENT_TYPES" :key="item.value" :value="item.value">
                {{ item.label }}
              </option>
            </select>
          </label>

          <template v-if="form.agreementType === 1">
            <AppInput v-model="form.schoolName" label="录取院校" :maxlength="200" placeholder="如 XX大学" />
            <AppInput v-model="form.major" label="录取专业" :maxlength="100" />
          </template>

          <template v-if="needsCompany">
            <AppInput v-model="form.companyName" label="单位名称" :maxlength="200"
              :required="isEmployed" :hint="form.agreementType === 4 ? '录用单位（选填）' : null" />
            <AppInput v-model="form.position" label="职位" :maxlength="100" />
          </template>

          <template v-if="isEmployed">
            <label class="crud-field">
              <span>单位性质</span>
              <select v-model.number="form.employerNature">
                <option :value="null">暂未填写</option>
                <option v-for="item in EMPLOYER_NATURES" :key="item.value" :value="item.value">
                  {{ item.label }}
                </option>
              </select>
            </label>
            <AppInput v-model="form.salary" label="薪资（元/月）" inputmode="decimal" placeholder="选填" />
            <label class="crud-field">
              <span>纸质协议申请日期</span>
              <input v-model="form.applyDate" type="date">
            </label>
            <label class="crud-field">
              <span>盖章上传日期</span>
              <input v-model="form.stampDate" type="date">
              <small>下载打印、盖章并上传后填写；有值即视为网签完成。</small>
            </label>
            <AppInput v-model="form.teacherName" label="校内指导老师" :maxlength="50" />
          </template>

          <label class="crud-field">
            <span>备注</span>
            <textarea v-model="form.remark" rows="3" maxlength="500" placeholder="选填" />
          </label>
          <p v-if="formError" class="crud-form-error" role="alert">{{ formError }}</p>
        </div>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeFill">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="submitting">提交</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 详情 -->
    <dialog ref="detailDialog" class="crud-dialog" aria-labelledby="employment-detail-title">
      <article v-if="detail" class="crud-dialog__body">
        <header class="crud-dialog__header">
          <div>
            <h2 id="employment-detail-title" class="crud-dialog__title">就业协议详情</h2>
            <p class="crud-dialog__desc">
              {{ detail.graduateYear }} 年 ·
              {{ detail.agreementTypeText || agreementTypeText(detail.agreementType) }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeDetail">×</button>
        </header>

        <dl class="employment-detail">
          <div><dt>确认状态</dt><dd>
            <span class="employment-status" :class="statusTone(detail.status, detail.invalid)">
              {{ statusLabel(detail) }}
            </span>
          </dd></div>
          <div><dt>协议阶段</dt><dd>{{ detail.stageText || '—' }}</dd></div>
          <div><dt>单位名称</dt><dd>{{ detail.companyName || '—' }}</dd></div>
          <div><dt>职位</dt><dd>{{ detail.position || '—' }}</dd></div>
          <div><dt>单位性质</dt><dd>{{ detail.employerNatureText || '—' }}</dd></div>
          <div><dt>薪资</dt><dd>{{ detail.salary === null ? '—' : `¥ ${detail.salary}` }}</dd></div>
          <div><dt>录取院校</dt><dd>{{ detail.schoolName || '—' }}</dd></div>
          <div><dt>录取专业</dt><dd>{{ detail.major || '—' }}</dd></div>
          <div><dt>申请日期</dt><dd>{{ detail.applyDate ? formatDate(detail.applyDate) : '—' }}</dd></div>
          <div><dt>盖章上传日期</dt><dd>{{ detail.stampDate ? formatDate(detail.stampDate) : '—' }}</dd></div>
          <div><dt>校内指导老师</dt><dd>{{ detail.teacherName || '—' }}</dd></div>
          <div><dt>备注</dt><dd>{{ detail.remark || '—' }}</dd></div>
          <div><dt>提交时间</dt><dd>{{ formatDateTime(detail.createTime) }}</dd></div>
          <div v-if="detail.status === 2"><dt>驳回原因</dt><dd>{{ detail.rejectReason || '—' }}</dd></div>
        </dl>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeDetail">关闭</AppButton>
        </footer>
      </article>
    </dialog>
  </div>
</template>

<style scoped>
.employment-status {
  display: inline-block;
  padding: 0 var(--space-2);
  border-radius: var(--radius-s);
  font-size: var(--font-size-s);
  white-space: nowrap;
}

.employment-status.is-pending {
  color: var(--color-warning-text, #9a6700);
  background: var(--color-warning-weak, rgba(154, 103, 0, 0.12));
}

.employment-status.is-confirmed {
  color: var(--color-success-text, #1a7f37);
  background: var(--color-success-weak, rgba(26, 127, 55, 0.12));
}

.employment-status.is-rejected {
  color: var(--color-danger-text, #cf222e);
  background: var(--color-danger-weak, rgba(207, 34, 46, 0.12));
}

.employment-status.is-invalid {
  color: var(--color-text-secondary);
  background: var(--color-bg-muted, rgba(127, 127, 127, 0.12));
}

.employment-detail {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr));
  gap: var(--space-3) var(--space-4);
  margin: 0;
}

.employment-detail div {
  min-width: 0;
}

.employment-detail dt {
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.employment-detail dd {
  margin: var(--space-1) 0 0;
  word-break: break-word;
}
</style>
