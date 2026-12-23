<template>
  <div class="log-tabs">
    <el-button v-for="(title,key) in tabs" :key="key" :type="tab===key?'primary':'default'"
               @click="router.replace(key==='ops'?'/logs':'/logs?tab='+key)">{{ title }}</el-button>
  </div>
  <LoginEvents v-if="tab==='login'" />
  <Deliveries v-else-if="tab==='delivery'" />
  <ProductCache v-else-if="tab==='cache'" />
  <Protection v-else-if="tab==='protection'" />
  <Logs v-else />
</template>
<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import LoginEvents from './LoginEvents.vue'
import Logs from './Logs.vue'
import Deliveries from './Deliveries.vue'
import ProductCache from './ProductCache.vue'
import Protection from './Protection.vue'
import { useAuth } from './api'
const router=useRouter(), route=useRoute()
const tabs=useAuth().demo ? {cache:'商品缓存',protection:'服务保护'} : {ops:'操作日志',login:'登录日志',delivery:'通知投递',cache:'商品缓存',protection:'服务保护'}
const tab=computed(()=>Object.hasOwn(tabs,route.query.tab)?route.query.tab:Object.keys(tabs)[0])
</script>
<style scoped>
.log-tabs { display:flex; flex-wrap:wrap; gap:8px; margin-bottom:16px }
.log-tabs .el-button { margin:0 }
</style>
