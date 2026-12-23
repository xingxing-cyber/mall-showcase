import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { createRouter, createWebHashHistory } from 'vue-router'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import App from './App.vue'
import { useAuth } from './api'
import { allowed } from './roles'
import { routes } from './navigation'

export async function mountAdmin(demo) {
  const router = createRouter({
    history: createWebHashHistory(),
    routes: [...routes, { path: '/:unknown(.*)', redirect: '/' }]
  })
  const app = createApp(App).use(createPinia()).use(ElementPlus, { locale: zhCn })
  const auth = useAuth()
  app.config.globalProperties.$demo = demo
  auth.demo = demo
  if (demo) {
    auth.token = localStorage.getItem('mall_token') || ''
    if (!auth.token) return auth.reset()
    window.addEventListener('storage', event => {
      if (event.key === 'mall_token' && event.newValue !== auth.token) location.reload()
    })
  }
  router.beforeEach(to => auth.user && !allowed(auth.role,to.path) ? auth.home : true)
  if (auth.token) {
    try { await auth.refresh() } catch (error) { if (auth.token && error.response?.status!==429) auth.reset() }
  }
  if (demo && !auth.token) return
  app.use(router)
  await router.isReady()
  app.mount('#app')
}
