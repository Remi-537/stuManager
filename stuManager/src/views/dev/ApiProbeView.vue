<script setup lang="ts">
/**
 * 开发期自测台（`import.meta.env.DEV` 才会注册路由，生产构建不含入口）。
 *
 * 存在理由：模块 1 交付的基础设施里，有一部分在仪表盘/登录页上**跑不到全部分支** ——
 *   - http.ts 的 400 / 403 / 404 / 网络错误分支；
 *   - AppPagination（模块 1 没有列表页）；
 *   - Toast / Confirm / 各类空态错误态。
 * 与其"写好了但没验证过"，不如提供一个可重复执行的自测台，把证据留下来。
 */
import { ref } from 'vue'

import AppBadge from '@/components/AppBadge.vue'
import AppButton from '@/components/AppButton.vue'
import AppRefreshButton from '@/components/AppRefreshButton.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppInput from '@/components/AppInput.vue'
import AppPageHeader from '@/components/AppPageHeader.vue'
import AppPagination from '@/components/AppPagination.vue'
import AppSkeleton from '@/components/AppSkeleton.vue'
import { BizError, NetError, http, request } from '@/api/http'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'

const toast = useToast()
const confirm = useConfirm()

const text = ref('')
const password = ref('')
const errorText = ref('')
const errorInput = ref('')
const pageNum = ref(3)
const pageSize = ref(10)

interface ProbeRow {
  name: string
  expected: string
  actual: string
  pass: boolean | null
}

const rows = ref<ProbeRow[]>([])
const running = ref(false)

function record(name: string, expected: string, actual: string, pass: boolean | null): void {
  rows.value = [...rows.value, { name, expected, actual, pass }]
}

/**
 * 六类响应的映射验证。
 * 期望：成功 → 直接拿到 body.data（数组长度可断言）；
 *      其余 → 抛出带 code / 可读 message 的错误，且 code 与后端 body.code 一致。
 */
async function runProbe(): Promise<void> {
  running.value = true
  rows.value = []

  const cases: Array<{ name: string; expected: string; run: () => Promise<unknown> }> = [
    {
      name: '200 成功（GET /dashboard/summary）',
      expected: '不抛错，返回对象且含 teacherCount',
      run: async () => {
        const data = await http.get<{ teacherCount: number }>('/dashboard/summary', { silent: true })
        if (typeof data?.teacherCount !== 'number') throw new Error('返回体缺少 teacherCount')
        return `teacherCount=${data.teacherCount}`
      },
    },
    {
      name: '400 参数错误（POST /auth/login 空 body）',
      expected: 'BizError code=400，msg 为后端文案',
      run: async () => {
        try {
          await http.post('/auth/login', { data: {}, authRedirect: false, silent: true })
        } catch (error) {
          if (error instanceof BizError && error.code === 400) return `BizError 400「${error.message}」`
          throw new Error(`期望 BizError(400)，实际 ${String(error)}`)
        }
        throw new Error('期望抛错但成功返回')
      },
    },
    {
      name: '401 未登录（GET /auth/me）',
      expected: 'BizError code=401，msg 为登录过期文案',
      run: async () => {
        try {
          await http.get('/auth/me', { authRedirect: false, silent: true })
        } catch (error) {
          if (error instanceof BizError && error.code === 401) return `BizError 401「${error.message}」`
          throw new Error(`期望 BizError(401)，实际 ${String(error)}`)
        }
        throw new Error('期望抛错但成功返回')
      },
    },
    {
      name: '403 无权限（GET /system/menu/tree，需 system:role:assign）',
      expected: 'BizError code=403；管理员访问则为 200（角色相关）',
      run: async () => {
        try {
          await http.get('/system/menu/tree', { silent: true })
          return '200 —— 当前账号是管理员，本用例在管理员下不产生 403（换学生账号可验）'
        } catch (error) {
          if (error instanceof BizError && error.code === 403) return `BizError 403「${error.message}」`
          throw new Error(`期望 BizError(403)，实际 ${String(error)}`)
        }
      },
    },
    {
      name: '404 资源不存在（GET /notice/99999999）',
      expected: 'BizError code=404，msg 为资源不存在',
      run: async () => {
        try {
          await http.get('/notice/99999999', { silent: true })
        } catch (error) {
          if (error instanceof BizError && error.code === 404) return `BizError 404「${error.message}」`
          throw new Error(`期望 BizError(404)，实际 ${String(error)}`)
        }
        throw new Error('期望抛错但成功返回')
      },
    },
    {
      name: '网络错误（请求不存在的端口 127.0.0.1:9）',
      expected: 'NetError，可读中文说明',
      run: async () => {
        try {
          await request('GET', 'http://127.0.0.1:9/nope', { silent: true, timeoutMs: 2000 })
        } catch (error) {
          if (error instanceof NetError) return `NetError「${error.message}」`
          throw new Error(`期望 NetError，实际 ${String(error)}`)
        }
        throw new Error('期望抛错但成功返回')
      },
    },
    {
      name: '非 JSON 响应（访问 Vite 首页 HTML）',
      expected: 'NetError，提示"服务返回异常"',
      run: async () => {
        try {
          await request('GET', '/index.html', { silent: true })
        } catch (error) {
          if (error instanceof NetError) return `NetError「${error.message}」`
          throw new Error(`期望 NetError，实际 ${String(error)}`)
        }
        throw new Error('期望抛错但成功返回')
      },
    },
  ]

  for (const item of cases) {
    try {
      const actual = String(await item.run())
      record(item.name, item.expected, actual, true)
    } catch (error) {
      record(item.name, item.expected, error instanceof Error ? error.message : String(error), false)
    }
  }

  running.value = false
}

async function askConfirm(): Promise<void> {
  const ok = await confirm.ask({
    title: '删除确认（自测）',
    message: '这是一个不会真正删除任何数据的确认弹窗，用于验证焦点、Esc 与遮罩行为。',
    confirmText: '确认删除',
    tone: 'danger',
  })
  toast.info(ok ? '你点了确认' : '你取消了操作')
}
</script>

<template>
  <div class="probe">
    <AppPageHeader
      title="组件与接口自测台"
      description="仅开发环境可用（import.meta.env.DEV）。用于验证基础组件的全部状态与 http 层的六类响应映射。"
    />

    <AppCard>
      <template #title>一、http 层映射</template>
      <template #description>
        逐项验证：成功直接返回 data；失败抛 BizError/NetError 且带后端原始 msg。
      </template>
      <template #actions>
        <AppButton variant="primary" :loading="running" @click="runProbe">运行探测</AppButton>
      </template>

      <ul v-if="rows.length" class="probe__rows">
        <li v-for="(row, index) in rows" :key="index" class="probe__row" :class="{ 'is-fail': row.pass === false }">
          <p class="probe__name">{{ row.pass === false ? '✗' : '✓' }} {{ row.name }}</p>
          <p class="probe__meta">期望：{{ row.expected }}</p>
          <p class="probe__meta">实际：{{ row.actual }}</p>
        </li>
      </ul>
      <AppEmptyState v-else compact title="尚未运行" description="点右上角「运行探测」开始。" />
    </AppCard>

    <AppCard>
      <template #title>二、基础组件状态</template>
      <template #description>按钮 / 输入 / 徽标 / 骨架 / 空态 / 错误态 / 分页 的全部状态。</template>

      <div class="probe__grid">
        <section>
          <h3>按钮</h3>
          <div class="probe__wrap">
            <AppButton variant="primary">主按钮</AppButton>
            <AppButton>次按钮</AppButton>
            <AppButton variant="ghost">幽灵按钮</AppButton>
            <AppButton variant="danger">危险按钮</AppButton>
            <AppButton variant="primary" loading>加载中</AppButton>
            <AppButton disabled>禁用</AppButton>
            <AppButton icon="plus" variant="primary">带图标</AppButton>
            <AppRefreshButton label="刷新图标按钮示例" />
          </div>
        </section>

        <section>
          <h3>输入</h3>
          <div class="probe__stack">
            <AppInput v-model="text" label="普通" placeholder="请输入内容" hint="这是提示文案" />
            <AppInput
              v-model="password"
              label="密码"
              type="password"
              revealable
              placeholder="请输入密码"
            />
            <AppInput v-model="errorInput" label="校验失败" :error="errorText || '账号或密码错误'" />
            <AppInput v-model="text" label="禁用" disabled placeholder="不可编辑" />
            <AppButton size="s" @click="errorText = errorText ? '' : '这是一条后端返回的错误文案'">
              切换错误态
            </AppButton>
          </div>
        </section>

        <section>
          <h3>徽标 / 骨架</h3>
          <div class="probe__stack">
            <p>角标：<AppBadge :count="3" /> <AppBadge :count="128" /> <AppBadge :count="0" /></p>
            <AppSkeleton :lines="3" />
            <AppSkeleton variant="block" height="64px" />
            <AppSkeleton variant="circle" height="40px" />
          </div>
        </section>

        <section>
          <h3>空态 / 错误态</h3>
          <div class="probe__stack">
            <AppCard compact><AppEmptyState compact title="暂无数据" description="这里会显示说明文案。" /></AppCard>
            <AppCard compact>
              <AppErrorState compact :error="new Error('网络连接失败，请检查网络后重试')" @retry="toast.info('触发了重试')" />
            </AppCard>
          </div>
        </section>

        <section>
          <h3>分页</h3>
          <div class="probe__stack">
            <p class="probe__meta">当前 pageNum={{ pageNum }} pageSize={{ pageSize }}</p>
            <AppPagination
              v-model:page-num="pageNum"
              v-model:page-size="pageSize"
              :total="248"
            />
            <AppPagination v-model:page-num="pageNum" v-model:page-size="pageSize" :total="0" />
          </div>
        </section>

        <section>
          <h3>Toast / Confirm</h3>
          <div class="probe__wrap">
            <AppButton @click="toast.success('操作成功')">成功提示</AppButton>
            <AppButton @click="toast.error('账号或密码错误')">错误提示</AppButton>
            <AppButton @click="toast.warning('口径与列表不一致，请查看说明')">警告提示</AppButton>
            <AppButton @click="toast.info('这是一条信息')">信息提示</AppButton>
            <AppButton variant="danger" @click="askConfirm">打开确认弹窗</AppButton>
          </div>
        </section>
      </div>
    </AppCard>
  </div>
</template>

<style scoped>
.probe {
  max-width: 1100px;
}

.probe__rows {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.probe__row {
  padding: var(--space-3);
  background: var(--color-success-weak);
  border-left: 3px solid var(--color-success);
  border-radius: var(--radius-xs);
}

.probe__row.is-fail {
  background: var(--color-danger-weak);
  border-left-color: var(--color-danger);
}

.probe__name {
  margin: 0;
  font-size: var(--font-size-m);
  font-weight: var(--font-weight-medium);
}

.probe__meta {
  margin: var(--space-1) 0 0;
  font-size: var(--font-size-s);
  color: var(--color-text-secondary);
  overflow-wrap: anywhere;
}

.probe__grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
  gap: var(--space-5);
}

.probe__grid h3 {
  margin: 0 0 var(--space-3);
  font-size: var(--font-size-m);
  color: var(--color-text-secondary);
}

.probe__wrap {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
}

.probe__stack {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.probe + * {
  margin-top: var(--space-6);
}

:deep(.card + .card) {
  margin-top: var(--space-5);
}
</style>
