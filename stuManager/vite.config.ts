import { fileURLToPath, URL } from 'node:url'

import vue from '@vitejs/plugin-vue'
import { defineConfig, loadEnv } from 'vite'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const proxyTarget = env.VITE_PROXY_TARGET || 'http://127.0.0.1:8080'

  return {
    plugins: [vue()],
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url)),
      },
    },
    // 前端 dev 与后端同源：浏览器只看到 127.0.0.1:5173，
    // 因此 Sa-Token 的 HttpOnly + SameSite=Lax Cookie 属第一方 Cookie，无需 CORS。
    // context-path 已是 /api-dev，故不做 rewrite，原样转发。
    server: {
      port: 5173,
      proxy: {
        '/api-dev': {
          target: proxyTarget,
          changeOrigin: true,
        },
      },
    },
    outDir: '../src/main/resources/static',
    // preview 服务的是**生产构建产物**（dist），而生产构建里的 baseURL 是 `/api`
    // （见 .env.production）。本地验收时后端跑的是 dev profile（context-path /api-dev），
    // 因此把 `/api` 重写到 `/api-dev`。
    // 这只影响 `npm run preview` 的本地验收，**不改变构建产物**，也不是生产部署方式。
    preview: {
      port: 4173,
      proxy: {
        // 顺序有意义：更具体的 /api-dev 必须排在 /api 之前，否则会被重写成 /api-dev-dev
        '/api-dev': {
          target: proxyTarget,
          changeOrigin: true,
        },
        '/api': {
          target: proxyTarget,
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/api/, '/api-dev'),
        },
      },
    },
    build: {
      chunkSizeWarningLimit: 600,
    },
  }
})
