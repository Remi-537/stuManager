<script setup lang="ts">
/**
 * 我的应征（学生端 /enlist）。
 *
 * 学生登记应征后，可在这里查看本人的花名册、学费资助与助学金/补偿信息，
 * 并上传入伍通知书等材料附件（最多 10 个）。
 */
import { computed, onMounted, reactive, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import StudentAffairsHeader from '@/components/affairs/StudentAffairsHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import FilePreviewDialog from '@/components/FilePreviewDialog.vue'
import {
  addEnlistAttachment,
  applyEnlist,
  deleteEnlistAttachment,
  fetchEnlistDetail,
  pageMyEnlistRecords,
  type EnlistAttachmentVO,
  type EnlistRecordVO,
} from '@/api/endpoints/enlist'
import { uploadFile } from '@/api/endpoints/file'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { formatDate, toCount } from '@/utils/format'
import {
  downloadUrl,
  fileExt,
  formatFileSize,
  isImageFile,
  previewUrl,
} from '@/utils/noticeFile'

const BRANCH_OPTIONS = [
  { value: 1, label: '陆军' },
  { value: 2, label: '海军' },
  { value: 3, label: '空军' },
  { value: 4, label: '火箭军' },
  { value: 5, label: '武警' },
  { value: 6, label: '其他' },
]

const MAX_ATTACHMENTS = 10
const ATTACHMENT_ACCEPT = '.jpg,.jpeg,.png,.gif,.pdf,.doc,.docx,.xls,.xlsx,.zip'

const toast = useToast()
const confirm = useConfirm()
const currentYear = String(new Date().getFullYear())

const rows = ref<EnlistRecordVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const error = ref<Error | null>(null)

const hasActiveCurrentYear = computed(() =>
  rows.value.some((row) => row.applyYear === currentYear && row.status !== 9),
)

async function loadList(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const result = await pageMyEnlistRecords({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
    })
    rows.value = result.records ?? []
    total.value = toCount(result.total)
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('我的应征加载失败')
  } finally {
    loading.value = false
  }
}

function onPage(next: number): void {
  pageNum.value = next
  void loadList()
}

function onPageSize(next: number): void {
  pageSize.value = next
  pageNum.value = 1
  void loadList()
}

// ---------------------------------------------------------------------------
// 登记
// ---------------------------------------------------------------------------
const applyDialog = ref<HTMLDialogElement | null>(null)
const applyError = ref('')
const applying = ref(false)
const applyForm = reactive({
  applyYear: currentYear,
  branch: 1,
  contactPhone: '',
  remark: '',
})

function openApply(): void {
  applyForm.applyYear = currentYear
  applyForm.branch = 1
  applyForm.contactPhone = rows.value[0]?.studentPhone ?? rows.value[0]?.contactPhone ?? ''
  applyForm.remark = ''
  applyError.value = ''
  applyDialog.value?.showModal()
}

function closeApply(): void {
  applyDialog.value?.close()
}

async function submitApply(): Promise<void> {
  applyError.value = ''
  if (!/^\d{4}$/.test(applyForm.applyYear.trim())) {
    applyError.value = '请填写 4 位应征年份，如 2026'
    return
  }
  applying.value = true
  try {
    const id = await applyEnlist({
      applyYear: applyForm.applyYear.trim(),
      branch: applyForm.branch,
      contactPhone: applyForm.contactPhone.trim() || undefined,
      remark: applyForm.remark.trim() || undefined,
    })
    closeApply()
    toast.success('应征登记已提交，等待辅导员初审')
    await loadList()
    const created = rows.value.find((row) => row.id === id)
    if (created) openDetail(created)
  } catch (caught) {
    applyError.value = caught instanceof Error ? caught.message : '登记失败'
  } finally {
    applying.value = false
  }
}

// ---------------------------------------------------------------------------
// 详情 + 材料附件
// ---------------------------------------------------------------------------
const detailDialog = ref<HTMLDialogElement | null>(null)
const previewDialog = ref<InstanceType<typeof FilePreviewDialog> | null>(null)
const detail = ref<EnlistRecordVO | null>(null)
const detailId = ref<number | null>(null)
const detailLoading = ref(false)
const detailError = ref<Error | null>(null)
const attachmentInput = ref<HTMLInputElement | null>(null)
const uploadingAttachments = ref(false)

function openDetail(row: { id: number }): void {
  detailId.value = row.id
  detail.value = null
  detailError.value = null
  detailDialog.value?.showModal()
  void loadDetail()
}

async function loadDetail(): Promise<void> {
  if (detailId.value === null) return
  detailLoading.value = true
  detailError.value = null
  try {
    detail.value = await fetchEnlistDetail(detailId.value)
  } catch (caught) {
    detailError.value = caught instanceof Error ? caught : new Error('应征详情加载失败')
  } finally {
    detailLoading.value = false
  }
}

function closeDetail(): void {
  detailDialog.value?.close()
  detailId.value = null
  detail.value = null
}

function openPreview(file: { name: string; url: string }): void {
  void previewDialog.value?.open(file)
}

function pickAttachments(): void {
  attachmentInput.value?.click()
}

async function onAttachmentsSelected(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const files = [...(input.files ?? [])]
  input.value = ''
  if (!files.length || !detail.value) return

  const current = detail.value.attachments ?? []
  const remaining = MAX_ATTACHMENTS - current.length
  if (remaining <= 0) {
    toast.warning(`最多上传 ${MAX_ATTACHMENTS} 个附件`)
    return
  }
  if (files.length > remaining) {
    toast.warning(`最多上传 ${MAX_ATTACHMENTS} 个附件，已忽略多余文件`)
  }
  uploadingAttachments.value = true
  try {
    for (const file of files.slice(0, remaining)) {
      try {
        const uploaded = await uploadFile(file)
        const saved = await addEnlistAttachment(detail.value.id, {
          name: uploaded.name,
          url: uploaded.url,
          size: uploaded.size,
        })
        detail.value.attachments = [...(detail.value.attachments ?? []), saved]
      } catch (caught) {
        if (caught instanceof Error) toast.error(`${file.name}：${caught.message}`)
      }
    }
  } finally {
    uploadingAttachments.value = false
  }
}

async function removeAttachment(file: EnlistAttachmentVO): Promise<void> {
  if (!detail.value) return
  const ok = await confirm.ask({
    title: '删除材料',
    message: `确定删除「${file.name}」吗？删除后需重新上传。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  await deleteEnlistAttachment(detail.value.id, file.id)
  detail.value.attachments = (detail.value.attachments ?? []).filter((item) => item.id !== file.id)
  toast.success('材料已删除')
}

// ---------------------------------------------------------------------------
// 展示
// ---------------------------------------------------------------------------
function statusTone(status: number): string {
  if (status === 9) return 'is-rejected'
  if (status === 3) return 'is-enlisted'
  if (status === 2) return 'is-audited'
  if (status === 1) return 'is-confirmed'
  return 'is-pending'
}

function amountText(value: number | null | undefined): string {
  if (value === null || value === undefined) return '—'
  return Number(value).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })
}

function pick(...values: Array<string | null | undefined>): string {
  return values.find((value) => value !== null && value !== undefined && value !== '') ?? '—'
}

function studentPhone(row: EnlistRecordVO): string {
  return pick(row.contactPhone, row.studentPhone)
}

function branchText(row: EnlistRecordVO): string {
  return row.branchText || '未知'
}

onMounted(loadList)
</script>

<template>
  <div class="crud-page enlist-page">
    <StudentAffairsHeader current="my-enlist"
      title="我的应征"
      description="登记应征并查看本人的花名册、学费资助与助学金/补偿信息；入伍通知书等材料可自行上传。"
    >
      <template #actions>
        <AppRefreshButton label="刷新应征记录" :loading="loading" @click="loadList" />
        <AppButton v-if="!hasActiveCurrentYear" variant="primary" icon="plus" @click="openApply">
          登记 {{ currentYear }} 年应征
        </AppButton>
      </template>
    </StudentAffairsHeader>

    <AppCard divided>
      <template #title>我的应征记录</template>
      <template #description>
        {{ loading ? '正在加载…' : `共 ${total} 条记录` }}
      </template>

      <AppSkeleton v-if="loading && !rows.length" :lines="6" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="我的应征加载失败" @retry="loadList" />
      <AppEmptyState
        v-else-if="!rows.length"
        compact
        icon="enlist"
        title="还没有应征记录"
        description="点击右上角「登记应征」提交当年的入伍意向。"
      />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th>应征年份</th>
              <th>入伍来源</th>
              <th>军种</th>
              <th>批次</th>
              <th>状态</th>
              <th>入伍时间</th>
              <th>学费资助</th>
              <th>助学金 / 补偿</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td><strong>{{ row.applyYear }}</strong><small>{{ formatDate(row.createTime) }} 登记</small></td>
              <td>{{ row.sourceText || '—' }}</td>
              <td>{{ branchText(row) }}</td>
              <td>{{ row.batch || '—' }}</td>
              <td>
                <span class="enlist-status" :class="statusTone(row.status)">
                  {{ row.statusText || '未知' }}
                </span>
                <small v-if="row.status === 9 && row.rejectReason">{{ row.rejectReason }}</small>
              </td>
              <td>{{ row.enlistTime ? formatDate(row.enlistTime) : '—' }}</td>
              <td>{{ row.tuitionAidAmount === null ? '—' : `¥ ${amountText(row.tuitionAidAmount)}` }}</td>
              <td>
                <small>助学金：{{ row.grantPaidText || '未登记' }}</small>
                <small>学费补偿：{{ row.tuitionCompensatedText || '未登记' }}</small>
              </td>
              <td>
                <div class="crud-row-actions">
                  <AppButton size="s" @click="openDetail(row)">查看详情</AppButton>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <AppPagination
        v-if="total"
        :page-num="pageNum"
        :page-size="pageSize"
        :total="total"
        :disabled="loading"
        @update:page-num="onPage"
        @update:page-size="onPageSize"
      />
    </AppCard>

    <!-- 登记应征 -->
    <dialog ref="applyDialog" class="crud-dialog" aria-labelledby="enlist-apply-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submitApply">
        <header class="crud-dialog__header">
          <div>
            <h2 id="enlist-apply-title" class="crud-dialog__title">登记应征</h2>
            <p class="crud-dialog__desc">一年限登记一次；被驳回后可重新登记。兵种与联系电话后续仍可调整。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeApply">×</button>
        </header>
        <div class="crud-form">
          <AppInput v-model="applyForm.applyYear" label="应征年份" required placeholder="如 2026" :maxlength="4" />
          <label class="crud-field">
            <span>军种意向 <b aria-hidden="true">*</b></span>
            <select v-model.number="applyForm.branch">
              <option v-for="item in BRANCH_OPTIONS" :key="item.value" :value="item.value">
                {{ item.label }}
              </option>
            </select>
          </label>
          <AppInput v-model="applyForm.contactPhone" label="联系电话" type="tel" :maxlength="20" placeholder="本人手机号" />
          <label class="crud-field">
            <span>备注</span>
            <textarea v-model="applyForm.remark" rows="3" maxlength="500" placeholder="可填写意向说明（选填）" />
          </label>
          <p v-if="applyError" class="crud-form-error" role="alert">{{ applyError }}</p>
        </div>
        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeApply">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="applying">提交登记</AppButton>
        </footer>
      </form>
    </dialog>

    <!-- 详情 -->
    <dialog ref="detailDialog" class="crud-dialog enlist-detail" aria-labelledby="enlist-detail-title">
      <article class="crud-dialog__body">
        <header class="crud-dialog__header">
          <div>
            <h2 id="enlist-detail-title" class="crud-dialog__title">我的应征记录</h2>
            <p v-if="detail" class="crud-dialog__desc">
              {{ detail.applyYear }} 年 · {{ detail.sourceText || '—' }} · {{ branchText(detail) }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeDetail">×</button>
        </header>

        <AppSkeleton v-if="detailLoading && !detail" :lines="6" height="2.5rem" />
        <AppErrorState v-else-if="detailError" :error="detailError" title="详情加载失败" @retry="loadDetail" />

        <template v-else-if="detail">
          <div class="enlist-summary">
            <p>
              <span>状态</span>
              <strong class="enlist-status" :class="statusTone(detail.status)">
                {{ detail.statusText || '未知' }}
              </strong>
            </p>
            <p><span>学号</span><strong>{{ detail.studentNo || '—' }}</strong></p>
            <p><span>姓名</span><strong>{{ detail.studentName || '—' }}</strong></p>
            <p><span>班级</span><strong>{{ detail.className || '—' }}</strong></p>
            <p><span>学院</span><strong>{{ detail.collegeName || '—' }}</strong></p>
            <p><span>专业</span><strong>{{ detail.majorName || '—' }}</strong></p>
          </div>

          <section class="enlist-section">
            <h3>应征信息</h3>
            <dl class="enlist-info">
              <div><dt>应征年份</dt><dd>{{ detail.applyYear }}</dd></div>
              <div><dt>入伍来源</dt><dd>{{ detail.sourceText || '—' }}</dd></div>
              <div><dt>军种</dt><dd>{{ branchText(detail) }}</dd></div>
              <div><dt>批次</dt><dd>{{ detail.batch || '—' }}</dd></div>
              <div><dt>入伍时间</dt><dd>{{ detail.enlistTime ? formatDate(detail.enlistTime) : '—' }}</dd></div>
              <div><dt>通知书编号</dt><dd>{{ detail.noticeNo || '—' }}</dd></div>
              <div><dt>材料收缴</dt><dd>{{ detail.materialStatus || '—' }}</dd></div>
              <div><dt>联系电话</dt><dd>{{ studentPhone(detail) }}</dd></div>
              <div><dt>应征地</dt><dd>{{ detail.enlistPlace || '—' }}</dd></div>
              <div><dt>是否休学</dt><dd>{{ detail.suspendedText || '未登记' }}</dd></div>
            </dl>
            <p v-if="detail.remark" class="enlist-note">{{ detail.remark }}</p>
          </section>

          <section class="enlist-section">
            <h3>花名册信息</h3>
            <dl class="enlist-info">
              <div><dt>性别</dt><dd>{{ detail.genderText || '—' }}</dd></div>
              <div><dt>身份证号</dt><dd>{{ detail.idCard || '—' }}</dd></div>
              <div><dt>籍贯</dt><dd>{{ pick(detail.nativePlace, detail.studentNativePlace) }}</dd></div>
              <div><dt>本人电话</dt><dd>{{ studentPhone(detail) }}</dd></div>
              <div><dt>母亲号码</dt><dd>{{ detail.motherPhone || '—' }}</dd></div>
              <div><dt>父亲电话</dt><dd>{{ detail.fatherPhone || '—' }}</dd></div>
              <div class="enlist-info__wide"><dt>家庭详细地址</dt><dd>{{ pick(detail.homeAddress, detail.studentHouseholdAddress) }}</dd></div>
              <div><dt>入学时间</dt><dd>{{ formatDate(detail.enrollDate ?? detail.studentEnrollmentDate) }}</dd></div>
              <div><dt>拟毕业时间</dt><dd>{{ formatDate(detail.expectedGraduateDate) }}</dd></div>
              <div><dt>学历层次</dt><dd>{{ pick(detail.educationLevel, detail.studentEducationLevel) }}</dd></div>
              <div><dt>学制</dt><dd>{{ pick(detail.schoolingYears, detail.studentStudyLength) }}</dd></div>
            </dl>
          </section>

          <section class="enlist-section">
            <h3>学费资助与发放</h3>
            <dl class="enlist-info">
              <div><dt>退役时间</dt><dd>{{ formatDate(detail.retireTime) }}</dd></div>
              <div><dt>复学时间</dt><dd>{{ formatDate(detail.resumeTime) }}</dd></div>
              <div><dt>毕业时间</dt><dd>{{ formatDate(detail.graduateTime) }}</dd></div>
              <div><dt>复学就读年限</dt><dd>{{ detail.resumeYears || '—' }}</dd></div>
              <div><dt>复学就读学历层次</dt><dd>{{ detail.resumeEducationLevel || '—' }}</dd></div>
              <div><dt>退役复学应缴学费</dt><dd>{{ detail.retireTuitionDue === null ? '—' : `¥ ${amountText(detail.retireTuitionDue)}` }}</dd></div>
              <div><dt>学费资助金额</dt><dd>{{ detail.tuitionAidAmount === null ? '—' : `¥ ${amountText(detail.tuitionAidAmount)}` }}</dd></div>
              <div><dt>学费减免表格</dt><dd>{{ detail.tuitionReduceFormSentText || '未登记' }}</dd></div>
              <div><dt>助学金是否发放</dt><dd>{{ detail.grantPaidText || '未登记' }}</dd></div>
              <div><dt>助学金金额</dt><dd>{{ detail.grantAmount === null ? '—' : `¥ ${amountText(detail.grantAmount)}` }}</dd></div>
              <div><dt>学费是否补偿</dt><dd>{{ detail.tuitionCompensatedText || '未登记' }}</dd></div>
              <div><dt>学费补偿金额</dt><dd>{{ detail.compensationAmount === null ? '—' : `¥ ${amountText(detail.compensationAmount)}` }}</dd></div>
              <div class="enlist-info__wide"><dt>减免明细</dt><dd>{{ detail.tuitionReduceDetail || '—' }}</dd></div>
              <div><dt>持卡人</dt><dd>{{ detail.cardHolder || '—' }}</dd></div>
              <div><dt>银行卡号</dt><dd>{{ detail.bankCardNo || '—' }}</dd></div>
              <div class="enlist-info__wide"><dt>开户行</dt><dd>{{ detail.bankBranch || '—' }}</dd></div>
            </dl>
          </section>

          <section class="enlist-section">
            <div class="enlist-section__head">
              <h3>材料附件（{{ detail.attachments?.length ?? 0 }}）</h3>
              <AppButton
                size="s"
                icon="plus"
                :loading="uploadingAttachments"
                :disabled="(detail.attachments?.length ?? 0) >= MAX_ATTACHMENTS"
                @click="pickAttachments"
              >上传材料</AppButton>
            </div>
            <p class="crud-hint">
              入伍通知书等材料均可上传；支持图片、PDF、Word、Excel、ZIP，单个不超过 10MB，最多 {{ MAX_ATTACHMENTS }} 个。
            </p>
            <ul v-if="detail.attachments?.length" class="enlist-attachments">
              <li v-for="file in detail.attachments" :key="file.id" class="enlist-attachment">
                <a
                  v-if="isImageFile(file)"
                  class="enlist-attachment__thumb"
                  :href="previewUrl(file)"
                  target="_blank"
                  rel="noopener"
                  :aria-label="`打开图片 ${file.name}`"
                >
                  <img :src="file.url" :alt="file.name" loading="lazy" />
                </a>
                <span v-else class="enlist-attachment__icon" aria-hidden="true">{{ fileExt(file.name) }}</span>
                <div class="enlist-attachment__info">
                  <strong :title="file.name">{{ file.name }}</strong>
                  <small>{{ formatFileSize(file.size) }}</small>
                </div>
                <div class="enlist-attachment__actions">
                  <button type="button" class="enlist-attachment__link" @click="openPreview(file)">预览</button>
                  <a class="enlist-attachment__link" :href="downloadUrl(file)" :download="file.name">下载</a>
                  <button type="button" class="enlist-attachment__link is-danger" @click="removeAttachment(file)">删除</button>
                </div>
              </li>
            </ul>
            <p v-else class="enlist-muted">尚未上传材料。</p>
            <input
              ref="attachmentInput"
              class="visually-hidden"
              type="file"
              :accept="ATTACHMENT_ACCEPT"
              multiple
              @change="onAttachmentsSelected"
            />
          </section>
        </template>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeDetail">关闭</AppButton>
        </footer>
      </article>
    </dialog>

    <FilePreviewDialog ref="previewDialog" />
  </div>
</template>

<style scoped>
.enlist-page {
  max-width: 1200px;
}

.enlist-status {
  display: inline-block;
  padding: 2px var(--space-2);
  border-radius: var(--radius-pill);
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-medium);
}

.enlist-status.is-pending {
  color: var(--color-warning-text);
  background: var(--color-warning-weak);
}

.enlist-status.is-confirmed,
.enlist-status.is-audited {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.enlist-status.is-enlisted {
  color: var(--color-success-text, var(--color-brand));
  background: var(--color-brand-weak);
}

.enlist-status.is-rejected {
  color: var(--color-danger-text);
  background: var(--color-danger-weak, var(--color-bg-sunken));
}

.enlist-detail {
  width: min(58rem, calc(100vw - 2rem));
}

.enlist-summary {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(10rem, 1fr));
  gap: var(--space-3);
  padding: var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.enlist-summary p {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 0;
}

.enlist-summary span {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.enlist-summary strong {
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  overflow-wrap: anywhere;
}

.enlist-section {
  margin-top: var(--space-4);
}

.enlist-section h3 {
  margin: 0 0 var(--space-2);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-secondary);
}

.enlist-section__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  margin-bottom: var(--space-2);
}

.enlist-section__head h3 {
  margin: 0;
}

.enlist-info {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
  gap: var(--space-3);
  margin: 0;
  padding: var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.enlist-info div {
  min-width: 0;
}

.enlist-info__wide {
  grid-column: 1 / -1;
}

.enlist-info dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.enlist-info dd {
  margin: 2px 0 0;
  font-size: var(--font-size-s);
  overflow-wrap: anywhere;
}

.enlist-note {
  margin: var(--space-2) 0 0;
  padding: var(--space-3);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  line-height: var(--line-height-relaxed);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.enlist-muted {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.enlist-attachments {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: var(--space-2) 0 0;
  padding: 0;
  list-style: none;
}

.enlist-attachment {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-2) var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.enlist-attachment__thumb {
  display: block;
  flex: 0 0 auto;
  width: 40px;
  height: 40px;
  overflow: hidden;
  border-radius: var(--radius-xs);
}

.enlist-attachment__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.enlist-attachment__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 40px;
  height: 40px;
  color: var(--color-text-tertiary);
  font-size: 0.6rem;
  font-weight: var(--font-weight-semibold);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-xs);
}

.enlist-attachment__info {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.enlist-attachment__info strong {
  overflow: hidden;
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.enlist-attachment__info small {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.enlist-attachment__actions {
  display: flex;
  flex: 0 0 auto;
  gap: var(--space-2);
}

.enlist-attachment__link {
  display: inline-flex;
  align-items: center;
  min-height: 32px;
  padding: 0;
  font: inherit;
  font-size: var(--font-size-s);
  color: var(--color-brand);
  background: transparent;
  border: 0;
  cursor: pointer;
}

.enlist-attachment__link:hover {
  text-decoration: underline;
}

.enlist-attachment__link.is-danger {
  color: var(--color-danger-text);
}

textarea {
  min-height: 4rem;
  padding: var(--space-2) var(--space-3);
  color: inherit;
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
  resize: vertical;
}
</style>
