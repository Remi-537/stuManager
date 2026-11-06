<script setup lang="ts">
/**
 * 公告通知（M13）。
 *
 * 全员可读：学生/辅导员只能看到已发布公告；管理角色（notice:manage）可新建、编辑草稿、
 * 发布、撤回与删除。可见范围由后端按学院收口：admin 全量，院长/书记为本院 + 全校公告。
 * 仪表盘“最新公告”会以 /notice?id=xxx 打开本页并直接弹详情。
 */
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import InformationHeader from '@/components/information/InformationHeader.vue'
import '@/styles/information.css'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import FilePreviewDialog from '@/components/FilePreviewDialog.vue'
import { uploadFile } from '@/api/endpoints/file'
import {
  createNotice,
  deleteNotice,
  fetchNoticeDetail,
  fetchNotices,
  publishNotice,
  revokeNotice,
  updateNotice,
} from '@/api/endpoints/notice'
import type { NoticeVO } from '@/api/types'
import { useConfirm } from '@/composables/useConfirm'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { truncate } from '@/utils/format'
import {
  displayPublishTime,
  downloadUrl,
  fileExt,
  formatFileSize,
  isImageFile,
  previewUrl,
} from '@/utils/noticeFile'

const route = useRoute()
const router = useRouter()
const toast = useToast()
const confirm = useConfirm()
const userStore = useUserStore()

const canManage = computed(() => userStore.hasPerm('notice:manage'))
const isAdmin = computed(() => userStore.hasRole('admin'))
const currentCollegeId = computed(() => userStore.user?.collegeId ?? null)
const pageDescription = computed(() =>
  canManage.value
    ? '发布与管理公告；学生仅能看到已发布内容，院长/书记发布本院公告，管理员发布全校公告。'
    : '查看学院与学校发布的公告，仅展示已发布内容。',
)

/** 全校公告只有 admin 能改；本院公告由同院管理角色维护。 */
function canManageRow(row: NoticeVO): boolean {
  if (!canManage.value) return false
  if (isAdmin.value) return true
  return row.collegeId !== null && row.collegeId === currentCollegeId.value
}

// --- 列表 -------------------------------------------------------------------
const rows = ref<NoticeVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const appliedKeyword = ref('')
const typeFilter = ref<number | null>(null)
const statusFilter = ref<number | null>(null)
const loading = ref(false)
const error = ref<Error | null>(null)

const NOTICE_TYPES = [
  { value: 1, label: '公告' },
  { value: 2, label: '通知' },
  { value: 3, label: '紧急' },
] as const

const NOTICE_STATUSES = [
  { value: 0, label: '草稿' },
  { value: 1, label: '已发布' },
] as const

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const result = await fetchNotices({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: appliedKeyword.value || undefined,
      noticeType: typeFilter.value ?? undefined,
      status: statusFilter.value ?? undefined,
    })
    rows.value = result.records ?? []
    total.value = result.total ?? 0
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('公告列表加载失败')
  } finally {
    loading.value = false
  }
}

function search(): void {
  appliedKeyword.value = keyword.value.trim()
  pageNum.value = 1
  void load()
}

function resetSearch(): void {
  keyword.value = ''
  appliedKeyword.value = ''
  typeFilter.value = null
  statusFilter.value = null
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

// --- 详情 -------------------------------------------------------------------
const detailDialogRef = ref<HTMLDialogElement | null>(null)
const detail = ref<NoticeVO | null>(null)
const previewDialog = ref<InstanceType<typeof FilePreviewDialog> | null>(null)

function openPreview(file: { name: string; url: string }): void {
  void previewDialog.value?.open(file)
}

/** 列表接口不返回附件，查看时按 id 取详情（同时拿到最新正文与附件）。 */
async function openDetail(row: NoticeVO): Promise<void> {
  await openDetailById(row.id)
}

async function openDetailById(id: number): Promise<void> {
  try {
    showDetail(await fetchNoticeDetail(id))
  } catch {
    // 全局请求层已提示（不可见/已删除统一 404）
  }
}

function showDetail(vo: NoticeVO): void {
  detail.value = vo
  void nextTick(() => {
    if (!detailDialogRef.value?.open) detailDialogRef.value?.showModal()
  })
}

function closeDetail(): void {
  detailDialogRef.value?.close()
}

function onDetailClosed(): void {
  detail.value = null
  if (route.query.id !== undefined) {
    const query = { ...route.query }
    delete query.id
    void router.replace({ query })
  }
}

// --- 新建 / 编辑 -------------------------------------------------------------
const formDialogRef = ref<HTMLDialogElement | null>(null)
const formOpen = ref(false)
const editingId = ref<number | null>(null)
const formError = ref('')
const { pending: saving, guard } = useSubmitGuard()

const form = reactive({
  title: '',
  content: '',
  noticeType: 1,
})

// --- 附件 -------------------------------------------------------------------
interface AttachmentDraft {
  name: string
  url: string
  size: number
}

const MAX_ATTACHMENTS = 10
/** 与后端 FileService 白名单保持一致；具体类型仍由服务端复核 */
const ATTACHMENT_ACCEPT = '.jpg,.jpeg,.png,.gif,.pdf,.doc,.docx,.xls,.xlsx,.zip'
const attachmentInput = ref<HTMLInputElement | null>(null)
const uploadingAttachments = ref(false)
const formAttachments = ref<AttachmentDraft[]>([])

function pickAttachments(): void {
  attachmentInput.value?.click()
}

async function onAttachmentsSelected(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const files = [...(input.files ?? [])]
  input.value = ''
  if (!files.length) return
  const remaining = MAX_ATTACHMENTS - formAttachments.value.length
  if (remaining <= 0) {
    toast.warning(`最多上传 ${MAX_ATTACHMENTS} 个附件`)
    return
  }
  const accepted = files.slice(0, remaining)
  if (files.length > remaining) {
    toast.warning(`最多上传 ${MAX_ATTACHMENTS} 个附件，已忽略多余文件`)
  }
  uploadingAttachments.value = true
  try {
    for (const file of accepted) {
      const uploaded = await uploadFile(file)
      formAttachments.value.push({ name: uploaded.name, url: uploaded.url, size: uploaded.size })
    }
  } catch (caught) {
    // 类型/大小/网络错误由后端或请求层给出中文文案
    if (caught instanceof Error) toast.error(caught.message)
  } finally {
    uploadingAttachments.value = false
  }
}

function removeAttachment(index: number): void {
  formAttachments.value.splice(index, 1)
}

function openCreate(): void {
  editingId.value = null
  form.title = ''
  form.content = ''
  form.noticeType = 1
  formAttachments.value = []
  formError.value = ''
  formOpen.value = true
  void nextTick(() => formDialogRef.value?.showModal())
}

/** 列表接口不带附件，编辑前取详情，避免保存时把已有附件覆盖掉。 */
async function openEdit(row: NoticeVO): Promise<void> {
  try {
    const vo = await fetchNoticeDetail(row.id)
    editingId.value = vo.id
    form.title = vo.title
    form.content = vo.content
    form.noticeType = vo.noticeType
    formAttachments.value = (vo.attachments ?? []).map((item) => ({
      name: item.name,
      url: item.url,
      size: item.size,
    }))
    formError.value = ''
    formOpen.value = true
    void nextTick(() => formDialogRef.value?.showModal())
  } catch {
    // 全局请求层已提示（不存在/越权统一 404）
  }
}

function closeForm(): void {
  formDialogRef.value?.close()
}

function onFormClosed(): void {
  formOpen.value = false
  formError.value = ''
  formAttachments.value = []
}

async function saveForm(publishNow: boolean): Promise<void> {
  await guard(async () => {
    const title = form.title.trim()
    const content = form.content
    if (!title) {
      formError.value = '请填写公告标题'
      return
    }
    if (title.length > 100) {
      formError.value = '标题最长 100 个字符'
      return
    }
    if (!content.trim()) {
      formError.value = '请填写公告正文'
      return
    }
    if (content.length > 5000) {
      formError.value = '正文最长 5000 个字符'
      return
    }
    formError.value = ''
    const payload = {
      title,
      content,
      noticeType: form.noticeType,
      publishNow,
      attachments: formAttachments.value.map(({ name, url, size }) => ({ name, url, size })),
    }
    if (editingId.value === null) {
      await createNotice(payload)
      toast.success(publishNow ? '公告已发布' : '草稿已保存')
    } else {
      await updateNotice(editingId.value, payload)
      toast.success('公告已保存')
    }
    closeForm()
    await load()
  })
}

// --- 发布 / 撤回 / 删除 -------------------------------------------------------
async function publish(row: NoticeVO): Promise<void> {
  const ok = await confirm.ask({
    title: '发布公告',
    message: `确定发布「${row.title}」吗？发布后${row.collegeId === null ? '全校' : '本院'}用户立即可见。`,
    confirmText: '发布',
  })
  if (!ok) return
  await publishNotice(row.id)
  toast.success('公告已发布')
  await load()
}

async function revoke(row: NoticeVO): Promise<void> {
  const ok = await confirm.ask({
    title: '撤回公告',
    message: `确定撤回「${row.title}」吗？撤回后该公告将从学生端下线，可编辑后重新发布。`,
    confirmText: '撤回',
  })
  if (!ok) return
  await revokeNotice(row.id)
  toast.success('公告已撤回')
  await load()
}

async function remove(row: NoticeVO): Promise<void> {
  const ok = await confirm.ask({
    title: '删除公告',
    message: `确定删除草稿「${row.title}」吗？删除后可在管理员回收站中恢复。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  await deleteNotice(row.id)
  toast.success('公告已删除')
  if (rows.value.length === 1 && pageNum.value > 1) pageNum.value -= 1
  await load()
}

/** 仪表盘“最新公告”以 ?id= 进入；同页再次带 id 跳转时也要打开详情。 */
watch(
  () => route.query.id,
  (value) => {
    const id = Number(value)
    if (Number.isInteger(id) && id > 0) void openDetailById(id)
  },
)

onMounted(() => {
  void load()
  const id = Number(route.query.id)
  if (Number.isInteger(id) && id > 0) void openDetailById(id)
})
</script>

<template>
  <div class="crud-page information-page">
    <InformationHeader current="notice" title="公告通知" :description="pageDescription" :count="total" count-label="条当前公告" :loading="loading">
      <template #actions>
        <AppButton v-if="canManage" variant="primary" icon="plus" @click="openCreate">新建公告</AppButton>
      </template>
    </InformationHeader>
    <aside class="information-note"><strong>发布范围</strong><span>{{ canManage ? '你可按权限发布和管理全校或本院公告；学生只能查看已发布内容。' : '当前仅展示你有权查看的已发布公告。' }}公告正文和附件以详情页为准。</span></aside>

    <AppCard divided>
      <template #title>公告列表</template>
      <template #description>{{ loading ? '正在加载…' : `共 ${total} 条` }}</template>

      <form class="crud-toolbar" role="search" @submit.prevent="search">
        <AppInput v-model="keyword" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="标题关键字" />
        <label class="crud-field crud-toolbar__field">
          <span>类型</span>
          <select v-model.number="typeFilter" @change="search">
            <option :value="null">全部类型</option>
            <option v-for="item in NOTICE_TYPES" :key="item.value" :value="item.value">{{ item.label }}</option>
          </select>
        </label>
        <label v-if="canManage" class="crud-field crud-toolbar__field">
          <span>状态</span>
          <select v-model.number="statusFilter" @change="search">
            <option :value="null">全部状态</option>
            <option v-for="item in NOTICE_STATUSES" :key="item.value" :value="item.value">{{ item.label }}</option>
          </select>
        </label>
        <div class="crud-toolbar__actions">
          <AppButton type="submit">查询</AppButton>
          <AppButton variant="ghost" @click="resetSearch">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="loading && !rows.length" :lines="5" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="公告列表加载失败" @retry="load" />
      <AppEmptyState v-else-if="!rows.length" compact icon="notice" title="暂无公告"
        :description="canManage ? '点击右上角「新建公告」发布第一条公告。' : '当前没有已发布的公告。'" />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th scope="col">标题</th>
              <th scope="col">类型</th>
              <th scope="col">状态</th>
              <th scope="col">归属</th>
              <th scope="col">发布人</th>
              <th scope="col">发布时间</th>
              <th scope="col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>
                <button type="button" class="notice-title" @click="openDetail(row)">{{ row.title }}</button>
                <small>{{ truncate(row.content, 60) }}</small>
              </td>
              <td><span class="notice-tag" :class="`notice-tag--${row.noticeType}`">{{ row.noticeTypeText }}</span></td>
              <td>
                <span class="notice-status" :class="row.status === 1 ? 'notice-status--published' : 'notice-status--draft'">
                  {{ row.statusText }}
                </span>
              </td>
              <td>{{ row.collegeName ?? '全校' }}</td>
              <td>{{ row.publisherName ?? '—' }}</td>
              <td>{{ displayPublishTime(row) }}</td>
              <td>
                <div class="crud-row-actions">
                  <AppButton size="s" @click="openDetail(row)">查看</AppButton>
                  <template v-if="canManageRow(row)">
                    <template v-if="row.status === 1">
                      <AppButton size="s" @click="revoke(row)">撤回</AppButton>
                    </template>
                    <template v-else>
                      <AppButton size="s" @click="openEdit(row)">编辑</AppButton>
                      <AppButton size="s" @click="publish(row)">发布</AppButton>
                      <AppButton size="s" variant="danger" @click="remove(row)">删除</AppButton>
                    </template>
                  </template>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <AppPagination v-if="total" :page-num="pageNum" :page-size="pageSize" :total="total"
        :disabled="loading" @update:page-num="onPage" @update:page-size="onPageSize" />
    </AppCard>

    <dialog ref="detailDialogRef" class="crud-dialog notice-detail" aria-labelledby="notice-detail-title"
      @close="onDetailClosed">
      <article v-if="detail" class="crud-dialog__body">
        <header class="crud-dialog__header">
          <div>
            <p class="notice-detail__meta">
              <span class="notice-tag" :class="`notice-tag--${detail.noticeType}`">{{ detail.noticeTypeText }}</span>
              <span class="notice-status"
                :class="detail.status === 1 ? 'notice-status--published' : 'notice-status--draft'">
                {{ detail.statusText }}
              </span>
              <span class="notice-detail__college">{{ detail.collegeName ?? '全校' }}</span>
            </p>
            <h2 id="notice-detail-title" class="notice-detail__title">{{ detail.title }}</h2>
            <p class="notice-detail__byline">
              {{ detail.publisherName ?? '—' }} · {{ displayPublishTime(detail) }}
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeDetail">×</button>
        </header>

        <div class="notice-detail__content">{{ detail.content }}</div>

        <section v-if="detail.attachments?.length" class="notice-attachments" aria-label="公告附件">
          <h3 class="notice-attachments__title">附件（{{ detail.attachments.length }}）</h3>
          <ul class="notice-attachments__list">
            <li v-for="file in detail.attachments" :key="file.id" class="notice-attachment">
              <a
                v-if="isImageFile(file)"
                class="notice-attachment__thumb"
                :href="previewUrl(file)"
                target="_blank"
                rel="noopener"
                :aria-label="`打开图片 ${file.name}`"
              >
                <img :src="file.url" :alt="file.name" loading="lazy" />
              </a>
              <span v-else class="notice-attachment__icon" aria-hidden="true">{{ fileExt(file.name) }}</span>
              <div class="notice-attachment__info">
                <strong :title="file.name">{{ file.name }}</strong>
                <small>{{ formatFileSize(file.size) }}</small>
              </div>
              <div class="notice-attachment__actions">
                <button type="button" class="notice-attachment__link" @click="openPreview(file)">预览</button>
                <a class="notice-attachment__link" :href="downloadUrl(file)" :download="file.name">下载</a>
              </div>
            </li>
          </ul>
        </section>

        <footer class="crud-dialog__footer">
          <AppButton @click="closeDetail">关闭</AppButton>
        </footer>
      </article>
    </dialog>

    <dialog ref="formDialogRef" class="crud-dialog notice-form" aria-labelledby="notice-form-title"
      @close="onFormClosed">
      <form v-if="formOpen" class="crud-dialog__body" novalidate @submit.prevent="saveForm(false)">
        <header class="crud-dialog__header">
          <div>
            <h2 id="notice-form-title" class="crud-dialog__title">{{ editingId === null ? '新建公告' : '编辑公告' }}</h2>
            <p class="crud-dialog__desc">
              {{ isAdmin ? '管理员发布的公告为全校可见。' : '发布的公告仅本院与全校公告可见。' }}
              已发布的公告需先撤回才能编辑。
            </p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeForm">×</button>
        </header>

        <div class="crud-form">
          <AppInput v-model="form.title" label="标题" required :maxlength="100" hint="最长 100 个字符" />
          <label class="crud-field">
            <span>类型</span>
            <select v-model.number="form.noticeType">
              <option v-for="item in NOTICE_TYPES" :key="item.value" :value="item.value">{{ item.label }}</option>
            </select>
          </label>
          <label class="crud-field">
            <span>正文 <span class="notice-required" aria-hidden="true">*</span></span>
            <textarea v-model="form.content" class="notice-textarea" rows="10" maxlength="5000"
              placeholder="填写公告正文，发布后按原格式展示" />
            <span class="crud-hint">{{ form.content.length }} / 5000</span>
          </label>

          <div class="notice-attachments-editor">
            <div class="notice-attachments-editor__head">
              <span class="notice-attachments-editor__label">附件</span>
              <AppButton
                size="s"
                icon="plus"
                :loading="uploadingAttachments"
                :disabled="saving || formAttachments.length >= MAX_ATTACHMENTS"
                @click="pickAttachments"
              >添加附件</AppButton>
            </div>
            <p class="crud-hint">支持图片、PDF、Word、Excel、ZIP；单个不超过 10MB，最多 {{ MAX_ATTACHMENTS }} 个。</p>
            <ul v-if="formAttachments.length" class="notice-attachments__list">
              <li v-for="(file, index) in formAttachments" :key="file.url" class="notice-attachment">
                <img
                  v-if="isImageFile(file)"
                  class="notice-attachment__thumb notice-attachment__thumb--static"
                  :src="file.url"
                  :alt="file.name"
                  loading="lazy"
                />
                <span v-else class="notice-attachment__icon" aria-hidden="true">{{ fileExt(file.name) }}</span>
                <div class="notice-attachment__info">
                  <strong :title="file.name">{{ file.name }}</strong>
                  <small>{{ formatFileSize(file.size) }}</small>
                </div>
                <AppButton
                  size="s"
                  variant="ghost"
                  :disabled="saving || uploadingAttachments"
                  @click="removeAttachment(index)"
                >移除</AppButton>
              </li>
            </ul>
            <input
              ref="attachmentInput"
              class="visually-hidden"
              type="file"
              :accept="ATTACHMENT_ACCEPT"
              multiple
              @change="onAttachmentsSelected"
            />
          </div>
        </div>

        <p v-if="formError" class="crud-form-error" role="alert">{{ formError }}</p>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeForm">取消</AppButton>
          <template v-if="editingId === null">
            <AppButton :loading="saving" @click="saveForm(false)">保存草稿</AppButton>
            <AppButton variant="primary" :loading="saving" @click="saveForm(true)">发布</AppButton>
          </template>
          <AppButton v-else type="submit" variant="primary" :loading="saving">保存</AppButton>
        </footer>
      </form>
    </dialog>

    <FilePreviewDialog ref="previewDialog" />
  </div>
</template>

<style scoped>
/* 标题即详情入口：用按钮保留键盘可达，同时保持表格文字观感 */
.notice-title {
  display: block;
  max-width: 30rem;
  padding: 0;
  overflow: hidden;
  color: var(--color-text-primary);
  font-weight: var(--font-weight-semibold);
  text-align: left;
  text-overflow: ellipsis;
  white-space: nowrap;
  background: transparent;
  border: 0;
}

.notice-title:hover {
  color: var(--color-brand);
  text-decoration: underline;
}

.notice-tag,
.notice-status {
  display: inline-flex;
  align-items: center;
  padding: 0 var(--space-2);
  min-height: 1.5rem;
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-medium);
  border-radius: var(--radius-pill);
  white-space: nowrap;
}

.notice-tag--1 {
  color: var(--color-brand);
  background: var(--color-bg-selected);
}

.notice-tag--2 {
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
}

.notice-tag--3 {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.notice-status--draft {
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
}

.notice-status--published {
  color: var(--color-success-text);
  background: var(--color-success-weak);
}

.notice-detail {
  width: min(44rem, calc(100vw - 2rem));
}

.notice-detail__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
  margin: 0 0 var(--space-2);
}

.notice-detail__college {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.notice-detail__title {
  margin: 0;
  font-size: var(--font-size-xl);
  line-height: var(--line-height-tight);
  overflow-wrap: anywhere;
}

.notice-detail__byline {
  margin: var(--space-2) 0 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.notice-detail__content {
  max-height: 55vh;
  padding: var(--space-4);
  overflow-y: auto;
  color: var(--color-text-primary);
  line-height: var(--line-height-relaxed);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.notice-form {
  width: min(40rem, calc(100vw - 2rem));
}

.notice-textarea {
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-primary);
  font: inherit;
  line-height: var(--line-height-normal);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-control);
  border-radius: var(--radius-s);
  resize: vertical;
}

.notice-textarea::placeholder {
  color: var(--color-text-tertiary);
}

.notice-textarea:focus-visible {
  border-color: var(--color-border-focus);
  outline: var(--focus-ring-width) solid var(--color-border-focus);
  outline-offset: var(--focus-ring-offset);
}

.notice-required {
  color: var(--color-danger-text);
}

/* --- 附件 --------------------------------------------------------------- */
.notice-attachments {
  margin-top: var(--space-4);
}

.notice-attachments__title {
  margin: 0 0 var(--space-2);
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-secondary);
}

.notice-attachments__list {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.notice-attachment {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-2) var(--space-3);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.notice-attachment__thumb {
  display: block;
  flex: 0 0 auto;
  width: 40px;
  height: 40px;
  overflow: hidden;
  border-radius: var(--radius-xs);
}

.notice-attachment__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.notice-attachment__thumb--static {
  cursor: default;
}

.notice-attachment__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 40px;
  height: 40px;
  font-size: 10px;
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-secondary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-xs);
}

.notice-attachment__info {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.notice-attachment__info strong {
  overflow: hidden;
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.notice-attachment__info small {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.notice-attachment__actions {
  display: flex;
  flex: 0 0 auto;
  gap: var(--space-2);
}

.notice-attachment__link {
  display: inline-flex;
  align-items: center;
  min-height: 32px;
  padding: 0;
  font: inherit;
  font-size: var(--font-size-s);
  color: var(--color-brand);
  text-decoration: none;
  background: transparent;
  border: 0;
  cursor: pointer;
}

.notice-attachment__link:hover {
  text-decoration: underline;
}

.notice-attachments-editor {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-border-subtle);
}

.notice-attachments-editor__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
}

.notice-attachments-editor__label {
  font-size: var(--font-size-s);
  font-weight: var(--font-weight-medium);
  color: var(--color-text-secondary);
}
</style>
