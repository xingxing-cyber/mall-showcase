// 站点模式来自后端。只调整导航和可见操作，权限由服务端独立校验。
export let demo = false
export async function loadMode() {
  const status = await fetch('/api/demo/status', { cache:'no-store', signal:AbortSignal.timeout(5000) }).then(r=>r.json())
  if (status.code!==0 || typeof status.data!=='boolean') throw new Error('无法确认站点模式')
  demo = status.data
}
export const previewUrl = import.meta.env.DEV && location.port==='5183'
  ? `${location.protocol}//${location.hostname}:5184/admin/` : '/admin/'
