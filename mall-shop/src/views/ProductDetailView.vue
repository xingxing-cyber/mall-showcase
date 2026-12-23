<template>
  <div class="page-container">
    <AddressPicker ref="picker" />
    <el-skeleton v-if="loading" :rows="8" animated />

    <template v-else-if="product">
      <el-breadcrumb separator="/" class="crumb">
        <el-breadcrumb-item :to="{ path: '/' }">首页</el-breadcrumb-item>
        <el-breadcrumb-item :to="{ name: 'products' }">全部商品</el-breadcrumb-item>
        <el-breadcrumb-item>{{ product.name }}</el-breadcrumb-item>
      </el-breadcrumb>

      <section class="detail-wrap">
        <!-- 左图 -->
        <div class="gallery">
          <el-image :src="productImage(mainImage)" fit="contain" class="main-img" :alt="[product.name, selectedSku?.skuName].filter(Boolean).join(' · ')">
            <template #error>
              <div class="img-placeholder">
                <el-icon :size="40"><Picture /></el-icon>
              </div>
            </template>
          </el-image>
          <div v-if="gallery.length > 1" class="thumbs">
            <button v-for="(img, i) in gallery" :key="i" class="thumb" :class="{ active: img === mainImage }"
              :aria-label="`查看${imageSku(img)?.skuName || `商品图 ${i + 1}`}`" :aria-pressed="img === mainImage"
              @click="chooseImage(img)">
              <el-image :src="productImage(img)" fit="contain" alt="" />
            </button>
          </div>
        </div>

        <!-- 右信息 -->
        <div class="info">
          <h1 class="title">{{ product.name }}</h1>
          <p class="subtitle">{{ product.subtitle }}</p>

          <div class="price-box">
            <span class="price big">{{ currentPrice }}</span>
            <span class="sales">已售 {{ product.sales }}</span>
            <el-button text type="primary" :icon="favorite ? StarFilled : Star" :loading="marking" :aria-pressed="favorite" @click="toggleFavorite">{{ favorite ? '已收藏' : '收藏' }}</el-button>
          </div>

          <!-- 规格选择 -->
          <div class="sku-box">
            <div class="sku-label">规格</div>
            <div class="sku-list">
              <button
                v-for="sku in product.skus"
                :aria-pressed="selectedSku?.id === sku.id"
                :key="sku.id"
                class="sku-item"
                :disabled="sku.stock <= 0"
                :class="{
                  active: selectedSku?.id === sku.id,
                  disabled: sku.stock <= 0
                }"
                @click="selectSku(sku)"
              >
                {{ sku.skuName }}
                <span class="sku-stock">
                  {{ sku.stock > 0 ? `库存 ${sku.stock}` : '无货' }}
                </span>
              </button>
            </div>
          </div>

          <dl v-if="selectedSku?.attrs && Object.keys(selectedSku.attrs).length" class="specs">
            <div v-for="(value, label) in selectedSku.attrs" :key="label">
              <dt>{{ label }}</dt><dd>{{ value }}</dd>
            </div>
          </dl>

          <!-- 数量 -->
          <div class="qty-box">
            <div class="sku-label">数量</div>
            <el-input-number
              v-model="quantity"
              :min="1"
              :max="maxQty"
              :disabled="!selectedSku || selectedSku.stock <= 0"
            />
            <span v-if="selectedSku" class="stock-tip">
              库存 {{ selectedSku.stock }} 件
            </span>
          </div>

          <div class="actions">
            <el-button
              type="primary"
              size="large"
              plain
              :icon="ShoppingCart"
              :disabled="!canBuy"
              :loading="adding"
              @click="onAddCart"
            >
              加入购物车
            </el-button>
            <el-button
              size="large"
              type="primary"
              :disabled="!canBuy"
              :loading="buying"
              @click="onBuyNow"
            >
              {{ demo ? '试算价格' : '立即购买' }}
            </el-button>
          </div>
        </div>
      </section>

      <!-- 详情 -->
      <el-card v-if="product.detail" shadow="never" class="detail-card">
        <template #header>
          <span class="section-title">商品详情</span>
        </template>
        <div class="rich-detail" style="white-space:pre-wrap">{{ product.detail }}</div>
      </el-card>
      <Reviews :spu-id="product.id" />
    </template>

    <el-empty v-else description="商品不存在或已下架" />
  </div>
</template>

<script setup>
import { demo } from '@/demo'
import { productImage } from '@/utils/productImage'
import Reviews from '@/components/Reviews.vue'
import AddressPicker from '@/components/AddressPicker.vue'
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { Picture, ShoppingCart, Star, StarFilled } from '@element-plus/icons-vue'
import { getProductDetail, createOrder } from '@/api'
import { useCartStore } from '@/stores/cart'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const picker = ref(null)
const router = useRouter()
const cart = useCartStore()
const user = useUserStore()

const product = ref(null)
const loading = ref(true)
const selectedSku = ref(null)
const quantity = ref(1)
const mainImage = ref('')
const adding = ref(false)
const buying = ref(false)
const favorite = ref(false), marking = ref(false)
async function recordVisit(id) {
  marking.value = true
  request.put(`/user/history/${id}`).catch(() => {})
  try { favorite.value = await request.get(`/user/favorites/${id}`) }
  catch { /* 已提示 */ } finally { marking.value = false }
}
async function toggleFavorite() {
  if (!user.isLoggedIn) return router.push({ name:'login', query:{ redirect:route.fullPath } })
  marking.value = true
  try {
    const url = `/user/favorites/${product.value.id}`
    if (favorite.value) await request.delete(url)
    else await request.put(url)
    favorite.value = !favorite.value
    ElMessage.success(favorite.value ? '已加入我的收藏' : '已取消收藏')
  } catch { /* 已提示 */ } finally { marking.value = false }
}

const gallery = computed(() => {
  if (!product.value) return []
  const imgs = product.value.images?.length
    ? product.value.images
    : [product.value.mainImage].filter(Boolean)
  return imgs
})

function imageSku(img) {
  const matches = product.value.skus?.filter(s => s.image === img)
  return matches?.length === 1 ? matches[0] : null
}
function chooseImage(img) {
  const sku = imageSku(img)
  if (sku && sku.id !== selectedSku.value?.id) selectSku(sku)
  else mainImage.value = img
}

const currentPrice = computed(() =>
  selectedSku.value ? selectedSku.value.price : product.value?.price ?? 0
)

const maxQty = computed(() => Math.max(1, selectedSku.value?.stock ?? 1))

const canBuy = computed(() => !!selectedSku.value && selectedSku.value.stock > 0)

function selectSku(sku) {
  if (sku.stock <= 0) {
    ElMessage.warning('该规格暂时无货')
    return
  }
  selectedSku.value = sku
  quantity.value = 1
  mainImage.value = sku.image || product.value.mainImage
}

async function onAddCart() {
  if (!user.isLoggedIn) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  adding.value = true
  try {
    await cart.add(selectedSku.value.id, quantity.value)
    ElMessage.success('已加入购物车')
  } catch {
    /* 拦截器已提示 */
  } finally {
    adding.value = false
  }
}

async function onBuyNow() {
  if (!user.isLoggedIn) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  buying.value = true
  try {
    const checkout = await picker.value.choose({ skuId:selectedSku.value.id, quantity:quantity.value })
    if (!checkout) return
    const token = `${user.user.id}-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
    const order = await createOrder({
      ...checkout,
      idempotentToken: token
    })
    ElMessage.success('下单成功')
    router.push({ name: 'order-detail', params: { orderNo: order.orderNo } })
  } catch {
    /* 拦截器已提示 */
  } finally {
    buying.value = false
  }
}

onMounted(async () => {
  try {
    product.value = await getProductDetail(route.params.spuId)
    if (user.isLoggedIn) recordVisit(product.value.id)
    // 默认选中第一个有货的 SKU
    const first = product.value.skus?.find((s) => s.stock > 0) || product.value.skus?.[0]
    if (first) selectedSku.value = first
    mainImage.value = first?.image || product.value.mainImage
  } catch {
    product.value = null
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.crumb { margin: 0 0 26px; font-size: 14px; line-height: 1.7; }
.detail-wrap { display: grid; grid-template-columns: 1.1fr 1fr; align-items: center; gap: 6%; margin-bottom: 38px; }
.gallery, .info { min-width: 0; }
.main-img { display: block; width: 100%; height: clamp(400px, 39vw, 506px); background: linear-gradient(140deg,#f5f8fd,#e6ecf7); border-radius: 24px; }
.main-img :deep(img) { padding: 6%; filter: drop-shadow(0 18px 14px #20346522); }
.img-placeholder { display: grid; height: 100%; place-items: center; color: var(--muted); }
.thumbs { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 12px; }
.thumb { background: var(--soft); border-radius: 12px; border: 2px solid transparent; width: 76px; height: 76px; cursor: pointer; }
.thumb .el-image { width: 100%; height: 100%; }
.thumb.active { border-color: var(--accent); }
.title { font-size: clamp(26px, 2.45vw, 36px); line-height: 1.3; overflow-wrap: anywhere; }
.subtitle { color: var(--muted); margin-top: 9px; }
.price-box, .sku-list, .qty-box, .actions { display: flex; align-items: center; flex-wrap: wrap; gap: 12px; }
.price-box { justify-content: space-between; margin: 22px 0; padding-bottom: 22px; border-bottom: 1px solid var(--line); }
.price.big { font-size: 32px; color: var(--accent); }
.sales, .stock-tip { color: var(--muted); font-size: 14px; }
.specs { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:9px 16px; font-size:13px; margin:0 0 24px; }
.specs div { display:flex; gap:10px; }
.specs dt { color:var(--muted); flex:none; }
.specs dd { margin:0; overflow-wrap:anywhere; }
.sku-label { font-size: 15px; font-weight: 600; }
.sku-list { margin: 12px 0 24px; }
.sku-item { display: grid; gap: 5px; padding: 12px 22px; border-radius: 12px; text-align: left; border: 1px solid var(--el-border-color); font-size: 15px; font-weight: 600; }
.sku-item:hover, .sku-item.active { border-color: var(--accent); color: var(--accent); }
.sku-item.active { background: var(--tint); box-shadow: inset 0 0 0 .5px var(--accent); }
.sku-item.disabled { opacity: .45; cursor: not-allowed; }
.sku-stock { color: var(--muted); font-size: 12px; font-weight: 400; }
.actions { margin-top: 35px; }
.actions .el-button { flex: 1; height: 50px; margin: 0; font-weight: 600; }
.rich-detail { line-height: 1.9; overflow-wrap: anywhere; }
@media (max-width: 760px) {
  .crumb { margin-bottom: 14px; font-size: 12px; }
  .detail-wrap { grid-template-columns: minmax(0, 1fr); gap: 22px; margin-bottom: 24px; }
  .main-img { height: min(78vw, 365px); border-radius: var(--radius); }
  .subtitle { font-size: 14px; }
  .price-box { margin: 12px 0 18px; padding-bottom: 12px; }
  .price.big { font-size: 28px; }
  .actions { margin-top: 22px; }
  .actions .el-button { padding: 0 8px; height: 46px; }
  .sku-item { padding: 10px 16px; }
}
</style>
