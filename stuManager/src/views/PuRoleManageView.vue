<script setup lang="ts">
/**
 * 活动 PU 档位（系统管理 · admin）。
 *
 * 只维护**全局模板**：活动发布时勾选开放哪些档位、并可覆盖分值；
 * 活动专属身份在活动发布弹窗里维护，不在这里增删。
 */
import { computed, onMounted, reactive, ref } from 'vue'

import AppButton from '@/components/AppButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import CampusHeader from '@/components/campus/CampusHeader.vue'
import '@/styles/campus.css'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  createPuRole,
  deletePuRole,
  listPuRoles,
  updatePuRole,
  type PuRoleForm,
} from '@/api/endpoints/puRole'
import type { PuRoleVO } from '@/api/endpoints/activity'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'

const toast = useToast()
const confirm = useConfirm()

const rows = ref<PuRoleVO[]>([])
const keyword = ref('')
const status = ref<number | null>(null)
const loading = ref(false)
const error = ref<Error | null>(null)

const dialogRef = ref<HTMLDialogElement | null>(null)
const editing = ref<PuRoleVO | null>(null)
const form = reactive({
  roleCode: '',
  roleName: '',
  defaultPu: '1',
  sort: '0',
  status: 0 as number,
  remark: '',
})
const formError = ref('')
const saving = ref(false)

const isEdit = computed(() => editing.value !== null)

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    rows.value = await listPuRoles(keyword.value.trim() || undefined, status.value ?? undefined)
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('PU 档位加载失败')
  } finally {
    loading.value = false
  }
}

function search(): void {
  void load()
}

function reset(): void {
  keyword.value = ''
  status.value = null
  void load()
}

function openCreate(): void {
  editing.value = null
  form.roleCode = ''
  form.roleName = ''
  form.defaultPu = '1'
  form.sort = '0'
  form.status = 0
  form.remark = ''
  formError.value = ''
  dialogRef.value?.showModal()
}

function openEdit(row: PuRoleVO): void {
  editing.value = row
  form.roleCode = row.roleCode
  form.roleName = row.roleName
  form.defaultPu = String(row.defaultPu ?? 1)
  form.sort = String(row.sort ?? 0)
  form.status = row.status ?? 0
  form.remark = row.remark ?? ''
  formError.value = ''
  dialogRef.value?.showModal()
}

function closeDialog(): void {
  dialogRef.value?.close()
}

async function submit(): Promise<void> {
  formError.value = ''
  const score = Number(form.defaultPu)
  if (!form.roleCode.trim()) {
    formError.value = '请填写角色编码'
    return
  }
  if (!form.roleName.trim()) {
    formError.value = '请填写角色名称'
    return
  }
  if (!Number.isFinite(score) || score < 0 || score > 20) {
    formError.value = '默认 PU 分值须在 0~20 之间'
    return
  }
  if (Math.round(score * 2) !== score * 2) {
    formError.value = '默认 PU 分值必须是 0.5 的倍数'
    return
  }
  const payload: PuRoleForm = {
    roleCode: form.roleCode.trim(),
    roleName: form.roleName.trim(),
    defaultPu: score,
    sort: form.sort ? Number(form.sort) : 0,
    status: form.status,
    remark: form.remark.trim() || null,
  }
  saving.value = true
  try {
    if (editing.value) {
      await updatePuRole(editing.value.id, payload)
      toast.success('档位已保存')
    } else {
      await createPuRole(payload)
      toast.success('档位已创建')
    }
    closeDialog()
    void load()
  } catch (caught) {
    formError.value = caught instanceof Error ? caught.message : '保存失败'
  } finally {
    saving.value = false
  }
}

async function remove(row: PuRoleVO): Promise<void> {
  const ok = await confirm.ask({
    title: '删除档位',
    message: `确定删除「${row.roleName}」吗？已被报名引用的档位不能删除，请改为停用。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!ok) return
  try {
    await deletePuRole(row.id)
    toast.success('档位已删除')
    void load()
  } catch {
    // 全局拦截器会提示“已被报名引用”等 400 文案
  }
}

onMounted(load)
</script>

<template>
  <div class="crud-page campus-page">
    <CampusHeader current="pu"
      title="活动PU档位"
      description="维护全局参与身份模板（观众/参赛者等）及默认分值；活动发布时可选择开放档位并覆盖分值。"
    >
      <template #actions>
        <AppButton variant="primary" @click="openCreate">新增档位</AppButton>
      </template>
    </CampusHeader>
    <aside class="campus-guidance"><strong>模板与活动</strong><span>这里维护可复用的全局参与身份模板；单个活动的开放身份及覆盖分值，仍在活动发布或编辑中配置。</span></aside>

    <p class="pu-role-note">
      此处只维护全局模板；活动专属身份在「活动管理 → 发布/编辑」中配置。默认分值 0~20、0.5 步进，0 = 不计分。
    </p>

    <AppCard class="section" divided>
      <form class="crud-toolbar" role="search" @submit.prevent="search">
        <AppInput v-model="keyword" class="crud-toolbar__field" label="搜索" type="search"
          placeholder="编码 / 名称" />
        <label class="crud-field crud-toolbar__field">
          <span>状态</span>
          <select v-model.number="status" @change="search">
            <option :value="null">全部状态</option>
            <option :value="0">启用</option>
            <option :value="1">停用</option>
          </select>
        </label>
        <div class="crud-toolbar__actions">
          <AppButton type="submit">查询</AppButton>
          <AppButton variant="ghost" @click="reset">重置</AppButton>
        </div>
      </form>

      <AppSkeleton v-if="loading && !rows.length" :lines="5" height="3rem" />
      <AppErrorState v-else-if="error" :error="error" title="PU 档位加载失败" @retry="load" />
      <AppEmptyState
        v-else-if="!rows.length"
        compact
        icon="activity"
        title="暂无 PU 档位"
        description="点击右上角「新增档位」创建全局参与身份模板。"
      />
      <div v-else class="crud-table-wrap">
        <table class="crud-table">
          <thead>
            <tr>
              <th>编码</th>
              <th>名称</th>
              <th>默认 PU</th>
              <th>排序</th>
              <th>状态</th>
              <th>备注</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in rows" :key="row.id">
              <td><code>{{ row.roleCode }}</code></td>
              <td><strong>{{ row.roleName }}</strong></td>
              <td>{{ Number(row.defaultPu ?? 0).toFixed(1) }}</td>
              <td>{{ row.sort ?? 0 }}</td>
              <td>
                <span class="pu-role-status" :class="row.status === 0 ? 'is-on' : 'is-off'">
                  {{ row.statusText || (row.status === 0 ? '启用' : '停用') }}
                </span>
              </td>
              <td>{{ row.remark || '—' }}</td>
              <td>
                <div class="crud-row-actions">
                  <AppButton size="s" @click="openEdit(row)">编辑</AppButton>
                  <AppButton size="s" variant="danger" @click="remove(row)">删除</AppButton>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </AppCard>

    <dialog ref="dialogRef" class="crud-dialog" aria-labelledby="pu-role-title">
      <form class="crud-dialog__body" novalidate @submit.prevent="submit">
        <header class="crud-dialog__header">
          <div>
            <h2 id="pu-role-title" class="crud-dialog__title">{{ isEdit ? '编辑档位' : '新增档位' }}</h2>
            <p class="crud-dialog__desc">编码建立后不建议修改；已被报名引用的档位只能停用。</p>
          </div>
          <button type="button" class="crud-dialog__close" aria-label="关闭" @click="closeDialog">×</button>
        </header>

        <div class="crud-form">
          <AppInput v-model="form.roleCode" label="角色编码" required :maxlength="30"
            :disabled="isEdit" placeholder="如：audience" hint="小写字母开头，可含数字/下划线" />
          <AppInput v-model="form.roleName" label="角色名称" required :maxlength="30"
            placeholder="如：观众" />
          <AppInput v-model="form.defaultPu" label="默认 PU 分值" inputmode="decimal"
            hint="0~20，0.5 步进；0 = 不计分" />
          <AppInput v-model="form.sort" label="排序" inputmode="numeric" hint="越小越靠前" />
          <label class="crud-field">
            <span>状态</span>
            <select v-model.number="form.status">
              <option :value="0">启用</option>
              <option :value="1">停用</option>
            </select>
          </label>
          <AppInput v-model="form.remark" label="备注" :maxlength="255" />
          <p v-if="formError" class="crud-form-error" role="alert">{{ formError }}</p>
        </div>

        <footer class="crud-dialog__footer">
          <AppButton variant="ghost" @click="closeDialog">取消</AppButton>
          <AppButton type="submit" variant="primary" :loading="saving">保存</AppButton>
        </footer>
      </form>
    </dialog>
  </div>
</template>

<style scoped>
.section {
  margin-top: var(--space-4);
}

.pu-role-note {
  margin: 0 0 var(--space-3);
  color: var(--color-text-secondary);
  font-size: var(--font-size-s);
}

.pu-role-status {
  display: inline-block;
  padding: 2px var(--space-2);
  border-radius: var(--radius-pill);
  font-size: var(--font-size-xs);
}

.pu-role-status.is-on {
  color: var(--color-brand);
  background: var(--color-brand-weak);
}

.pu-role-status.is-off {
  color: var(--color-text-secondary);
  background: var(--color-bg-sunken);
}
</style>
