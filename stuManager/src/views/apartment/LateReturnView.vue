<script setup lang="ts">
/** 晚归登记记录：公寓管理下的只读台账，小程序提交后在此集中查看。 */
import { onBeforeUnmount, onMounted, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import FilePreviewDialog from '@/components/FilePreviewDialog.vue'
import { fetchLateReturnPage, type LateReturnAttachment, type LateReturnRecord } from '@/api/endpoints/lateReturn'
import { formatDateTime } from '@/utils/format'
import { downloadUrl, fileExt, formatFileSize, isImageFile } from '@/utils/noticeFile'

const loading = ref(false)
const error = ref<Error | null>(null)
const rows = ref<LateReturnRecord[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const dateFrom = ref('')
const dateTo = ref('')
const previewDialog = ref<InstanceType<typeof FilePreviewDialog> | null>(null)
let controller: AbortController | null = null

async function load(): Promise<void> {
  controller?.abort()
  const current = new AbortController()
  controller = current
  loading.value = true
  error.value = null
  try {
    const page = await fetchLateReturnPage(
      {
        keyword: keyword.value.trim() || undefined,
        dateFrom: dateFrom.value || undefined,
        dateTo: dateTo.value || undefined,
        pageNum: pageNum.value,
        pageSize: pageSize.value,
      },
      { signal: current.signal },
    )
    rows.value = page.records
    total.value = page.total
  } catch (cause) {
    if (current.signal.aborted) return
    error.value = cause instanceof Error ? cause : new Error('晚归记录加载失败')
    rows.value = []
    total.value = 0
  } finally {
    if (!current.signal.aborted) loading.value = false
  }
}

function search(): void {
  pageNum.value = 1
  void load()
}

function resetFilters(): void {
  keyword.value = ''
  dateFrom.value = ''
  dateTo.value = ''
  pageNum.value = 1
  void load()
}

function dormText(row: LateReturnRecord): string {
  if (row.dormText) return row.dormText
  const parts = [row.buildingName, row.roomNo, row.bedNo].filter(Boolean)
  return parts.length ? parts.join('-') : '未分配宿舍'
}

function openPreview(file: LateReturnAttachment): void {
  void previewDialog.value?.open(file)
}

onMounted(load)
onBeforeUnmount(() => controller?.abort())
</script>

<template>
  <div class="crud-page late-return-page">
    <AppPageHeader title="晚归登记" description="查看小程序端学生提交的晚归登记与佐证材料。">
      <template #actions>
        <AppRefreshButton label="刷新晚归记录" :loading="loading" @click="load" />
      </template>
    </AppPageHeader>

    <AppCard divided>
      <form class="crud-toolbar" role="search" @submit.prevent="search">
        <AppInput
          v-model="keyword"
          class="crud-toolbar__field"
          label="搜索"
          type="search"
          placeholder="学号 / 姓名 / 班级 / 宿舍"
        />
        <label class="crud-field crud-toolbar__field">
          <span>晚归日期起</span>
          <input v-model="dateFrom" type="date">
        </label>
        <label class="crud-field crud-toolbar__field">
          <span>晚归日期止</span>
          <input v-model="dateTo" type="date">
        </label>
        <div class="crud-toolbar__actions">
          <AppButton type="submit">查询</AppButton>
          <AppButton variant="ghost" @click="resetFilters">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="loading && !rows.length" :lines="6" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="晚归记录加载失败" @retry="load" />
      <AppEmptyState
        v-else-if="!rows.length"
        compact
        icon="apartment"
        title="暂无晚归记录"
        description="学生通过小程序提交后，记录会显示在这里。"
      />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th>学生</th>
              <th>学院 / 班级</th>
              <th>宿舍</th>
              <th>晚归时间</th>
              <th>晚归原因</th>
              <th>佐证材料</th>
              <th>登记信息</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td>
                <strong>{{ row.studentName }}</strong>
                <small>{{ row.studentNo }}</small>
              </td>
              <td>
                {{ row.className || '未分班' }}
                <small>{{ row.collegeName || '未知学院' }}</small>
              </td>
              <td>{{ dormText(row) }}</td>
              <td>{{ formatDateTime(row.lateTime) }}</td>
              <td class="late-return-page__reason">{{ row.reason }}</td>
              <td>
                <ul v-if="row.attachments.length" class="late-return-page__files">
                  <li v-for="file in row.attachments" :key="file.url">
                    <button type="button" class="late-return-page__file" @click="openPreview(file)">
                      <span v-if="isImageFile(file)" class="late-return-page__thumb" aria-hidden="true">图</span>
                      <span v-else class="late-return-page__ext" aria-hidden="true">{{ fileExt(file.name) }}</span>
                      <span class="late-return-page__file-name">{{ file.name }}</span>
                    </button>
                    <a class="late-return-page__download" :href="downloadUrl(file)" :download="file.name">下载</a>
                    <small>{{ formatFileSize(file.size) }}</small>
                  </li>
                </ul>
                <span v-else>—</span>
              </td>
              <td>
                {{ formatDateTime(row.createTime) }}
                <small v-if="row.submitIp">IP {{ row.submitIp }}</small>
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
        @update:page-num="(next: number) => { pageNum = next; load() }"
        @update:page-size="(next: number) => { pageSize = next; pageNum = 1; load() }"
      />
    </AppCard>

    <FilePreviewDialog ref="previewDialog" />
  </div>
</template>

<style scoped>
.late-return-page__reason {
  max-width: 22rem;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.late-return-page__files {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.late-return-page__files li {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  min-width: 0;
}

.late-return-page__file {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  min-width: 0;
  padding: 0;
  color: var(--color-brand);
  background: none;
  border: 0;
  cursor: pointer;
  text-align: left;
}

.late-return-page__file:hover .late-return-page__file-name {
  text-decoration: underline;
}

.late-return-page__file-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 12rem;
}

.late-return-page__thumb,
.late-return-page__ext {
  flex: 0 0 auto;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 1.75rem;
  height: 1.75rem;
  padding: 0 var(--space-1);
  font-size: var(--font-size-xs);
  font-weight: var(--font-weight-semibold);
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
  border-radius: var(--radius-s);
}

.late-return-page__download {
  flex: 0 0 auto;
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.late-return-page__download:hover {
  color: var(--color-brand);
}
</style>
