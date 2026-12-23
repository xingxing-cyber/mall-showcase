import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { createRouter, createWebHashHistory } from 'vue-router'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
import './style.css'
import App from './App.vue'
import { useAuth } from './api'
import { allowed } from './roles'
import { routes } from './navigation'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [...routes, { path: '/:unknown(.*)', redirect: '/' }]
})
const app = createApp(App).use(createPinia()).use(ElementPlus, { locale: zhCn })
const auth = useAuth()
router.beforeEach(to => auth.user && !allowed(auth.role,to.path) ? auth.home : true)
async function start() {
  if (auth.token) {
    try { await auth.refresh() } catch (error) { if (error.response?.status!==429) auth.reset() }
  }
  app.use(router)
  await router.isReady()
  app.mount('#app')
}
start()
