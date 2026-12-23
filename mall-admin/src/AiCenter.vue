<template>
  <nav v-if="!demo" class="ai-tabs" aria-label="AI 管理中心">
    <router-link v-for="(title,key) in tabs" :key="key" :to="key==='home'?'/ai':'/ai?tab='+key"
                 :aria-current="tab===key?'page':null">{{ title }}</router-link>
  </nav>
  <section v-if="demo" class="panel">
    <article v-if="sample" class="sample-run">
      <b>{{ sample.name }} · V{{ sample.version }}</b>
      <p>{{ sample.answer }}</p>
      <small>结算试算 · {{ sample.elapsedMs }} ms · 未确认加购 · 本地工具执行，不消耗模型额度</small>
    </article>
    <h2>智能体工具调试</h2>
    <ToolRunner v-if="tools.length" :tools="tools" />
    <el-empty v-else-if="failed" description="工具加载失败，请刷新重试" />
    <el-skeleton v-else :rows="4" animated />
  </section>
  <AiAgents v-else-if="tab==='agents'" />
  <AgentExecutions v-else-if="tab==='executions'" :key="route.fullPath" />
  <AgentQuality v-else-if="tab==='quality'" />
  <AiModels v-else-if="tab==='models'" />
  <AiPrompt v-else-if="tab==='prompt'" />
  <AiKnowledge v-else-if="tab==='knowledge'" />
  <AiReports v-else :key="tab" :detail="tab==='calls'" />
</template>
<script setup>
import { computed, ref, onMounted } from 'vue'
import { api, useAuth } from './api'
import ToolRunner from './agent/ToolRunner.vue'
import { useRoute } from 'vue-router'
import AiAgents from './agent/AiAgents.vue'
import AgentQuality from './agent/AgentQuality.vue'
import AgentExecutions from './agent/AgentExecutions.vue'
import AiModels from './AiModels.vue'
import AiPrompt from './AiPrompt.vue'
import AiKnowledge from './AiKnowledge.vue'
import AiReports from './AiReports.vue'
const demo=useAuth().demo
const tools=ref([]), failed=ref(false), sample=ref(null)
onMounted(async ()=>{
  if (!demo) return
  api.get('/demo/example-run',{silent:true}).then(row=>{ sample.value=row }).catch(()=>{})
  try { tools.value=await api.get('/demo/tools') }
  catch { failed.value=true }
})
const route=useRoute()
const tabs={home:'AI 工作台',agents:'智能体管理',executions:'执行追踪',quality:'版本评测',models:'模型管理',prompt:'提示词管理',knowledge:'知识库管理',calls:'调用记录'}
const tab=computed(()=>Object.hasOwn(tabs,route.query.tab)?route.query.tab:'home')
</script>
<style scoped>
.sample-run { background:var(--soft); border-radius:12px; margin-bottom:24px; padding:18px; line-height:1.65 }
.sample-run p { margin:6px 0 }
.sample-run small { color:var(--muted) }
.ai-tabs { display:flex; gap:4px; flex-wrap:wrap; margin-bottom:18px }
.ai-tabs a { padding:10px 16px; border-radius:10px; color:var(--muted); font-weight:550 }
.ai-tabs a:hover { color:var(--accent); background:var(--tint) }
.ai-tabs a[aria-current] { color:white; background:var(--accent) }
@media(max-width:520px){.ai-tabs { display:grid; grid-template-columns:1fr 1fr; text-align:center }}
</style>
