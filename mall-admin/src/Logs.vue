<template>
  <section class="panel">
    <div class="tools">
      <el-input v-model.trim="keyword" :prefix-icon="Search" clearable placeholder="操作人、操作或对象编号" @keyup.enter="load(1)" @clear="load(1)" />
      <el-select v-model="area" clearable placeholder="全部模块" @change="load(1)"><el-option v-for="label in modules" :key="label" :value="label" :label="label" /></el-select>
      <el-button @click="load(1)">查询</el-button>
    </div>
    <p>记录功能启用后成功提交的后台变更，不包含密码、地址或完整请求内容。</p>
    <div class="records" role="table" v-loading="loading" aria-label="操作日志">
      <div class="record labels" role="row"><span v-for="label in ['操作时间','操作人','模块','操作内容','操作对象']" :key="label" role="columnheader">{{ label }}</span></div>
      <div v-for="row in rows" :key="row.id" class="record" role="row">
        <time role="cell">{{ row.created.replace('T',' ').slice(0,19) }}</time>
        <span role="cell" class="actor">{{ row.actor }} · #{{ row.actorId }}</span>
        <span role="cell" class="module">{{ row.module }}</span>
        <b role="cell">{{ row.action }}</b><span role="cell" class="target">{{ row.target }}</span>
      </div>
    </div>
    <el-empty v-if="!loading && !rows.length" :description="failed?'日志加载失败，请重试':'暂无符合条件的日志'" />
    <el-pagination v-if="total" background :current-page="page" :page-size="15" :pager-count="5" :total="total" layout="total,prev,pager,next" @current-change="load" />
  </section>
</template>
<script setup>
import { ref,onMounted } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { api } from './api'
const modules=['轮播图','系统公告','商品','分类','物流','售后','用户','优惠券','评价','系统设置','管理员','AI 管理','智能体','站内通知','限时秒杀','商品缓存']
const area=ref(''),keyword=ref(''),page=ref(1),total=ref(0),rows=ref([]),loading=ref(true),failed=ref(false)
let latest=0
async function load(pageNo) {
  const id=++latest
  loading.value=true
  failed.value=false
  try {
    const data=await api.get('/admin/logs',{params:{module:area.value,keyword:keyword.value,pageNo}})
    if(id!==latest) return
    rows.value=data.records
    total.value=data.total
    page.value=pageNo
  } catch {
    if(id===latest) { rows.value=[]; total.value=0; failed.value=true }
  } finally { if(id===latest) loading.value=false }
}
onMounted(()=>load(1))
</script>
<style scoped>
p,time,.target { color:var(--muted) } p { margin-bottom:18px }
.records { --columns:1.2fr .8fr .68fr 1fr 1.45fr; min-height:48px }
.module { color:var(--accent); background:var(--tint); padding:4px 10px; width:fit-content; border-radius:8px; font-size:13px }
@media(max-width:1080px) {
  .record { grid-template-columns:1fr auto; grid-template-areas:'action module' 'target target' 'time actor' }
  b {grid-area:action} .module {grid-area:module;justify-self:end} .target {grid-area:target;text-align:left} time {grid-area:time;font-size:12px} .actor {grid-area:actor;font-size:12px}
}
</style>
