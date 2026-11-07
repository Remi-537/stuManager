<script setup lang="ts">
/**
 * 政审统计（教师端 /enlist-admin/political，从征兵管理页「政审统计」按钮进入）。
 *
 * 展示「征兵工作资料」政审统计 Sheet 导入的寄送记录（按批次/学院/班级），
 * 数据范围由后端强制：admin 全量、书记/院长本院、辅导员本班（按导入文本匹配）。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import AdminWorkspaceHeader from '@/components/admin/AdminWorkspaceHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  exportEnlistPolitical,
  pageEnlistPolitical,
  type EnlistPoliticalVO,
} from '@/api/endpoints/enlist'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'

const toast = useToast()
const userStore = useUserStore()
const router = useRouter()

const canExport = computed(() => userStore.hasPerm('enlist:record:export'))

const filters = reactive({
  applyYear: String(new Date().getFullYear()),
  keyword: '',
})
const pageNum = ref(1)
const pageSize = ref(20)
const total = ref(0)
const rows = ref<EnlistPoliticalVO[]>([])
const loading = ref(false)
const loadError = ref<Error | null>(null)
const exporting = ref(false)

function queryParams(): { applyYear?: string; keyword?: string; pageNum?: number; pageSize?: number } {
  return {
    applyYear: filters.applyYear.trim() || undefined,
    keyword: filters.keyword.trim() || undefined,
  }
}

async function loadList(): Promise<void> {
  loading.value = true
  loadError.value = null
  try {
    const result = await pageEnlistPolitical({ ...queryParams(), pageNum: pageNum.value, pageSize: pageSize.value })
    rows.value = result.records
    total.value = Number(result.total)
  } catch (caught) {
    loadError.value = caught instanceof Error ? caught : new Error('政审统计加载失败')
  } finally {
    loading.value = false
  }
}

function resetAndLoad(): void {
  pageNum.value = 1
  void loadList()
}

function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  URL.revokeObjectURL(url)
}

async function exportCurrent(): Promise<void> {
  exporting.value = true
  try {
    const blob = await exportEnlistPolitical(queryParams())
    const year = filters.applyYear.trim() || '全部'
    saveBlob(blob, `政审统计_${year}.xlsx`)
    toast.success('导出完成')
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '导出失败')
  } finally {
    exporting.value = false
  }
}

function text(value: string | null | undefined): string {
  return value && value.trim() ? value : '—'
}

onMounted(() => {
  void loadList()
})
</script>

<template>
  <div class="crud-page enlist-page">
    <AdminWorkspaceHeader
      title="政审统计"
      description="政审表寄送记录（来自征兵工作资料导入），按批次/学院/班级登记；数据范围与征兵管理一致。"
    >
      <template #actions>
        <AppButton @click="router.push('/enlist-admin')">返回征兵管理</AppButton>
        <AppButton v-if="canExport" variant="primary" :loading="exporting" @click="exportCurrent">
          导出政审统计
        </AppButton>
      </template>
    </AdminWorkspaceHeader>

    <AppCard>
      <div class="crud-toolbar">
        <AppInput v-model="filters.applyYear" label="应征年份" placeholder="yyyy" :maxlength="4" @keyup.enter="resetAndLoad" />
        <AppInput v-model="filters.keyword" label="关键词" placeholder="学院/班级/班主任/学生/运单号" @keyup.enter="resetAndLoad" />
        <div class="crud-toolbar__actions">
          <AppButton variant="primary" @click="resetAndLoad">查询</AppButton>
        </div>
      </div>

      <AppSkeleton v-if="loading && !rows.length" :lines="8" height="2rem" />
      <AppErrorState v-else-if="loadError" :error="loadError" title="政审统计加载失败" @retry="loadList" />
      <AppEmptyState v-else-if="!rows.length" title="暂无政审统计" description="导入征兵工作资料（含政审统计 Sheet）后在此展示。" />

      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th>序号</th>
              <th>批次</th>
              <th>学院</th>
              <th>班级（专业全称）</th>
              <th>班主任</th>
              <th>政审学生</th>
              <th>学历情况</th>
              <th>学制</th>
              <th>邮政运单号</th>
              <th>收件人</th>
              <th>收件地址</th>
              <th>寄件人</th>
              <th>备注</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(row, index) in rows" :key="row.id">
              <td>{{ (pageNum - 1) * pageSize + index + 1 }}</td>
              <td>{{ text(row.batch) }}</td>
              <td>{{ text(row.collegeName) }}</td>
              <td>{{ text(row.className) }}</td>
              <td>{{ text(row.classTeacher) }}</td>
              <td>{{ text(row.reviewStudents) }}</td>
              <td>{{ text(row.educationStatus) }}</td>
              <td>{{ text(row.schoolingYears) }}</td>
              <td>{{ text(row.trackingNo) }}</td>
              <td>{{ text(row.receiver) }}</td>
              <td class="enlist-cell-wide">{{ text(row.receiverAddress) }}</td>
              <td>{{ text(row.sender) }}</td>
              <td class="enlist-cell-wide">{{ text(row.remark) }}</td>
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
        @update:page-num="(next: number) => { pageNum = next; loadList() }"
        @update:page-size="(next: number) => { pageSize = next; pageNum = 1; loadList() }"
      />
    </AppCard>
  </div>
</template>
