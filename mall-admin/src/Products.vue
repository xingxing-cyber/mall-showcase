<template>
  <section class="panel">
    <div class="tools">
      <el-input v-model.trim="formFilters.keyword" clearable :prefix-icon="Search" placeholder="搜索商品名称" @keyup.enter="search" @clear="search" />
      <el-select v-model="formFilters.status" clearable placeholder="全部状态" @change="search">
        <el-option label="在售" :value="1" /><el-option label="已下架" :value="0" />
      </el-select>
      <el-button @click="search">查询</el-button>
      <ExportButton resource="products" name="商品" :params="filters" :disabled="loading || !data.total" />
      <el-button v-if="!$demo" class="end" type="primary" :icon="Plus" @click="edit()">新增商品</el-button>
    </div>
    <div v-if="!$demo" class="batch">
      <el-checkbox :model-value="!!data.records.length && selected.length===data.records.length" :indeterminate="selected.length>0 && selected.length<data.records.length"
                   :disabled="loading || !data.total" @change="selected=$event?data.records.map(r=>r.id):[]">全选本页 · 已选 {{ selected.length }}</el-checkbox>
      <el-button size="small" :disabled="!selected.length || changing" @click="setStatus(1)">批量上架</el-button>
      <el-button size="small" :disabled="!selected.length || changing" @click="setStatus(0)">批量下架</el-button>
    </div>
    <div v-loading="loading" class="records products" role="table" aria-label="商品列表">
      <div role="row" class="record labels">
        <span v-for="label in ['商品名称','分类','起售价','销量','库存','状态','操作']" :key="label" role="columnheader">{{ label }}</span>
      </div>
      <div v-for="row in data.records" :key="row.id" role="row" class="record">
        <div role="cell" class="product-title">
          <input v-if="!$demo" type="checkbox" class="row-check" v-model="selected" :value="row.id" :aria-label="`选择${row.name}`" />
          <div><b>{{ row.name }}</b><small>ID: {{ row.id }}</small></div>
        </div>
        <span class="category" role="cell">{{ categoryNames[row.categoryId] || '未分类' }}</span>
        <strong role="cell" class="amount">{{ money(row.price) }}</strong>
        <span role="cell" class="sales"><span class="compact-label">销量 </span>{{ row.sales }}</span>
        <router-link role="cell" class="stock" :class="{warning:row.minStock<=data.threshold}" :to="{path:'/products',query:{tab:'inventory',productId:row.id}}">
          <span class="compact-label">库存 </span>{{ row.stock }}<small v-if="row.minStock<=data.threshold">{{ row.minStock===0?'有缺货':'低库存' }}</small>
        </router-link>
        <span role="cell" class="status" :class="{good:row.status}">{{ row.status ? '在售' : '已下架' }}</span>
        <div role="cell" class="actions">
          <el-button link type="primary" @click="edit(row.id)">{{ $demo ? '查看详情' : '编辑' }}</el-button>
          <el-button v-if="!$demo" link type="danger" @click="remove(row)">删除</el-button>
        </div>
      </div>
    </div>
    <el-empty v-if="!loading && !data.total" :description="failed?'加载失败，请重试':'暂无符合条件的商品'" :image-size="94" />
    <el-pagination background :pager-count="5" :current-page="page" :page-size="15" :total="data.total" layout="total, prev, pager, next" @current-change="load" />
  </section>
  <el-drawer v-model="show" destroy-on-close :title="$demo ? '商品详情' : form.id ? '编辑商品' : '新增商品'" size="min(760px,100vw)" :close-on-click-modal="false">
    <el-form :disabled="$demo" label-position="top">
      <h2 class="form-heading">基本信息</h2>
      <el-form-item label="商品名称" required><el-input v-model.trim="form.name" maxlength="200" /></el-form-item>
      <div class="pair">
        <el-form-item label="所属分类" required>
          <el-select v-model="form.categoryId" filterable placeholder="请选择分类">
            <el-option v-for="(name,id) in categoryNames" :key="id" :value="Number(id)" :label="name" />
          </el-select>
        </el-form-item>
        <el-form-item label="上架状态"><el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="上架销售" /></el-form-item>
      </div>
      <el-form-item label="副标题"><el-input v-model.trim="form.subtitle" maxlength="255" /></el-form-item>
      <el-form-item label="商品主图">
        <el-input v-model.trim="form.mainImage" maxlength="255" placeholder="输入图片地址或上传图片" clearable />
        <div class="media">
          <el-image v-if="form.mainImage?.startsWith('/api/media/')" :src="form.mainImage" fit="contain" />
          <ImageUpload v-if="!$demo" label="上传主图" @pending="uploads+=$event" @uploaded="form.mainImage=$event" />
        </div>
      </el-form-item>
      <el-form-item label="商品详情"><el-input v-model="form.detail" type="textarea" :rows="3" maxlength="20000" /></el-form-item>
      <div class="tools"><h2>销售规格</h2><el-button v-if="!$demo" class="end" :icon="Plus" @click="form.skus.push(variant())">添加规格</el-button></div>
      <div v-for="(sku,i) in form.skus" :key="sku.id || sku.draftKey" class="variant">
        <el-form-item label="规格名称" required><el-input v-model.trim="sku.skuName" maxlength="200" placeholder="如 黑色 256G" /></el-form-item>
        <el-form-item label="价格（元）" required><el-input-number v-model="sku.price" :controls="false" :min="0.01" :precision="2" /></el-form-item>
        <el-form-item label="库存" required><el-input-number v-model="sku.stock" :controls="false" :min="0" :precision="0" /></el-form-item>
        <el-button v-if="!$demo" link type="danger" :disabled="form.skus.length===1" @click="form.skus.splice(i,1)">移除</el-button>
        <el-input v-model.trim="sku.image" class="image" placeholder="规格图片地址（选填）" maxlength="255" clearable />
        <div class="image media">
          <el-image v-if="sku.image?.startsWith('/api/media/')" :src="sku.image" fit="contain" />
          <ImageUpload v-if="!$demo" label="上传规格图" @pending="uploads+=$event" @uploaded="sku.image=$event" />
        </div>
      </div>
    </el-form>
    <template v-if="!$demo" #footer>
      <el-button @click="show=false">取消</el-button>
      <el-button type="primary" :disabled="uploads>0" :loading="saving" @click="save">保存商品</el-button>
    </template>
  </el-drawer>
</template>
<script setup>
import ImageUpload from './ImageUpload.vue'
import ExportButton from './ExportButton.vue'
import { usePage } from './usePage'
import { Plus, Search } from '@element-plus/icons-vue'
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { api, money, confirm } from './api'
const uploads = ref(0)
const show = ref(false), saving = ref(false), form = ref({})
const formFilters = ref({keyword:''}), categoryNames = ref({}), changing = ref(false)
const { data, page, selected, failed, loading, filters, load, search } = usePage('/admin/products', () => formFilters.value)
let draftId = 0
const variant = () => ({draftKey:`draft-${++draftId}`,skuName:'',price:1,stock:0,image:''})
async function setStatus(status) {
  const ids = [...selected.value]
  if (!await confirm(`确定${status?'上架':'下架'}所选的 ${ids.length} 件商品？`)) return
  changing.value = true
  try {
    await api.put('/admin/products/status',{ids,status})
    ElMessage.success('已更新商品状态')
    await load()
  } catch { /* 已提示 */ } finally { changing.value = false }
}
onMounted(async () => {
  const categories = await api.get('/categories')
  for (const c of categories) {
    categoryNames.value[c.id] = c.name
    for (const child of c.children || []) categoryNames.value[child.id] = `${c.name} / ${child.name}`
  }
})
async function edit(id) {
  if (id) {
    const {product,skus} = await api.get(`/admin/products/${id}`)
    form.value = {...product,skus:skus.map(s => ({...s,originalStock:s.stock}))}
  } else form.value = {name:'',status:1,skus:[variant()]}
  show.value = true
}
async function save() {
  const {id,...data} = form.value
  if (!data.name || !data.categoryId || data.skus.some(s => !s.skuName || !s.price || s.stock == null)) {
    return ElMessage.warning('请填写商品名称、分类和所有规格的名称、价格、库存')
  }
  data.skus = data.skus.map(({draftKey,...sku}) => sku)
  saving.value = true
  try {
    if (id) await api.put(`/admin/products/${id}`,data)
    else await api.post('/admin/products',data)
    show.value = false
    ElMessage.success('已保存')
    await load()
  } finally { saving.value = false }
}
async function remove(row) {
  if (!await confirm(`删除「${row.name}」及全部规格？历史订单将保留。`)) return
  await api.delete(`/admin/products/${row.id}`)
  await load()
}
</script>
<style scoped>
.products { --columns: 1.7fr 1fr 1fr .55fr .7fr .7fr 90px; }
.product-title { display: flex; align-items: center; gap: 12px; }
.product-title small { display: block; font-size: 12px; margin-top: 3px; }
.category { color: var(--muted); }
.stock { color:var(--accent) }
.stock:hover { text-decoration:underline }
.stock small { display:block; color:inherit; font-size:12px }
.stock.warning { color:#b45508 }
.form-heading { margin-bottom: 18px; }
.pair,.variant { display: grid; grid-template-columns: minmax(0,2fr) minmax(0,1fr); gap: 0 14px; }
.variant { grid-template-columns: 2fr 1fr 1fr auto; padding: 16px; margin-bottom: 14px; background: var(--soft); border-radius: 14px; border: 1px solid var(--line); }
.variant .el-form-item { min-width: 0; }
.variant .el-input-number { width: 100%; }
.media { display:flex; align-items:center; gap:12px; min-width:0 }
.media .el-image { width:58px; height:58px; flex:none; border-radius:8px; margin-top:6px }
.image { grid-column: 1/-1; }
@media (max-width: 1080px) {
  .products .record { grid-template-columns: minmax(0,1fr) auto; grid-template-areas: 'name status' 'category sales' 'stock stock' 'price actions'; }
  .product-title { grid-area: name; }
  .stock { grid-area:stock } .stock small { display:inline; margin-left:8px }
  .category { grid-area: category; font-size: 13px; }
  .sales { grid-area: sales; text-align: right; color: var(--muted); font-size: 13px; }
}
@media (max-width: 540px) {
  .variant { grid-template-columns: repeat(2,minmax(0,1fr)); }
  .variant .el-form-item:first-child { grid-column: 1 / -1; }
  .variant > .el-button { grid-area: 4 / 2; margin-top: 10px; justify-self: end; }
  .pair { grid-template-columns: minmax(0,1fr); }
}
</style>
