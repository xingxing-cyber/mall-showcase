<template>
  <section class="panel">
    <div class="tools">
      <el-input v-model.trim="form.keyword" clearable :prefix-icon="Search" placeholder="商品名称或规格" @keyup.enter="search" @clear="search" />
      <el-select v-model="form.level" aria-label="库存状态" @change="search">
        <el-option label="全部库存" value="all" /><el-option label="全部预警" value="warning" />
        <el-option label="低库存" value="low" /><el-option label="已缺货" value="empty" />
      </el-select>
      <el-select v-model="form.status" clearable placeholder="全部商品" @change="search">
        <el-option label="在售" :value="1" /><el-option label="已下架" :value="0" />
      </el-select>
      <el-button @click="search">查询</el-button>
      <el-tag v-if="form.productId" closable @close="router.replace('/products?tab=inventory')">商品 #{{ form.productId }}</el-tag>
      <small v-if="data.threshold" class="end">每个规格 ≤ {{ data.threshold }} 件预警，0 件为缺货</small>
    </div>
    <div v-if="!$demo" class="batch">
      <el-checkbox :model-value="!!data.records.length && selected.length===data.records.length" :indeterminate="!!selected.length && selected.length<data.records.length"
                   :disabled="loading || !data.total" @change="selected=$event?data.records.map(r=>r.id):[]">全选本页 · 已选 {{ selected.length }}</el-checkbox>
      <el-button size="small" type="primary" :disabled="!selected.length" @click="edit(data.records.filter(r=>selected.includes(r.id)))">批量调整库存</el-button>
    </div>
    <div v-loading="loading" class="records" role="table" aria-label="规格库存">
      <div class="record labels" role="row"><span v-for="title in ['商品 / 规格','销售状态','可用库存','库存状态','操作']" :key="title" role="columnheader">{{ title }}</span></div>
      <div v-for="row in data.records" :key="row.id" role="row" class="record">
        <label role="cell" class="name">
          <input v-if="!$demo" v-model="selected" class="row-check" type="checkbox" :value="row.id">
          <span><b>{{ row.name }}</b><small>{{ row.skuName }} · SKU #{{ row.id }}</small></span>
        </label>
        <span role="cell" class="sale">{{ row.status?'在售':'已下架' }}</span>
        <strong role="cell" class="amount">{{ row.stock }} 件</strong>
        <span role="cell" class="status" :class="!row.stock?'alert':row.stock<=data.threshold?'pending':'good'">{{ !row.stock?'已缺货':row.stock<=data.threshold?'低库存':'充足' }}</span>
        <div role="cell" class="actions"><span v-if="$demo">只读</span><el-button v-else link type="primary" @click="edit([row])">{{ row.stock<=data.threshold?'快捷补货':'调整库存' }}</el-button></div>
      </div>
    </div>
    <el-empty v-if="!loading && !data.total" :description="failed?'加载失败，请重试':'暂无符合条件的规格'" />
    <el-pagination v-if="data.total" background :pager-count="5" :current-page="page" :page-size="15" :total="data.total" layout="total,prev,pager,next" @current-change="load" />
  </section>
  <el-dialog v-model="show" title="调整规格库存" width="min(560px,94vw)" :close-on-click-modal="false">
    <div class="apply">
      <span>每个规格增加</span>
      <el-input-number v-model="amount" aria-label="补货数量" :min="1" :max="100000000" :precision="0" />
      <el-button :disabled="!amount" @click="apply">填入数量</el-button>
    </div>
    <p>可直接填写调整后的可用库存，不影响已下单占用的数量。</p>
    <div class="changes">
      <div v-for="row in draft" :key="row.id" class="change">
        <div><b>{{ row.name }} · {{ row.skuName }}</b><small>原库存 {{ row.originalStock }} 件</small></div>
        <el-input-number v-model="row.stock" :aria-label="`${row.skuName} 调整后库存`" :min="0" :max="100000000" :precision="0" controls-position="right" />
      </div>
    </div>
    <template #footer>
      <el-button @click="show=false">取消</el-button>
      <el-button type="primary" :loading="saving" :disabled="!changes.length || draft.some(r=>r.stock==null)" @click="save">保存 {{ changes.length }} 项调整</el-button>
    </template>
  </el-dialog>
</template>
<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Search } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { api, confirm } from './api'
import { usePage } from './usePage'
const {query} = useRoute(), router = useRouter()
const form = ref({keyword:'',level:query.level==='warning'?'warning':'all',productId:query.productId,status:query.status==='1'?1:undefined})
const { data, selected, page, loading, failed, search, load } = usePage('/admin/inventory', () => form.value)
const show = ref(false), saving = ref(false), draft = ref([]), amount = ref(20)
const changes = computed(() => draft.value.filter(row => row.stock!==row.originalStock).map(({id,stock,originalStock})=>({id,stock,originalStock})))
function edit(rows) {
  draft.value = rows.map(row=>({...row,originalStock:row.stock}))
  amount.value = 20
  show.value = true
}
function apply() {
  if (draft.value.some(row=>row.originalStock+amount.value>100000000)) return ElMessage.warning('单规格库存不能超过一亿件')
  draft.value.forEach(row=>{row.stock=row.originalStock+amount.value})
}
async function save() {
  const items = changes.value
  if (items.some(row=>row.stock<row.originalStock) && !await confirm('本次操作会减少部分规格的可用库存，确认保存？')) return
  saving.value = true
  try {
    await api.put('/admin/inventory',{changes:items})
    ElMessage.success('库存已更新')
    show.value = false
    await load()
  } catch { /* 保留调整明细供核对 */ } finally { saving.value = false }
}
</script>
<style scoped>
.records { --columns:2fr 1fr 1fr 1fr 90px }
.name,.apply,.change { display:flex; align-items:center; gap:12px }
.name { cursor:pointer; min-width:0 }
.name span,.change div { overflow-wrap:anywhere; min-width:0 }
.name small,.change small { display:block; margin-top:4px }
.sale,p { color:var(--muted) }
.apply { flex-wrap:wrap }
p { font-size:13px; margin:14px 0 }
.changes { max-height:44vh; overflow:auto }
.change { justify-content:space-between; border-top:1px solid var(--line); padding:14px 4px }
.el-input-number { width:136px; flex:none }
@media (max-width:1080px) {
  .records .record { grid-template-columns:minmax(0,1fr) auto; grid-template-areas:'name status' 'sale sale' 'price actions' }
  .name { grid-area:name } .sale { grid-area:sale; font-size:13px }
}
</style>
