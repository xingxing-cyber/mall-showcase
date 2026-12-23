import { createApp } from 'vue'
import 'element-plus/dist/index.css'
import './style.css'

// 先确定站点模式，访客预览不初始化管理员路由、登录表单或后台轮询。
async function start() {
  const root=document.querySelector('#app')
  try {
    const status=await fetch('/api/demo/status',{cache:'no-store',signal:AbortSignal.timeout(5000)}).then(r=>r.json())
    if (status.code!==0 || typeof status.data!=='boolean') throw new Error()
    if (status.data) {
      const {default:Preview}=await import('./ShowcasePreview.vue')
      document.title='运营后台 · 只读预览'
      createApp(Preview).mount(root)
    } else {
      const {mountAdmin}=await import('./mountAdmin')
      await mountAdmin()
    }
  } catch {
    root.textContent='暂时无法加载后台，请检查服务后刷新。'
  }
}
start()
