<template>
  <section class="panel chooser">
    <header><h2>版本评测</h2><el-button :icon="Refresh" :disabled="loading" @click="init">刷新</el-button></header>
    <div v-if="guide" class="filters">
      <label>智能体<el-select v-model="agent" aria-label="智能体" @change="switchGuide">
        <el-option v-for="g in guides" :key="g.id" :value="g.id" :label="`${g.name} · #${g.id}`" />
      </el-select></label>
      <label>评测版本<el-select v-model="version" aria-label="评测版本" @change="switchVersion">
        <el-option v-for="v in versions" :key="v" :value="v" :label="v===guide.published?`V${v} · 当前发布`:`V${v}`" />
      </el-select></label>
      <label>对照版本<el-select v-model="baseline" aria-label="对照版本" @change="load">
        <el-option :value="0" label="不对照" />
        <el-option v-for="v in versions.filter(v=>v!==version)" :key="v" :value="v" :label="`V${v}`" />
      </el-select></label>
      <label>统计时间<el-select v-model="days" aria-label="统计时间" @change="load">
        <el-option v-for="d in [1,7,30,90]" :key="d" :value="d" :label="`近 ${d} 天`" />
      </el-select></label>
    </div>
  </section>
  <el-skeleton v-if="loading" :rows="8" animated />
  <el-empty v-else-if="failed" description="加载失败，请刷新版本列表"><el-button @click="init">重试</el-button></el-empty>
  <el-empty v-else-if="!guide" description="发布智能体后即可检查试算规则，不需要先开放给买家。"><router-link to="/ai?tab=agents">前往智能体管理 →</router-link></el-empty>
  <template v-else-if="report">
    <header class="title"><h2>买家任务表现</h2><small>截至 {{ stamp(report.until) }} · 不含清单复核</small></header>
    <div class="columns">
      <section v-for="(s,i) in summaries" :key="s.version" class="panel summary" :class="{secondary:i}">
        <header><b>{{ i?'对照':'评测' }} · {{ s.name }} V{{ s.version }}</b>
          <router-link v-if="s.tasks" :to="trace(s)">查看追踪 →</router-link></header>
        <small>{{ s.maxSteps }} 步上限 · {{ number(s.maxTokens) }} 输出 Token · {{ s.timeoutSeconds }} 秒超时</small>
        <p v-if="!s.tasks" class="notice">该时段没有导购任务。仍可在下方查看离线规则检查。</p>
        <template v-else>
          <p v-if="s.truncated" class="notice">仅展示最近 {{ number(report.limit) }} 条任务，非时段总量。</p>
          <div class="hero">
            <div>任务完成率<strong>{{ percent(s.completed,s.tasks) }}</strong><small>{{ s.completed }} / {{ s.tasks }} 条</small></div>
            <div>平均任务费用<strong>{{ money(s.avgCost) }}</strong><small>计费完整 {{ s.costSamples }} / {{ s.tasks }}</small></div>
            <div>P95 耗时<strong>{{ duration(s.p95Ms) }}</strong><small>按任务统计</small></div>
          </div>
          <p v-if="!i && delta(s,report.baseline)" class="diff">完成率{{ delta(s,report.baseline) }}</p>
          <dl>
            <dt>已知估算费用</dt><dd>{{ money(s.cost) }} · {{ s.costSamples }} 条</dd>
            <dt>已知 Token</dt><dd>{{ number(s.tokens) }} · {{ s.tokenSamples }} 条</dd>
            <dt>模型调用成功</dt><dd>{{ percent(s.modelOk,s.modelCalls) }} · {{ s.modelOk }} / {{ s.modelCalls }} 次</dd>
            <dt>工具执行成功</dt><dd>{{ percent(s.toolOk,s.toolCalls) }} · {{ s.toolOk }} / {{ s.toolCalls }} 次</dd>
            <dt>反馈有帮助</dt><dd>{{ percent(s.helpful,s.votes) }} · {{ s.helpful }} / {{ s.votes }} 票</dd>
          </dl>
          <small v-if="s.legacy">含 {{ s.legacy }} 条旧摘要，缺少每轮用量，不计入费用和模型调用统计。</small>
          <header class="sub"><h3>任务结束原因</h3><router-link v-if="s.tasks>s.completed" :to="trace(s,'STOPPED')">排查提前结束 →</router-link></header>
          <div v-for="[reason,count] in counts(s.reasons)" :key="reason" class="bar">
            <span>{{ reasons[reason] || reason }}</span><i><em :style="{width:share(count,s.tasks)}" /></i><b>{{ count }}</b>
          </div>
          <h3 class="sub">加购清单</h3>
          <div class="decisions"><span v-for="[state,n] in counts(s.decisions)" :key="state">{{ plans[state] }} · {{ n }}</span>
            <small v-if="!Object.keys(s.decisions).length">没有生成清单</small></div>
        </template>
      </section>
    </div>
    <p class="note">只统计保存成功的导购回复。完成不代表回答正确或买家加购。费用只对有完整用量及单价的任务求和、取平均，缺失项不作零元处理。两个版本的用户和问题可能不同。</p>
    <section class="panel checks">
      <header><h2>离线试算规则检查</h2><small>固定样本 · 不调用模型</small></header>
      <p class="note">普通会员，笔记本 ¥5999 + 耳机 ¥499。检查工具授权、步数、应付金额和预算判断，不评测模型是否会主动选对工具。</p>
      <div class="grid" :style="{'--versions':summaries.length}">
        <div class="row headings"><b>场景 / 预期结果</b><b v-for="s in summaries" :key="s.version">V{{ s.version }} · 通过 {{ passed(s.checks) }}/{{ s.checks.length }}</b></div>
        <div v-for="(c,k) in report.current.checks" :key="c.title" class="row">
          <div><b>{{ c.title }}</b><small>{{ c.question }}</small><small>运费 ¥{{ c.freight }} · 券减 ¥{{ c.saving }} · {{ c.steps }} 步</small><small>预期 {{ verdict(c.expected,c.expectedWithin) }}</small></div>
          <div v-for="s in summaries" :key="s.version">
            <span class="status" :class="s.checks[k].result==='PASS'?'good':'pending'">V{{ s.version }} · {{ failures[s.checks[k].result] || (s.checks[k].result==='PASS'?'通过':'未通过') }}</span>
            <small v-if="s.checks[k].actual!=null">{{ verdict(s.checks[k].actual,s.checks[k].within) }}</small>
          </div>
        </div>
      </div>
    </section>
  </template>
</template>
<script setup>
import { ref, computed, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { api } from '../api'
import { url } from './agent'
import { number, money, duration, share, stamp, plans, reasons } from './executions'
import { percent, passed, counts, delta, failures, verdict } from './quality'
const endpoint=`${url}/quality`
const guides=ref([]), agent=ref(null), version=ref(0), baseline=ref(0), days=ref(7)
const loading=ref(true), failed=ref(false), report=ref(null)
const guide=computed(()=>guides.value.find(g=>g.id===agent.value))
const versions=computed(()=>Array.from({length:guide.value.published},(_,i)=>guide.value.published-i))
const summaries=computed(()=>[report.value.current,report.value.baseline].filter(Boolean))
const trace=(s,result)=>({path:'/ai',query:{tab:'executions',agent:agent.value,version:s.version,days:days.value,result}})
let revision=0
async function init(){
  const request=++revision
  loading.value=true; failed.value=false
  try {
    const list=await api.get(endpoint)
    if(request!==revision) return
    guides.value=list
    if(!list.length){ report.value=null; return }
    if(!guide.value){ agent.value=list[0].id; switchGuide() }
    else load()
  } catch { if(request===revision) failed.value=true }
  finally { if(request===revision) loading.value=false }
}
function switchGuide(){ version.value=guide.value.published; baseline.value=version.value-1; load() }
function switchVersion(){ if(baseline.value===version.value) baseline.value=0; load() }
async function load(){
  const request=++revision
  loading.value=true; failed.value=false
  const params={version:version.value,baseline:baseline.value||undefined,days:days.value}
  try {
    const next=await api.get(`${endpoint}/${agent.value}`,{params})
    if(request===revision) report.value=next
  } catch { if(request===revision) failed.value=true }
  finally { if(request===revision) loading.value=false }
}
onMounted(init)
</script>
<style scoped>
header,.decisions { display:flex; justify-content:space-between; align-items:center; gap:10px; flex-wrap:wrap }
.chooser { margin-bottom:20px }
.filters { display:grid; grid-template-columns:2fr repeat(3,minmax(120px,1fr)); gap:14px; margin-top:12px }
label,.hero div,dt,.note { color:var(--muted); font-size:13px }
label .el-select { margin-top:7px; display:block }
.title { margin:26px 0 14px }
.columns { display:grid; gap:16px; grid-template-columns:repeat(auto-fit,minmax(min(100%,380px),1fr)) }
.summary,.checks { font-variant-numeric:tabular-nums; overflow-wrap:anywhere }
.summary { --tone:var(--accent); border-top:3px solid var(--tone) }
.secondary { --tone:#68788f }
.summary header b { font-size:16px }
a,.diff { color:var(--accent); font-size:13px; font-weight:550 }
.summary>small,.row small { display:block; margin-top:6px; line-height:1.55 }
.notice,.hero { padding:16px; margin:18px 0 0; border-radius:12px; background:var(--soft); line-height:1.65 }
.hero { display:grid; gap:14px; grid-template-columns:repeat(auto-fit,minmax(100px,1fr)); background:color-mix(in srgb,var(--tone) 6%,white) }
.hero strong { display:block; color:var(--ink); font-size:clamp(17px,1.45vw,22px); margin:4px 0 }
.hero small { font-size:12px }
.diff { margin:10px 0 0 }
dl { display:grid; grid-template-columns:auto 1fr; gap:12px 8px; margin:20px 0 0 }
dd { margin:0; text-align:right }
.sub { padding-top:16px; margin:18px 0 10px; border-top:1px solid var(--line) }
.bar { display:grid; grid-template-columns:104px 1fr 35px; gap:8px; align-items:center; font-size:13px; line-height:2.1 }
.bar b { text-align:right }
i,em { display:block; height:7px; border-radius:6px; background:var(--soft) }
em { background:var(--tone) }
.decisions { justify-content:flex-start; gap:8px }
.decisions span { padding:6px 9px; border-radius:8px; font-size:13px; background:var(--soft) }
.note { line-height:1.8; margin:12px 0 22px }
.row { display:grid; grid-template-columns:1.5fr repeat(var(--versions),minmax(145px,1fr)); gap:12px; padding:16px; border-bottom:1px solid var(--line); align-items:center }
.headings { background:var(--soft); color:var(--muted); font-size:13px; border:none; border-radius:10px }
.row:last-child { border-bottom:0; padding-bottom:0 }
.row .status { white-space:normal }
@media(max-width:900px){.filters { grid-template-columns:1fr 1fr }}
@media(max-width:700px){
  .row { grid-template-columns:repeat(var(--versions),minmax(0,1fr)); padding-inline:0 }
  .row>:first-child { grid-column:1/-1 }
  .headings>:first-child { display:none }
  .headings { padding-inline:10px }
}
@media(max-width:430px){.filters { gap:10px; grid-template-columns:repeat(2,minmax(0,1fr)) }.hero { gap:8px }}
</style>
