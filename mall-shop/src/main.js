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
app.use(router)
app.use(ElementPlus, { locale: zhCn })
app.mount('#app')

loadBrand()
