<template>
  <section class="panel records">
    <header>
      <div><h2>通知投递 <small v-if="report">{{ report.rabbit?'RabbitMQ':'本地任务' }}</small></h2>
        <p>秒杀成单、发货、退款审核与定向发券后的站内通知。送达表示已写入消息中心，不代表买家已读。</p></div>
      <el-button :icon="Refresh" :loading="loading" @click="load(page)">刷新</el-button>
    </header>
    <div class="filters" v-if="report">
      <button v-for="(label,key) in labels" :key="key" :aria-pressed="state===key" @click="state=key;load(1)">
        {{ label }} <b>{{ totals[key] || 0 }}</b>
      </button>
    </div>
    <el-skeleton v-if="loading" :rows="5" animated />
    <el-empty v-else-if="!report" description="通知列表加载失败"><el-button @click="load(page)">重试</el-button></el-empty>
    <el-empty v-else-if="!report.page.total" :description="state?'暂时没有此状态的任务':'新产生的通知任务会在这里显示'" />
    <template v-else>
      <div class="record labels"><span>任务 / 业务</span><span>投递状态</span><span>投递次数</span><span>时间记录</span><span>操作</span></div>
      <div v-for="r in report.page.records" :key="r.id" class="record">
        <div><b>{{ kinds[r.kind] || r.kind }}</b><small>#{{ r.id }}</small></div>
        <div><span class="status" :class="tone[r.state]">{{ labels[r.state] }}</span><small v-if="r.failure">{{ failures[r.failure] || r.failure }}</small></div>
        <div>本轮 {{ r.attempts }} / 6 次<small>人工重试 {{ r.replays }} 次</small></div>
        <div><time>{{ stamp(r.created) }}</time><small v-if="r.finished">送达 {{ stamp(r.finished) }}</small>
          <small v-else-if="r.nextAt">{{ r.state==='SENT' || r.state==='SENDING'?'复查':'下次投递' }} {{ stamp(r.nextAt) }}</small>
          <small v-else>请先排查原因再重试</small></div>
        <div class="actions"><el-button v-if="r.state==='DEAD'" :disabled="busy" link type="primary" @click="replay(r)">重新投递</el-button><span v-else>—</span></div>
      </div>
      <el-pagination v-if="report.page.total>15" background :current-page="page" :page-size="15" :total="report.page.total" layout="total,prev,pager,next" :pager-count="5" @current-change="load" />
    </template>
  </section>
</template>
<script setup>
import { ref,computed,onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { api,confirm } from './api'
const url='/admin/deliveries'
const report=ref(null),loading=ref(true),busy=ref(false),page=ref(1),state=ref('')
const kinds={flash:'秒杀成单',shipment:'订单发货',refund:'退款审核',coupon:'定向发券'}
const labels={'':'全部',READY:'待发送',SENDING:'发送中',SENT:'待消费',RETRY:'等待重试',DEAD:'已暂停',DONE:'已送达'}
const tone={SENT:'moving',SENDING:'moving',RETRY:'pending',DEAD:'alert',DONE:'good'}
const failures={PUBLISH_ERROR:'消息服务不可用',DELIVERY_ERROR:'站内信写入异常',UNROUTABLE:'目标队列不存在',NACK:'消息未被接收',CONFIRM_TIMEOUT:'发送确认超时',NO_RECEIPT:'未收到消费结果'}
const stamp=t=>t.replace('T',' ').slice(0,19)
const totals=computed(()=>{
  const values={'':0}
  for(const row of report.value.counts){ values[row.state]=row.amount; values['']+=row.amount }
  return values
})
let revision=0
async function load(n){
  const request=++revision
  loading.value=true; page.value=n
  try {
    const data=await api.get(url,{params:{state:state.value||undefined,pageNo:n}})
    if(request!==revision) return
    if(n>1 && !data.page.records.length) return load(1)
    report.value=data
  } catch { if(request===revision) report.value=null }
  finally { if(request===revision) loading.value=false }
}
async function replay(row){
  if(busy.value || !await confirm(`重新投递通知 #${row.id}？仅重试站内消息，不重复发货、退款或发券。`)) return
  busy.value=true
  try {
    await api.post(`${url}/${row.id}/retry`,null,{params:{replays:row.replays}})
    ElMessage.success('已重新排队，请刷新查看结果')
  } catch { /* API 拦截器提示失败 */ }
  finally { busy.value=false;load(page.value) }
}
onMounted(()=>load(1))
</script>
<style scoped>
.records { --columns:1fr 1.2fr 1fr 1.8fr 90px }
header,.filters { display:flex; flex-wrap:wrap; align-items:center; gap:10px; margin-bottom:20px }
header { justify-content:space-between }
h2 small { display:inline-block; margin-left:6px; border-radius:6px; background:var(--tint); color:var(--accent); padding:4px 8px }
p { color:var(--muted); margin:8px 0 0; font-size:13px; line-height:1.65 }
.filters button { padding:9px 12px; color:var(--muted); border:0; border-radius:9px; cursor:pointer; background:var(--soft) }
.filters button[aria-pressed=true] { background:var(--accent); color:white }
.filters b { margin-left:4px }
.record small { display:block; margin-top:5px; font-size:12px }
@media(max-width:1080px){.record { grid-template-columns:1fr 1fr; grid-template-areas:'a b' 'c d' 'actions actions' }.record>:nth-child(even){ text-align:right }.actions span {display:none}}
</style>
