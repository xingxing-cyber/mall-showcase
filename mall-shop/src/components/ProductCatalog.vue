<template>
  <div class="page-container catalog">
    <ProductSpotlight v-if="discovery?.banners.length" :items="discovery.banners" />
    <el-skeleton-item v-else-if="home && discovering && !keyword" class="hero-placeholder" animated />
    <Recommendations v-if="discovery?.hot.length && !activeCat" :data="discovery" />
    <div v-if="!home || keyword" class="results">
      <h1>{{ keyword ? `“${keyword}” 的搜索结果` : '全部商品' }}</h1>
      <span v-if="!loading">共 {{ total }} 件商品</span>
    </div>
    <div class="tools">
      <nav class="categories" aria-label="商品分类">
        <button :aria-pressed="activeCat === null" @click="selectCategory(null)">
          <el-icon><Menu /></el-icon>全部商品
        </button>
        <button v-for="cat in categories" :key="cat.id" :aria-pressed="parent?.id === cat.id" @click="selectCategory(cat.id)">
          <el-icon><component :is="icons[cat.name] || CollectionTag" /></el-icon>{{ cat.name }}
        </button>
      </nav>
      <div class="sort" role="group" aria-label="商品排序">
        <span v-if="home && !keyword" class="count">共 {{ total }} 件商品</span>
        <button :aria-pressed="!sortBy" @click="sortBy = ''">综合</button>
        <button :aria-pressed="sortBy === 'sales'" @click="sortBy = 'sales'">销量</button>
        <button :aria-pressed="sortBy.startsWith('price')" :title="sortBy === 'price_asc' ? '按价格从高到低' : '按价格从低到高'"
          @click="sortBy = sortBy === 'price_asc' ? 'price_desc' : 'price_asc'">
          价格<el-icon><Top v-if="sortBy === 'price_asc'"/><Bottom v-else-if="sortBy === 'price_desc'"/><Sort v-else/></el-icon>
        </button>
      </div>
    </div>
    <nav v-if="parent?.children?.length" class="subcategories" aria-label="子分类">
      <button v-for="child in [parent, ...parent.children]" :key="child.id" :aria-pressed="activeCat === child.id" @click="selectCategory(child.id)">
        {{ child === parent ? '全部' : child.name }}
      </button>
    </nav>
    <div v-if="kinds.length" class="filters">
      <nav aria-label="商品类型">
        <span>类型</span>
        <button v-for="k in ['', ...kinds]" :key="k" :aria-pressed="kind === k" @click="selectKind(k)">{{ k || '不限' }}</button>
      </nav>
      <nav v-if="features.length" aria-label="主打功能">
        <span>主打功能</span>
        <button v-for="f in ['', ...features]" :key="f" :aria-pressed="feature === f" @click="feature = f">{{ f || '不限' }}</button>
      </nav>
    </div>
    <div v-if="loading" class="grid" aria-label="正在加载商品">
      <el-skeleton v-for="n in 3" :key="n" animated><template #template><el-skeleton-item variant="image" class="photo" /></template></el-skeleton>
    </div>
    <div v-else-if="products.length" class="grid">
      <router-link v-for="p in products" :key="p.id" class="product" :to="`/products/${p.id}`">
        <div class="photo" :data-image="productImage(p.mainImage)">
          <el-image :src="productImage(p.mainImage)" fit="contain" :alt="p.name">
            <template #error><el-icon :size="32"><Picture /></el-icon></template>
          </el-image>
        </div>
        <div class="caption">
          <div class="name"><h2>{{ p.name }}</h2><el-icon><TopRight /></el-icon></div>
          <p>{{ p.subtitle }}</p>
          <div class="meta"><span class="price">{{ p.price }}</span><span>已售 {{ p.sales }}</span></div>
        </div>
      </router-link>
    </div>
    <el-empty v-else :description="failed ? '商品加载失败' : '没有找到相关商品'">
      <el-button v-if="failed" @click="loadProducts">重新加载</el-button>
      <router-link v-else to="/products" @click="selectCategory(null)">查看全部商品</router-link>
    </el-empty>
    <el-pagination v-if="total > 8" v-model:current-page="pageNo" v-model:page-size="pageSize" :total="total" :page-sizes="[8, 12, 20, 40]"
      layout="prev, pager, next, sizes, total" :pager-count="5" background />
  </div>
</template>

<script setup>
import { computed, ref, watch, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { Apple, CollectionTag, Menu, Monitor, Iphone, Headset, Picture, Sort, Top, Bottom, TopRight } from '@element-plus/icons-vue'
import { getCategoryTree, getProducts } from '@/api'
import { demo } from '@/demo'
import { productImage } from '@/utils/productImage'
import { useUserStore } from '@/stores/user'
import request from '@/utils/request'
import Recommendations from './Recommendations.vue'
import ProductSpotlight from './ProductSpotlight.vue'

const props = defineProps({ home: Boolean })
const route = useRoute()
const icons = { 手机: Iphone, 笔记本电脑: Monitor, 耳机音响: Headset, 数码电器: Monitor, 服饰鞋包: CollectionTag, 食品生鲜: Apple }
const categories = ref([])
const activeCat = ref(null)
const parent = computed(() => categories.value.find(c => c.id === activeCat.value || c.children?.some(s => s.id === activeCat.value)))
const kind = ref(''), feature = ref('')
const filters = computed(() => parent.value?.filters || [])
const kinds = computed(() => [...new Set(filters.value.map(f => f.kind).filter(Boolean))])
const features = computed(() => [...new Set(filters.value.filter(f => !kind.value || f.kind === kind.value)
  .map(f => f.feature).filter(Boolean))])
function selectKind(value) {
  kind.value = value
  feature.value = ''
}
const keyword = computed(() => route.query.keyword || '')
const products = ref([])
const discovery = ref(null), discovering = ref(false)
const user = useUserStore()
watch([keyword, () => user.user?.id], async ([term],previous,onCleanup) => {
  discovery.value = null
  discovering.value = false
  if (!props.home || term) return
  let active = true
  onCleanup(() => { active = false })
  discovering.value = true
  try {
    const data = await request.get('/products/discovery')
    if (active) discovery.value = data
  } catch { /* 推荐失败不影响全部商品 */ }
  finally { if (active) discovering.value = false }
}, { immediate:true })
const total = ref(0)
const pageNo = ref(1)
const pageSize = ref(12)
const sortBy = ref('')
const loading = ref(true)
const failed = ref(false)
let requestId = 0

async function loadProducts() {
  const id = ++requestId
  loading.value = true
  failed.value = false
  try {
    const data = await getProducts({
      pageNo: pageNo.value, pageSize: pageSize.value, categoryId: activeCat.value ?? undefined,
      kind: kind.value || undefined, feature: feature.value || undefined,
      keyword: keyword.value || undefined, sortBy: sortBy.value || undefined
    })
    // 切换分类、排序时忽略过期响应。
    if (id !== requestId) return
    products.value = data.records || []
    total.value = data.total || 0
  } catch {
    if (id !== requestId) return
    products.value = []
    total.value = 0
    failed.value = true
  } finally {
    if (id === requestId) loading.value = false
  }
}
function selectCategory(id) { activeCat.value = id; selectKind('') }
watch(keyword, () => selectCategory(null))
watch([keyword, activeCat, kind, feature, sortBy, pageSize], () => { pageNo.value = 1 })
watch([keyword, activeCat, kind, feature, sortBy, pageSize, pageNo], loadProducts, { immediate: true })
onMounted(async () => {
  try {
    const roots = await getCategoryTree()
    // 演示站直接展示有商品的分类，普通商城仍使用原来的两级导航。
    const populated = roots.flatMap(c => [c, ...(c.children || [])]).filter(c => c.filters?.length)
    categories.value = demo && populated.length ? populated.map(c => ({ ...c, children: [] })) : roots
  } catch { categories.value = [] }
})
</script>
<style scoped>
.catalog { padding-top: 28px; }
.hero-placeholder { height: clamp(300px, 27vw, 355px); border-radius: 24px; }
.results, .tools, nav, button, .sort, .name, .meta { display: flex; align-items: center; }
.results, .tools, .name, .meta { justify-content: space-between; }
.results { align-items: baseline; flex-wrap: wrap; gap: 6px; margin: 10px 0; color: var(--muted); font-size: 14px; }
.results h1 { color: var(--ink); font-size: 28px; overflow-wrap: anywhere; }
.tools { margin: 34px 0 22px; gap: 16px; }
nav { gap: 10px; flex-wrap: wrap; }
button { white-space: nowrap; color: #515c71; font-size: 14px; transition: background .18s, color .18s; }
.categories button { gap: 8px; font-size: 15px; padding: 11px 20px; background: var(--soft); border-radius: 24px; }
.categories .el-icon { font-size: 18px; }
.categories button:hover { background: var(--tint); color: var(--accent); }
.categories button[aria-pressed=true] { color: white; background: var(--accent); }
.subcategories { gap: 22px; margin: -4px 0 22px 6px; }
.filters { margin: -4px 0 24px; display: grid; gap: 10px; }
.filters nav { display: flex; gap: 4px 8px; padding-left: 74px; position: relative; }
.filters span { position: absolute; left: 4px; top: 6px; color: var(--muted); font-size: 13px; }
.filters button { font-size: 13px; padding: 6px 10px; border-radius: 8px; }
.filters button[aria-pressed=true], .filters button:hover { background: var(--tint); color: var(--accent); }
.sort { gap: 24px; }
.count { font-size: 13px; color: var(--muted); padding-right: 22px; border-right: 1px solid var(--line); }
.sort button { gap: 3px; padding: 8px 0; }
button:hover, button[aria-pressed=true], .el-empty a { color: var(--accent); }
button[aria-pressed=true] { font-weight: 600; }
.grid { display: grid; grid-template-columns: repeat(3, minmax(0,1fr)); gap: 36px 24px; }
.photo { position: relative; display: grid; place-items: center; background: var(--soft); border-radius: var(--radius); overflow: hidden; color: #a1acbe; aspect-ratio: 1.47; }
.photo[data-image^="/demo/laptop"] { background: linear-gradient(135deg,#eff4fb,#e0e8f3); }
.photo[data-image^="/demo/phone"] { background: linear-gradient(135deg,#f4f1fb,#e7e5f5); }
.photo[data-image^="/demo/in-ear"], .photo[data-image^="/demo/voice"], .photo[data-image^="/demo/semi-ear"], .photo[data-image^="/demo/sport-earbuds"] { background: linear-gradient(135deg,#effaf8,#d8eee8); }
.photo[data-image^="/demo/over-ear"], .photo[data-image^="/demo/spatial"], .photo[data-image^="/demo/gaming-headset"] { background: linear-gradient(135deg,#f2f0fa,#e2dfef); }
.photo[data-image^="/demo/earphone"], .photo[data-image^="/demo/speaker"] { background: linear-gradient(135deg,#eef4fb,#dbe5f3); }
.photo .el-image { position: absolute; inset: 0; transition: transform .45s cubic-bezier(.2,.65,.35,1); }
.photo[data-image^="/demo/"] .el-image { inset: 7%; filter: drop-shadow(5px 12px 8px #32292420); }
.photo :deep(.el-image__wrapper) { display: grid; place-items: center; }
.product:hover .el-image { transform: scale(1.06); }
.product:hover h2, .product:hover .el-icon { color: var(--accent); }
.caption { padding: 16px 4px 0; }
h2, p { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
h2 { font-size: 19px; line-height: 1.5; }
.name .el-icon { color: var(--muted); font-size: 19px; }
p, .meta { color: var(--muted); font-size: 14px; margin-top: 5px; }
.meta { font-size: 13px; margin-top: 14px; }
.price { font-size: 23px; }
.el-pagination { margin-top: 36px; }
@media (max-width: 950px) {
  .grid { gap: 24px 16px; }
  .categories button { padding: 9px 14px; font-size: 14px; }
  .sort { gap: 18px; }
  .count { display: none; }
  .tools { flex-wrap: wrap; }
  .photo { aspect-ratio: 1.2; }
}
@media (max-width: 760px) {
  .catalog { padding-top: 16px; }
  .results h1 { font-size: 22px; }
  .tools { margin: 20px 0 10px; gap: 8px; }
  .categories { flex-wrap: nowrap; overflow-x: auto; scrollbar-width: none; flex: 1 0 100%; gap: 7px; }
  .categories button { padding: 9px 14px; gap: 5px; font-size: 13px; }
  .sort { gap: 19px; width: 100%; }
  .count { display: block; order: 1; margin-left: auto; padding: 0; border: 0; font-size: 12px; }
  .sort button, .subcategories button { font-size: 13px; }
  .subcategories { margin: 0 0 14px; gap: 14px; }
  .grid { grid-template-columns: repeat(2, minmax(0,1fr)); gap: 22px 12px; }
  .photo { aspect-ratio: 1.05; }
  .product:only-child { grid-column: 1 / -1; }
  .product:only-child .photo { aspect-ratio: 1.55; max-height: 280px; }
  .caption { padding: 10px 2px 0; }
  h2 { font-size: 15px; }
  .name .el-icon { display: none; }
  p, .meta { font-size: 12px; margin-top: 4px; }
  .price { font-size: 18px; }
  .hero-placeholder { height: clamp(218px, 52vw, 260px); }
}
@media (max-width: 500px) {
  .categories button { flex: 1; justify-content: center; padding: 9px 10px; }
  .categories .el-icon { display: none; }
}
@media (max-width: 365px) {
  .categories { gap: 4px; }
  .categories button { padding-inline: 5px; font-size: 12px; }
}
</style>
