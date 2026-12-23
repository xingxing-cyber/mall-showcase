<template>
  <section class="page-container">
    <header><h1 class="page-title">领券中心</h1><router-link to="/benefits">会员与积分 →</router-link></header>
    <nav v-if="!demo" aria-label="优惠券分类"><button v-for="item in tabs" :key="item.label" :aria-pressed="mine===item.mine" @click="switchTab(item.mine)">{{ item.label }}</button></nav>
    <p v-if="demo">体验券已放入你的账户，可去购物车选择优惠券试算。</p>
    <p v-else>普通订单通用，秒杀除外 · 每个活动限领一次，每单可用一张。先享会员价，再用券，最后抵积分。</p>
    <div v-loading="loading" class="grid">
      <article v-for="c in result.records" :key="c.id" :class="{inactive:c.usageState==='已过期' || c.orderNo}">
        <div class="value"><b>{{ c.kind==='fixed' ? `¥${c.discount}` : `${c.discount/10} 折` }}</b><span>{{ c.threshold ? `满 ¥${c.threshold} 可用` : '无门槛' }}</span></div>
        <div class="info"><h3>{{ c.title }}</h3><small>有效至 {{ time(c.ends) }}</small>
          <el-button v-if="c.usageState==='可领取'" type="primary" round size="small" :loading="claiming===c.id" :disabled="!!claiming" @click="claim(c)">立即领取</el-button>
          <router-link v-else-if="c.usageState==='可使用'" :to="demo ? '/cart' : '/products'">{{ demo ? '去试算' : '已领取 · 去使用' }} →</router-link>
          <router-link v-else-if="c.orderNo" :to="'/orders/'+c.orderNo">已用于订单 →</router-link>
          <span v-else>{{ c.usageState }}</span>
        </div>
      </article>
    </div>
    <el-empty v-if="!loading && !result.total" :description="mine ? '还没有领过优惠券' : '暂无可领优惠券，稍后再来看看吧'">
      <el-button v-if="mine" plain type="primary" @click="switchTab(false)">去领券</el-button>
    </el-empty>
    <el-pagination hide-on-single-page background layout="prev,pager,next" :page-size="12" :total="result.total" :current-page="page" @current-change="load" />
  </section>
</template>
<script setup>
import { demo } from '@/demo'
import { watch,ref } from 'vue'
import { useRoute,useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
const tabs = [{label:'可领好券',mine:false},{label:'我的优惠券',mine:true}]
const route=useRoute(), router=useRouter()
const mine=ref(false), page=ref(1), result=ref({records:[],total:0})
const claiming=ref(null), loading=ref(false)
const time = value => String(value).replace('T',' ').slice(0,19)
let seq=0
async function load(pageNo) {
  const current=++seq
  loading.value=true
  try {
    const data=await request.get('/coupons',{params:{mine:mine.value,pageNo}})
    if(current===seq) { result.value=data; page.value=pageNo }
  } finally { if(current===seq) loading.value=false }
}
function switchTab(value) {
  router.replace({query:{...route.query,mine:value?'1':undefined}})
}
async function claim(c) {
  claiming.value=c.id
  try {
    await request.post(`/coupons/${c.id}/claim`)
    ElMessage.success('已领取，可在结算时使用')
  } catch { /* 拦截器提示，刷新剩余名额 */ }
  finally { claiming.value=null; await load(page.value) }
}
watch(()=>route.query.mine, value=>{
  mine.value=demo || value==='1'
  load(1)
},{immediate:true})
</script>
<style scoped>
header,nav,article { display:flex; align-items:center }
header { justify-content:space-between; margin-bottom:18px }
header .page-title { margin:0 }
a,button[aria-pressed=true],.value { color:var(--accent) }
nav { gap:24px; border-bottom:1px solid var(--line) }
nav button { padding:12px 0; border-bottom:3px solid transparent }
button[aria-pressed=true] { border-color:currentColor; font-weight:600 }
p,small { color:var(--muted) }
p { font-size:14px; margin:18px 0 }
.grid { display:grid; gap:18px; grid-template-columns:repeat(auto-fit,minmax(min(340px,100%),1fr)); min-height:40px }
article { border:1px solid var(--line); border-radius:16px; overflow:hidden; max-width:540px }
.value { align-self:stretch; min-width:32%; background:var(--tint); border-right:1px dashed #adc1ff; padding:20px 10px; display:grid; place-content:center; text-align:center; font-size:13px; overflow-wrap:anywhere }
b { font-size:clamp(21px,2vw,29px) }
.info { padding:20px 16px; font-size:14px; overflow-wrap:anywhere; min-width:0 }
small { display:block; margin:5px 0 13px }
.inactive .value { background:var(--soft); color:var(--muted); border-color:var(--line) }
</style>
