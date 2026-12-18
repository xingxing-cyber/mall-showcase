<template>
  <div class="period">
    <span v-if="trend.length">{{ trend[0].day }} 至 {{ trend.at(-1).day }} · 含今天</span>
    <div class="buttons"><button v-for="n in [7,30]" :key="n" :aria-pressed="days===n" @click="load(n)">近 {{ n }} 天</button></div>
    <ExportButton resource="statistics" name="销售日报" :params="{days}" :disabled="loading || !trend.length" />
  </div>
  <el-skeleton v-if="loading" :rows="8" animated />
  <el-empty v-else-if="!trend.length" description="统计加载失败"><el-button @click="load(days)">重试</el-button></el-empty>
  <template v-else>
    <div class="stats" aria-label="选择趋势指标">
      <button v-for="(label,key) in labels" :key="key" class="panel metric" :aria-pressed="key===field" @click="field=key">
        <span>{{ label }}</span><strong>{{ format(key,totals[key]) }}</strong>
      </button>
    </div>
    <section class="panel trend">
      <h2>{{ labels[field] }}趋势</h2>
      <div class="plot">
        <div class="axis"><span v-for="n in 5" :key="n">{{ ((5-n)*unit).toLocaleString('zh-CN') }}</span></div>
        <div class="bars">
          <el-tooltip v-for="(d,i) in trend" :key="d.day" :content="`${d.day} · ${labels[field]} ${format(field,d[field])}`" placement="top">
            <div tabindex="0" class="day" :aria-label="`${d.day} ${labels[field]} ${format(field,d[field])}`">
              <div v-if="Number(d[field])>0" class="bar" :style="{height:`${d[field]*25/unit}%`}" />
              <small v-if="days===7 || [2,7,12,17,22,27].includes(i)">{{ d.day.slice(5).replace('-','/') }}</small>
            </div>
          </el-tooltip>
        </div>
      </div>
      <p>销售额与订单量按支付日统计，含审核中的订单，不含已退款订单。退款金额和笔数按审核通过日统计，无需从销售额再次扣除。新增买家不含管理员。</p>
    </section>
    <section class="panel">
      <h2>商品销量排行 · 前 10 名（金额为优惠前原额）</h2>
      <div class="rank" v-for="(row,i) in top" :key="row.id">
        <b>{{ i+1 }}</b><span>{{ row.name }}</span><span>{{ row.units }} 件</span><strong>{{ money(row.amount) }}</strong>
      </div>
      <el-empty v-if="!top.length" description="所选时间段内没有成交商品" :image-size="78" />
    </section>
  </template>
</template>
<script setup>
import ExportButton from './ExportButton.vue'
import { computed, onMounted, ref } from 'vue'
import { api,money } from './api'
const labels={revenue:'销售额',orders:'支付订单',buyers:'新增买家',refunds:'退款笔数',refunded:'退款金额'}
const trend=ref([]),top=ref([]),field=ref('revenue'),days=ref(7),loading=ref(true)
const monetary=key=>['revenue','refunded'].includes(key)
const format=(key,n)=>monetary(key)?money(n):Number(n).toLocaleString('zh-CN')
const totals=computed(()=>Object.fromEntries(Object.keys(labels).map(key=>{
  const scale=monetary(key)?100:1
  const sum=trend.value.reduce((n,d)=>n+Math.round(Number(d[key])*scale),0)
  return [key,sum/scale]
})))
const unit=computed(()=>{
  const step=Math.max(1,...trend.value.map(d=>d[field.value]/4))
  const scale=10**Math.floor(Math.log10(step))
  return Math.ceil(step/scale)*scale
})
let latest=0
async function load(n) {
  const id=++latest
  days.value=n
  loading.value=true
  trend.value=[]
  try {
    const data=await api.get('/admin/statistics/period',{params:{days:n}})
    if(id!==latest) return
    trend.value=data.trend
    top.value=data.top
  } catch { /* 已提示 */ } finally { if(id===latest) loading.value=false }
}
onMounted(()=>load(7))
</script>
<style scoped>
.period,.buttons,.plot,.bars,.day,.axis { display:flex }
.period { align-items:center; justify-content:space-between; gap:12px; flex-wrap:wrap; margin-bottom:18px; color:var(--muted) }
.buttons { padding:4px; border:1px solid var(--line); border-radius:12px; background:white; margin-left:auto }
button { color:var(--ink); cursor:pointer }
.buttons button { padding:7px 14px; background:white; border-radius:8px; border:none }
.buttons [aria-pressed=true] { color:var(--accent); background:var(--tint) }
.stats { display:grid; grid-template-columns:repeat(5,minmax(0,1fr)); gap:14px }
.metric { text-align:left; color:var(--muted); font-size:14px; padding:18px }
.metric strong { display:block; margin-top:12px; color:var(--ink); font-size:clamp(18px,1.5vw,26px); overflow-wrap:anywhere }
.metric[aria-pressed=true],.metric[aria-pressed=true] strong { color:white; background:var(--accent); border-color:var(--accent) }
.trend { margin:18px 0 }
.plot { height:212px; margin:32px 0 40px; gap:12px; color:var(--muted); font-size:12px }
.axis { flex-direction:column; justify-content:space-between; line-height:0; text-align:right }
.bars { flex:1; background:linear-gradient(var(--line) 1px,transparent 1px) 0 0/100% 25%; border-bottom:1px solid var(--line) }
.day { flex:1; position:relative; align-items:end; justify-content:center }
.day:hover,.day:focus-visible { background:var(--tint) }
.day small { position:absolute; top:calc(100% + 10px); white-space:nowrap; font-size:12px }
.bar { background:var(--bar-gradient); width:min(58%,38px); border-radius:5px 5px 0 0; min-height:2px }
p { color:var(--muted); font-size:13px; line-height:1.8 }
.rank { display:grid; grid-template-columns:32px 1fr auto auto; align-items:center; gap:16px; padding:16px 0; overflow-wrap:anywhere }
.rank+.rank { border-top:1px solid var(--line) }
.rank b { color:var(--accent); background:var(--tint); text-align:center; border-radius:6px; padding:4px }
.rank strong { min-width:110px; text-align:right }
@media(max-width:1150px) { .stats { grid-template-columns:repeat(3,minmax(0,1fr)) } }
@media(max-width:680px) {
  .stats { grid-template-columns:repeat(2,minmax(0,1fr)); gap:10px } .metric { padding:14px }
  .plot { gap:4px; height:166px; font-size:10px } .day small { font-size:10px }
  .rank { grid-template-columns:24px minmax(0,1fr) auto auto; gap:8px; font-size:12px } .rank strong { min-width:70px }
}
</style>
