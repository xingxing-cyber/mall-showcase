<template>
  <article v-for="item in message.orders" :key="item.number" class="card">
    <div class="row"><b class="state">{{ item.status }}</b><small>{{ item.date }}</small></div>
    <div class="row">
      <el-image v-if="item.image" :src="productImage(item.image)" fit="contain" alt="商品快照" />
      <div class="info"><b>{{ item.items }}</b><small>订单号 {{ item.number }}</small></div>
    </div>
    <div class="row"><span>订单金额 <b>¥{{ money(item.amount) }}</b></span>
      <button class="detail" @click="emit('go',{name:'order-detail',params:{orderNo:item.number}})">查看订单 →</button>
    </div>
  </article>
  <article v-for="p in message.products" :key="p.spuId" class="card">
    <div class="row">
      <el-image v-if="p.image" :src="productImage(p.image)" fit="contain" :alt="p.name" />
      <div class="info"><b>{{ p.name }}</b><small>{{ p.variants.length>1 ? '请选择一个规格' : '匹配的规格' }}</small></div>
    </div>
    <div class="variants">
      <button v-for="sku in p.variants" :key="sku.skuId" :aria-pressed="selected(p)?.skuId===sku.skuId"
        :disabled="adding!==null || sku.stock<=0" @click="choice[p.spuId]=sku.skuId">
        <span>{{ sku.skuName || '默认规格' }}</span><small>库存 {{ sku.stock }}</small><b>¥{{ money(sku.price) }}</b>
      </button>
    </div>
    <div class="row">
      <button class="detail" @click="emit('go',{name:'product-detail',params:{spuId:p.spuId}})">查看详情 →</button>
      <el-button round type="primary" size="small" :disabled="!selected(p) || adding!==null" :loading="adding===p.spuId" @click="add(p)">加入购物车</el-button>
    </div>
  </article>
</template>
<script setup>
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getProductDetail } from '@/api'
import { useCartStore } from '@/stores/cart'
import { productImage } from '@/utils/productImage'

defineProps({message:{type:Object,required:true}})
const emit = defineEmits(['go'])
const cart = useCartStore(), choice = reactive({}), adding = ref(null)
const money = n => Number(n).toFixed(2)
const selected = p => p.variants.find(s => s.stock>0 && (p.variants.length===1 || choice[p.spuId]===s.skuId))
async function add(p) {
  const sku = selected(p)
  if (!sku || adding.value!==null) return
  adding.value = p.spuId
  try {
    const current = await getProductDetail(p.spuId)
    const fresh = current.skus.find(s => s.id===sku.skuId)
    if (!fresh || fresh.stock<=0 || fresh.price!==sku.price || fresh.skuName!==sku.skuName) {
      ElMessage.warning('规格、价格或库存有变，请到商品详情重新确认')
      return
    }
    await cart.add(sku.skuId,1)
    ElMessage.success('已加入购物车')
  } catch { /* 请求拦截器提示 */ } finally { adding.value=null }
}
</script>
<style scoped>
.card { margin-top:10px; padding:13px; border-radius:14px; border:1px solid var(--line); background:white; font-size:13px; display:grid; gap:12px; overflow-wrap:anywhere }
.row,.variants button { display:flex; align-items:center; gap:10px; justify-content:space-between }
.el-image { flex:none; width:56px; height:56px; border-radius:10px; background:var(--soft) }
.info { flex:1; display:grid; gap:4px; font-size:14px }
small { color:var(--muted); font-size:12px }
.variants { display:grid; gap:6px }
.variants button { border:1px solid var(--line); padding:8px; border-radius:9px; text-align:left; flex-wrap:wrap; gap:5px }
.variants span { flex:1; min-width:3em }
.variants b { font-variant-numeric:tabular-nums }
.variants [aria-pressed=true] { border-color:var(--accent); background:var(--tint); color:var(--accent) }
.state,.detail { color:var(--accent); font-weight:600 }
.detail:hover { text-decoration:underline }
</style>
