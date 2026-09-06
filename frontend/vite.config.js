import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      // ✅ 确保匹配的是 /api-dev
      '/api-dev': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        configure: (proxy) => {
          proxy.on('proxyReq', (proxyReq, req) => {
            console.log('[Proxy]', req.url, '→', 'http://localhost:8080' + proxyReq.path)
          })
          proxy.on('error', (err, req, res) => {
            console.error('[Proxy Error]', err)
          })
        },
      },
    },
  },
})