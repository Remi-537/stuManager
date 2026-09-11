<template>
  <div class="login-page">
    <el-card class="login-card">
      <h2 class="title">学工管理系统</h2>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item label="登录账号" prop="username">
          <!-- 第 44 课：学生用学号、教师用工号登录（管理员保持原账号） -->
          <el-input v-model="form.username" placeholder="学生=学号 / 教师=工号 / 管理员=账号" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="请输入密码"
                    @keyup.enter="handleLogin" />
        </el-form-item>
        <el-button type="primary" class="full-btn" :loading="loading" @click="handleLogin">登 录</el-button>
        <el-button link type="primary" class="full-btn" @click="openRegister">没有账号？点此注册</el-button>
      </el-form>
    </el-card>

    <!-- 注册弹窗：对接 POST /auth/register -->
    <el-dialog v-model="registerVisible" title="注册新账号" width="420px">
      <el-form ref="regFormRef" :model="regForm" :rules="regRules" label-position="top">
        <el-form-item label="登录账号（3~50 位）" prop="username">
          <el-input v-model="regForm.username" placeholder="请输入登录账号" />
        </el-form-item>
        <el-form-item label="密码（6~100 位）" prop="password">
          <el-input v-model="regForm.password" type="password" show-password placeholder="请输入密码" />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="regForm.confirmPassword" type="password" show-password placeholder="请再次输入密码" />
        </el-form-item>
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="regForm.realName" placeholder="请输入真实姓名" />
        </el-form-item>
        <el-form-item label="联系电话（选填）">
          <el-input v-model="regForm.phone" placeholder="请输入联系电话" />
        </el-form-item>
        <el-form-item label="邮箱（选填）">
          <el-input v-model="regForm.email" placeholder="请输入邮箱" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="registerVisible = false">取消</el-button>
        <el-button type="primary" :loading="registering" @click="handleRegister">注册</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login, register } from '../api/auth'
import { useUserStore } from '../stores/user'

const router = useRouter()
const store = useUserStore()

const formRef = ref()
const form = reactive({ username: '', password: '' })
const rules = {
  username: [{ required: true, message: '请输入登录账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}
const loading = ref(false)

async function handleLogin() {
  await formRef.value.validate()
  loading.value = true
  try {
    // 登录成功：返回的就是用户对象；登录态在 Cookie 里（Sa-Token 自动 Set-Cookie，无需 token）
    const user = await login(form)
    store.setUser(user)
    // 无权限提示：新账号/未分配菜单的角色会走到这里（守卫会送它回登录页，这里给出明确原因）
    if (!(user?.perms || []).length) {
      ElMessage.warning('登录成功，但该账号暂未分配任何权限，请联系管理员配置')
      return
    }
    ElMessage.success('登录成功')
    router.push('/')
  } finally {
    loading.value = false
  }
}

const registerVisible = ref(false)
const registering = ref(false)
const regFormRef = ref()
const regForm = reactive({ username: '', password: '', confirmPassword: '', realName: '', phone: '', email: '' })
const regRules = {
  username: [
    { required: true, message: '请输入登录账号', trigger: 'blur' },
    { min: 3, max: 50, message: '账号长度 3~50 位', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 100, message: '密码长度 6~100 位', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (rule, value, cb) =>
        value === regForm.password ? cb() : cb(new Error('两次输入的密码不一致')),
      trigger: 'blur',
    },
  ],
}

function openRegister() {
  registerVisible.value = true
}

async function handleRegister() {
  await regFormRef.value.validate()
  registering.value = true
  try {
    await register({ username: regForm.username, password: regForm.password, realName: regForm.realName, phone: regForm.phone, email: regForm.email })
    ElMessage.success('注册成功，请登录')
    registerVisible.value = false
    form.username = regForm.username
  } finally {
    registering.value = false
  }
}
</script>

<style scoped>
.login-page {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1f3a5f, #3a6ea5);
}
.login-card { width: 380px; padding: 8px 12px; }
.title { text-align: center; margin-bottom: 24px; color: #1f3a5f; }
.full-btn { width: 100%; margin-top: 8px; }
</style>
