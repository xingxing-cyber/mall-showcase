<template>
  <div v-if="tool==='searchProducts' || tool==='getProductDetail'">
    <p v-if="!products.length">没有匹配的在售商品，试试其他关键词或价格上限。</p>
    <article v-for="product in products" :key="product.spuId">
      <b>{{ product.name }}</b> <small>商品 #{{ product.spuId }} {{ product.subtitle }}</small>
      <div class="row" v-for="v in product.variants" :key="v.skuId">
        <span>{{ v.skuName }} <small>SKU #{{ v.skuId }}</small></span>
        <span>{{ money(v.price) }} · 库存 {{ v.stock }}</span>
        <el-button v-if="canPick" link type="primary" @click="emit('pick',product,v)">{{ selected.includes(v.skuId)?'取消选择':'选择规格' }}</el-button>
      </div>
    </article>
  </div>
  <article v-else-if="tool==='checkStock'">
    <b>{{ output.name }} · {{ output.skuName }}</b>
    <div class="row">现有 {{ output.stock }} 件，需求 {{ output.quantity }} 件
      <el-tag :type="output.enough?'success':'warning'">{{ output.enough?'库存充足':'库存不足' }}</el-tag>
    </div>
  </article>
  <div v-else-if="tool==='compareProducts'" class="compare">
    <article v-for="p in output" :key="p.variant.skuId">
      <b>{{ p.name }} · {{ p.variant.skuName }}</b>
      <p>{{ p.subtitle }}</p>
      <p v-for="(value,key) in p.variant.attrs" :key="key">{{ key }}：{{ value }}</p>
      <p>库存 {{ p.variant.stock }} 件</p>
      <strong>{{ money(p.variant.price) }}</strong>
      <small>{{ p.aboveLowest ? ` 高出 ${money(p.aboveLowest)}` : ' 最低单价' }}</small>
    </article>
  </div>
  <article v-else-if="tool==='getAvailableCoupons'">
    <b>{{ output.count ? `共 ${output.count} 张券可用，按可省金额排序` : '当前账号没有适用于这个组合的优惠券' }}</b>
    <div class="row" v-for="c in output.coupons" :key="c.id">
      <span>{{ c.title }} <small>券 #{{ c.id }}</small></span><span>可省 {{ money(c.saving) }}</span>
      <el-button link type="primary" v-if="canQuote" @click="emit('coupon',c.id)">带入试算</el-button>
    </div>
  </article>
  <article v-else-if="tool==='calculateOrderPrice'">
    <div class="row">
      <div>预计实付 <strong>{{ money(output.payAmount) }}</strong></div>
      <el-tag v-if="output.budget!=null" :type="output.withinBudget?'success':'warning'">
        {{ output.withinBudget?'符合预算':`超出预算 ${money(output.overBudget)}` }}
      </el-tag>
    </div>
    <div class="row" v-for="item in output.items" :key="item.skuId">
      <span>{{ item.name }} · {{ item.skuName }} × {{ item.quantity }}</span><b>{{ money(item.subtotal) }}</b>
    </div>
    <div class="row"><span>商品合计</span><b>{{ money(output.totalAmount) }}</b></div>
    <div class="row" v-for="(label,key) in discounts" :key="key"><span>{{ label }}</span><b>− {{ money(output[key]) }}</b></div>
    <div class="row"><span>运费</span><b>+ {{ money(output.freight) }}</b></div>
    <small>此结果不锁定价格、库存或权益，实际金额以下单时为准。</small>
  </article>
  <pre v-else>{{ JSON.stringify(output,null,2) }}</pre>
</template>
<script setup>
import {computed} from 'vue'
import {money} from '../api'
const props=defineProps({tool:String,output:[Array,Object],selected:Array,canPick:Boolean,canQuote:Boolean})
const emit=defineEmits(['pick','coupon'])
const products=computed(()=>props.tool==='searchProducts'?props.output:[props.output])
const discounts={memberDiscount:'会员折扣',couponDiscount:'优惠券',pointsDiscount:'积分抵扣'}
</script>
<style scoped>
article { border-radius:14px; background:var(--soft); padding:14px 16px; margin:10px 0; overflow-wrap:anywhere }
.row { display:flex; flex-wrap:wrap; gap:6px 12px; align-items:center; justify-content:space-between; margin:8px 0 }
small,p { color:var(--muted); font-size:13px }
strong { font-size:19px; color:var(--accent) }
.compare { display:grid; grid-template-columns:repeat(auto-fit,minmax(min(210px,100%),1fr)); gap:10px }
.compare p { margin:5px 0 }
</style>
