import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    // E2E 产物/用例文件不参与热更监听：否则测试运行或编辑器写入临时文件时
    // chokidar 会抛 EBUSY 把 dev server 直接带崩（第 28 课踩到，第 33 课复现）
    watch: {
      ignored: [
        '**/e2e/**',
        '**/playwright-report/**',
        '**/test-results/**',
        '**/target/**',
        // 编辑器/工具"原子写"文件时会在源码目录留下 .xxx.<uuid>.tmpdir 临时目录，
        // 监听它会在文件被锁或瞬删时抛 EBUSY 把 dev server 带崩 —— 一并忽略
        '**/*.tmpdir/**',
        '**/.*.tmpdir/**',
      ],
    },
    proxy: {
      // ✅ 确保匹配的是 /api-dev
      '/api-dev': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        configure: (proxy) => {
          proxy.on('error', (err, req, res) => {
            console.error('[Proxy Error]', err)
          })
        },
      },
    },
  },
})