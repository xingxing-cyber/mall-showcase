<template>
  <section class="page-container sales">
    <header>
      <div><h1><el-icon><Lightning /></el-icon>限时秒杀</h1>
        <p v-if="demo">演示模式仅供浏览活动，不参与抢购。</p>
        <p v-else>每人每场限一单，包邮，不叠加其他优惠。取消或退款后不能再抢同一场。</p></div>
      <el-button round :icon="Refresh" :loading="loading" @click="load(page)">刷新</el-button>
    </header>
    <el-skeleton v-if="loading && !board" :rows="5" animated />
    <el-empty v-else-if="!board" description="活动加载失败"><el-button @click="load(page)">重试</el-button></el-empty>
    <el-empty v-else-if="!board.total" description="暂时没有秒杀活动，先逛逛其他商品吧">
      <router-link to="/products">浏览全部商品 →</router-link>
    </el-empty>
    <div v-else class="grid">
      <article v-for="s in board.records" :key="s.id">
        <router-link class="photo" :to="`/products/${s.spuId}`" :aria-label="`查看${s.name}`">
          <el-image :src="productImage(s.image)" fit="contain" alt=""><template #error><el-icon :size="38"><Picture /></el-icon></template></el-image>
          <span :class="{live:active(s)}">{{ saleStatus(s,now) }}</span>
        </router-link>
        <div class="copy">
          <h2>{{ s.name }}</h2><p>{{ s.skuName }} · 限量 {{ s.quota }} 件</p>
          <div class="row"><div><strong class="price">{{ money(s.price) }}</strong> <del>¥{{ money(s.listPrice) }}</del></div><small>剩余 {{ s.remaining }} 份</small></div>
          <div class="bar"><div :style="{width:`${100*(1-s.remaining/s.quota)}%`}" /></div>
          <div class="row" aria-live="polite">
            <template v-if="s.orderNo"><p>{{ s.state==='RELEASED'?'本场已参与':'请查看支付状态' }}</p><router-link :to="`/orders/${s.orderNo}`">查看订单 →</router-link></template>
            <template v-else-if="s.state==='QUEUED'"><p>已受理，正在生成订单</p><el-button round :loading="!paused" @click="load(page)">{{ paused?'查询结果':'排队中' }}</el-button></template>
            <template v-else>
              <time v-if="!s.stopped && now<s.endsAt" aria-live="off">距{{ now<s.startsAt?'开始':'结束' }} {{ countdown((now<s.startsAt?s.startsAt:s.endsAt)-now) }}</time>
              <el-button v-if="!demo" type="primary" round :disabled="!active(s) || submitting" @click="choose(s)">{{ active(s)?(s.state==='FAILED'?'重新抢购':'立即抢购'):saleStatus(s,now) }}</el-button>
            </template>
          </div>
          <p v-if="s.failure" class="failure">上次未成单：{{ s.failure }}，未扣款。</p>
        </div>
      </article>
    </div>
    <el-pagination v-if="board?.total>12" background :current-page="page" :page-size="12" :total="board.total" :pager-count="5" layout="prev,pager,next" @current-change="load" />
    <el-dialog v-model="visible" title="确认抢购" width="min(460px,94vw)" :close-on-click-modal="false">
      <template v-if="selected">
        <h2>{{ selected.name }}</h2><p>{{ selected.skuName }} × 1</p>
        <el-skeleton v-if="fetching" :rows="2" animated />
        <el-radio-group v-else-if="addresses.length" v-model="addressId" aria-label="选择收货地址">
          <el-radio v-for="a in addresses" :key="a.id" :value="a.id" border>
            <b>{{ a.receiver }} · {{ a.phone }}</b><p>{{ a.province }}{{ a.city }}{{ a.district }}{{ a.detail }}</p>
          </el-radio>
        </el-radio-group>
        <p v-else class="missing">请先<router-link to="/account?tab=addresses">添加收货地址 →</router-link></p>
        <div class="row"><span>应付（包邮）</span><strong class="price">{{ money(selected.price) }}</strong></div>
        <p>提交后排队创建订单，不会自动付款。结果以实际成单为准。</p>
      </template>
      <template #footer><el-button :disabled="submitting" @click="visible=false">取消</el-button><el-button type="primary" :disabled="!addressId || !selected || !active(selected)" :loading="submitting" @click="submit">确认抢购</el-button></template>
    </el-dialog>
  </section>
</template>
<script setup>
import { demo } from '@/demo'
import { onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Lightning, Refresh, Picture } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { productImage } from '@/utils/productImage'
import request from '@/utils/request'
import { saleStatus, countdown } from './flash'
const router=useRouter(),user=useUserStore()
const board=ref(null),page=ref(1),loading=ref(false),now=ref(Date.now()),paused=ref(false)
const visible=ref(false),selected=ref(null),addresses=ref([]),addressId=ref(null),submitting=ref(false),fetching=ref(false)
const money=v=>Number(v).toFixed(2),active=s=>saleStatus(s,now.value)==='抢购中'
let poll,revision=0,offset=0,disposed=false
const clock=setInterval(()=>now.value=Date.now()+offset,1000)
onUnmounted(()=>{disposed=true;clearTimeout(poll);clearInterval(clock)})
async function load(n){
  if(disposed) return
  const id=++revision
  clearTimeout(poll);loading.value=true;paused.value=false
  try {
    const data=await request.get('/flash-sales',{params:{pageNo:n}})
    if(id!==revision || disposed) return
    if(n>1 && !data.page.records.length) return load(1)
    offset=data.now-Date.now();now.value=data.now;board.value=data.page;page.value=n
    watchPending(id,0)
  } catch { if(id===revision) paused.value=true }
  finally { if(id===revision) loading.value=false }
}
function watchPending(id,attempt){
  const pending=board.value.records.filter(s=>s.state==='QUEUED')
  if(!pending.length) return
  if(attempt>=12) { paused.value=true;return }
  poll=setTimeout(async()=>{
    try {
      for(const sale of pending){
        if(disposed || id!==revision) return
        const outcome=await request.get(`/flash-sales/${sale.id}/result`)
        if(disposed || id!==revision) return
        Object.assign(sale,outcome)
        if(outcome.state==='FAILED' || outcome.state==='RELEASED') return load(page.value)
      }
      watchPending(id,attempt+1)
    } catch { if(id===revision) paused.value=true }
  },Math.min(3000,600+attempt*300))
}
async function choose(s){
  if(!user.isLoggedIn) return router.push({name:'login',query:{redirect:'/flash-sales'}})
  selected.value=s;addresses.value=[];addressId.value=null;visible.value=true;fetching.value=true
  try {
    const rows=await request.get('/addresses')
    if(selected.value.id!==s.id) return
    addresses.value=rows;addressId.value=(rows.find(a=>a.isDefault)||rows[0])?.id
  } catch { visible.value=false }
  finally { if(selected.value.id===s.id) fetching.value=false }
}
async function submit(){
  if(submitting.value || !addressId.value || !active(selected.value)) return
  const s=selected.value
  submitting.value=true
  try {
    const result=await request.post(`/flash-sales/${s.id}/join`,{addressId:addressId.value,expectedPrice:s.price})
    if(result.state==='FULL') ElMessage.warning('名额已被抢占，请刷新查看是否有名额释放')
    else if(result.state==='BUSY') ElMessage.info('请求正在受理，请稍后刷新')
    else if(result.state==='QUEUED') ElMessage.success('已进入队列，请等待成单结果')
    if(result.state==='QUEUED') { s.state='QUEUED';s.failure=null }
  } catch { /* 网络中断也要查询服务端的实际结果 */ }
  finally { visible.value=false;submitting.value=false;load(page.value) }
}
onMounted(()=>load(1))
</script>
<style scoped>
header,.row,h1 { display:flex; align-items:center; gap:12px }
header,.row { justify-content:space-between;flex-wrap:wrap }
header { background:linear-gradient(115deg,#edf2ff,#f7f8ff 70%,#fff3ec);padding:clamp(20px,3vw,36px);border-radius:var(--radius);margin-bottom:24px }
h1 { font-size:28px;letter-spacing:-1px;margin-bottom:7px }
h1 .el-icon { background:var(--accent);color:white;border-radius:12px;padding:6px;font-size:34px }
h2 { font-size:18px;overflow-wrap:anywhere }
p,small,del,time { font-size:13px;color:var(--muted);line-height:1.7 }
.grid { display:grid;grid-template-columns:repeat(auto-fill,minmax(min(345px,100%),1fr));gap:22px }
article { border:1px solid var(--line);border-radius:var(--radius);overflow:hidden }
.photo { display:grid;place-items:center;position:relative;background:var(--soft);height:218px }
.photo .el-image { height:80%;width:85%;color:var(--muted) }
.photo span { position:absolute;top:15px;left:15px;color:var(--muted);font-size:13px;background:white;border-radius:18px;padding:5px 12px }
.photo .live { background:#ffebe3;color:#b4390e;font-weight:600 }
.copy { padding:20px }
.row { margin:14px 0 6px }
.price { font-size:27px;color:#ce431b;margin-right:4px }
.bar { height:5px;background:#fff0e8;border-radius:10px;overflow:hidden }
.bar div { background:linear-gradient(90deg,#ffa773,#ed613a);height:100%;border-radius:inherit }
time { font-variant-numeric:tabular-nums;color:var(--ink) }
a:not(.photo) { color:var(--accent);font-weight:600;font-size:14px }
.el-pagination { justify-content:center;margin-top:30px }
.el-radio-group { width:100%;margin:16px 0;gap:8px;max-height:230px;overflow:auto }
.el-radio { width:100%;margin:0;height:auto;padding:14px }
.el-radio :deep(.el-radio__label) { white-space:normal;overflow-wrap:anywhere;min-width:0 }
.failure { color:#ad421e;margin-top:10px }
.missing { margin:22px 0 }
</style>
