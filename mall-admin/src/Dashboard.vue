<template>
  <el-skeleton v-if="!stats" :rows="6" animated />
  <template v-else>
    <nav aria-label="运营快捷入口">
      <router-link to="/analytics">数据统计 →</router-link><router-link to="/banners">{{ auth.demo ? '查看首页轮播' : '管理首页轮播' }} →</router-link><router-link to="/announcements">{{ auth.demo ? '查看系统公告' : '发布系统公告' }} →</router-link>
    </nav>
    <div class="metrics">
      <section v-for="metric in metrics" :key="metric.label" class="panel metric">
        <div><el-icon><component :is="metric.icon" /></el-icon>{{ metric.label }}</div>
        <strong>{{ metric.value }}</strong>
      </section>
    </div>
    <section class="panel tasks" aria-label="运营待办">
      <h2>运营待办</h2>
      <router-link v-if="auth.role==='ADMIN'" to="/shipments?pending=1">待发货 <b>{{ stats.totals.toShip }}</b> <span>→</span></router-link>
      <router-link v-if="auth.role==='ADMIN'" to="/refunds?pending=1">待审核退款 <b>{{ stats.totals.refunds }}</b> <span>→</span></router-link>
      <router-link to="/products?tab=inventory&level=warning&status=1">库存预警（规格） <b>{{ stats.totals.stockAlerts }}</b> <span>→</span></router-link>
    </section>
    <div class="charts">
      <section class="panel trend">
        <div class="heading">
          <h2>近七日趋势</h2>
          <div class="switch">
            <button v-for="(label,key) in series" :key="key" :aria-pressed="field === key" @click="field=key">{{ label }}</button>
          </div>
        </div>
        <p>{{ days[0].day }} 至 {{ days[6].day }} · {{ field === 'revenue' ? '元' : '单' }}</p>
        <div class="plot">
          <div class="axis" aria-hidden="true"><span v-for="n in 5" :key="n">{{ ((5-n)*unit).toLocaleString('zh-CN') }}</span></div>
          <div class="bars">
            <el-tooltip v-for="d in days" :key="d.day" :content="`${d.day} · ${money(d.revenue)} · ${d.orders} 单`" placement="top">
              <div class="day" tabindex="0" :aria-label="`${d.day} 销售额 ${money(d.revenue)}，订单 ${d.orders} 单`">
                <div v-if="Number(d[field]) > 0" class="bar" :style="{height:`${100*d[field]/(unit*4)}%`}"></div>
                <span>{{ d.day.slice(5).replace('-', '/') }}</span>
              </div>
            </el-tooltip>
          </div>
        </div>
      </section>
      <section class="panel ranking">
        <div class="heading"><h2>热销商品</h2><small>TOP 5</small></div>
        <div v-if="stats.top.length" class="rank-list">
          <div class="rank-row"><span>排名</span><span>商品名称</span><span>销量</span><span>商品原额</span></div>
          <div v-for="(item,i) in stats.top" :key="i" class="rank-row">
            <b>{{ i+1 }}</b><span class="product-name" :title="item.name">{{ item.name }}</span>
            <span>{{ item.units }}</span><strong>{{ money(item.amount) }}</strong>
          </div>
        </div>
        <el-empty v-else description="暂时没有成交商品" :image-size="100" />
      </section>
    </div>
    <p class="note"><el-icon><InfoFilled /></el-icon>按支付时间统计，含售后审核中的订单，不含已退款和已取消订单。</p>
  </template>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { Box, InfoFilled, Tickets, TrendCharts, Wallet } from '@element-plus/icons-vue'
import { api, money, useAuth } from './api'

const auth = useAuth()
const stats = ref(null)
const series = { revenue: '销售额', orders: '订单量' }
const field = ref('revenue')
onMounted(async () => { stats.value = await api.get('/admin/statistics') })
const metrics = computed(() => [
  { label: '累计销售额', icon: Wallet, value: money(stats.value.totals.revenue) },
  { label: '已支付订单', icon: Tickets, value: stats.value.totals.paidOrders },
  { label: '累计销量', icon: Box, value: stats.value.units },
  { label: '客单价', icon: TrendCharts, value: money(stats.value.totals.paidOrders ? stats.value.totals.revenue / stats.value.totals.paidOrders : 0) }
])
const days = computed(() => Array.from({length:7}, (_,i) => {
  const day = new Date(Date.now() + (i-6)*86400000 + 8*3600000).toISOString().slice(0,10)
  return stats.value.trend.find(d => d.day === day) || {day,revenue:0,orders:0}
}))
// 将纵轴分为四段，订单量使用整数刻度。
const unit = computed(() => {
  const step = Math.max(1, ...days.value.map(d => Number(d[field.value]) / 4))
  const scale = 10 ** Math.floor(Math.log10(step))
  return Math.ceil(step / scale) * scale
})
</script>

<style scoped>
nav { display:flex; flex-wrap:wrap; gap:10px 22px; margin-bottom:18px; color:var(--accent); font-size:14px }
nav a:hover { text-decoration:underline }
.metrics, .charts { display: grid; gap: 18px; grid-template-columns: repeat(4,minmax(0,1fr)); margin-bottom: 20px; }
.metric { position: relative; overflow: hidden; }
.metric > div { display: flex; align-items: center; gap: 10px; color: var(--muted); }
.metric .el-icon { width: 34px; height: 34px; background: var(--tint); color: var(--accent); border-radius: 10px; font-size: 20px; }
.metric strong { display: block; position: relative; margin-top: 17px; font: 700 clamp(22px,2.1vw,34px)/1.2 Arial,sans-serif; letter-spacing: -.035em; overflow-wrap: anywhere; }
.metric:first-child { background: var(--summary-gradient); border-color: transparent; color: white; }
.metric:first-child::before { content:''; position:absolute; width: 260px; height: 260px; right:-170px; bottom:-150px; border-radius:50%; border:1px solid #ffffff33; box-shadow: 0 0 0 16px #ffffff0d,0 0 0 32px #ffffff0d,0 0 0 48px #ffffff0d; }
.metric:first-child > div { color: white; }
.metric:first-child .el-icon { background: #ffffff29; color: white; }
.metric:nth-child(3) .el-icon { background: #e3f8f2; color: #0c9575; }
.metric:last-child .el-icon { background: #fff1de; color: #ed861c; }
.tasks { display:grid; align-items:center; grid-template-columns:auto; grid-auto-flow:column; grid-auto-columns:1fr; gap:10px; padding-block:14px; margin-bottom:20px }
.tasks h2 { margin-right:12px }
.tasks a { display:flex; align-items:center; gap:10px; padding:9px 14px; border-radius:10px; color:var(--ink); background:var(--soft) }
.tasks a:hover { background:var(--tint) }
.tasks b { margin-left:auto; font:700 20px Arial; color:var(--accent) }
.tasks span { color:var(--muted) }
@media (max-width:780px) { .tasks { grid-template-columns:1fr; grid-auto-flow:row; gap:6px } }
.charts { grid-template-columns: 1.15fr 1fr; }
.heading, .switch { display: flex; align-items: center; justify-content: space-between; }
.heading { min-height: 36px; }
.heading small { color: var(--accent); background: var(--tint); border-radius: 7px; font: 700 12px Arial; padding: 5px 8px; }
.switch { padding: 3px; border-radius: 10px; background: var(--soft); }
.switch button { background: none; border: 0; color: var(--muted); border-radius: 7px; padding: 6px 12px; cursor: pointer; }
.switch [aria-pressed=true] { background: white; color: var(--accent); box-shadow: 0 1px 5px #24395912; font-weight: 600; }
.trend p, .note { color: var(--muted); font-size: 13px; margin-top: 8px; }
.plot { display: flex; gap: 10px; height: 210px; margin: 34px 0 30px; color: var(--muted); font-size: 12px; font-variant-numeric: tabular-nums; }
.axis { display: flex; flex-direction: column; justify-content: space-between; text-align: right; line-height: 0; }
.bars { display: flex; flex: 1; background: linear-gradient(var(--line) 1px,transparent 1px) 0 0/100% 25%; border-bottom: 1px solid var(--line); }
.day { flex: 1; position: relative; display: flex; justify-content: center; align-items: end; }
.day span { position: absolute; top: calc(100% + 11px); }
.bar { width: min(48%, 34px); min-height: 2px; border-radius: 6px 6px 0 0; background: var(--bar-gradient); transition: height .25s; }
.day:hover { background: var(--row-hover); }
.rank-list { margin-top: 14px; }
.rank-row { display: grid; align-items: center; grid-template-columns: 34px 1fr auto auto; gap: 14px; min-height: 52px; font-variant-numeric: tabular-nums; }
.rank-row + .rank-row { border-top: 1px solid var(--line); }
.rank-row:first-child { color: var(--muted); font-size: 13px; min-height: 40px; }
.rank-row span:nth-child(3) { min-width: 34px; text-align: right; }
.rank-row :last-child { min-width: 104px; text-align: right; }
.rank-row b { display: grid; place-items: center; border-radius: 7px; height: 25px; width: 25px; color: var(--muted); background: var(--soft); }
.rank-row:nth-child(2) b { background: #fff1d6; color: #ba6806; }
.rank-row:nth-child(3) b { background: #e8eefb; color: #5471a0; }
.rank-row:nth-child(4) b { background: #ffebde; color: #ac6440; }
.product-name { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.note { display: flex; gap: 8px; align-items: baseline; }
@media (max-width: 1150px) { .charts { grid-template-columns: minmax(0,1fr); } .metrics { grid-template-columns: repeat(2,minmax(0,1fr)); } }
@media (max-width: 700px) {
  .metrics, .charts { gap: 12px; margin-bottom: 12px; }
  .metric { padding: 13px; }
  .metric > div { font-size: 13px; gap: 7px; }
  .metric .el-icon { font-size: 16px; width: 27px; height: 27px; }
  .metric strong { font-size: clamp(16px,4.6vw,22px); margin-top: 14px; }
  .plot { height: 166px; font-size: 10px; gap: 3px; }
  .rank-row { grid-template-columns: 26px 1fr auto auto; gap: 6px; font-size: 13px; }
  .rank-row :last-child { min-width: 82px; }
  .switch button { padding-inline: 8px; }
}
</style>
