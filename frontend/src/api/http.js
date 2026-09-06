import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'
import { useUserStore } from '../stores/user'

// 统一请求实例：baseURL = 后端 context-path（context-path 本身就是接口前缀）
// 开发环境：application-dev.yml context-path=/api-dev → 默认 baseURL /api-dev
// 生产环境：application-prod.yml context-path=/api → 构建时注入 VITE_API_BASE_URL=/api
// 控制器已不含 /api 前缀（第 12 课后重构），完整 URL = baseURL + '/模块/实体/动作'
// withCredentials: 让浏览器携带 Cookie（Sa-Token 登录后 Set-Cookie，名字以后端配置为准，前端不关心）
const baseURL = import.meta.env.VITE_API_BASE_URL || '/api-dev'

const http = axios.create({
  baseURL,
  timeout: 30000,
  withCredentials: true, // 携带 Cookie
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
