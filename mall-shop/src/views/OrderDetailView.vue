<template>
  <div class="page-container">
    <el-skeleton v-if="loading" :rows="6" animated />

    <template v-else-if="order">
      <div class="head-row">
        <h2 class="page-title">订单详情</h2>
        <el-button text @click="router.push('/orders')">返回列表</el-button>
      </div>

      <el-result
        :icon="resultIcon"
        :title="order.statusDesc"
        :sub-title="statusTip"
      >
        <template #extra>
          <el-alert v-if="demo && order.status === 0" class="demo-payment-note" type="info" :closable="false" show-icon title="当前为演示模式，不支持支付调用；此订单仅用于展示，不会真实扣款或发货。" />
          <!-- ★ 待支付倒计时 -->
          <div v-if="!demo && order.status === 0 && order.remainSeconds > 0" class="detail-countdown">
            <span>请在</span>
            <Countdown
              :seconds="order.remainSeconds"
              :warn-at="60"
              @expired="onExpired"
            />
            <span>内完成支付，超时订单将自动取消</span>
          </div>

          <div v-if="!demo" class="action-row">
            <el-button
              v-if="order.status === 0"
              type="primary"
              size="large"
              :loading="paying"
              @click="onPay"
            >
              立即支付
            </el-button>
            <el-button
              v-if="order.status === 0"
              type="danger"
              plain
              @click="onCancel"
            >
              取消订单
            </el-button>
            <el-button
              v-if="order.status === 2"
              type="primary"
              @click="onReceive"
            >
              确认收货
            </el-button>
            <el-button v-if="order.refundable" plain @click="reason=''; applying=true">申请退款</el-button>
          </div>
        </template>
      </el-result>
      <el-dialog v-model="applying" title="申请整单退款" width="min(460px,94vw)">
        <p>退款金额：<span class="price">{{ order.payAmount }}</span> · 模拟退款</p>
        <p class="hint">提交后等待商家审核。{{ order.status===1 ? '审核期间暂停发货。' : '商品已发出，请与商家联系退货，商家确认入库后才能同意退款。' }}</p>
        <el-input v-model.trim="reason" type="textarea" :rows="4" placeholder="请填写退款原因" maxlength="300" show-word-limit />
        <template #footer><el-button type="primary" :loading="submitting" :disabled="!reason" @click="applyRefund">提交申请</el-button></template>
      </el-dialog>
      <el-card v-if="order.fulfillment?.refunds?.length" shadow="never" class="block">
        <template #header>售后记录</template>
        <div v-for="item in order.fulfillment.refunds" :key="item.id" class="progress">
          <b>{{ ['待审核','已同意 · 模拟退款','未通过'][Number(item.decision)] }}　¥{{ item.amount }}</b>
          <p>申请原因：{{ item.reason }}</p>
          <p v-if="item.reply">商家回复：{{ item.reply }}</p>
          <small>申请于 {{ formatTime(item.created) }} <span v-if="item.reviewed"> · 审核于 {{ formatTime(item.reviewed) }}</span></small>
        </div>
      </el-card>
      <el-card v-if="order.fulfillment?.shipments?.length" shadow="never" class="block">
        <template #header>物流信息</template>
        <div v-for="item in order.fulfillment.shipments" :key="item.tracking" class="progress">
          <b>{{ item.carrier }}</b><p>运单号：{{ item.tracking }}</p><small>发货于 {{ formatTime(item.shipped) }}</small>
        </div>
      </el-card>

      <el-card shadow="never" class="block">
        <template #header><span class="section-title">收货信息</span></template>
        <el-descriptions :column="1" label-width="88px">
          <el-descriptions-item label="收货人">{{ receiver.receiver }}</el-descriptions-item>
          <el-descriptions-item label="电话">{{ receiver.phone }}</el-descriptions-item>
          <el-descriptions-item label="地址">
            {{ receiver.province }}{{ receiver.city }}{{ receiver.district }}{{ receiver.detail }}
          </el-descriptions-item>
        </el-descriptions>
      </el-card>

      <el-card shadow="never" class="block">
        <template #header><span class="section-title">商品清单</span></template>
        <article v-for="row in order.items" :key="row.id" class="goods">
          <el-image :src="productImage(row.productImage)" fit="contain" class="goods-img" />
          <div class="goods-info">
            <b>{{ row.productName }}</b>
            <p>{{ row.skuName }}</p>
            <span class="price">{{ row.price }}</span> × {{ row.quantity }}
          </div>
          <div class="item-total">
            <span class="price">{{ row.totalPrice }}</span>
            <template v-if="order.status === 3">
              <el-button v-if="row.reviewed" link @click="router.push(`/products/${row.spuId}`)">已评价</el-button>
              <el-button v-else type="primary" plain @click="review = {orderItemId:row.id,rating:5,content:'',images:[],name:row.productName}">写评价</el-button>
            </template>
          </div>
        </article>
        <el-dialog :model-value="!!review" @close="review=null" title="分享购物体验" width="min(460px,94vw)">
          <template v-if="review">
            <b>{{ review.name }}</b>
            <el-rate v-model="review.rating" style="display:flex;margin:12px 0" />
            <el-input v-model.trim="review.content" type="textarea" :rows="5" placeholder="商品用起来怎么样？" maxlength="500" show-word-limit />
            <div class="photos">
              <div v-for="(url,i) in review.images" :key="url"><el-image :src="url" fit="cover" /><el-button link @click="review.images.splice(i,1)">移除</el-button></div>
            </div>
            <ImageUpload v-if="review.images.length<3" label="添加晒图（最多 3 张）" @pending="uploads+=$event" @uploaded="review.images.push($event)" />
          </template>
          <template #footer>
            <el-button type="primary" :loading="posting" :disabled="uploads>0 || !review?.content || !review.rating" @click="postReview">发布评价</el-button>
          </template>
        </el-dialog>

        <div class="amount-box">
          <div>商品总额：<span class="price">{{ order.totalAmount }}</span></div>
          <template v-if="benefits?.tier">
            <div v-if="benefits.memberDiscount">{{ benefits.tier }}：−¥{{ benefits.memberDiscount.toFixed(2) }}</div>
            <div v-if="benefits.couponTitle">{{ benefits.couponTitle }}：−¥{{ benefits.couponDiscount.toFixed(2) }}</div>
            <div v-if="benefits.pointsUsed">积分抵扣（{{ benefits.pointsUsed }} 分）：−¥{{ (benefits.pointsUsed/100).toFixed(2) }}</div>
            <div v-if="benefits.earned">收货赠送 {{ benefits.earned }} 积分和成长值{{ benefits.reversed ? '（已扣回）' : '' }}</div>
            <div v-if="benefits.reversed && (benefits.pointsUsed || benefits.couponTitle)">已返还所用券或积分，券有效期不变</div>
          </template>
          <div>运费：<span class="price">{{ order.freight }}</span></div>
          <div class="pay-line">
            {{ [0,4].includes(order.status) ? '应付款' : order.status===5 ? '已退款' : '实付款' }}：<span class="price big">{{ order.payAmount }}</span>
          </div>
        </div>
      </el-card>

      <el-card shadow="never" class="block">
        <template #header><span class="section-title">订单信息</span></template>
        <el-descriptions :column="1" label-width="88px">
          <el-descriptions-item label="订单号">{{ order.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="下单时间">{{ formatTime(order.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="支付时间">{{ formatTime(order.payTime) }}</el-descriptions-item>
          <el-descriptions-item label="发货时间">{{ formatTime(order.shipTime) }}</el-descriptions-item>
          <el-descriptions-item label="备注">{{ order.remark || '-' }}</el-descriptions-item>
        </el-descriptions>
      </el-card>
    </template>

    <el-empty v-else description="订单不存在" />
  </div>
</template>

<script setup>
import { demo } from '@/demo'
import ImageUpload from '@/components/ImageUpload.vue'
import { productImage } from '@/utils/productImage'
import request from '@/utils/request'
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getOrderDetail, cancelOrder, receiveOrder, createPayment, payCallback } from '@/api'
import Countdown from '@/components/Countdown.vue'

const route = useRoute()
const router = useRouter()
const order = ref(null)
const benefits = computed(() => order.value?.fulfillment?.benefits)
const loading = ref(true)
const paying = ref(false)

const uploads = ref(0), applying = ref(false), reason = ref(''), submitting = ref(false)
async function applyRefund() {
  submitting.value = true
  try {
    await request.post(`/orders/${order.value.orderNo}/refund`, {reason:reason.value})
    applying.value = false
    ElMessage.success('退款申请已提交')
    await load()
  } catch { /* 已提示 */ } finally { submitting.value = false }
}
const review = ref(null), posting = ref(false)
async function postReview() {
  posting.value = true
  try {
    const {orderItemId, rating, content, images} = review.value
    await request.post('/reviews', {orderItemId, rating, content, images})
    review.value = null
    ElMessage.success('评价已发布')
    await load()
  } catch { /* 已提示 */ } finally { posting.value = false }
}

const receiver = computed(() => {
  try {
    return JSON.parse(order.value?.receiverInfo || '{}')
  } catch {
    return {}
  }
})

const resultIcon = computed(() => {
  const s = order.value?.status
  if (s === 3) return 'success'
  if (s === 4) return 'info'
  return 'warning'
})

const statusTip = computed(() => {
  if (demo) return order.value?.status === 0 ? '演示订单已提交，当前为演示模式，不支持支付调用。' : '示例物流与地址均为虚构。'
  return {
    0: '请尽快完成支付，超时订单将自动取消',
    1: '商家正在备货中',
    2: '商品已发出，请注意查收',
    3: '交易已完成，感谢购买',
    4: '订单已取消，库存已退回',
    5: '模拟退款已完成，不涉及真实资金',
    6: '售后处理中'
  }[order.value?.status] || ''
})

function formatTime(t) {
  if (!t) return '-'
  return String(t).replace('T', ' ').slice(0, 19)
}

async function load() {
  loading.value = true
  try {
    order.value = await getOrderDetail(route.params.orderNo)
  } catch {
    order.value = null
  } finally {
    loading.value = false
  }
}

/**
 * 模拟支付流程：
 * 1. 调 /pay/create 拿到 payNo + sign
 * 2. 用这两个值调 /pay/callback，模拟支付平台回调
 * 3. 刷新订单状态
 *
 * 真实接入时第 2 步会跳到第三方收银台，人在那边付完钱，
 * 平台再异步回调我们的 /pay/callback。
 */
async function onPay() {
  try {
    await ElMessageBox.confirm(
      `需支付 ¥${order.value.payAmount}，确认支付吗？`,
      '模拟支付',
      { type: 'warning', confirmButtonText: '确认支付' }
    )
  } catch {
    return
  }

  paying.value = true
  try {
    const pay = await createPayment(order.value.orderNo)
    await payCallback({
      payNo: pay.payNo,
      orderNo: pay.orderNo,
      amount: pay.amount,
      sign: pay.sign
    })
    ElMessage.success('支付成功')
    await load()
  } catch {
    /* 拦截器已提示 */
  } finally {
    paying.value = false
  }
}

/** 倒计时归零：等后端定时任务处理完再刷新 */
function onExpired() {
  ElMessage.warning('支付超时，订单即将自动取消')
  setTimeout(() => load(), 3000)
}

async function onCancel() {
  try {
    await ElMessageBox.confirm('确定取消这个订单吗？库存会退回。', '提示', { type: 'warning' })
  } catch {
    return
  }
  await cancelOrder(order.value.orderNo)
  ElMessage.success('订单已取消')
  await load()
}

async function onReceive() {
  try {
    await ElMessageBox.confirm('确认已收到货物吗？', '提示', { type: 'info' })
  } catch {
    return
  }
  await receiveOrder(order.value.orderNo)
  ElMessage.success('已确认收货')
  await load()
}

onMounted(load)
</script>

<style scoped>
.hint,.progress small { color:var(--muted); margin:10px 0 16px }
.progress { overflow-wrap:anywhere; font-size:14px; line-height:1.9 }
.progress + .progress { margin-top:16px; padding-top:16px; border-top:1px solid var(--line) }
.photos { display:flex; gap:12px; margin-top:12px; text-align:center }
.photos .el-image { width:68px; height:68px; display:block; border-radius:10px }
.page-container { max-width: 980px; }
.head-row { display: flex; align-items: baseline; justify-content: space-between; }
.block, .el-result { margin-bottom: 20px; }
.el-result { background: linear-gradient(115deg,#f1f5ff,#f6f9ff); padding: 26px 16px; border-radius: var(--radius); }
.el-result :deep(.el-result__extra) { margin-top: 16px; }
.demo-payment-note { max-width:620px; margin:0 auto 16px }
.detail-countdown { display: inline-flex; align-items: center; justify-content: center; flex-wrap: wrap; gap: 6px; font-size: 14px; color: var(--muted); margin-bottom: 16px; }
.action-row { display: flex; justify-content: center; align-items: center; flex-wrap: wrap; }
.el-descriptions { overflow-wrap: anywhere; }
.el-descriptions :deep(.el-descriptions__label) { color: var(--muted); display: inline-block; }
.goods { display: grid; grid-template-columns: 86px 1fr auto; gap: 16px; align-items: center; padding-bottom: 18px; border-bottom: 1px solid var(--line); }
.goods + .goods { padding-top: 18px; }
.goods-img { width: 100%; aspect-ratio: 1; border-radius: 12px; background: var(--soft); padding: 6px; }
.goods-info { color: var(--muted); font-size: 14px; overflow-wrap: anywhere; }
.goods-info b { font-size: 16px; color: var(--ink); }
.goods-info p { margin: 4px 0; }
.item-total { display: grid; justify-items: end; gap: 10px; font-size: 18px; }
.amount-box { text-align: right; padding-top: 18px; font-size: 14px; color: var(--muted); line-height: 2; }
.price.big { color: var(--accent); font-size: 24px; }
@media (max-width: 640px) {
  .goods { grid-template-columns: 60px minmax(0, 1fr) auto; gap: 10px; }
  .goods-info { font-size: 13px; }
  .goods-info b, .item-total { font-size: 15px; }
  .item-total .el-button { padding: 6px 10px; }
}
</style>
