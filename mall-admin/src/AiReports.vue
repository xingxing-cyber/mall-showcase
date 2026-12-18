<template>
  <div class="toolbar">
    <div class="switch" aria-label="统计来源">
      <button v-for="item in sources" :key="item.label" :aria-pressed="source===item.key" @click="change(item.key)">{{ item.label }}</button>
    </div>
    <el-select v-if="detail" v-model="outcome" clearable placeholder="全部结果" @change="load(1)">
      <el-option v-for="(label,value) in results" :key="value" :label="label" :value="value" />
    </el-select>
    <small v-else>按调用次数统计 · {{ source==='knowledge'?'索引按批次计数，检索按请求计数':source==='test'?'仅管理员主动测试':'不含本地查单、知识库及连接测试' }}</small>
  </div>
  <el-skeleton v-if="loading" :rows="8" animated />
  <el-empty v-else-if="failed" description="加载失败"><el-button @click="load(page)">重试</el-button></el-empty>
  <template v-else>
    <template v-if="!detail">
      <div class="metrics">
        <section class="panel metric" v-for="item in metrics" :key="item.title">
          <span>{{ item.title }}</span><strong>{{ item.value }}</strong><small>{{ item.note }}</small>
        </section>
      </div>
      <section v-if="source==='chat'" class="panel feedback">
        <div class="heading"><h2>买家反馈</h2><small>近 7 天 · 含本地查单，每条回复只计最后一次评价</small></div>
        <div v-if="data.feedback?.length" class="votes">
          <span v-for="row in data.feedback" :key="row.rating" :class="{positive:row.rating==='有帮助'}">{{ row.rating }} <b>{{ number(row.votes) }}</b></span>
        </div>
        <small v-else>暂无评价，买家可在客服回复下方提交反馈。</small>
      </section>
      <div class="charts">
        <section class="panel">
          <div class="heading"><h2>近 7 天调用趋势</h2><small>共 {{ number(total) }} 次</small></div>
          <div class="plot">
            <div v-for="day in data.trend" :key="day.day" class="column" :title="`${day.day} · 成功 ${day.successes} / ${day.calls}`">
              <div class="bar" :style="{height:(day.calls/peak*78)+'%'}"><b>{{ number(day.calls) }}</b></div>
              <small>{{ day.day.slice(5).replace('-','/') }}</small>
            </div>
          </div>
        </section>
        <section class="panel">
          <div class="heading"><h2>模型占比</h2><small>近 7 天</small></div>
          <div class="distribution" v-if="total">
            <div class="model" v-for="m in data.models" :key="m.profileId+':'+m.model">
              <div class="heading"><span>#{{ m.profileId }} · {{ m.model }}</span><b>{{ (100*m.calls/total).toFixed(1) }}%</b></div>
              <div class="track"><div :style="{width:(100*m.calls/total)+'%'}"></div></div>
            </div>
          </div>
          <el-empty v-else :image-size="62" description="近 7 天暂无调用" />
        </section>
      </div>
    </template>
    <section class="panel calls">
      <div class="heading"><h2>{{ detail?'调用记录':'最近调用' }}</h2>
        <router-link v-if="!detail" :to="{path:'/ai',query:{tab:'calls',source:source==='chat'?undefined:source}}">查看全部 →</router-link>
        <small v-else>共 {{ number(calls.total) }} 条</small>
      </div>
      <p>按每次模型尝试记录，备用调用单独计数。用量以服务商返回为准，缺失用量或单价时显示「—」。费用仅供参考，不是账单。</p>
      <div class="table-wrap" v-if="calls.total">
        <table>
          <thead><tr><th>调用时间</th><th>模型</th><th>来源</th><th>输入 / 输出 Token</th><th>预估费用</th><th>耗时</th><th>结果</th></tr></thead>
          <tbody><tr v-for="c in calls.records.slice(0,detail?15:5)" :key="c.id">
            <td>{{ c.created.replace('T',' ').slice(0,19) }}</td>
            <td><b>{{ c.label }} #{{ c.profileId }}</b><small>{{ c.model }}</small></td>
            <td>{{ scenes[c.scene] }}</td>
            <td>{{ number(c.inputTokens) }} / {{ number(c.outputTokens) }}<small v-if="c.inputTokens==null && c.totalTokens!=null">合计 {{ number(c.totalTokens) }}</small></td>
            <td>{{ cost(c.cost) }}</td><td>{{ number(c.elapsedMs) }} ms</td>
            <td><span class="status" :class="c.outcome==='SUCCESS'?'good':c.outcome==='CANCELLED'?'':'alert'">{{ results[c.outcome] }}</span></td>
          </tr></tbody>
        </table>
      </div>
      <el-empty v-else :image-size="72" :description="outcome?'未找到符合条件的记录':source==='knowledge'?'还没有索引或检索记录':source==='test'?'还没有连接测试记录':'新对话调用外部模型后，会在这里显示记录'">
        <router-link to="/ai?tab=models">前往模型管理 →</router-link>
      </el-empty>
      <el-pagination v-if="detail && calls.total" background :current-page="page" :page-size="15" :total="calls.total" :pager-count="5" layout="total,prev,pager,next" @current-change="load" />
    </section>
  </template>
</template>
<script setup>
import { ref,computed,onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { api } from './api'
const props=defineProps({detail:Boolean})
const sources=[{label:'客服对话',key:'chat'},{label:'知识库',key:'knowledge'},{label:'连接测试',key:'test'}]
const results={SUCCESS:'成功',FAILED:'失败',TIMEOUT:'超时',CANCELLED:'已取消'}
const scenes={PRIMARY:'默认',AGENT:'智能导购',BACKUP:'备用',TEST:'测试',INDEX:'建索引',SEARCH:'检索'}
const initial=useRoute().query.source
const source=ref(sources.some(s=>s.key===initial)?initial:'chat'),outcome=ref(''),loading=ref(true),failed=ref(false),page=ref(1)
const data=ref(null),calls=ref({records:[],total:0})
const number=v=>v==null?'—':Number(v).toLocaleString('zh-CN')
const cost=v=>v==null?'—':v>0 && v<0.000001?'< ¥0.000001':'¥'+Number(v).toLocaleString('zh-CN',{minimumFractionDigits:2,maximumFractionDigits:6})
const total=computed(()=>data.value.trend.reduce((n,d)=>n+Number(d.calls),0))
const peak=computed(()=>Math.max(1,...data.value.trend.map(d=>d.calls)))
const metrics=computed(()=>{
  const d=data.value.today
  return [
    {title:'今日调用',value:number(d.calls),note:`成功 ${number(d.successes)} 次`},
    {title:'今日 Token',value:number(d.tokens),note:`${number(d.measured)} 次返回用量`},
    {title:'今日预估费用',value:cost(d.cost),note:`${number(d.priced)} 次可估算`},
    {title:'今日成功率',value:d.calls?(100*d.successes/d.calls).toFixed(1)+'%':'—',note:d.avgMs==null?'暂无耗时':`平均 ${number(d.avgMs)} ms`}
  ]
})
let revision=0
async function load(n=1){
  const id=++revision
  loading.value=true; failed.value=false; page.value=n
  const params={tests:source.value==='test',knowledge:source.value==='knowledge'}
  try {
    const [summary,records]=await Promise.all([
      props.detail?null:api.get('/admin/ai-settings/overview',{params}),
      api.get('/admin/ai-settings/calls',{params:{...params,outcome:outcome.value||undefined,pageNo:n}})
    ])
    if(id===revision){ data.value=summary; calls.value=records }
  } catch { if(id===revision) failed.value=true } finally { if(id===revision) loading.value=false }
}
function change(value){ source.value=value; outcome.value=''; load() }
onMounted(()=>load())
</script>
<style scoped>
.toolbar,.heading,.switch { display:flex; align-items:center; gap:12px }
.toolbar { justify-content:space-between; flex-wrap:wrap; margin-bottom:18px }
.toolbar .el-select { width:130px }
.heading { justify-content:space-between }
.switch { flex-wrap:wrap; background:var(--panel,white); border:1px solid var(--line); border-radius:12px; padding:4px; gap:3px }
.switch button { font:inherit; background:none; color:var(--muted); border:0; padding:6px 12px; border-radius:8px; cursor:pointer }
.switch [aria-pressed=true] { background:var(--tint); color:var(--accent); font-weight:600 }
.metrics,.charts { display:grid; grid-template-columns:repeat(4,minmax(0,1fr)); gap:16px; margin-bottom:16px }
.metric { display:grid; gap:8px; color:var(--muted); font-variant-numeric:tabular-nums }
.metric strong { color:var(--ink); font-size:clamp(19px,1.8vw,30px); overflow-wrap:anywhere }
.metric:first-child { background:var(--summary-gradient); color:white }
.metric:first-child strong,.metric:first-child small { color:white }
.feedback { margin-bottom:16px }
.feedback .heading,.votes { display:flex; flex-wrap:wrap; gap:10px; margin-bottom:10px }
.votes { margin:0 }
.votes span { padding:6px 12px; border-radius:9px; background:var(--soft); font-size:13px }
.votes b { margin-left:6px; font-variant-numeric:tabular-nums }
.votes .positive { color:var(--accent); background:var(--tint) }
.charts { grid-template-columns:minmax(0,1.5fr) minmax(0,1fr) }
.plot { display:flex; height:156px; gap:6px; margin:16px 0 28px; border-bottom:1px solid var(--line); background:repeating-linear-gradient(to top,transparent 0 38px,var(--line) 38px 39px) }
.column { flex:1; min-width:0; display:flex; align-items:end; justify-content:center; position:relative }
.column small { position:absolute; top:calc(100% + 10px); font-size:12px }
.bar { width:60%; max-width:32px; background:var(--accent); border-radius:6px 6px 0 0; position:relative }
.bar b { position:absolute; left:50%; transform:translateX(-50%); bottom:calc(100% + 5px); font-size:12px; font-weight:550 }
.distribution { max-height:194px; overflow:auto; padding-right:6px }
.model { margin-top:18px }
.model span { overflow:hidden; text-overflow:ellipsis; white-space:nowrap }
.track { height:7px; background:var(--soft); border-radius:8px; margin-top:9px }
.track div { height:100%; background:var(--accent); border-radius:inherit }
.calls a { color:var(--accent) }
p { color:var(--muted); font-size:13px; line-height:1.7; margin:10px 0 18px }
.table-wrap { overflow:auto }
table { width:100%; border-collapse:collapse; font-variant-numeric:tabular-nums; text-align:left; white-space:nowrap }
td,th { padding:14px 12px; border-bottom:1px solid var(--line) }
th { font-weight:550; color:var(--muted); background:var(--table-head,var(--soft)); font-size:13px }
td:nth-child(2) { min-width:130px; max-width:240px; white-space:normal; overflow-wrap:anywhere }
td small { display:block; margin-top:4px }
@media(max-width:1120px){.metrics {grid-template-columns:repeat(2,minmax(0,1fr))}.charts {grid-template-columns:minmax(0,1fr)}}
@media(max-width:520px){.metrics { gap:8px }.metric {padding:12px}.plot {gap:1px}.column small {font-size:10px}}
</style>
