import 'element-plus/dist/index.css'
import './style.css'

// 先确定站点模式，再选择登录身份。两种模式共用原版后台。
async function start() {
  const root=document.querySelector('#app')
  try {
    const status=await fetch('/api/demo/status',{cache:'no-store',signal:AbortSignal.timeout(5000)}).then(r=>r.json())
    if (status.code!==0 || typeof status.data!=='boolean') throw new Error()
    if (status.data && import.meta.env.DEV && location.port==='5184') {
      location.replace(`${location.protocol}//${location.hostname}:5183/admin/${location.hash}`)
      return
    }
    const {mountAdmin}=await import('./mountAdmin')
    await mountAdmin(status.data)
  } catch {
    root.textContent='暂时无法加载后台，请检查服务后刷新。'
  }
}
start()
