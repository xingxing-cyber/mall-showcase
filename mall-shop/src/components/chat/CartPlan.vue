<template>
  <section class="plan" aria-label="导购加购清单">
    <header><strong>加购清单 · {{ quantity }} 件</strong><span v-if="pending">剩余 {{ countdown }}</span></header>
    <ul>
      <li v-for="line in plan.items" :key="line.skuId">
        <div><button @click="emit('go',{name:'product-detail',params:{spuId:line.spuId}})">{{ line.name }} ↗</button><small>{{ line.skuName }}</small></div>
        <span>¥{{ line.unitPrice.toFixed(2) }} × {{ line.quantity }}</span>
      </li>
    </ul>
    <div class="sum"><span>商品小计</span><b>¥{{ subtotal }}</b></div>
    <p role="status">{{ note }}</p>
    <footer v-if="uncertain">
      <el-button round size="small" :loading="!!saving" :disabled="busy" @click="submit('status')">查询处理结果</el-button>
    </footer>
    <footer v-else-if="pending">
      <el-button round size="small" :disabled="busy || !!saving" :loading="saving==='decline'" @click="submit('decline')">不加了</el-button>
      <el-button type="primary" round size="small" :disabled="busy || !!saving" :loading="saving==='confirm'" @click="submit('confirm')">确认加购 · {{ quantity }} 件</el-button>
    </footer>
    <footer v-else-if="plan.state==='ADDED'"><button @click="emit('go','/cart')">查看购物车 →</button></footer>
  </section>
</template>
<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import request from '@/utils/request'
import { useCartStore } from '@/stores/cart'
import { safeCartPlan } from '@/api/cartPlan'

const props=defineProps({plan:{type:Object,required:true},busy:Boolean})
const emit=defineEmits(['go','update'])
const cart=useCartStore(), saving=ref(''), uncertain=ref(false), now=ref(Date.now())
const quantity=computed(()=>props.plan.items.reduce((n,i)=>n+i.quantity,0))
const subtotal=computed(()=>(props.plan.items.reduce((n,i)=>n+Math.round(i.unitPrice*100)*i.quantity,0)/100).toFixed(2))
const seconds=computed(()=>Math.max(0,Math.ceil((props.plan.expiresAt-now.value)/1000)))
const pending=computed(()=>props.plan.state==='PENDING' && seconds.value>0)
const countdown=computed(()=>`${Math.floor(seconds.value/60)}:${String(seconds.value%60).padStart(2,'0')}`)
let timer
watch(pending,active=>{
  clearInterval(timer)
  if (active) timer=setInterval(()=>{now.value=Date.now()},1000)
},{immediate:true})
onBeforeUnmount(()=>clearInterval(timer))
const notes={
  ADDED:'这份清单已成功加购，未下单。', DECLINED:'已取消这次加购。', EXPIRED:'清单已过期，请重新试算。',
  CHANGED:'商品、规格或价格已变化，整组未加购，请重新试算。', STOCK_CHANGED:'库存有变或合并后库存不足，整组未加购。',
  REPLACED:'已有新的试算清单，请查看最新方案。', REVOKED:'导购版本已撤下，这份清单已失效。'
}
const note=computed(()=>{
  if (uncertain.value) return '尚未确认处理结果，请先查询，不要重复加购。'
  if (saving.value) return '正在核对清单…'
  if (pending.value) return '将按以上数量追加到购物车，不下单、不用券。优惠和运费以结算页为准。'
  return notes[props.plan.state] || notes.EXPIRED
})
async function submit(action) {
  if (saving.value || props.busy || (action!=='status' && (!pending.value || uncertain.value))) return
  saving.value=action
  const path=`/ai/cart-plans/${props.plan.id}`
  try {
    const result=safeCartPlan(action==='status' ? await request.get(path) : await request.post(`${path}/${action}`,{}))
    if (result?.id!==props.plan.id) throw new Error('清单不匹配')
    uncertain.value=false
    emit('update',result)
    if (result.state==='ADDED') cart.load().catch(()=>{})
  } catch { uncertain.value=true }
  finally { saving.value='' }
}
</script>
<style scoped>
.plan { margin-top:10px; background:white; border:1px solid var(--el-color-primary-light-7); border-radius:14px; padding:14px; font-size:13px; overflow-wrap:anywhere }
header,li,.sum,footer { display:flex; align-items:center; justify-content:space-between; gap:10px }
header strong,.sum b { font-size:15px }
header span,button { color:var(--accent) }
li button { text-align:left; overflow-wrap:anywhere }
span,b { font-variant-numeric:tabular-nums; white-space:nowrap }
ul { margin:12px 0; padding:12px 0; display:grid; gap:12px; border-block:1px solid var(--line) }
small,p { color:var(--muted); display:block; font-size:12px; line-height:1.6 }
p { margin:8px 0 0 }
footer { justify-content:flex-end; margin-top:12px; flex-wrap:wrap }
footer .el-button { margin:0 }
</style>
