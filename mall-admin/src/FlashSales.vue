<template>
  <section class="panel records">
    <div class="tools">
      <div><h2>限时秒杀</h2><p>名额与普通订单共享商品库存。每人每场限一单，活动价包邮。</p></div>
      <el-button class="end" :loading="loading" @click="load(page)">刷新</el-button>
      <el-button v-if="!$demo" type="primary" :icon="Plus" @click="open">新建活动</el-button>
    </div>
    <el-skeleton v-if="loading" animated :rows="4" />
    <el-empty v-else-if="!board" description="活动加载失败"><el-button @click="load(page)">重试</el-button></el-empty>
    <el-empty v-else-if="!board.total" :description="$demo ? '暂无活动' : '暂无活动，选择一个在售规格开始吧'" />
    <template v-else>
      <div class="record labels"><span>活动 / 商品</span><span>秒杀价</span><span>开始 / 结束</span><span>名额与订单</span><span>状态</span><span>操作</span></div>
      <div v-for="r in board.records" :key="r.id" class="record">
        <div><b>{{ r.name }}</b><small>{{ $demo && r.id < 0 ? '演示场次' : `#${r.id}` }} · {{ r.skuName }}</small></div>
        <div><strong>{{ money(r.price) }}</strong><small>原价 {{ money(r.listPrice) }}</small></div>
        <div>{{ stamp(r.startsAt) }}<small>至 {{ stamp(r.endsAt) }}</small></div>
        <div>剩余 {{ r.remaining }} / {{ r.quota }}<small>排队 {{ r.queued }} · 有效订单 {{ r.quota-r.remaining-r.queued }} · 失败 {{ r.failed }}</small></div>
        <div><span class="status" :class="{good:state(r)==='进行中',pending:state(r)==='待开始',alert:state(r)==='规格不可售'}">{{ state(r) }}</span></div>
        <div><el-button v-if="!$demo && !ended(r)" type="danger" link :disabled="saving" @click="stop(r)">停止</el-button><span v-else>—</span></div>
      </div>
      <el-pagination hide-on-single-page :current-page="page" :page-size="12" :total="board.total" layout="prev,pager,next" @current-change="load" />
    </template>
    <el-dialog v-model="visible" title="新建秒杀活动" width="min(500px,94vw)" :close-on-click-modal="false">
      <el-form label-position="top" @submit.prevent="save">
        <el-form-item label="在售商品" required>
          <el-select v-model="product" filterable remote :remote-method="search" :loading="searching" placeholder="输入商品名搜索" @change="selectProduct">
            <el-option v-for="p in products" :key="p.id" :value="p.id" :label="p.name+' · #'+p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="销售规格" required>
          <el-select v-model="form.skuId" :disabled="!skus.length" placeholder="选择有库存的规格" @change="form.price=null;form.quota=1">
            <el-option v-for="s in skus" :key="s.id" :value="s.id" :disabled="!s.stock || s.price<=0.01" :label="`${s.skuName} · ${money(s.price)} · 库存 ${s.stock}`" />
          </el-select>
        </el-form-item>
        <div class="pair">
          <el-form-item label="秒杀价（元）" required><el-input-number v-model="form.price" :precision="2" :min="0.01" :controls="false" placeholder="低于规格价" /></el-form-item>
          <el-form-item label="活动名额" required><el-input-number v-model="form.quota" :min="1" :max="Math.min(10000,sku?.stock||1)" :precision="0" /></el-form-item>
        </div>
        <el-form-item label="开始时间"><el-date-picker v-model="form.startsAt" type="datetime" value-format="x" placeholder="留空则立即开始" /></el-form-item>
        <el-form-item label="持续时间（分钟，最长 7 天）"><el-input-number v-model="form.minutes" :min="1" :max="10080" :precision="0" /></el-form-item>
        <p>不叠加会员价、优惠券或积分。发布后不能修改价格或名额，可提前停止新抢购。</p>
      </el-form>
      <template #footer><el-button @click="visible=false">取消</el-button><el-button type="primary" :loading="saving" @click="save">发布活动</el-button></template>
    </el-dialog>
  </section>
</template>
<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { api, money, confirm } from './api'
const url='/admin/flash-sales'
const board=ref(null),page=ref(1),loading=ref(false),saving=ref(false),visible=ref(false)
const form=ref({}),product=ref(null),products=ref([]),skus=ref([]),searching=ref(false)
const sku=computed(()=>skus.value.find(s=>s.id===form.value.skuId))
const now=ref(Date.now()),ended=r=>r.stopped || now.value>=r.endsAt
const state=r=>r.stopped?'已停止':ended(r)?'已结束':now.value<r.startsAt?'待开始':!r.remaining?'已抢完':!r.available?'规格不可售':'进行中'
const stamp=t=>new Date(t).toLocaleString('zh-CN',{month:'2-digit',day:'2-digit',hour:'2-digit',minute:'2-digit',hour12:false})
let offset=0,revision=0,searchId=0
const clock=setInterval(()=>now.value=Date.now()+offset,1000)
onUnmounted(()=>clearInterval(clock))
async function load(n){
  const id=++revision
  loading.value=true
  try {
    const data=await api.get(url,{params:{pageNo:n}})
    if(id!==revision) return
    offset=data.now-Date.now();now.value=data.now;page.value=n;board.value=data.page
  } catch { if(id===revision) board.value=null }
  finally { if(id===revision) loading.value=false }
}
async function search(keyword){
  const id=++searchId
  searching.value=true
  try {
    const result=await api.get('/admin/products',{params:{keyword,status:1}})
    if(id===searchId) products.value=result.records
  } catch { if(id===searchId) products.value=[] }
  finally { if(id===searchId) searching.value=false }
}
async function selectProduct(id){
  skus.value=[];form.value.skuId=null;form.value.price=null;form.value.quota=1
  try {
    const data=await api.get(`/admin/products/${id}`)
    if(product.value===id) skus.value=data.skus
  } catch { /* 请求拦截器已提示 */ }
}
function open(){
  form.value={minutes:60,quota:1,price:null};product.value=null;skus.value=[];visible.value=true;search('')
}
async function save(){
  if(saving.value) return
  const f=form.value
  if(!sku.value || !f.price || f.price>=sku.value.price || !f.minutes || !f.quota) return ElMessage.warning('请选择规格并填写低于规格价的秒杀价、名额和时长')
  saving.value=true
  try {
    await api.post(url,{...f,startsAt:f.startsAt?Number(f.startsAt):null})
    visible.value=false;ElMessage.success('活动已发布');await load(1)
  } catch { /* 请求拦截器已提示 */ }
  finally { saving.value=false }
}
async function stop(r){
  if(!await confirm(`停止活动 #${r.id}？已受理的请求仍会处理，已有订单不受影响。`)) return
  saving.value=true
  try { await api.put(`${url}/${r.id}/stop`);ElMessage.success('已停止抢购') }
  catch { /* 请求拦截器已提示 */ }
  finally { saving.value=false;load(page.value) }
}
onMounted(()=>load(1))
</script>
<style scoped>
.records { --columns:1.4fr 1fr 1.25fr 1.7fr .8fr 50px }
h2 { font-size:18px }
p,small { display:block;color:var(--muted);margin-top:5px;font-size:13px;line-height:1.6 }
strong { color:var(--accent) }
.pair { display:grid;grid-template-columns:1fr 1fr;gap:12px }
.el-form :deep(.el-input-number),.el-form :deep(.el-date-editor) { width:100% }
@media(max-width:1080px){ .record { grid-template-columns:1fr 1fr } .record>div:nth-child(even) { text-align:right } }
</style>
