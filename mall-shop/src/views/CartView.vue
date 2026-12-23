<template>
  <div class="page-container">
    <AddressPicker ref="picker" />
    <h2 class="page-title">购物车</h2>

    <el-skeleton v-if="cart.loading" :rows="5" animated />

    <template v-else>
      <div v-if="cart.items.length" class="cart-layout">
        <section class="items" aria-label="购物车商品">
          <article v-for="row in cart.items" :key="row.id">
            <el-checkbox :model-value="row.checked === 1" :aria-label="`选择${row.productName}`" @change="onToggle(row, $event)" />
            <el-image :src="productImage(row.productImage)" fit="contain" class="goods-img" />
            <div class="goods-info">
              <h3>{{ row.productName }}</h3>
              <p>{{ row.skuName }}</p>
              <span class="price">{{ row.price }}</span>
            </div>
            <el-input-number :model-value="row.quantity" :min="1" :max="row.stock" size="small"
              :aria-label="`${row.productName}数量`" @change="onChangeQty(row, $event)" />
            <div class="subtotal">小计 <span class="price">{{ row.subtotal }}</span></div>
            <el-button class="remove" link @click="onRemove(row)">删除</el-button>
          </article>
        </section>
        <aside>
          <h3>结算明细</h3>
          <div class="line"><span>已选商品</span><b>{{ checkedCount }} 件</b></div>
          <div class="line total"><span>优惠前合计</span><span class="price">{{ checkedAmount }}</span></div>
          <el-button type="primary" size="large" :disabled="checkedCount === 0" :loading="submitting" @click="onCheckout">
            {{ demo ? '去下演示订单' : '去结算' }}
          </el-button>
        </aside>
      </div>

      <el-empty v-else description="购物车还是空的">
        <el-button type="primary" @click="router.push('/products')">去逛逛</el-button>
      </el-empty>
    </template>
  </div>
</template>

<script setup>
import { demo } from '@/demo'
import { productImage } from '@/utils/productImage'
import AddressPicker from '@/components/AddressPicker.vue'
import { computed, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useCartStore } from '@/stores/cart'
import { createOrder } from '@/api'
import { useUserStore } from '@/stores/user'

const picker = ref(null)
const router = useRouter()
const cart = useCartStore()
const user = useUserStore()
const submitting = ref(false)

const checkedItems = computed(() => cart.items.filter((i) => i.checked === 1))
const checkedCount = computed(() =>
  checkedItems.value.reduce((s, i) => s + i.quantity, 0)
)
const checkedAmount = computed(() =>
  checkedItems.value.reduce((s, i) => s + Number(i.subtotal || 0), 0).toFixed(2)
)

async function onToggle(row, val) {
  await cart.toggleChecked(row.id, val ? 1 : 0)
}

async function onChangeQty(row, val) {
  if (!val || val === row.quantity) return
  try {
    await cart.changeQuantity(row.id, val)
  } catch {
    /* 拦截器提示，重新加载还原 */
    await cart.load()
  }
}

async function onRemove(row) {
  try {
    await ElMessageBox.confirm(`确定删除「${row.productName}」吗？`, '提示', {
      type: 'warning'
    })
  } catch {
    return
  }
  await cart.remove(row.id)
  ElMessage.success('已删除')
}

async function onCheckout() {
  if (checkedItems.value.length === 0) return
  submitting.value = true
  try {
    const cartIds = checkedItems.value.map((i) => i.id).join(',')
    const checkout = await picker.value.choose({ cartIds })
    if (!checkout) return
    const token = `${user.user?.id}-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
    const order = await createOrder({
      ...checkout,
      idempotentToken: token
    })
    await cart.load()
    ElMessage.success(demo ? '演示订单已提交，不支持支付调用' : '下单成功')
    router.push({ name: 'order-detail', params: { orderNo: order.orderNo } })
  } catch {
    /* 拦截器已提示（如库存不足） */
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  cart.load()
})
</script>

<style scoped>
.cart-layout { display: grid; grid-template-columns: minmax(0,1fr) minmax(294px, 29%); gap: 24px; align-items: start; }
.items, aside { border: 1px solid var(--line); border-radius: var(--radius); padding: 0 24px; }
article { display: grid; grid-template-columns: auto 100px minmax(0,1fr) auto auto auto; gap: 20px; align-items: center; padding: 24px 0; }
article + article { border-top: 1px solid var(--line); }
.el-checkbox { margin: 0; }
.el-checkbox :deep(.el-checkbox__inner) { border-radius: 5px; }
.goods-img { width: 100%; padding: 5px; aspect-ratio: 1; border-radius: 14px; background: var(--soft); }
.goods-info { overflow-wrap: anywhere; }
h3 { font-size: 16px; }
p, .line, .remove, .subtotal { color: var(--muted); font-size: 14px; }
p { margin: 4px 0 7px; }
.remove:hover { color: var(--el-color-danger); }
.subtotal { display: grid; gap: 4px; min-width: 80px; text-align: right; }
.subtotal .price { font-size: 17px; }
aside { padding-block: 24px; background: var(--soft); position: sticky; top: 108px; }
aside h3 { font-size: 19px; margin-bottom: 24px; }
.line { display: flex; align-items: center; justify-content: space-between; }
.line b { color: var(--ink); }
.total { border-top: 1px solid #dfe4ee; padding: 16px 0; margin-top: 20px; }
.total .price { font-size: 26px; color: var(--accent); }
aside .el-button { width: 100%; }
@media (max-width: 1100px) {
  .cart-layout { grid-template-columns: minmax(0,1fr); }
  aside { position: static; }
}
@media (max-width: 760px) {
  .cart-layout { gap: 16px; }
  .items { padding: 0 14px; }
  article { grid-template-columns: auto 64px minmax(0, 1fr) auto; gap: 12px; padding: 16px 0; }
  .remove { grid-area: 1 / 4; align-self: start; }
  .el-input-number { grid-area: 2 / 2 / 3 / 4; width: min(120px, 34vw); }
  .subtotal { grid-area: 2 / 3 / 3 / 5; justify-self: end; display: block; width: fit-content; }
  h3, .subtotal .price { font-size: 15px; }
  p, .subtotal { font-size: 12px; }
  aside { padding: 20px; }
}
@media (max-width: 380px) { article { gap: 8px; } .subtotal { display: grid; gap: 0; } }
</style>
