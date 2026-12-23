<template>
  <section class="panel protection">
    <header>
      <div><h2>服务保护</h2><p>今日额度按北京时间零点重置<span v-if="updated"> · {{ updated }} 更新</span></p></div>
      <el-button :icon="Refresh" type="primary" :loading="loading" @click="load">刷新</el-button>
    </header>
    <el-skeleton v-if="!data && loading" :rows="7" animated />
    <el-empty v-else-if="!data" description="暂时无法读取保护状态" />
    <template v-else>
      <el-alert v-if="!ai.shared || data.api.fallback" type="warning" :closable="false"
        title="共享计数暂不可用或正在恢复。普通接口可切换到本机限流，无法核对额度时暂停模型请求。" />
      <div class="overview">
        <article>
          <h3>全站模型请求 · 今日</h3>
          <strong>{{ ai.shared?.calls ?? '—' }}</strong> / {{ ai.outbound }} 次
          <div class="track" v-if="ai.shared"><div :style="{width:percent(ai.shared.calls,ai.outbound)}"></div></div>
          <p>含工具续轮、备用模型、向量请求和连接测试。次数不等于费用。</p>
        </article>
        <article>
          <h3>进行中的 AI 对话 · 全站</h3>
          <strong>{{ ai.shared?.active ?? '—' }}</strong> / {{ ai.parallel }} 个
          <div class="track" v-if="ai.shared"><div :style="{width:percent(ai.shared.active,ai.parallel)}"></div></div>
          <p v-if="$demo">每个体验账号每天最多与真实 AI 对话 20 轮，本地查单与工具试算不消耗模型额度。</p>
          <p v-else>每人每天 {{ ai.daily }} 轮，同时最多 {{ ai.personal }} 个对话。普通客服和导购共享额度。</p>
        </article>
      </div>
      <div class="metrics">
        <span>额度拦截 <b>{{ ai.exhausted }}</b></span><span>并发拦截 <b>{{ ai.busy }}</b></span>
        <span>AI 计数异常 <b>{{ ai.errors }}</b></span><span>本机降级计数 <b>{{ data.api.localChecks }}</b></span>
      </div>
      <h3>接口频率限制</h3>
      <p>频率限制由各实例共享。拦截、异常与降级次数仅统计当前 API 实例启动以来的数据。</p>
      <table>
        <thead><tr><th>接口组</th><th>计数对象</th><th>每分钟上限</th><th>拦截次数</th></tr></thead>
        <tbody><tr v-for="row in data.api.rules" :key="row.rule">
          <td>{{ row.label }}</td><td>{{ scope(row.rule) }}</td><td>{{ row.limit }}</td>
          <td :class="{warn:row.blocked}">{{ row.blocked }}</td>
        </tr></tbody>
      </table>
      <footer>本地查单不占 AI 日额度和并发名额，仍受提问频率限制。调整上限需修改部署配置并重启服务。</footer>
    </template>
  </section>
</template>
<script setup>
import { computed, onMounted, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { api } from './api'
const loading=ref(false), data=ref(null), updated=ref('')
const ai=computed(()=>data.value?.ai)
const percent=(used,limit)=>limit>0 ? Math.min(100,100*used/limit)+'%' : '0%'
function scope(rule){
  if(['LOGIN','REGISTER','CALLBACK'].includes(rule)) return '来源 IP'
  return ['READ','WRITE'].includes(rule) ? '账号或 IP' : '账号'
}
async function load(){
  if(loading.value) return
  loading.value=true
  try {
    data.value=await api.get('/admin/protection')
    updated.value=new Date().toLocaleTimeString('zh-CN',{hour12:false})
  } catch { data.value=null;updated.value='' }
  finally { loading.value=false }
}
onMounted(load)
</script>
<style scoped>
header,.metrics { display:flex;align-items:center;gap:12px;flex-wrap:wrap;justify-content:space-between }
header { margin-bottom:20px }
h2,h3 { margin:0;color:var(--ink) }
h3 { font-size:15px }
p,footer,.metrics,article,th { color:var(--muted);font-size:13px;line-height:1.6 }
p { margin:5px 0 0 }
.overview { margin-top:16px;display:grid;grid-template-columns:1fr 1fr;gap:16px }
article { padding:18px;border:1px solid var(--line);border-radius:14px }
strong,b { color:var(--ink);font-variant-numeric:tabular-nums }
strong { display:inline-block;margin:7px 3px 0 0;font-size:28px }
.track { background:var(--soft);margin:10px 0;height:7px;border-radius:8px;overflow:hidden }
.track div { background:var(--accent);height:100% }
article+article .track div { background:#19a28d }
.metrics { background:var(--soft);padding:14px 18px;border-radius:12px;margin:14px 0 28px }
b { margin-left:7px;font-size:15px }
table { border-collapse:collapse;width:100%;margin:14px 0;font-variant-numeric:tabular-nums }
th,td { text-align:left;border-bottom:1px solid var(--line);padding:12px 10px }
th { background:var(--soft);font-weight:500 }
:is(th,td):nth-child(n+3) { text-align:right }
.warn { color:#af5309;font-weight:600 }
@media (max-width:720px) { .overview { grid-template-columns:1fr } th,td { padding:10px 3px;font-size:12px } }
</style>
