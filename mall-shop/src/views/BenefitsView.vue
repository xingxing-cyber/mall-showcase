<template>
  <section class="page-container" v-loading="loading">
    <h1 class="page-title">会员与积分</h1>
    <template v-if="data">
      <div class="hero">
        <div class="level">
          <h2>{{ data.tier.name }}</h2>
          <p>成长值 {{ data.account.growth }} · {{ next ? `再获 ${next.growth-data.account.growth} 点升级为${next.name}` : '已达最高等级' }}</p>
          <el-progress :percentage="next ? Math.floor(data.account.growth/next.growth*100) : 100" :show-text="false" />
        </div>
        <div><p>积分余额</p><strong>{{ data.account.points }}</strong></div>
        <router-link to="/coupons?mine=1"><p>可用优惠券</p><strong>{{ data.couponCount }} ›</strong></router-link>
        <el-button v-if="!demo" type="primary" round :loading="busy" :disabled="data.account.checkedIn" @click="checkIn">{{ data.account.checkedIn ? '今日已签到' : `签到 +${data.checkInPoints} 积分` }}</el-button>
      </div>
      <div class="tiers">
        <div v-for="t in data.tiers" :key="t.name" :class="{current:data.tier.name===t.name}">
          <b>{{ t.name }}</b><span>{{ t.percent===100 ? '基础权益' : `全场 ${t.percent/10} 折` }}</span><small>成长值 ≥ {{ t.growth }}</small>
        </div>
      </div>
      <div class="rules">
        确认收货后，实付每满 ¥1 送 1 积分和 1 成长值。100 积分抵 ¥1，最多抵券后金额的 20%。<br>
        取消订单或退款成功后返还抵扣积分和优惠券，券不延期。退款还会扣回赠分和成长值，等级随之调整；负积分由后续入账补足。
        <router-link to="/coupons">去领券 →</router-link>
      </div>
      <h2 class="title">积分与成长明细</h2>
      <article v-for="(row,i) in data.records" :key="i">
        <div><b>{{ row.reason }}</b><small>{{ row.created.replace('T',' ').slice(0,19) }}</small>
          <router-link v-if="row.orderNo" :to="'/orders/'+row.orderNo">订单 {{ row.orderNo }} →</router-link>
        </div>
        <div><b :class="{credit:row.pointsDelta>0}">{{ signed(row.pointsDelta) }} 积分</b>
          <small>余额 {{ row.balance }} <span v-if="row.growthDelta"> · 成长 {{ signed(row.growthDelta) }}</span></small></div>
      </article>
      <el-empty v-if="!data.total" :description="demo ? '暂无积分明细' : '暂无明细，签到领取第一笔积分吧'" :image-size="90" />
      <el-pagination hide-on-single-page background layout="prev,pager,next" :page-size="15" :current-page="page" :total="data.total" @current-change="load" />
    </template>
  </section>
</template>
<script setup>
import { demo } from '@/demo'
import { ref,computed,onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
const page=ref(1), data=ref(null), loading=ref(false), busy=ref(false)
const next=computed(()=>data.value.tiers.find(t=>t.growth>data.value.account.growth))
const signed=n=>n>0?'+'+n:n
async function load(pageNo) {
  loading.value=true
  try {
    data.value=await request.get('/benefits',{params:{pageNo}})
    page.value=pageNo
  } finally { loading.value=false }
}
async function checkIn() {
  busy.value=true
  try {
    await request.post('/benefits/check-in')
    ElMessage.success(`签到成功，已获得 ${data.value.checkInPoints} 积分`)
  } catch { /* 已提示 */ }
  finally { busy.value=false; await load(1) }
}
onMounted(()=>load(1))
</script>
<style scoped>
.hero,.tiers,article,.tiers div { display:flex; align-items:center; gap:16px; flex-wrap:wrap }
.hero { gap:clamp(24px,5vw,80px); background:linear-gradient(120deg,#e6edff,#f4f8ff); padding:clamp(22px,4vw,44px); border-radius:var(--radius) }
.level { flex:1; min-width:min(270px,100%) }
.level p { margin:4px 0 16px }
.hero strong { font-size:28px }
.hero a,.rules a,.credit,article a,.current b { color:var(--accent) }
.tiers { margin:20px 0; align-items:stretch }
.tiers div { flex:1 1 200px; border:1px solid var(--line); padding:18px; border-radius:16px; gap:6px; justify-content:space-between }
.tiers .current { border-color:var(--accent) }
.tiers small { width:100% }
.rules,p,small { color:var(--muted); font-size:14px; line-height:1.8 }
.title { font-size:20px; margin:32px 0 6px }
article { justify-content:space-between; border-bottom:1px solid var(--line); padding:16px 0; font-size:14px; gap:8px }
article div:last-child { text-align:right; margin-left:auto }
small { display:block; font-size:13px }
@media(max-width:650px){.level {flex-basis:100%} .tiers div {flex-basis:100%} .tiers small {width:auto} }
</style>
