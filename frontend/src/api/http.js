import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'
import { useUserStore } from '../stores/user'

// 统一请求实例：baseURL=/api（Vite 代理转发到 8080）
// withCredentials: 让浏览器携带 Cookie（Sa-Token 登录后 Set-Cookie，名字以后端配置为准，前端不关心）
const http = axios.create({
  baseURL: '/api',
  timeout: 10000,
  withCredentials: true,
})

// 响应拦截器：后端所有响应都是 {code, msg, data}（HTTP 状态码恒为 200）
// code=200 成功 → 直接返回 data；其他 code → 提示错误（401 强制回登录页）
http.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body.code === 200) return body.data
    if (body.code === 401) {
      useUserStore().clear()
      // 弹出后端具体提示（如"你的账号已在别处登录，如非本人操作请及时修改密码"）再跳登录页
      ElMessage.error(body.msg || '未登录或登录已过期')
      router.push('/login')
      return Promise.reject(new Error(body.msg || '未登录'))   // 提前返回：避免再弹一条错误提示
    }
    ElMessage.error(body.msg || '请求失败')
    return Promise.reject(new Error(body.msg || '请求失败'))
  },
  (error) => {
    ElMessage.error(error.response?.data?.msg || error.message || '网络异常')
    return Promise.reject(error)
  },
)

export default http
