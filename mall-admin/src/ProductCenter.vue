<template>
  <nav class="tabs" aria-label="商品管理">
    <router-link v-for="(name,key) in tabs" :key="key" :to="{path:'/products',query:key==='list'?{}:{tab:key}}"
                 :class="{active:tab===key}" :aria-current="tab===key?'page':null">{{ name }}</router-link>
  </nav>
  <Inventory v-if="tab==='inventory'" :key="route.fullPath" />
  <Reviews v-else-if="tab==='reviews'" />
  <FlashSales v-else-if="tab==='flash'" />
  <Products v-else />
</template>
<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useAuth } from './api'
import Products from './Products.vue'
import Inventory from './Inventory.vue'
import Reviews from './Reviews.vue'
import FlashSales from './FlashSales.vue'
const route = useRoute()
const role = useAuth().role
const tabs = role==='DEMO' ? {list:'商品列表',inventory:'库存预警',flash:'限时秒杀'} : role==='SUPPORT'? {reviews:'评价管理'} : role==='WAREHOUSE'? {inventory:'库存预警'} : {list:'商品列表',inventory:'库存预警',reviews:'评价管理',flash:'限时秒杀'}
const tab = computed(() => Object.keys(tabs).includes(route.query.tab) ? route.query.tab : Object.keys(tabs)[0])
</script>
<style scoped>
.tabs { display:flex; gap:4px; flex-wrap:wrap; margin-bottom:16px }
.tabs a { padding:9px clamp(9px,1.5vw,20px); color:var(--muted); border-radius:10px; font-weight:550 }
.tabs a:hover { background:var(--tint); color:var(--accent) }
.tabs .active { color:white; background:var(--accent) }
</style>
