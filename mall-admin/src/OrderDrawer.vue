<template>
  <el-drawer v-model="show" :title="title" size="min(560px,100vw)">
    <template v-if="order">
      <div class="summary">
        <span class="status" :class="tones[order.status]">{{ states[order.status] }}</span>
        <strong>{{ money(order.payAmount) }}</strong>
      </div>
      <dl>
        <dt>订单号</dt><dd>{{ order.orderNo }}</dd>
        <dt>收货人</dt><dd>{{ address.receiver }}　{{ address.phone }}</dd>
        <dt>收货地址</dt><dd>{{ address.province }} {{ address.city }} {{ address.district }} {{ address.detail }}</dd>
        <template v-if="order.remark"><dt>备注</dt><dd>{{ order.remark }}</dd></template>
      </dl>
      <article v-if="auth.demo && detail.payment">
        <b>模拟支付 · {{ detail.payment.status === 3 ? '已全额退款' : '支付成功' }} · {{ money(detail.payment.amount) }}</b>
        <p>支付流水 {{ detail.payment.number }}</p>
        <p>支付时间 {{ time(detail.payment.paidAt) }}</p>
      </article>
      <article v-if="detail.benefits?.tier">
        <b>{{ detail.benefits.tier }} · 订单优惠{{ detail.benefits.reversed ? '（已撤销）' : '' }}</b>
        <p>会员减免 {{ money(detail.benefits.memberDiscount) }} · 积分抵扣 {{ money(detail.benefits.pointsUsed / 100) }}</p>
        <p v-if="detail.benefits.couponTitle">{{ detail.benefits.couponTitle }} · 减免 {{ money(detail.benefits.couponDiscount) }}</p>
        <p v-if="detail.benefits.earned">收货赠分 {{ detail.benefits.earned }}{{ detail.benefits.reversed ? '（已扣回）' : '' }}</p>
      </article>
      <section v-if="canShip" class="shipping">
        <h2>发货信息</h2>
        <el-form label-position="top">
          <el-form-item label="快递公司" required><el-input v-model.trim="shipment.carrier" maxlength="50" placeholder="填写快递公司名称" /></el-form-item>
          <el-form-item label="运单号" required><el-input v-model.trim="shipment.tracking" maxlength="64" placeholder="4–64 位字母、数字或短横线" /></el-form-item>
        </el-form>
      </section>
      <section v-if="detail.shipments.length">
        <h2>物流信息</h2>
        <article v-for="item in detail.shipments" :key="item.tracking">
          <b>{{ item.carrier }}</b> · {{ item.tracking }}<p>发货于 {{ time(item.shipped) }}</p>
        </article>
      </section>
      <article v-if="mode==='shipments' && !canShip && !detail.shipments.length">历史订单未记录快递公司或运单号。</article>
      <section v-if="detail.refunds.length">
        <h2>退款售后</h2>
        <article v-for="item in detail.refunds" :key="item.id">
          <b>{{ ['待审核','已退款','已拒绝'][Number(item.decision)] }} · {{ money(item.amount) }}</b>
          <p>{{ time(item.created) }} · 申请时{{ states[Number(item.priorStatus)] }}</p>
          <div>申请原因：{{ item.reason }}</div>
          <template v-if="!auth.demo && Number(item.decision)===0 && mode!=='shipments'">
            <el-input v-model.trim="reply" type="textarea" :rows="3" maxlength="300" show-word-limit placeholder="填写回复，拒绝时必填" />
            <el-checkbox v-if="Number(item.priorStatus)!==1" v-model="returned">已收到退货，并确认可以入库</el-checkbox>
            <div class="decide">
              <el-button type="danger" plain :disabled="!reply || sending" @click="decide(item,false)">拒绝退款</el-button>
              <el-button type="primary" :loading="sending" :disabled="Number(item.priorStatus)!==1 && !returned" @click="decide(item,true)">同意退款</el-button>
            </div>
          </template>
          <template v-else-if="Number(item.decision)!==0">
            <div v-if="item.reply">审核回复：{{ item.reply }}</div>
            <p>审核于 {{ time(item.reviewed) }}</p>
          </template>
        </article>
      </section>
      <h2>商品清单</h2>
      <el-table :data="items">
        <el-table-column label="商品" prop="productName" />
        <el-table-column label="规格" prop="skuName" />
        <el-table-column label="数量" prop="quantity" width="66" />
      </el-table>
    </template>
    <template v-if="canShip" #footer><el-button :disabled="!shipment.carrier || !shipment.tracking" type="primary" :loading="sending" @click="ship">确认发货</el-button></template>
  </el-drawer>
</template>
<script setup>
import { ref, computed, inject } from 'vue'
import { ElMessage } from 'element-plus'
import { api, money, confirm, useAuth } from './api'
import { states, tones } from './orderStates'
const auth = useAuth()
const props = defineProps({ mode: {type:String,default:'orders'} })
const emit = defineEmits(['changed'])
const refreshTasks = inject('refreshOrderTasks', () => {})
const show = ref(false)
const order = ref(null), items = ref([]), address = ref({}), sending = ref(false)
const detail = ref({shipments:[],refunds:[]}), shipment = ref({}), returned = ref(false), reply = ref('')
const time = value => String(value).replace('T',' ').slice(0,19)
const canShip = computed(() => !auth.demo && auth.role!=='SUPPORT' && props.mode !== 'refunds' && order.value?.status===1)
const title = computed(() => props.mode==='refunds' ? '退款申请详情' : props.mode==='shipments' ? '物流详情' : '订单详情')
let latest = 0
async function view(row) {
  const current = ++latest
  // 演示后台仅可读本人及公共模拟订单，不借用买家接口。
  const [goods, fulfillment] = auth.demo
    ? await api.get(`/demo/orders/${row.orderNo}`).then(data => [data.items, data.fulfillment])
    : await Promise.all([
        api.get(`/admin/orders/${row.id}/items`),
        api.get(`/admin/orders/${row.orderNo}/fulfillment`)
      ])
  if (current !== latest) return
  if (props.mode === 'refunds') {
    fulfillment.refunds = fulfillment.refunds.filter(item => item.id === row.refundId)
    if (!fulfillment.refunds.length || fulfillment.refunds[0].decision !== row.decision) {
      ElMessage.warning('申请状态已变化，列表已刷新')
      emit('changed')
      return
    }
  }
  items.value = goods
  detail.value = fulfillment
  shipment.value = { carrier:'', tracking:'' }
  returned.value = false
  reply.value = ''
  order.value = row
  try { address.value = JSON.parse(row.receiverInfo) || {} } catch { address.value = {} }
  show.value = true
}
async function ship() {
  if (!/^[a-zA-Z0-9-]{4,64}$/.test(shipment.value.tracking)) return ElMessage.warning('请填写有效的运单号')
  if (!await confirm(`确认通过 ${shipment.value.carrier} 发货？运单号：${shipment.value.tracking}`)) return
  sending.value = true
  try {
    await api.put(`/admin/orders/${order.value.orderNo}/ship`,shipment.value)
    ElMessage.success('已发货')
    show.value = false
    refreshTasks()
    emit('changed')
  } finally { sending.value = false }
}
async function decide(item,approve) {
  const text = approve ? `确认模拟退款 ${money(item.amount)} 并恢复库存、撤销订单权益？此操作不可撤销。` : `确认拒绝退款，恢复到「${states[Number(item.priorStatus)]}」？`
  if (!await confirm(text)) return
  sending.value = true
  try {
    await api.put(`/admin/orders/${order.value.orderNo}/refund/${item.id}`,{
      approve, returned:returned.value, reply:reply.value
    })
    ElMessage.success(approve ? '已完成模拟退款并恢复库存' : '已拒绝退款')
    show.value = false
    refreshTasks()
    emit('changed')
  } finally { sending.value = false }
}
defineExpose({ view })
</script>
<style scoped>
article { background:var(--soft); border-radius:12px; padding:16px; margin-bottom:18px; overflow-wrap:anywhere; line-height:1.7 }
article p { font-size:13px; color:var(--muted); margin:4px 0 }
article .el-textarea,.decide { margin-top:12px }
.decide { display:flex; justify-content:flex-end; flex-wrap:wrap }
.shipping { margin-bottom:26px }
dt { color: var(--muted); }
.summary { display: flex; align-items: center; justify-content: space-between; background: var(--soft); padding: 18px; border-radius: 14px; }
.summary strong { font-size: 24px; }
.summary .status { font-size: 15px; font-weight: 600; }
dl { display: grid; grid-template-columns: 68px 1fr; gap: 16px; margin: 24px 0 32px; overflow-wrap: anywhere; }
h2 { margin-bottom: 15px; }
</style>
