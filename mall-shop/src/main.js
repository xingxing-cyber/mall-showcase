import { demo, loadMode } from './demo'
import { loadBrand } from './brand'
import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import zhCn from 'element-plus/es/locale/lang/zh-cn'

import { useUserStore } from './stores/user'
import { useCartStore } from './stores/cart'
import App from './App.vue'
import router from './router'
import './styles/main.css'

const app = createApp(App)

app.use(createPinia())
window.addEventListener('mall:expired', () => {
  useUserStore().logout()
  useCartStore().clear()
})
app.use(ElementPlus, { locale: zhCn })
loadBrand()
loadMode().then(() => {
  if (demo) {
    const session = useUserStore()
    if (session.user?.role !== 'DEMO') session.logout()
    window.addEventListener('storage', event => {
      if (event.key === 'mall_token' && event.newValue !== (session.token || null)) location.reload()
    })
  }
  app.use(router)
  app.mount('#app')
}, () => {
  document.querySelector('#app').textContent='暂时无法加载商城，请检查服务后刷新。'
})
