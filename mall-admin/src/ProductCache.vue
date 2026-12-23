<template>
  <section class="panel cache">
    <header>
      <div><h2>商品详情缓存</h2><p>当前 API 实例启动以来的累计数据<span v-if="updated"> · {{ updated }} 更新</span></p></div>
      <div class="actions">
        <el-button v-if="!$demo" :disabled="!data || loading" :loading="clearing" @click="clearLocal">清理本机缓存</el-button>
        <el-button type="primary" :icon="Refresh" :loading="loading" :disabled="clearing" @click="load">刷新</el-button>
      </div>
    </header>
    <el-skeleton v-if="loading && !data" animated :rows="6" />
    <el-empty v-else-if="!data" description="缓存数据加载失败"><el-button @click="load">重试</el-button></el-empty>
    <template v-else>
      <el-alert v-if="data.shared.coolingDown" type="warning" :closable="false" title="Redis 访问异常，暂时跳过二级缓存。未命中的资料将从数据库读取。" />
      <div class="cards">
        <article v-for="(item,i) in cards" :key="item.label">
          <div class="label"><i :class="'tone'+i" />{{ item.label }}</div>
          <strong>{{ fmt(item.value) }}<small> 次</small></strong>
          <p>{{ item.note }}</p>
        </article>
      </div>
      <div class="bar" aria-hidden="true"><div v-for="(width,i) in summary.portions" :key="i" :class="'tone'+i" :style="{width:width+'%'}" /></div>
      <p>上图统计静态资料的读取来源。每次有效详情请求仍查一次实时数据，避免使用旧价格、库存、销量或上下架状态。</p>
      <div class="details">
        <section><h3>本机缓存</h3>
          <dl><dt>商品资料条目 · {{ data.localSeconds }} 秒</dt><dd>{{ fmt(data.entries) }}</dd>
            <dt>不存在的商品 ID · {{ data.missingSeconds }} 秒</dt><dd>{{ fmt(data.negatives) }}</dd>
            <dt>空值拦截次数</dt><dd>{{ fmt(data.negativeHits) }}</dd>
            <dt>实时数据查询次数</dt><dd>{{ fmt(data.liveReads) }}</dd></dl>
        </section>
        <section><h3>共享缓存 <small>Redis · {{ data.minSeconds }}–{{ data.maxSeconds }} 秒</small></h3>
          <dl><dt>等待其他实例加载</dt><dd>{{ fmt(data.shared.waits) }}</dd>
            <dt>绕过缓存回源</dt><dd>{{ fmt(data.shared.bypasses) }}</dd>
            <dt>无效资料读数</dt><dd>{{ fmt(data.shared.invalid) }}</dd>
            <dt>Redis 操作异常</dt><dd :class="{exception:data.shared.errors}">{{ fmt(data.shared.errors) }}</dd></dl>
        </section>
      </div>
      <footer><b>如何验证？</b>在买家端连续打开同一商品详情两次，刷新本页查看一级命中。清理本机缓存后再次打开商品，若共享副本未过期，二级命中会增加。</footer>
    </template>
  </section>
</template>
<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { api, confirm } from './api'
import { cacheSummary } from './cacheSummary'

const url='/admin/product-cache'
const data=ref(null),updated=ref(''),loading=ref(false),clearing=ref(false)
const fmt=value=>value.toLocaleString('zh-CN')
const summary=computed(()=>cacheSummary(data.value))
const cards=computed(()=>[
  {label:'一级命中 · Caffeine',value:data.value.hits,note:`本机命中率 ${summary.value.local}`},
  {label:'二级命中 · Redis',value:data.value.shared.hits,note:`本机未命中后，共享缓存命中率 ${summary.value.shared}`},
  {label:'资料回源 · MySQL',value:data.value.shared.loads,note:'含降级读取，不含实时字段查询'}
])
async function load(){
  if(loading.value) return
  loading.value=true
  try {
    data.value=await api.get(url)
    updated.value=new Date().toLocaleTimeString('zh-CN',{hour12:false})
  } catch { data.value=null;updated.value='' }
  finally { loading.value=false }
}
async function clearLocal(){
  if(clearing.value || !await confirm('清理当前 API 实例的商品资料和空值缓存？不会删除 Redis 数据、重置统计或更改库存。')) return
  clearing.value=true
  try {
    await api.delete(url+'/local')
    ElMessage.success('本机商品缓存已清理')
    await load()
  } catch { /* 拦截器提示 */ }
  finally { clearing.value=false }
}
onMounted(load)
</script>
<style scoped>
header,.actions,.label,.bar { display:flex;align-items:center }
header { justify-content:space-between;gap:16px;flex-wrap:wrap;margin-bottom:24px }
h2,h3 { margin:0 }
h3 { font-size:15px }
p,small,footer { color:var(--muted);font-size:13px;line-height:1.7;font-weight:400 }
p { margin:5px 0 0 }
.cards,.details { display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:16px;margin-top:22px }
article { padding:18px;border:1px solid var(--line);border-radius:14px }
.label { gap:8px;font-weight:550 }
i { width:9px;height:9px;border-radius:50% }
strong { display:block;margin:10px 0 0;font-size:29px;font-variant-numeric:tabular-nums;overflow-wrap:anywhere }
.bar { height:9px;overflow:hidden;background:var(--soft);border-radius:12px;margin:20px 0 9px }
.bar div { height:100% }
.tone0 { background:var(--accent) }
.tone1 { background:#18a48b }
.tone2 { background:#efaa50 }
.details { grid-template-columns:1fr 1fr;gap:clamp(18px,4vw,60px);margin:30px 0 22px }
dl { display:grid;grid-template-columns:1fr auto;gap:12px;margin:16px 0 0 }
dt { color:var(--muted) }
dd { margin:0;text-align:right;font-weight:600;font-variant-numeric:tabular-nums }
.exception { color:#bb540d }
footer { padding:14px 16px;background:var(--soft);border-radius:12px }
footer b { color:var(--ink);margin-right:6px }
@media(max-width:820px){ .cards,.details { grid-template-columns:1fr } .cards {gap:8px} article { padding:14px } strong {margin-top:4px;font-size:23px} }
</style>
