<template>
  <div class="page-container">
    <h2 class="page-title">我的订单</h2>

    <el-tabs v-model="activeStatus" @tab-change="changeStatus">
      <el-tab-pane label="全部" name="all" />
      <el-tab-pane label="待支付" name="0" />
      <el-tab-pane label="待发货" name="1" />
      <el-tab-pane label="待收货" name="2" />
      <el-tab-pane label="已完成" name="3" />
      <el-tab-pane label="售后中" name="6" />
      <el-tab-pane label="已退款" name="5" />
      <el-tab-pane label="已取消" name="4" />
    </el-tabs>

    <el-skeleton v-if="loading" :rows="5" animated />

    <template v-else>
      <div v-if="orders.length" class="order-list">
        <el-card v-for="o in orders" :key="o.id" shadow="never" class="order-card">
          <div class="order-head">
            <div class="order-no">
              订单号：<span class="mono">{{ o.orderNo }}</span>
            </div>
            <div class="order-time">{{ formatTime(o.createTime) }}</div>
            <el-tag :type="statusType(o.status)" size="small">{{ o.statusDesc }}</el-tag>
            <!-- ★ 待支付订单显示倒计时 -->
            <span v-if="o.status === 0 && o.remainSeconds > 0" class="countdown-box">
              剩余支付时间
              <Countdown
                :seconds="o.remainSeconds"
                :warn-at="60"
                @expired="onExpired(o)"
              />
            </span>
          </div>

          <div class="order-body">
            <div class="order-items">
              <div v-for="it in o.items" :key="it.id" class="order-item">
                <el-image :src="productImage(it.productImage)" fit="contain" class="item-img" />
                <div class="item-info">
                  <div class="item-name">{{ it.productName }}</div>
                  <div class="item-sku">{{ it.skuName }}</div>
                </div>
                <div class="item-qty">×{{ it.quantity }}</div>
                <div class="item-price price">{{ it.price }}</div>
              </div>
            </div>

            <div class="order-side">
              <div class="side-amount">
                实付：<span class="price total">{{ o.payAmount }}</span>
              </div>
              <div class="side-actions">
                <el-button size="small" text @click="goDetail(o.orderNo)">{{ !demo && o.status === 3 && o.items.some(i => !i.reviewed) ? '去评价' : '查看详情' }}</el-button>
                <el-button
                  v-if="!demo && o.status === 0"
                  size="small"
                  type="primary"
                  :loading="acting === o.orderNo"
                  @click="onPay(o)"
                >
                  立即支付
                </el-button>
                <el-button
                  v-if="!demo && o.status === 0"
                  size="small"
                  type="danger"
                  plain
                  :loading="acting === o.orderNo"
                  @click="onCancel(o)"
                >
                  取消订单
                </el-button>
                <el-button
                  v-if="!demo && o.status === 2"
                  size="small"
                  type="primary"
                  :loading="acting === o.orderNo"
                  @click="onReceive(o)"
                >
                  确认收货
                </el-button>
              </div>
            </div>
          </div>
        </el-card>
      </div>

      <el-empty v-else description="暂无订单">
        <el-button type="primary" @click="router.push('/products')">去购物</el-button>
      </el-empty>
    </template>
  </div>
</template>

<script setup>
import { demo } from '@/demo'
import { productImage } from '@/utils/productImage'
import { ref, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getOrders, cancelOrder, receiveOrder, createPayment, payCallback } from '@/api'
import Countdown from '@/components/Countdown.vue'

const router = useRouter()
const orders = ref([])
const loading = ref(true)
const initialStatus = router.currentRoute.value.query.status
const activeStatus = ref(/^[0-6]$/.test(initialStatus) ? initialStatus : 'all')
const acting = ref('')
let autoTimer = null

function changeStatus(status) {
  router.replace({ name:'orders', query: status === 'all' ? {} : { status } })
  load()
}
function statusType(status) {
  return {
    0: 'warning',
    1: 'primary',
    2: 'primary',
    3: 'success',
    4: 'info',
    5: 'danger',
    6: 'danger'
  }[status] || 'info'
}

function formatTime(t) {
  if (!t) return '-'
  return String(t).replace('T', ' ').slice(0, 19)
}

async function load() {
  loading.value = true
  try {
    const status = activeStatus.value === 'all' ? undefined : Number(activeStatus.value)
    orders.value = await getOrders(status)
  } finally {
    loading.value = false
  }
}

function goDetail(orderNo) {
  router.push({ name: 'order-detail', params: { orderNo } })
}

/**
 * 倒计时归零：后端定时任务最多 20 秒内会处理，
 * 这里延迟一下再刷新，确保能拿到「已取消」状态。
 */
function onExpired(o) {
  ElMessage.warning(`订单 ${o.orderNo.slice(-6)} 支付超时，正在取消...`)
  setTimeout(() => load(), 3000)
}

async function onPay(o) {
  try {
    await ElMessageBox.confirm(
      `需支付 ¥${o.payAmount}，确认支付吗？`,
      '模拟支付',
      { type: 'warning', confirmButtonText: '确认支付' }
    )
  } catch {
    return
  }
  acting.value = o.orderNo
  try {
    const pay = await createPayment(o.orderNo)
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
    acting.value = ''
  }
}

async function onCancel(o) {
  try {
    await ElMessageBox.confirm('确定取消这个订单吗？库存会退回。', '提示', { type: 'warning' })
  } catch {
    return
  }
  acting.value = o.orderNo
  try {
    await cancelOrder(o.orderNo)
    ElMessage.success('订单已取消')
    await load()
  } finally {
    acting.value = ''
  }
}

async function onReceive(o) {
  try {
    await ElMessageBox.confirm('确认已收到货物吗？', '提示', { type: 'info' })
  } catch {
    return
  }
  acting.value = o.orderNo
  try {
    await receiveOrder(o.orderNo)
    ElMessage.success('已确认收货')
    await load()
  } finally {
    acting.value = ''
  }
}

onMounted(() => {
  load()
  // ★ 有未支付订单时，每 30 秒自动静默刷新一次，
  // 这样后端定时任务取消了订单，页面能自己变过来
  autoTimer = setInterval(() => {
    const hasPending = orders.value.some((o) => o.status === 0)
    if (hasPending) silentReload()
  }, 30000)
})

onUnmounted(() => {
  if (autoTimer) clearInterval(autoTimer)
})

/** 静默刷新：不显示 loading，避免页面闪烁 */
async function silentReload() {
  try {
    const status = activeStatus.value === 'all' ? undefined : Number(activeStatus.value)
    const data = await getOrders(status)
    // 状态有变化才替换，减少无谓渲染
    const changed = data.some((d, i) => orders.value[i]?.status !== d.status)
    if (changed || data.length !== orders.value.length) {
      orders.value = data
    }
  } catch {
    /* 静默失败 */
  }
}
</script>

<style scoped>
.page-container { max-width: 1024px; }
.order-list { display: grid; gap: 20px; grid-template-columns: minmax(0,1fr); margin-top: 10px; }
.order-card :deep(.el-card__body) { padding: 0; }
.order-head, .order-body, .order-item, .order-side, .side-actions { display: flex; align-items: center; gap: 16px; }
.order-head { flex-wrap: wrap; padding: 16px 24px; background: var(--soft); font-size: 14px; }
.mono { font-family: ui-monospace, Menlo, Consolas, monospace; overflow-wrap: anywhere; }
.order-time { color: var(--muted); margin-left: auto; font-size: 13px; }
.countdown-box { display: inline-flex; align-items: center; gap: 6px; font-size: 13px; color: var(--muted); }
.order-body { padding: 20px 24px; gap: 24px; }
.order-items { flex: 1; min-width: 0; display: grid; gap: 14px; }
.item-img { width: 84px; height: 84px; padding: 6px; border-radius: 12px; flex-shrink: 0; background: var(--soft); }
.item-info { flex: 1; min-width: 0; overflow-wrap: anywhere; }
.item-name { font-size: 16px; font-weight: 600; }
.item-sku, .item-qty, .side-amount { font-size: 14px; color: var(--muted); }
.item-sku { margin-top: 4px; }
.item-price { min-width: 70px; text-align: right; }
.order-side { align-items: flex-end; flex-direction: column; border-left: 1px solid var(--line); padding-left: 24px; }
.price.total { font-size: 21px; color: var(--accent); }
.side-actions { gap: 6px; flex-wrap: wrap; justify-content: flex-end; }
.side-actions .el-button { margin-left: 0; height: 32px; font-size: 13px; border-radius: 8px; }
@media (max-width: 800px) {
  .order-head, .order-body { padding: 14px; font-size: 13px; gap: 10px; }
  .order-no { width: 100%; }
  .order-time { margin: 0 auto 0 0; }
  .order-body { display: block; }
  .order-item { gap: 9px; }
  .item-img { width: 58px; height: 58px; }
  .item-name, .item-price { font-size: 14px; }
  .item-sku, .item-qty { font-size: 12px; }
  .item-price { min-width: auto; }
  .order-side { border: none; border-top: 1px solid var(--line); margin-top: 14px; padding: 12px 0 0; gap: 10px; }
}
</style>
