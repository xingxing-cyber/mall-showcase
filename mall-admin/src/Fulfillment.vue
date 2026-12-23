<template>
  <section class="panel">
    <div class="tools">
      <el-input v-model.trim="keyword" :prefix-icon="Search" :placeholder="refunds ? '搜索订单号、退款原因' : '搜索订单号、运单号、快递公司'" clearable @keyup.enter="load(1)" @clear="load(1)" />
      <el-button @click="load(1)">查询</el-button>
      <div class="switch" :aria-label="refunds ? '审核状态' : '发货状态'">
        <button v-for="(label,i) in tabs" :key="label" :aria-pressed="state===i-1" @click="state=i-1; load(1)">{{ label }}</button>
      </div>
    </div>
    <div v-loading="loading" class="records" role="table" :aria-label="refunds?'退款申请':'物流订单'">
      <div class="record labels" role="row">
        <span v-for="name in columns" :key="name" role="columnheader">{{ name }}</span>
      </div>
      <div v-for="row in rows" :key="row.refundId ?? row.id" class="record" role="row">
        <div role="cell" class="order"><b>{{ row.orderNo }}</b><small>{{ states[row.status] }}{{ refunds ? ' · 申请 #'+row.refundId : '' }}</small></div>
        <div v-if="refunds" role="cell" class="info">
          <div class="reason" :title="row.reason">{{ row.reason }}</div>
          <small>申请于 {{ time(row.created) }}</small>
        </div>
        <div v-else role="cell" class="info">
          <template v-if="row.tracking"><b>{{ row.carrier }}</b><div>{{ row.tracking }}</div></template>
          <span v-else>{{ row.status===1 ? '尚未填写运单' : '历史订单无运单记录' }}</span>
        </div>
        <strong v-if="refunds" role="cell" class="amount">{{ money(row.amount) }}</strong>
        <span v-else role="cell" class="date">{{ row.status===1 ? '付款' : '发货' }} · {{ time(row.shipped || row.paid) }}</span>
        <span v-if="refunds" role="cell" class="status" :class="['pending','good','alert'][row.decision]">{{ tabs[Number(row.decision)+1] }}</span>
        <span v-else role="cell" class="status" :class="row.status===1?'pending':'good'">{{ row.status===1?'待发货':'已发货' }}</span>
        <div role="cell" class="actions">
          <el-button type="primary" link @click="drawer.view(row)">{{ $demo ? '查看详情' : refunds ? (row.decision===0 ? '审核退款' : '查看记录') : (row.status===1 ? '填写运单' : '查看物流') }}</el-button>
        </div>
      </div>
    </div>
    <el-empty v-if="!loading && !rows.length" :image-size="96" :description="empty">
      <p v-if="!keyword && state===-1">{{ refunds ? '买家在订单详情提交退款申请后，申请会显示在这里。' : '买家付款后，订单会进入待发货列表。' }}</p>
    </el-empty>
    <el-pagination v-if="total" background :pager-count="5" :page-size="15" :total="total" :current-page="page" layout="total,prev,pager,next" @current-change="load" />
  </section>
  <OrderDrawer ref="drawer" :mode="mode" @changed="load(page)" />
</template>
<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { Search } from '@element-plus/icons-vue'
import { api, money } from './api'
import { states } from './orderStates'
import OrderDrawer from './OrderDrawer.vue'

const props = defineProps({ mode: { type:String,required:true } })
const refunds = props.mode === 'refunds'
const tabs = refunds ? ['全部','待审核','已退款','已拒绝'] : ['全部','待发货','已发货']
const columns = refunds ? ['订单号','退款原因 / 申请时间','退款金额','审核状态','操作'] : ['订单号','快递公司 / 运单号','处理时间','发货状态','操作']
const keyword = ref(''), state = ref(useRoute().query.pending === '1' ? 0 : -1), page = ref(1), total = ref(0), rows = ref([])
const drawer = ref(), loading = ref(false), failed = ref(false)
const time = value => value ? String(value).replace('T',' ').slice(0,16) : '—'
const empty = computed(() => {
  if (failed.value) return '加载失败，请刷新重试'
  if (keyword.value || state.value!==-1) return '暂无符合条件的记录'
  return refunds ? '暂无退款申请' : '暂无待发货订单或物流记录'
})
let latest = 0
async function load(pageNo) {
  const current = ++latest
  loading.value = true
  failed.value = false
  try {
    const data = await api.get(`/admin/orders/${props.mode}`, {params:{keyword:keyword.value,state:state.value,pageNo}})
    if (current!==latest) return
    if (!data.records.length && pageNo>1) return load(1)
    page.value = pageNo
    total.value = data.total
    rows.value = data.records
  } catch {
    if (current===latest) {
      failed.value = true
      rows.value = []
      total.value = 0
    }
  } finally { if (current===latest) loading.value = false }
}
onMounted(() => load(1))
</script>
<style scoped>
.records { --columns:1.15fr 1.45fr 1.1fr .65fr 80px; min-height:52px }
.switch { margin-left:auto; display:flex; background:var(--soft); border-radius:10px; padding:4px; gap:2px }
.switch button { flex:1; border:0; cursor:pointer; background:transparent; padding:7px 14px; border-radius:8px; color:var(--muted); white-space:nowrap }
.switch [aria-pressed=true] { color:var(--accent); background:white; box-shadow:0 1px 5px #12285114; font-weight:600 }
small,.date,.el-empty p { display:block; color:var(--muted); font-size:13px }
small { margin-top:4px }
.reason { display:-webkit-box; -webkit-box-orient:vertical; -webkit-line-clamp:2; overflow:hidden }
@media(max-width:1080px) {
  .record { grid-template-columns:minmax(0,1fr) auto; grid-template-areas:'order status' 'info info' 'price actions' }
  .order { grid-area:order } .info { grid-area:info } .date { grid-area:price }
}
@media(max-width:700px) {
  .tools > .el-input { flex:1; min-width:0 }
  .switch { flex-basis:100% } .switch button { padding:7px 3px }
}
</style>
