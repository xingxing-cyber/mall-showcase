import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  base: '/admin/',
  plugins: [vue()],
  cacheDir: process.env.MALL_DEV_API === '8081' ? 'node_modules/.vite-showcase' : 'node_modules/.vite',
  server: { port: 5174, hmr: process.env.MALL_DEV_API === '8081' ? false : undefined, proxy: { '/api': `http://127.0.0.1:${process.env.MALL_DEV_API || 8080}` } }
})
