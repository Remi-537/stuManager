<script setup lang="ts">
import AppButton from '@/components/AppButton.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import type { DictOption } from '@/api/endpoints/dict'
import type { usePagedList } from '@/composables/usePagedList'
import { useUserStore } from '@/stores/user'

defineProps<{
  items: ReturnType<typeof usePagedList<DictOption>>
  ready: boolean
}>()

const emit = defineEmits<{ edit: [item: DictOption]; remove: [item: DictOption] }>()
const user = useUserStore()
</script>

<template>
  <div class="dict-items" :aria-busy="items.loading.value">
    <AppErrorState v-if="items.error.value" compact :error="items.error.value" @retry="items.load" />
    <AppSkeleton v-else-if="!ready" :lines="4" height="1.75rem" />
    <AppEmptyState v-else-if="!items.rows.value.length" compact title="暂无字典项" />
    <div v-else class="advanced-scroll dict-items__table">
      <table class="advanced-table">
        <thead>
          <tr><th scope="col">标签</th><th scope="col">值</th><th scope="col">排序</th><th scope="col">状态</th><th scope="col">操作</th></tr>
        </thead>
        <tbody>
          <tr v-for="item in items.rows.value" :key="item.id">
            <td>{{ item.dictLabel }}</td>
            <td>{{ item.dictValue }}</td>
            <td>{{ item.sort ?? '—' }}</td>
            <td>{{ item.status === 1 ? '停用' : '正常' }}</td>
            <td>
              <AppButton v-if="user.hasPerm('system:dict:update')" variant="ghost" size="s" :disabled="items.loading.value" @click="emit('edit', item)">编辑</AppButton>
              <AppButton v-if="user.hasPerm('system:dict:delete')" variant="ghost" size="s" :disabled="items.loading.value" @click="emit('remove', item)">删除</AppButton>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <AppPagination
      v-if="ready && !items.error.value && items.total.value"
      :page-num="items.pageNum.value"
      :page-size="items.pageSize.value"
      :total="items.total.value"
      :disabled="items.loading.value"
      @update:page-num="items.go"
      @update:page-size="items.resize"
    />
  </div>
</template>

<style scoped>
.dict-items { display: grid; grid-template-rows: minmax(0, 1fr) auto; min-height: 0; }
.dict-items__table { overflow: auto; }
</style>
