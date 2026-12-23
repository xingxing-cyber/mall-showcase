<template>
  <section class="panel">
    <div class="tools"><h2>首页精选</h2><el-button v-if="!$demo" class="end" type="primary" :icon="Plus" @click="edit()">新增轮播图</el-button></div>
    <p class="tip">按排序值从小到大展示。没有配置时自动精选热销商品；全部停用可隐藏轮播。关联商品下架后不再展示。</p>
    <el-skeleton v-if="loading" :rows="4" animated />
    <el-empty v-else-if="!rows.length" :description="failed?'加载失败，请刷新重试':'尚未配置轮播图，首页使用自动精选'" />
    <div class="cards">
      <article v-for="row in rows" :key="row.id">
        <div class="preview">
          <div><small>排序 {{ row.sort }}</small><h3>{{ row.title }}</h3><p>{{ row.subtitle }}</p></div>
          <el-image v-if="picture(row)" :src="picture(row)" fit="contain" />
          <el-icon v-else :size="42"><Picture /></el-icon>
        </div>
        <div class="target">商品 #{{ row.spuId }} · {{ row.productName || '商品已删除' }}</div>
        <div class="actions">
          <span class="status" :class="!row.enabled?'':row.available?'good':'alert'">{{ !row.enabled?'已停用':row.available?'展示中':'商品不可用' }}</span>
          <el-button v-if="!$demo" link type="primary" @click="edit(row)">编辑</el-button>
          <el-button v-if="!$demo" link :disabled="saving || (!row.enabled && !row.available)" @click="toggle(row)">{{ row.enabled?'停用':'启用' }}</el-button>
          <el-button v-if="!$demo" link type="danger" :disabled="saving" @click="remove(row)">删除</el-button>
        </div>
      </article>
    </div>
  </section>
  <el-drawer v-model="show" :title="form.id?'编辑轮播图':'新增轮播图'" size="min(530px,100vw)" destroy-on-close :close-on-click-modal="false">
    <el-form label-position="top" @submit.prevent="save">
      <el-form-item label="跳转商品" required>
        <el-select v-model="form.spuId" filterable remote :remote-method="search" :loading="searching" placeholder="输入商品名称搜索在售商品" @change="selectProduct">
          <el-option v-for="row in choices" :key="row.id" :label="`${row.name} · #${row.id}`" :value="row.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="标题" required><el-input v-model.trim="form.title" maxlength="60" show-word-limit /></el-form-item>
      <el-form-item label="副标题"><el-input v-model.trim="form.subtitle" maxlength="100" show-word-limit /></el-form-item>
      <el-form-item label="轮播配图">
        <el-image v-if="picture(form)" class="thumb" :src="picture(form)" fit="contain" />
        <ImageUpload :label="form.image?'更换配图':'上传配图'" @pending="uploads+=$event" @uploaded="form.image=$event" />
        <el-button v-if="form.image" link type="primary" @click="form.image=''">改用商品主图</el-button>
        <small v-else>默认使用商品主图，上传后替换首页轮播右侧配图。</small>
      </el-form-item>
      <el-form-item label="排序值（越小越靠前）"><el-input-number v-model="form.sort" :min="0" :max="9999" :precision="0" /></el-form-item>
      <el-switch v-model="form.enabled" active-text="在首页展示" />
    </el-form>
    <template #footer><el-button @click="show=false">取消</el-button><el-button type="primary" :loading="saving" :disabled="uploads>0 || !form.title || !form.spuId || form.sort==null" @click="save">保存轮播图</el-button></template>
  </el-drawer>
</template>
<script setup>
import { ref,onMounted,computed } from 'vue'
import { Plus, Picture } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import ImageUpload from './ImageUpload.vue'
import { api,confirm } from './api'
const rows=ref([]), form=ref({}), products=ref([]), show=ref(false), uploads=ref(0)
const loading=ref(true), failed=ref(false), saving=ref(false), searching=ref(false)
const picture = row => row.image || (row.productImage?.startsWith('/upload/') ? '' : row.productImage)
const choices = computed(() => {
  const current=form.value
  if (!current.spuId || products.value.some(p=>p.id===current.spuId)) return products.value
  return [{id:current.spuId,name:current.productName || '原商品'},...products.value]
})
async function load() {
  loading.value=true
  try {
    const list=await api.get('/admin/banners')
    rows.value=list.map(row=>({...row,enabled:!!Number(row.enabled),available:!!Number(row.available)}))
    failed.value=false
  } catch { failed.value=true } finally { loading.value=false }
}
let latest=0
async function search(keyword='') {
  const current=++latest
  searching.value=true
  try {
    const data=await api.get('/admin/products',{params:{keyword,status:1}})
    if (current===latest) products.value=data.records
  } finally { if(current===latest) searching.value=false }
}
function selectProduct(id) {
  const p=products.value.find(p=>p.id===id)
  if (!p) return
  form.value.productImage=p.mainImage
  form.value.productName=p.name
  if (!form.value.title) form.value.title=p.name.slice(0,60)
  if (!form.value.subtitle) form.value.subtitle=(p.subtitle||'').slice(0,100)
}
function edit(row) {
  form.value=row?{...row}:{title:'',subtitle:'',image:'',sort:0,enabled:true}
  show.value=true
  search()
}
async function persist(row) {
  const {id,spuId,title,subtitle,image,sort,enabled}=row
  const data={spuId,title,subtitle,image,sort,enabled}
  saving.value=true
  try {
    if(id) await api.put(`/admin/banners/${id}`,data)
    else await api.post('/admin/banners',data)
    show.value=false
    ElMessage.success('轮播图已更新')
    await load()
  } catch { /* 已提示 */ } finally { saving.value=false }
}
function save() {
  const row=form.value
  if(!saving.value && !uploads.value && row.title && row.spuId && row.sort!=null) return persist(row)
}
function toggle(row) { return persist({...row,enabled:!row.enabled}) }
async function remove(row) {
  if(!await confirm(`删除轮播图「${row.title}」？${rows.value.length===1?'删除后首页将恢复自动精选。':''}`)) return
  await api.delete(`/admin/banners/${row.id}`)
  await load()
}
onMounted(load)
</script>
<style scoped>
.tip { color:var(--muted); line-height:1.8; margin-bottom:22px }
.cards { display:grid; grid-template-columns:repeat(auto-fill,minmax(min(320px,100%),1fr)); gap:18px }
article { border:1px solid var(--line); border-radius:16px; padding:12px }
.preview { display:grid; grid-template-columns:1.45fr 1fr; align-items:center; gap:12px; background:linear-gradient(115deg,#f2f7ff,#b3d1ff); padding:18px; min-height:146px; border-radius:12px }
.preview div { min-width:0 } .preview .el-image { height:108px; width:100% }
.preview .el-icon { justify-self:center; color:var(--muted) }
h3,.target,.preview p { overflow:hidden; text-overflow:ellipsis; white-space:nowrap }
h3 { margin:8px 0; font-size:19px } .target { margin:14px 4px 8px; color:var(--muted) }
.actions { display:flex; align-items:center; padding:4px } .status { margin-right:auto }
.thumb { width:88px; height:88px; background:var(--soft); margin-right:14px; border-radius:12px }
.el-form-item small { line-height:1.5 }
</style>
