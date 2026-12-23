<template>
  <div class="shell" :class="{ compact: !mobile && compact }">
    <aside v-if="!mobile">
      <AdminNav :counts="counts" :compact="compact" @logout="emit('logout')" />
    </aside>
    <el-drawer v-else v-model="drawer" direction="ltr" size="min(276px,86vw)" :with-header="false" title="运营导航" class="nav-drawer" destroy-on-close>
      <AdminNav mobile :counts="counts" @logout="emit('logout')" @navigate="drawer=false" />
    </el-drawer>
    <main>
      <header class="topbar">
        <button class="toggle" :aria-label="toggleLabel" :title="toggleLabel" :aria-expanded="mobile ? drawer : !compact" @click="toggle">
          <el-icon :class="{ reverse: mobile || compact }"><Fold /></el-icon>
          <span v-if="mobile && (counts.shipments || counts.refunds)" class="indicator"></span>
        </button>
        <nav aria-label="面包屑" class="crumb">
          <router-link :to="auth.home">运营后台</router-link><el-icon><ArrowRight /></el-icon>
          <span>{{ route.meta.groupName }}</span><el-icon><ArrowRight /></el-icon>
          <strong aria-current="page">{{ route.name }}</strong>
        </nav>
        <span class="date"><el-icon><Calendar /></el-icon>{{ date }}</span>
        <ThemePalette />
        <a v-if="auth.demo" class="back-shop" href="/">返回商城 →</a>
        <router-link v-else class="profile" to="/profile" title="个人中心" aria-label="个人中心">
          <img v-if="auth.user.avatar" :src="auth.user.avatar" alt=""><span v-else>{{ (auth.user.nickname || auth.user.username).slice(0,1) }}</span>
        </router-link>
      </header>
      <div class="content">
        <div v-if="auth.demo" class="demo-note"><strong>演示模式 · 后台只读</strong> 经营报表为近 30 天模拟数据。明细可查看示例买家和你自己的记录。</div>
        <div class="title"><h1>{{ route.name }}</h1><el-button :icon="Refresh" @click="refresh">刷新</el-button></div>
        <router-view :key="route.path + version" />
      </div>
    </main>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, provide, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowRight, Calendar, Fold, Refresh } from '@element-plus/icons-vue'
import AdminNav from './AdminNav.vue'
import ThemePalette from './ThemePalette.vue'
import { api, useAuth } from './api'
const auth = useAuth()

const emit = defineEmits(['logout'])
const route = useRoute()
const viewport = window.matchMedia('(max-width: 900px)')
const mobile = ref(viewport.matches), drawer = ref(false)
const compact = ref(localStorage.getItem('ops-nav-compact') === '1')
const toggleLabel = computed(() => mobile.value ? '打开导航' : compact.value ? '展开侧栏' : '收起侧栏')
function toggle() {
  if (mobile.value) { drawer.value = true; return }
  compact.value = !compact.value
  localStorage.setItem('ops-nav-compact', compact.value ? '1' : '0')
}
function resize() {
  mobile.value = viewport.matches
  drawer.value = false
}
watch(() => route.path, () => { drawer.value = false })

const version = ref(0), counts = ref({})
const today = () => new Date().toLocaleDateString('zh-CN', { year: 'numeric', month: 'long', day: 'numeric', weekday: 'long' })
const date = ref(today())
let revision = 0, timer
async function refreshTasks() {
  if (document.hidden) return
  date.value = today()
  if (auth.demo || auth.role==='OPS') return
  const current = ++revision
  try {
    const data = await api.get('/admin/orders/pending-counts', { silent: true })
    if (current === revision) counts.value = {shipments:auth.role==='SUPPORT'?0:data.shipments, refunds:auth.role==='WAREHOUSE'?0:data.refunds}
  } catch { /* 后台轮询失败时保留上次结果，不打断当前操作 */ }
}
provide('refreshOrderTasks', refreshTasks)
function refresh() {
  version.value++
  refreshTasks()
}
onMounted(() => {
  refreshTasks()
  if (!auth.demo) timer = setInterval(refreshTasks, 60000)
  document.addEventListener('visibilitychange', refreshTasks)
  viewport.addEventListener('change', resize)
})
onUnmounted(() => {
  clearInterval(timer)
  document.removeEventListener('visibilitychange', refreshTasks)
  viewport.removeEventListener('change', resize)
})
</script>

<style scoped>
.back-shop { flex:none; color:var(--accent); font-size:14px; font-weight:600 }
.demo-note { margin-bottom:18px; padding:12px 16px; border-radius:12px; background:var(--tint); color:var(--ink); line-height:1.7; font-size:13px }
.demo-note strong { color:var(--accent); margin-right:12px }
.shell { --rail-motion:280ms cubic-bezier(.4,0,.2,1); display:grid; grid-template-columns:224px minmax(0,1fr); min-height:100vh }
.shell.compact { grid-template-columns:76px minmax(0,1fr) }
aside { position:sticky; top:0; height:100vh; height:100dvh; border-right:1px solid var(--line); min-width:0 }
:global(.el-drawer.nav-drawer) { --el-drawer-padding-primary:0 }
main { background:var(--page-background, var(--soft)); min-width:0; --gutter:clamp(20px,2.8vw,48px) }
.topbar,.toggle,.crumb,.date,.title { display:flex; align-items:center }
.topbar { gap:14px; border-bottom:1px solid var(--line); background:var(--top-background, white); padding:0 var(--gutter); height:76px }
.toggle { position:relative; justify-content:center; background:none; border:0; border-radius:10px; color:#495874; width:36px; height:36px; padding:0; margin-left:-6px; cursor:pointer; font-size:21px }
.toggle .reverse { transform:rotateY(180deg) }
@media (min-width:901px) and (prefers-reduced-motion:no-preference) {
  .shell { transition:grid-template-columns var(--rail-motion) }
  .toggle { transition:background-color .16s ease, color .16s ease }
  .toggle .el-icon { transition:transform var(--rail-motion) }
}
.toggle:hover { background:var(--tint); color:var(--accent) }
.indicator { position:absolute; width:8px; height:8px; top:4px; right:4px; border-radius:50%; background:#e34d54 }
.crumb,.date { color:var(--muted); gap:10px; white-space:nowrap }
.crumb a:hover { color:var(--accent) }
.crumb strong { color:var(--accent); font-weight:550 }
.crumb .el-icon { font-size:12px; color:#a3adc2 }
.profile,.profile img { width:34px; height:34px; border-radius:50%; object-fit:cover }
.profile { flex:none; display:grid; place-items:center; background:var(--tint); color:var(--accent); font-size:15px; font-weight:650; border:1px solid var(--el-color-primary-light-8) }
.date { margin-left:auto }
.date .el-icon { font-size:17px }
.content { max-width:1520px; padding:30px var(--gutter) 48px; margin:auto }
.title h1 { display:flex; align-items:center; gap:12px }
.title h1::before { content:""; width:5px; height:.95em; background:var(--accent); border-radius:4px }
.title { justify-content:space-between; margin-bottom:24px }
@media(max-width:1130px) { .shell { grid-template-columns:204px minmax(0,1fr) } }
@media(max-width:900px) {
  .shell { display:block }
  .topbar { height:60px; gap:10px; padding:0 16px }
  .content { padding:20px 16px 32px }
  .title { margin-bottom:16px }
  .date { display:none }
}
@media(max-width:480px) {
  .crumb { gap:7px; font-size:13px }
  .topbar { gap:7px; padding-inline:12px }
  .crumb a,.crumb .el-icon:first-of-type { display:none }
}
@media(max-width:370px) { .crumb span,.crumb .el-icon { display:none } }
</style>
