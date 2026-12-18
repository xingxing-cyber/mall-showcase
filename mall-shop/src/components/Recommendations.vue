<template>
  <section class="suggest" aria-label="商品推荐">
    <header>
      <h2>商品推荐</h2>
      <nav aria-label="推荐方式">
        <button v-for="(label,key) in labels" :key="key" :aria-pressed="key===mode" @click="mode=key; offset=0">{{ label }}</button>
      </nav>
      <button v-if="items.length>3" class="more" @click="offset=offset ? 0 : 3"><el-icon><Refresh /></el-icon>换一组</button>
    </header>
    <div class="strip">
      <router-link v-for="p in visible" :key="p.id" :to="`/products/${p.id}`">
        <el-image :src="productImage(p.mainImage)" fit="contain" />
        <div><b :title="p.name">{{ p.name }}</b><small>{{ p.subtitle || `已售 ${p.sales} 件` }}</small><span class="price">{{ p.price }}</span></div>
      </router-link>
    </div>
  </section>
</template>
<script setup>
import { computed, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { productImage } from '@/utils/productImage'
const props = defineProps({ data:{type:Object,required:true} })
const labels = {personal:'猜你喜欢', hot:'热销推荐', fresh:'新品上架'}
const mode = ref('personal'), offset = ref(0)
const items = computed(() => props.data[mode.value])
const visible = computed(() => items.value.slice(offset.value,offset.value+3))
</script>
<style scoped>
.suggest { margin:28px 0; border-bottom:1px solid var(--line); padding-bottom:24px }
header,nav,a,.more { display:flex; align-items:center }
header { gap:18px; flex-wrap:wrap; margin-bottom:16px }
h2 { font-size:20px }
nav { background:var(--soft); border-radius:20px; padding:4px }
button { font-size:14px; color:var(--muted); border-radius:18px; padding:6px 15px; white-space:nowrap }
button[aria-pressed=true] { background:white; box-shadow:0 2px 7px #26376312; font-weight:600; color:var(--accent) }
.more { margin-left:auto; gap:5px; padding-inline:0 }
.strip { display:grid; gap:16px; grid-template-columns:repeat(3,minmax(0,1fr)) }
a { border:1px solid var(--line); border-radius:16px; padding:12px; gap:14px; min-width:0 }
a:hover { border-color:var(--accent); color:var(--accent) }
.el-image { flex:none; background:var(--soft); border-radius:12px; width:clamp(66px,7vw,94px); aspect-ratio:1; padding:6px }
a div { min-width:0 } b,small { display:block; white-space:nowrap; overflow:hidden; text-overflow:ellipsis }
small { color:var(--muted); margin:4px 0 7px }
.price { color:var(--accent); font-size:17px }
@media(max-width:820px) {
  .strip { display:flex; overflow-x:auto; scroll-snap-type:x mandatory; gap:10px; padding-bottom:4px }
  a { flex:0 0 min(82%,278px); scroll-snap-align:start; font-size:14px }
  header { gap:10px } h2 { font-size:18px } nav { order:3; width:100% } nav button { flex:1; font-size:13px; padding-inline:4px }
}
</style>
