<template>
  <el-drawer v-model="open" :title="`任务 #${id}`" size="min(630px,100%)" @closed="emit('close')">
    <el-skeleton v-if="loading" :rows="9" animated />
    <el-empty v-else-if="!run" description="未能获取任务详情"><el-button @click="load">重试</el-button></el-empty>
    <article v-else>
      <header>
        <h2>{{ run.name }} · V{{ run.version }}</h2>
        <span class="status" :class="tone(run.reason)">{{ reasons[run.reason] || run.reason }}</span>
      </header>
      <small>智能体 #{{ run.agentId }} · 保存于 {{ stamp(run.created) }}</small>
      <div class="metrics">
        <div>总耗时<strong>{{ duration(run.elapsedMs) }}</strong></div>
        <div>模型 / 工具<strong>{{ run.rounds }} / {{ run.tools }}</strong></div>
        <div>Token<strong>{{ number(run.totalTokens) }}</strong></div>
        <div>估算费用<strong>{{ money(run.cost) }}</strong></div>
      </div>
      <section v-if="run.plan">
        <header><h3>加购清单 #{{ run.plan.id }}</h3><b>{{ plans[run.plan.state] }}</b></header>
        <p v-if="run.reason==='CART_REVIEW'">复用了原试算清单，未再次调用模型或创建加购任务。</p>
        <p v-if="run.plan.decided">状态更新于 {{ stamp(run.plan.decided) }}</p>
        <p v-else>确认截止时间 {{ expiry(run.plan.expiresAt) }}（北京时间）</p>
      </section>
      <header><h3>{{ run.legacy?'历史工具摘要':'执行时间线' }}</h3><small v-if="run.events.length">耗时条按总耗时占比显示</small></header>
      <p v-if="run.legacy">这条记录保存于升级前，只有原有摘要，无法还原每轮模型调用。</p>
      <p v-else-if="!run.events.length">本次没有调用模型或工具。</p>
      <ol v-if="run.events.length">
        <li v-for="(event,index) in run.events" :key="index" :class="[event.kind,{failed:event.outcome!=='SUCCESS'}]">
          <header><b>{{ index+1 }} · {{ event.kind==='MODEL'?'模型':'工具' }}<template v-if="event.round"> · 第 {{ event.round }} 轮</template></b>
            <small>{{ outcomes[event.outcome] || event.outcome }}<template v-if="event.code!=null && event.outcome!=='SUCCESS'"> #{{ event.code }}</template> · {{ duration(event.elapsedMs) }}</small></header>
          <strong>{{ event.label }}</strong>
          <p v-if="event.kind==='MODEL'">输入 {{ number(event.inputTokens) }} · 输出 {{ number(event.outputTokens) }} · 合计 {{ number(event.totalTokens) }} Token · {{ money(event.cost) }}</p>
          <div class="track" aria-hidden="true"><i :style="{width:share(event.elapsedMs,run.elapsedMs)}" /></div>
        </li>
      </ol>
      <p v-if="run.rounds">费用按调用时的模型单价估算。用量或单价不完整时，对应合计显示为「—」。</p>
    </article>
    <template #footer><el-button :disabled="loading" @click="load();emit('refresh')">刷新记录</el-button></template>
  </el-drawer>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import { api } from '../api'
import { url } from './agent'
import { number, money, duration, share, stamp, plans, reasons, outcomes, tone } from './executions'
const props=defineProps({id:{type:Number,required:true}})
const emit=defineEmits(['close','refresh'])
const open=ref(true), loading=ref(true), run=ref(null)
const expiry=ms=>new Date(ms).toLocaleString('zh-CN',{timeZone:'Asia/Shanghai',hour12:false})
async function load(){
  loading.value=true
  try { run.value=await api.get(`${url}/executions/${props.id}`) }
  catch { run.value=null } finally { loading.value=false }
}
onMounted(load)
</script>
<style scoped>
article { font-variant-numeric:tabular-nums; color:var(--ink); overflow-wrap:anywhere }
header { display:flex; align-items:center; justify-content:space-between; gap:6px; flex-wrap:wrap; margin-bottom:6px }
p { color:var(--muted); line-height:1.7; font-size:13px; margin:4px 0 0 }
.metrics { display:grid; grid-template-columns:repeat(4,1fr); gap:16px 8px; margin:20px 0 24px; background:var(--soft); border-radius:12px; padding:16px; color:var(--muted); font-size:12px }
.metrics strong { display:block; margin-top:6px; color:var(--ink); font-size:16px }
section { padding:15px; border:1px solid var(--line); border-radius:12px; margin-bottom:26px }
section b { color:var(--accent) }
ol { margin:18px 0 0; padding:0; list-style:none }
li { --node:var(--accent); margin-left:6px; position:relative; padding:0 0 24px 22px }
li:not(:last-child)::before { content:''; position:absolute; left:0; top:8px; height:100%; border-left:1px solid var(--line) }
li::after { content:''; position:absolute; left:-5px; top:4px; width:11px; height:11px; border-radius:50%; background:var(--node); box-shadow:0 0 0 3px white }
li.TOOL { --node:#138469 }
li.failed { --node:var(--el-color-danger) }
li b,.failed small { color:var(--node); font-size:13px }
.track { height:5px; margin-top:10px; background:var(--soft); border-radius:4px; overflow:hidden }
i { display:block; height:100%; background:var(--node); border-radius:4px }
@media(max-width:520px){.metrics { grid-template-columns:1fr 1fr }}
</style>
