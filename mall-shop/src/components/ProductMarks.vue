<template>
  <el-skeleton v-if="loading" animated :rows="4" />
  <el-empty v-else-if="!rows.length" :description="history ? '还没有浏览足迹' : '还没有收藏商品'">
    <el-button type="primary" @click="$router.push('/products')">去逛逛</el-button>
  </el-empty>
  <template v-else>
    <div class="top">共 {{ rows.length }} 件商品
      <el-popconfirm v-if="history" title="清空全部浏览足迹？" @confirm="clear">
        <template #reference><el-button text type="danger">清空足迹</el-button></template>
      </el-popconfirm>
    </div>
    <section v-for="(group,day) in groups" :key="day">
      <h3 v-if="history">{{ day }}</h3>
      <div class="grid">
        <article v-for="item in group" :key="item.id">
          <component :is="Number(item.status)===1 ? 'router-link' : 'div'" :to="`/products/${item.id}`">
            <el-image :src="productImage(item.mainImage)" fit="contain" lazy />
            <b>{{ item.name }}</b>
          </component>
          <div class="top"><span class="price">{{ item.price }}</span>
            <el-button link @click="remove(item.id)">{{ history ? '移除' : '取消收藏' }}</el-button>
          </div>
          <el-button v-if="Number(item.status)!==1" disabled>商品已下架</el-button>
          <el-button v-else-if="!history" type="primary" plain :disabled="!!opening" :loading="opening===item.id" @click="choose(item.id)">选规格加购</el-button>
        </article>
      </div>
    </section>
  </template>
  <el-dialog :model-value="!!product" @close="product=null" title="选择商品规格" width="min(440px,94vw)">
    <template v-if="product">
      <h3>{{ product.name }}</h3>
      <el-radio-group v-model="skuId">
        <el-radio v-for="sku in product.skus" :key="sku.id" :value="sku.id" :disabled="sku.stock<=0">
          {{ sku.skuName }} · ¥{{ sku.price }} {{ sku.stock<=0 ? '（无货）' : '' }}
        </el-radio>
      </el-radio-group>
    </template>
    <template #footer><el-button type="primary" :loading="adding" :disabled="!skuId" @click="add">加入购物车</el-button></template>
  </el-dialog>
</template>
<script setup>
import { computed,ref,onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useCartStore } from '@/stores/cart'
import { productImage } from '@/utils/productImage'
import { getProductDetail } from '@/api'
import request from '@/utils/request'
const props = defineProps({ kind:String })
const history = props.kind === 'history', path = `/user/${props.kind}`, cart = useCartStore()
const rows = ref([]), loading = ref(true), product = ref(null), skuId = ref(), adding = ref(false), opening = ref(null)
const groups = computed(() => {
  const result = {}
  for (const row of rows.value) (result[history ? row.day : 'all'] ??= []).push(row)
  return result
})
onMounted(async () => {
  try { rows.value = await request.get(path) } finally { loading.value = false }
})
async function remove(id) {
  await request.delete(`${path}/${id}`)
  rows.value = rows.value.filter(row => row.id !== id)
}
async function clear() {
  await request.delete(path)
  rows.value = []
}
async function choose(id) {
  opening.value = id
  try {
    product.value = await getProductDetail(id)
    skuId.value = product.value.skus.find(s => s.stock>0)?.id
  } finally { opening.value = null }
}
async function add() {
  adding.value = true
  try {
    await cart.add(skuId.value,1)
    product.value = null
    ElMessage.success('已加入购物车')
  } catch { /* 已提示 */ } finally { adding.value = false }
}
</script>
<style scoped>
.top { display:flex; align-items:center; justify-content:space-between; font-size:14px; color:var(--muted); margin-bottom:12px; flex-wrap:wrap }
h3 { font-size:16px; margin:14px 0; overflow-wrap:anywhere }
.grid { display:grid; grid-template-columns:repeat(auto-fill,minmax(min(205px,100%),1fr)); gap:16px; margin-bottom:28px }
article { border:1px solid var(--line); border-radius:var(--radius); padding:14px; min-width:0 }
.el-image { display:block; width:100%; aspect-ratio:1.35; background:var(--soft); border-radius:12px; padding:8px }
b { display:block; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; margin:12px 0 6px }
a:hover,.price { color:var(--accent) }
.price { font-size:18px }
article > .el-button { width:100% }
.el-radio-group { display:grid }
.el-radio { height:auto; margin:8px 0 }
.el-radio :deep(.el-radio__label) { white-space:normal; overflow-wrap:anywhere }
@media(max-width:520px) { .grid { grid-template-columns:repeat(2,minmax(0,1fr)); gap:10px } article { padding:10px } .price { font-size:16px } }
</style>
