<script setup lang="ts">
/**
 * 首页公告详情弹窗：点击“最新公告”条目原地预览，不离开首页。
 * 右下角「查看全部公告」进入公告列表页。
 */
import { nextTick, ref } from 'vue'
import { useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import FilePreviewDialog from '@/components/FilePreviewDialog.vue'
import { fetchNoticeDetail } from '@/api/endpoints/notice'
import type { NoticeVO } from '@/api/types'
import {
  displayPublishTime,
  downloadUrl,
  fileExt,
  formatFileSize,
  isImageFile,
  previewUrl,
} from '@/utils/noticeFile'

const router = useRouter()

const dialogRef = ref<HTMLDialogElement | null>(null)
const previewDialog = ref<InstanceType<typeof FilePreviewDialog> | null>(null)
const detail = ref<NoticeVO | null>(null)
const loading = ref(false)
const error = ref(false)
const lastId = ref<number | null>(null)
let requestToken = 0

async function load(id: number): Promise<void> {
  const token = ++requestToken
  lastId.value = id
  loading.value = true
  error.value = false
  try {
    const vo = await fetchNoticeDetail(id)
    if (token === requestToken) detail.value = vo
  } catch {
    // 不可见/已删除统一 404，全局请求层已提示
    if (token === requestToken) error.value = true
  } finally {
    if (token === requestToken) loading.value = false
  }
}

async function open(id: number): Promise<void> {
  detail.value = null
  error.value = false
  void nextTick(() => {
    if (!dialogRef.value?.open) dialogRef.value?.showModal()
  })
  await load(id)
}

function close(): void {
  dialogRef.value?.close()
}

function onClosed(): void {
  requestToken += 1
  detail.value = null
  loading.value = false
  error.value = false
  lastId.value = null
}

function retry(): void {
  if (lastId.value !== null) void load(lastId.value)
}

function openPreview(file: { name: string; url: string }): void {
  void previewDialog.value?.open(file)
}

function goNoticeList(): void {
  close()
  void router.push('/notice')
}

defineExpose({ open })
</script>

<template>
  <dialog
    ref="dialogRef"
    class="crud-dialog notice-preview"
    :aria-label="detail ? undefined : '公告详情'"
    :aria-labelledby="detail ? 'notice-preview-title' : undefined"
    @close="onClosed"
  >
    <article class="crud-dialog__body">
      <header class="crud-dialog__header">
        <div>
          <p v-if="detail" class="notice-preview__meta">
            <span class="notice-preview__tag" :class="`notice-preview__tag--${detail.noticeType}`">
              {{ detail.noticeTypeText }}
            </span>
            <span class="notice-preview__college">{{ detail.collegeName ?? '全校' }}</span>
          </p>
          <h2 v-if="detail" id="notice-preview-title" class="notice-preview__title">{{ detail.title }}</h2>
          <p v-else class="notice-preview__title">公告详情</p>
          <p v-if="detail" class="notice-preview__byline">
            {{ detail.publisherName ?? '—' }} · {{ displayPublishTime(detail) }}
          </p>
        </div>
        <button type="button" class="crud-dialog__close" aria-label="关闭" @click="close">×</button>
      </header>

      <p v-if="loading" class="notice-preview__state">正在加载公告…</p>

      <div v-else-if="error" class="notice-preview__state">
        <p>公告加载失败，可能已被删除或无权查看。</p>
        <AppButton size="s" @click="retry">重试</AppButton>
      </div>

      <template v-else-if="detail">
        <div class="notice-preview__content">{{ detail.content }}</div>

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
      </template>

      <footer class="crud-dialog__footer">
        <AppButton variant="ghost" @click="close">关闭</AppButton>
        <AppButton variant="primary" @click="goNoticeList">查看全部公告</AppButton>
      </footer>
    </article>
  </dialog>

  <FilePreviewDialog ref="previewDialog" />
</template>

<style scoped>
.notice-preview {
  width: min(44rem, calc(100vw - 2rem));
}

.notice-preview__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
  margin: 0 0 var(--space-2);
}

.notice-preview__tag {
  display: inline-flex;
  align-items: center;
  padding: 0 var(--space-2);
  min-height: 1.5rem;
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-medium);
  border-radius: var(--radius-pill);
  white-space: nowrap;
}

.notice-preview__tag--1 {
  color: var(--color-brand);
  background: var(--color-bg-selected);
}

.notice-preview__tag--2 {
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
}

.notice-preview__tag--3 {
  color: var(--color-danger-text);
  background: var(--color-danger-weak);
}

.notice-preview__college {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.notice-preview__title {
  margin: 0;
  font-size: var(--font-size-xl);
  line-height: var(--line-height-tight);
  overflow-wrap: anywhere;
}

.notice-preview__byline {
  margin: var(--space-2) 0 0;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.notice-preview__state {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: var(--space-3);
  padding: var(--space-4);
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.notice-preview__state p {
  margin: 0;
}

.notice-preview__content {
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
</style>
