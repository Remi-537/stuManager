<script setup lang="ts">
/**
 * 用户菜单（顶栏右侧）+ 资料弹窗。
 *
 * 菜单实现选择：自绘按钮 + `role="menu"`，而不是依赖 Popover API
 * （`popover` 属较新的 Baseline，目标浏览器矩阵未全部核实，见设计基线 §11）。
 * 键盘行为：Enter/Space 打开、↓ 聚焦首项、Esc 关闭并把焦点交还触发按钮、点击外部关闭。
 *
 * 退出登录：先用原生 `<dialog>` 二次确认（不可逆操作），
 * 成功后清空本地状态（含界面状态）并跳转登录页。
 */
import { nextTick, onBeforeUnmount, ref } from 'vue'
import { useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppIcon from '@/components/AppIcon.vue'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { useSubmitGuard } from '@/composables/useSubmitGuard'
import { useUiStore } from '@/stores/ui'
import { useUserStore } from '@/stores/user'
import { uploadAvatar } from '@/api/endpoints/auth'

const router = useRouter()
const userStore = useUserStore()
const uiStore = useUiStore()
const toast = useToast()
const confirm = useConfirm()
const { pending: loggingOut, guard } = useSubmitGuard()

const open = ref(false)
const triggerRef = ref<HTMLButtonElement | null>(null)
const menuRef = ref<HTMLElement | null>(null)
const firstItemRef = ref<HTMLButtonElement | null>(null)

const profileOpen = ref(false)
const profileDialogRef = ref<HTMLDialogElement | null>(null)
const avatarInputRef = ref<HTMLInputElement | null>(null)
const avatarUploading = ref(false)

function onDocumentClick(event: MouseEvent): void {
  const target = event.target as Node | null
  if (!target) return
  if (menuRef.value?.contains(target) || triggerRef.value?.contains(target)) return
  open.value = false
}

function toggle(): void {
  open.value = !open.value
  if (open.value) {
    document.addEventListener('click', onDocumentClick)
    void nextTick(() => firstItemRef.value?.focus())
  } else {
    document.removeEventListener('click', onDocumentClick)
  }
}

function closeMenu(returnFocus = true): void {
  if (!open.value) return
  open.value = false
  document.removeEventListener('click', onDocumentClick)
  if (returnFocus) triggerRef.value?.focus()
}

function onTriggerKeydown(event: KeyboardEvent): void {
  if (event.key === 'ArrowDown' && !open.value) {
    event.preventDefault()
    toggle()
  }
}

function onMenuKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape') {
    event.preventDefault()
    closeMenu()
  }
}

onBeforeUnmount(() => {
  document.removeEventListener('click', onDocumentClick)
})

function openProfile(): void {
  closeMenu(false)
  profileOpen.value = true
  void nextTick(() => {
    const dialog = profileDialogRef.value
    if (dialog && !dialog.open) dialog.showModal()
  })
}

function openChangePassword(): void {
  closeMenu(false)
  void router.push('/change-password')
}

function closeProfile(): void {
  profileDialogRef.value?.close()
  profileOpen.value = false
  triggerRef.value?.focus()
}

async function onLogout(): Promise<void> {
  closeMenu(false)
  const confirmed = await confirm.ask({
    title: '退出登录',
    message: '退出后需要重新输入账号密码才能进入系统，确定退出吗？',
    confirmText: '退出登录',
    tone: 'danger',
  })
  if (!confirmed) return

  await guard(async () => {
    try {
      await userStore.logout()
    } finally {
      // 无论接口成败都清干净本地状态，避免停留在"已登录"假象
      uiStore.reset()
      toast.clear()
      await router.replace('/login')
    }
  })
}

function display(value: string | null | undefined): string {
  return value && String(value).trim() ? String(value) : '—'
}

async function onAvatarSelected(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  if (!file.type.startsWith('image/')) {
    toast.warning('个人照只能上传图片文件')
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    toast.warning('头像图片不能超过 5MB')
    return
  }
  avatarUploading.value = true
  try {
    userStore.replaceUser(await uploadAvatar(file))
    toast.success('头像已更新')
  } catch {
    // 统一请求层已展示后端错误。
  } finally {
    avatarUploading.value = false
  }
}
</script>

<template>
  <div class="user-menu" @keydown="onMenuKeydown">
    <button
      ref="triggerRef"
      class="user-menu__trigger"
      type="button"
      aria-haspopup="menu"
      :aria-label="`用户菜单：${userStore.displayName}`"
      :aria-expanded="open ? 'true' : 'false'"
      @click="toggle"
      @keydown="onTriggerKeydown"
    >
      <span class="user-menu__avatar" aria-hidden="true">
        <img v-if="userStore.user?.avatarUrl" :src="userStore.user.avatarUrl" alt="">
        <AppIcon v-else name="account" :size="18" />
      </span>
      <span class="user-menu__name">{{ userStore.displayName }}</span>
      <AppIcon name="chevronDown" :size="16" />
    </button>

    <div v-if="open" ref="menuRef" class="user-menu__popup">
      <ul class="user-menu__list" role="menu" aria-label="用户菜单">
        <li role="none">
          <button
            ref="firstItemRef"
            class="user-menu__item"
            type="button"
            role="menuitem"
            @click="openProfile"
          >
            <AppIcon name="account" :size="18" />
            <span>查看资料</span>
          </button>
        </li>
        <li role="none">
          <button
            class="user-menu__item"
            type="button"
            role="menuitem"
            @click="openChangePassword"
          >
            <AppIcon name="lock" :size="18" />
            <span>修改密码</span>
          </button>
        </li>
        <li role="none">
          <button
            class="user-menu__item user-menu__item--danger"
            type="button"
            role="menuitem"
            :disabled="loggingOut"
            @click="onLogout"
          >
            <AppIcon name="logout" :size="18" />
            <span>{{ loggingOut ? '正在退出…' : '退出登录' }}</span>
          </button>
        </li>
      </ul>
    </div>

    <!-- 资料弹窗：只展示 /auth/me 真实返回的字段，不编造数据 -->
    <dialog
      ref="profileDialogRef"
      class="profile"
      aria-labelledby="profile-title"
      @close="profileOpen = false"
    >
      <h2 id="profile-title" class="profile__title">我的资料</h2>
      <div class="profile__avatar-block">
        <div class="profile__avatar">
          <img v-if="userStore.user?.avatarUrl" :src="userStore.user.avatarUrl" alt="当前个人照" />
          <AppIcon v-else name="account" :size="30" />
        </div>
        <div>
          <AppButton size="s" :loading="avatarUploading" @click="avatarInputRef?.click()">上传个人照</AppButton>
          <input ref="avatarInputRef" class="visually-hidden" type="file" accept="image/jpeg,image/png,image/gif" @change="onAvatarSelected">
          <p>建议上传竖版 3 寸人像照，支持 JPG、PNG、GIF，大小不超过 5MB。</p>
        </div>
      </div>
      <dl class="profile__list">
        <div class="profile__row">
          <dt>姓名</dt>
          <dd>{{ display(userStore.user?.realName) }}</dd>
        </div>
        <div class="profile__row">
          <dt>登录账号</dt>
          <dd>{{ display(userStore.user?.username) }}</dd>
        </div>
        <div class="profile__row">
          <dt>学号 / 工号</dt>
          <dd>{{ display(userStore.user?.userNo) }}</dd>
        </div>
        <div class="profile__row">
          <dt>手机</dt>
          <dd>{{ display(userStore.user?.phone) }}</dd>
        </div>
        <div class="profile__row">
          <dt>邮箱</dt>
          <dd>{{ display(userStore.user?.email) }}</dd>
        </div>
        <div class="profile__row">
          <dt>角色（系统编码）</dt>
          <dd class="profile__roles">
            <span v-for="role in userStore.roles" :key="role" class="profile__chip">{{ role }}</span>
            <span v-if="userStore.roles.length === 0">—</span>
          </dd>
        </div>
      </dl>
      <p class="profile__hint">
        手机号由服务端脱敏展示。如需修改资料，请联系学院管理员。
      </p>
      <div class="profile__actions">
        <AppButton variant="primary" @click="closeProfile">关闭</AppButton>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.user-menu {
  position: relative;
}

.user-menu__trigger {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  /* ≥40px 触摸目标（移动端便捷性，与 AppButton 的 m 尺寸对齐） */
  min-height: 2.5rem;
  padding: var(--space-1) var(--space-2);
  font-size: var(--font-size-m);
  color: var(--color-text-primary);
  border: 1px solid transparent;
  border-radius: var(--radius-s);
  transition: background-color var(--duration-instant) var(--curve-standard);
}

@media (hover: hover) {
  .user-menu__trigger:hover {
    background: var(--color-bg-hover);
  }
}

.user-menu__trigger:active {
  background: var(--color-bg-pressed);
}

.user-menu__avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  color: var(--color-brand);
  background: var(--color-brand-weak);
  border-radius: var(--radius-pill);
}

.profile__avatar img { width: 100%; height: 100%; object-fit: cover; }

.user-menu__name {
  max-width: 8em;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-menu__popup {
  position: absolute;
  top: calc(100% + var(--space-2));
  right: 0;
  z-index: var(--z-dropdown);
  min-width: 11rem;
  padding: var(--space-1);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-s);
  box-shadow: var(--elevation-2);
}

.user-menu__list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.user-menu__item {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  width: 100%;
  min-height: 40px;
  padding: var(--space-2) var(--space-3);
  font-size: var(--font-size-m);
  color: var(--color-text-primary);
  text-align: left;
  border-radius: var(--radius-xs);
  transition: background-color var(--duration-instant) var(--curve-standard);
}

@media (hover: hover) {
  .user-menu__item:hover:not(:disabled) {
    background: var(--color-bg-hover);
  }
}

.user-menu__item:active:not(:disabled) {
  background: var(--color-bg-pressed);
}

.user-menu__item--danger {
  color: var(--color-danger-text);
}

.user-menu__item:disabled {
  color: var(--color-text-disabled);
  cursor: not-allowed;
}

/* ---- 资料弹窗 ---- */
.profile {
  width: min(92vw, 26rem);
  padding: var(--space-5);
  color: var(--color-text-primary);
  background: var(--color-bg-surface);
  border: 1px solid var(--color-border-subtle);
  border-radius: var(--radius-l);
  box-shadow: var(--elevation-3);
}

.profile::backdrop {
  background: var(--color-bg-overlay);
}

.profile__title {
  margin: 0 0 var(--space-4);
  font-size: var(--font-size-l);
  font-weight: var(--font-weight-semibold);
}

.profile__avatar-block { display: flex; align-items: center; gap: var(--space-5); margin-bottom: var(--space-5); padding-bottom: var(--space-5); border-bottom: 1px solid var(--color-border-subtle); }
.profile__avatar { display: flex; align-items: center; justify-content: center; width: 108px; height: 144px; flex: none; color: var(--color-brand); background: var(--color-brand-weak); border: 1px solid var(--color-border-subtle); border-radius: var(--radius-m); box-shadow: var(--elevation-1); overflow: hidden; }
.profile__avatar-block p { margin: var(--space-1) 0 0; color: var(--color-text-tertiary); font-size: var(--font-size-xs); }

.user-menu__avatar img { width: 100%; height: 100%; object-fit: cover; }

.profile__list {
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.profile__row {
  display: grid;
  grid-template-columns: 7.5em 1fr;
  gap: var(--space-3);
  align-items: start;
}

.profile__row dt {
  font-size: var(--font-size-s);
  color: var(--color-text-tertiary);
}

.profile__row dd {
  margin: 0;
  font-size: var(--font-size-m);
  color: var(--color-text-primary);
  overflow-wrap: anywhere;
}

.profile__roles {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-1);
}

.profile__chip {
  padding: 1px var(--space-2);
  font-size: var(--font-size-xs);
  color: var(--color-text-secondary);
  background: var(--color-info-weak);
  border-radius: var(--radius-pill);
}

.profile__hint {
  margin: var(--space-4) 0 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-tertiary);
  line-height: var(--line-height-normal);
}

.profile__actions {
  display: flex;
  justify-content: flex-end;
  margin-top: var(--space-4);
}
@media (max-width: 480px) {
  .user-menu__name { display: none; }
}
</style>
