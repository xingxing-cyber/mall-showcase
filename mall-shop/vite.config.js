import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

export default defineConfig({
  plugins: [vue()],
  cacheDir: process.env.MALL_DEV_API === '8081' ? 'node_modules/.vite-showcase' : 'node_modules/.vite',
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    port: 5173,
    proxy: {
      // 演示站与部署环境一样，从商城同源访问后台，不在 URL 传递身份。
      ...(process.env.MALL_DEV_API === '8081' ? { '/admin': 'http://127.0.0.1:5184' } : {}),
      // 开发期把 /api 代理到后端，避免跨域
      '/api': {
        target: `http://127.0.0.1:${process.env.MALL_DEV_API || 8080}`,
        changeOrigin: true
      }
    }
  }
})
