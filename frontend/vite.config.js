import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 开发服务器配置：/api 请求转发到后端 8080
// 前端 5173 与后端 8080 不同端口 = 跨域，用代理让浏览器认为同源
// Sa-Token 是 Cookie 模式：同源后 Cookie 自动携带，无需后端配 CORS
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
