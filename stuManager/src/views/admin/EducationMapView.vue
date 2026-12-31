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
  <div class="advanced-page">
    <EducationHeader current="map" title="教学组织" description="" />
    <AppErrorState v-if="error" :error="error" @retry="load" />
    <AppSkeleton v-else-if="loading" />
    <AppEmptyState v-else-if="!tree.length" title="暂无教学组织" icon="college" />
    <OrgCanvas v-else :tree="tree" :selected-id="selected?.id ?? null" @select="selected = $event">
      <template #tl>
        <div class="org-panel m-float map-count">
          <strong>{{ tree.length }} 个学院</strong>
          <span v-if="user.hasPerm('system:major:list')">{{ count.majors }} 个专业</span>
          <span v-if="user.hasPerm('system:major:list') && user.hasPerm('system:class:list')">{{ count.classes }} 个班级</span>
        </div>
      </template>
      <template #tr>
        <div v-if="selected" class="org-panel m-float map-count">
          <strong>{{ selected.name }}</strong>
          <span>{{ selected.kind }} · {{ selected.code }}</span>
          <AppButton size="s" @click="openList(selected)">查看列表</AppButton>
        </div>
      </template>
    </OrgCanvas>
  </div>
</template>

<style scoped>
.map-count { display: grid; gap: 5px; padding: 12px; border-radius: var(--r-md); }
@media (max-width: 620px) {
  .map-count { max-width: 140px; }
}
</style>
