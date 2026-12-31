<script setup lang="ts">
import { computed, onMounted, ref, shallowRef } from 'vue'
import { useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import EducationHeader from '@/components/education/EducationHeader.vue'
import OrgCanvas from '@/components/education/OrgCanvas.vue'
import { fetchClassPage, fetchCollegePage, fetchMajorPage, type EducationNode } from '@/api/endpoints/edu'
import { readPages } from '@/api/readPages'
import { useUserStore } from '@/stores/user'

const user = useUserStore()
const router = useRouter()
const tree = shallowRef<EducationNode[]>([])
const selected = shallowRef<EducationNode | null>(null)
const error = shallowRef<unknown>(null)
const loading = ref(false)
const count = computed(() => tree.value.reduce((value, college) => {
  const majors = college.children ?? []
  return { majors: value.majors + majors.length, classes: value.classes + majors.reduce((total, major) => total + (major.children?.length ?? 0), 0) }
}, { majors: 0, classes: 0 }))

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    const [colleges, majors, classes] = await Promise.all([
      readPages((pageNum, pageSize) => fetchCollegePage({ pageNum, pageSize }, { silent: true })),
      user.hasPerm('system:major:list')
        ? readPages((pageNum, pageSize) => fetchMajorPage({ pageNum, pageSize }, { silent: true }))
        : Promise.resolve([]),
      user.hasPerm('system:major:list') && user.hasPerm('system:class:list')
        ? readPages((pageNum, pageSize) => fetchClassPage({ pageNum, pageSize }, { silent: true }))
        : Promise.resolve([]),
    ])
    let nodeId = 0
    const byMajor = new Map<number, EducationNode[]>()
    for (const row of classes) {
      const children = byMajor.get(row.majorId) ?? []
      children.push({ id: ++nodeId, recordId: row.id, name: row.className, code: row.classCode, status: row.status, kind: '班级' })
      byMajor.set(row.majorId, children)
    }
    const byCollege = new Map<number, EducationNode[]>()
    for (const row of majors) {
      const children = byCollege.get(row.collegeId) ?? []
      children.push({
        id: ++nodeId, recordId: row.id, name: row.majorName, code: row.majorCode, status: row.status,
        kind: '专业', children: byMajor.get(row.id),
      })
      byCollege.set(row.collegeId, children)
    }
    tree.value = colleges.map(row => ({
      id: ++nodeId, recordId: row.id, name: row.collegeName, code: row.collegeCode, status: row.status,
      kind: '学院', children: byCollege.get(row.id),
    }))
    selected.value = null
  } catch (cause) {
    error.value = cause
  } finally {
    loading.value = false
  }
}

function openList(node: EducationNode): void {
  void router.push({ path: { 学院: '/college', 专业: '/major', 班级: '/class' }[node.kind], query: { keyword: node.code } })
}

onMounted(load)
</script>

<template>
  <div class="advanced-page" :aria-busy="loading">
    <EducationHeader current="map" title="教学组织" description="" />
    <AppErrorState v-if="error" :error="error" @retry="load" />
    <AppSkeleton v-else-if="loading && !tree.length" />
    <AppEmptyState v-else-if="!tree.length" title="暂无教学组织" icon="college" />
    <section v-else class="org-workspace m-surface" aria-label="教学组织">
      <header class="org-workspace__bar">
        <dl class="org-workspace__counts">
          <div><dt>学院</dt><dd>{{ tree.length }}</dd></div>
          <div v-if="user.hasPerm('system:major:list')"><dt>专业</dt><dd>{{ count.majors }}</dd></div>
          <div v-if="user.hasPerm('system:major:list') && user.hasPerm('system:class:list')">
            <dt>班级</dt><dd>{{ count.classes }}</dd>
          </div>
        </dl>
        <div class="org-workspace__selection" aria-live="polite">
          <template v-if="selected">
            <div><strong>{{ selected.name }}</strong><small>{{ selected.kind }} · {{ selected.code }}</small></div>
            <AppButton size="s" @click="openList(selected)">查看列表</AppButton>
          </template>
        </div>
      </header>
      <OrgCanvas :tree="tree" :selected-id="selected?.id ?? null" @select="selected = $event" />
    </section>
  </div>
</template>

<style scoped>
.org-workspace { min-width: 0; border-radius: var(--r-xl); }

.org-workspace__bar,
.org-workspace__counts,
.org-workspace__counts div,
.org-workspace__selection {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.org-workspace__bar { justify-content: space-between; padding: 12px 16px; }
.org-workspace__counts { margin: 0; }
.org-workspace__counts div {
  gap: 6px;
  padding: 5px 12px;
  border-radius: var(--radius-pill);
  background: var(--groove-bg);
  white-space: nowrap;
}
.org-workspace__counts dt, .org-workspace__selection small { color: var(--ink-muted); }
.org-workspace__counts dd { margin: 0; color: var(--ink); font-weight: 650; font-variant-numeric: tabular-nums; }
.org-workspace__selection { min-width: 0; min-height: 32px; }
.org-workspace__selection strong, .org-workspace__selection small { display: block; overflow-wrap: anywhere; }
.org-workspace__selection:empty { display: none; }
.org-workspace :deep(.org-canvas) { border-radius: 0 0 var(--r-xl) var(--r-xl); border-width: 1px 0 0; box-shadow: none; }
</style>
