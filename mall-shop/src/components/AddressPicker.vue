<template>
  <el-dialog v-model="visible" :title="demo ? '确认演示订单' : '确认订单'" width="min(560px, 94vw)" top="6vh" @closed="finish(null)" :close-on-click-modal="false" :show-close="!saving" :close-on-press-escape="!saving">
    <div v-for="a in rows" :key="a.id" class="address">
      <el-radio v-model="selected" :value="a.id" @change="editing = false">
        <strong>{{ a.receiver }} · {{ a.phone }}</strong><br>
        {{ a.province }} {{ a.city }} {{ a.district }} {{ a.detail }}
      </el-radio>
      <el-popconfirm v-if="!demo" title="删除这个地址？" @confirm="remove(a.id)">
        <template #reference><el-button text type="danger">删除</el-button></template>
      </el-popconfirm>
    </div>
    <el-button v-if="!demo && !editing" link type="primary" @click="editing = true">＋ 使用新地址</el-button>
    <el-form v-else-if="!demo" label-position="top" @submit.prevent>
      <el-form-item v-for="(label,key) in labels" :key="key" :label="label" required>
        <el-input v-model.trim="form[key]" :maxlength="key === 'detail' ? 255 : 50" />
      </el-form-item>
    </el-form>
    <el-alert v-if="demo" class="demo-note" type="info" :closable="false" show-icon title="当前为演示模式，可提交演示订单；不支持支付调用，不会发生真实扣款或发货。" />
    <section class="checkout" v-if="quote">
      <div class="line"><b>商品总额</b><b>¥{{ money(quote.totalAmount) }}</b></div>
      <div class="line"><span>{{ quote.tier }}</span><span>{{ quote.memberDiscount ? '−¥'+money(quote.memberDiscount) : '暂无会员折扣' }}</span></div>
      <el-select v-model="couponId" clearable :disabled="saving || calculating" :placeholder="quote.coupons.length ? '选择优惠券（每单限一张）' : '没有符合门槛的优惠券'" @change="selectCoupon">
        <el-option v-for="c in quote.coupons" :key="c.id" :value="c.id" :label="`${c.title} · 省 ¥${money(c.saving)}`" />
      </el-select>
      <div v-if="quote.couponDiscount" class="line"><span>优惠券</span><span>−¥{{ money(quote.couponDiscount) }}</span></div>
      <div class="line"><span>积分余额 {{ quote.balance }} · 最多用 {{ quote.maxPoints }} 分</span>
        <el-button link type="primary" :disabled="!quote.maxPoints || calculating || saving" @click="setPoints(quote.maxPoints)">全部抵扣</el-button>
      </div>
      <div class="line">
        <el-input-number :model-value="points" :min="0" :max="quote.maxPoints" :precision="0" :disabled="saving || !quote.maxPoints" aria-label="抵扣积分" @update:model-value="setPoints" />
        <span>−¥{{ money(quote.pointsDiscount) }}</span>
      </div>
      <small>100 积分抵 ¥1，最多抵券后金额的 20%。更换券后请重新选择积分。</small>
      <div class="line"><span>运费</span><span>{{ Number(quote.freight) ? '¥'+money(quote.freight) : '包邮' }}</span></div>
      <div class="line due"><b>应付金额</b><strong>{{ calculating ? '计算中…' : failed ? '请重新试算' : '¥'+money(quote.payAmount) }}</strong></div>
      <el-button v-if="failed" type="primary" link @click="selectCoupon(null)">清空优惠并重新试算</el-button>
    </section>
    <template #footer>
      <el-button @click="visible = false" :disabled="saving">{{ demo ? '返回购物车' : '取消' }}</el-button>
      <el-button type="primary" :loading="saving" :disabled="calculating || failed || !quote || !selected" @click="submit">{{ demo ? '提交演示订单' : (editing ? '保存地址并下单' : '确认下单') }}</el-button>
    </template>
  </el-dialog>
</template>
<script setup>
import { demo } from '@/demo'
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
const labels = { receiver:'收货人', phone:'手机', province:'省份', city:'城市', district:'区县', detail:'详细地址' }
const visible = ref(false), rows = ref([]), selected = ref(null), editing = ref(false)
const form = ref({}), saving = ref(false)
const quote = ref(null), couponId = ref(null), points = ref(0), calculating = ref(false), failed = ref(false)
const money = v => Number(v).toFixed(2)
let resolveChoice, lines, revision = 0
async function choose(items) {
  lines = { ...items }
  couponId.value = null
  points.value = 0
  failed.value = calculating.value = false
  const [addresses, initial] = await Promise.all([request.get('/addresses'), request.post('/orders/quote',lines)])
  rows.value = addresses
  quote.value = initial
  selected.value = rows.value[0]?.id
  editing.value = !selected.value
  form.value = {}
  visible.value = true
  return new Promise(resolve => { resolveChoice = resolve })
}
function selectCoupon(id) {
  couponId.value = id || null
  setPoints(0)
}
async function setPoints(value) {
  points.value = value || 0
  const seq = ++revision
  calculating.value = true
  try {
    const next = await request.post('/orders/quote',{...lines,couponId:couponId.value,points:points.value})
    if (seq === revision) { quote.value = next; failed.value = false }
  } catch { if (seq === revision) failed.value = true }
  finally { if (seq === revision) calculating.value = false }
}
function finish(id) {
  revision++
  resolveChoice?.(id ? {...lines, addressId:id, couponId:couponId.value, points:quote.value.pointsUsed, expectedPayAmount:quote.value.payAmount} : null)
  resolveChoice = null
  visible.value = false
}
async function remove(id) {
  await request.delete(`/addresses/${id}`)
  rows.value = rows.value.filter(a => a.id !== id)
  if (id === selected.value) selected.value = rows.value[0]?.id
  if (!selected.value) editing.value = true
}
async function submit() {
  if (calculating.value || failed.value || saving.value || !quote.value) return
  if (demo) return finish(selected.value)
  if (!editing.value) return finish(selected.value)
  if (Object.keys(labels).some(k => !form.value[k])) return ElMessage.warning('请完整填写收货信息')
  saving.value = true
  try { finish(await request.post('/addresses', form.value)) } catch { /* 已提示 */ }
  finally { saving.value = false }
}
defineExpose({ choose })
</script>
<style scoped>
.address { display:flex; align-items:center; justify-content:space-between; border-bottom:1px solid #eee; margin-bottom:14px; padding-bottom:12px }
.address :deep(.el-radio) { height:auto; min-width:0; margin:0 }
.address :deep(.el-radio__label) { white-space:normal; line-height:1.7; overflow-wrap:anywhere }
.el-form { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:0 12px }
.el-form-item:last-child { grid-column:1/-1 }
.demo-note { margin-top:16px }
.checkout { background:var(--soft); padding:16px; border-radius:14px; margin-top:16px; display:grid; gap:12px; grid-template-columns:minmax(0,1fr) }
.line { display:flex; justify-content:space-between; align-items:center; gap:8px; flex-wrap:wrap }
.due { border-top:1px solid var(--line); padding-top:12px; font-size:16px }
.due strong { font-size:23px; color:var(--accent) }
small { color:var(--muted); line-height:1.6 }
</style>
