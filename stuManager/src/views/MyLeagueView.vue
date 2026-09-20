<script setup lang="ts">
/**
 * 我的团员（/my-league）—— 学生端查看本人团员档案。
 *
 * 只读页：团员档案由辅导员/书记在「团员管理」页建档与维护；
 * 学生在这里确认自己的团支部、入团日期与备注是否正确，有疑问找辅导员修改。
 * 无档案时后端返回 data=null（不是 404），据此显示空态而不是报错。
 */
import { computed, onMounted, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { fetchMyLeague, type PartyProfileVO } from '@/api/endpoints/party'
import { formatDate, formatDateTime } from '@/utils/format'

const profile = ref<PartyProfileVO | null>(null)
const loading = ref(false)
const error = ref<Error | null>(null)

async function reload(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    profile.value = await fetchMyLeague()
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('团员档案加载失败')
  } finally {
    loading.value = false
  }
}

/** 展示用字段（值为空时统一用「—」，避免出现空白格子） */
const facts = computed(() => {
  const item = profile.value
  if (!item) return []
  return [
    { label: '身份', value: item.derivedIdentityText ?? '团员' },
    { label: '姓名', value: item.personName ?? item.studentName ?? '—' },
    { label: '学号', value: item.studentNo ?? '—' },
    { label: '班级', value: item.className ?? '—' },
    { label: '团支部', value: item.branchName ?? '—' },
    { label: '入团日期', value: formatDate(item.joinDate) },
    { label: '登记时间', value: formatDateTime(item.createTime) },
    { label: '备注', value: item.remark ?? '—' },
  ]
})

onMounted(reload)
</script>

<template>
  <div class="my-league">
    <AppPageHeader
      title="我的团员"
      description="本人团员档案：团支部、入团日期与备注。档案由辅导员维护，如有出入请联系辅导员更正。"
    >
      <template #actions>
        <AppButton icon="refresh" :loading="loading" @click="reload">刷新</AppButton>
      </template>
    </AppPageHeader>

    <AppSkeleton v-if="loading && !profile" :lines="5" height="2.5rem" />
    <AppErrorState v-else-if="error" :error="error" title="团员档案加载失败" @retry="reload" />

    <AppCard v-else-if="!profile">
      <template #title>暂无团员档案</template>
      <template #description>团员档案由辅导员或学工书记录入</template>
      <AppEmptyState
        icon="myLeague"
        title="系统里还没有你的团员档案"
        description="如果你是团员但这里显示为空，请把团员证或入团志愿书信息交给辅导员，由老师在「团员管理」页补录。"
      />
    </AppCard>

    <AppCard v-else class="league-card" divided>
      <template #title>团员档案</template>
      <template #description>数据来自党团档案表（profileType=团员），只读</template>

      <div class="hero">
        <span class="hero__badge">{{ profile.derivedIdentityText ?? '团员' }}</span>
        <div>
          <p class="hero__name">{{ profile.personName ?? profile.studentName ?? '—' }}</p>
          <p class="hero__meta">
            {{ profile.studentNo ?? '—' }} · {{ profile.className ?? '未分班' }} ·
            {{ profile.branchName ?? '未填写团支部' }}
          </p>
        </div>
      </div>

      <dl class="facts">
        <div v-for="item in facts" :key="item.label">
          <dt>{{ item.label }}</dt>
          <dd>{{ item.value }}</dd>
        </div>
      </dl>

      <p class="note">
        <AppIcon name="info" :size="16" />
        <span>
          团员身份会影响入党流程中"仅团员必答"的步骤（如团组织推荐表）：有团员档案才需要提交。
        </span>
      </p>
    </AppCard>
  </div>
</template>

<style scoped>
.my-league {
  max-width: 900px;
}

.hero {
  display: flex;
  align-items: center;
  gap: var(--space-4);
  margin-bottom: var(--space-5);
  flex-wrap: wrap;
}

.hero__badge {
  padding: var(--space-1) var(--space-4);
  color: var(--color-text-inverse);
  font-size: var(--font-size-l);
  font-weight: var(--font-weight-semibold);
  background: var(--color-brand);
  border-radius: var(--radius-pill);
}

.hero__name {
  margin: 0;
  font-size: var(--font-size-xl);
  font-weight: var(--font-weight-semibold);
}

.hero__meta {
  margin: var(--space-1) 0 0;
  color: var(--color-text-tertiary);
  font-size: var(--font-size-s);
}

.facts {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-3);
  margin: 0;
}

.facts > div {
  padding: var(--space-3);
  background: var(--color-bg-canvas);
  border-radius: var(--radius-s);
}

.facts dt {
  color: var(--color-text-tertiary);
  font-size: var(--font-size-xs);
}

.facts dd {
  margin: var(--space-1) 0 0;
  font-weight: var(--font-weight-medium);
  overflow-wrap: anywhere;
}

.note {
  display: flex;
  align-items: flex-start;
  gap: var(--space-2);
  margin: var(--space-5) 0 0;
  padding: var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
  line-height: var(--line-height-normal);
  background: var(--color-info-weak);
  border-radius: var(--radius-s);
}

@media (max-width: 767px) {
  .facts {
    grid-template-columns: 1fr;
  }
}
</style>
